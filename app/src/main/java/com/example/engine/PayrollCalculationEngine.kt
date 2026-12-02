package com.example.engine

import com.example.model.AttendanceCodes
import com.example.model.AttendanceRecord
import com.example.model.Employee
import com.example.model.Form24Snapshot
import com.example.model.HolidayEntry
import com.example.model.LeaveLedgerEntry
import com.example.model.LeaveSettings
import com.example.model.OvertimeEntry
import com.example.model.PtaxSlab
import com.example.model.RateRevision
import com.example.model.WageOverride
import java.util.Calendar
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

data class PeriodMetrics(
    val year: Int,
    val month: Int,
    val periodId: String,
    val startDateIso: String,
    val endDateIso: String,
    val daysInMonth: Int,
    val nhFhHolidayCount: Int,
    val matchingHolidays: List<HolidayEntry>
)

data class MusterSummary(
    val employee: Employee,
    val dailyCodes: List<String>,
    val totalWorkedDays: Int,
    val weeklyOffDays: Int,
    val nhFhEhDays: Int,
    val leaveDays: Int,
    val absentDays: Int,
    val totalDays: Int,
    val otHours: Double,
    val maxContinuousPresent: Int,
    val continuousWorkWarning: Boolean,
    val remarks: String
)

data class WageRowCalculation(
    val serialNo: Int,
    val employee: Employee,
    val totalDaysWorked: Int,
    val nhFhDaysWorked: Int,
    val otHours: Double,
    val dailyRate: Double,
    val monthlyEquivalent: Double,
    val basic: Double,
    val basicArrear: Double,
    val vda: Double,
    val hra: Double,
    val specialAllowance: Double,
    val nhFhWage: Double,
    val otherAllowance: Double,
    val lastMonthArrears: Double,
    val otAmount: Double,
    val gross: Double,
    val pfWageBase: Double,
    val pf: Double,
    val esiEligible: Boolean,
    val esi: Double,
    val ptax: Double,
    val lwf: Double,
    val otherDeduction: Double,
    val totalDeduction: Double,
    val netPayment: Double,
    val approved: Boolean,
    val auditSteps: List<Pair<String, String>>
)

data class OvertimeRowCalculation(
    val entry: OvertimeEntry,
    val employee: Employee,
    val normalHoursPerDay: Double,
    val normalHourlyRate: Double,
    val otHourlyRate: Double,
    val normalDailyEarning: Double,
    val otEarning: Double,
    val totalEarning: Double
)

data class LeaveRowCalculation(
    val entry: LeaveLedgerEntry,
    val earnedDays: Double,
    val totalAvailable: Double,
    val closingBalance: Double,
    val normalDailyWage: Double,
    val leaveWagesPayable: Double
)

enum class Form24MonthStatus { LIVE, SAVED, MISSING }

data class Form24MonthRow(
    val year: Int,
    val month: Int,
    val status: Form24MonthStatus,
    val estimatedDaysWorked: Double,
    val maxWorkmenDay: Int,
    val otHours: Double,
    val mandays: Double,
    val grossWages: Double,
    val pfDeducted: Double,
    val esiDeducted: Double
)

data class Form24HalfYearSummary(
    val year: Int,
    val isFirstHalf: Boolean, // true = Jan-Jun, false = Jul-Dec
    val rows: List<Form24MonthRow>,
    val totalEstimatedDays: Double,
    val peakMaxWorkmen: Int,
    val totalOtHours: Double,
    val totalMandays: Double,
    val totalGrossWages: Double,
    val totalPfDeducted: Double,
    val totalEsiDeducted: Double,
    val missingMonths: List<Int>
) {
    val hasMissingMonths: Boolean get() = missingMonths.isNotEmpty()
}

/**
 * Pure, unit-testable calculation engine preserving exact BHARAT HR Excel workbook formulas.
 */
object PayrollCalculationEngine {

    fun round2(value: Double): Double = Math.round(value * 100.0) / 100.0

    fun roundWhole(value: Double): Double = Math.round(value).toDouble()

    fun daysInMonth(year: Int, month: Int): Int {
        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, (month - 1).coerceIn(0, 11))
        cal.set(Calendar.DAY_OF_MONTH, 1)
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun dayOfWeekShort(year: Int, month: Int, day: Int): String {
        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, (month - 1).coerceIn(0, 11))
        cal.set(Calendar.DAY_OF_MONTH, day)
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SUNDAY -> "Sun"
            Calendar.MONDAY -> "Mon"
            Calendar.TUESDAY -> "Tue"
            Calendar.WEDNESDAY -> "Wed"
            Calendar.THURSDAY -> "Thu"
            Calendar.FRIDAY -> "Fri"
            Calendar.SATURDAY -> "Sat"
            else -> ""
        }
    }

    fun calculateControlMetrics(
        year: Int,
        month: Int,
        holidays: List<HolidayEntry>,
        extraOneOffDates: List<String> = emptyList()
    ): PeriodMetrics {
        val days = daysInMonth(year, month)
        val periodId = String.format(Locale.US, "%04d-%02d", year, month)
        val startIso = "$periodId-01"
        val endIso = String.format(Locale.US, "%04d-%02d-%02d", year, month, days)
        val inMonthHolidays = holidays.filter {
            it.dateIso.startsWith(periodId) && it.countAsNhFh
        }
        val extraCount = extraOneOffDates.count { extra ->
            extra.startsWith(periodId) && inMonthHolidays.none { it.dateIso == extra }
        }
        return PeriodMetrics(
            year = year,
            month = month,
            periodId = periodId,
            startDateIso = startIso,
            endDateIso = endIso,
            daysInMonth = days,
            nhFhHolidayCount = inMonthHolidays.size + extraCount,
            matchingHolidays = inMonthHolidays
        )
    }

    /**
     * FORM XVI Muster Roll summary including >6 continuous Present ('P') warning.
     */
    fun calculateMusterSummary(
        employee: Employee,
        attendance: AttendanceRecord?,
        daysInMonth: Int,
        overtimeEntriesForEmp: List<OvertimeEntry> = emptyList()
    ): MusterSummary {
        val rawCodes = attendance?.dailyCodes ?: emptyList()
        val normalized = List(daysInMonth) { idx ->
            rawCodes.getOrNull(idx)?.uppercase(Locale.US)?.trim().orEmpty()
        }

        var worked = 0
        var weeklyOff = 0
        var nhFhEh = 0
        var leave = 0
        var absent = 0
        var currentStreak = 0
        var maxStreak = 0

        for (code in normalized) {
            when {
                code == AttendanceCodes.PRESENT -> {
                    worked++
                    currentStreak++
                    if (currentStreak > maxStreak) maxStreak = currentStreak
                }
                code == AttendanceCodes.WEEKLY_OFF -> {
                    weeklyOff++
                    currentStreak = 0
                }
                code in AttendanceCodes.HOLIDAY_CODES -> {
                    nhFhEh++
                    currentStreak = 0
                }
                code in AttendanceCodes.LEAVE_CODES -> {
                    leave++
                    currentStreak = 0
                }
                code == AttendanceCodes.ABSENT -> {
                    absent++
                    currentStreak = 0
                }
                else -> {
                    currentStreak = 0
                }
            }
        }

        val entryOtSum = overtimeEntriesForEmp.sumOf { it.durationHours }
        val totalOt = if (entryOtSum > 0.0) entryOtSum else (attendance?.otHours ?: 0.0)

        return MusterSummary(
            employee = employee,
            dailyCodes = normalized,
            totalWorkedDays = worked,
            weeklyOffDays = weeklyOff,
            nhFhEhDays = nhFhEh,
            leaveDays = leave,
            absentDays = absent,
            totalDays = worked + weeklyOff + nhFhEh + leave,
            otHours = round2(totalOt),
            maxContinuousPresent = maxStreak,
            continuousWorkWarning = maxStreak > 6,
            remarks = attendance?.remarks.orEmpty()
        )
    }

    /**
     * Jharkhand Professional Tax slab lookup using annualized gross (editable table from Rates sheet).
     */
    fun calculateJharkhandPTax(monthlyGross: Double, slabs: List<PtaxSlab>): Double {
        if (monthlyGross <= 0.0 || slabs.isEmpty()) return 0.0
        val annualized = monthlyGross * 12.0
        val matched = slabs.firstOrNull { annualized >= it.minAnnualIncome && annualized <= it.maxAnnualIncome }
            ?: slabs.lastOrNull { annualized >= it.minAnnualIncome }
        return round2(matched?.monthlyTax ?: 0.0)
    }

    /**
     * FORM XVII Wage Register exact workbook calculation engine.
     */
    fun calculateWageRow(
        serialNo: Int,
        employee: Employee,
        muster: MusterSummary,
        override: WageOverride?,
        rates: RateRevision
    ): WageRowCalculation {
        val dailyRate = employee.dailyRate
        val workedDays = muster.totalWorkedDays
        val nhFhDays = muster.nhFhEhDays
        val otHours = muster.otHours

        // 1. Basic = Daily Rate x Total Days Worked
        val basic = round2(dailyRate * workedDays)
        val basicArrear = round2(override?.basicArrear ?: 0.0)
        val vda = round2(override?.vda ?: 0.0)
        val hra = round2(override?.hra ?: 0.0)
        val specialAllowance = round2(override?.specialAllowance ?: 0.0)

        // 2. NH/FH Wage = NH/FH Days x Daily Rate x NH/FH Extra Wage Multiple
        val nhFhWage = round2(nhFhDays * dailyRate * rates.nhFhMultiple)
        val otherAllowance = round2(override?.otherAllowance ?: 0.0)
        val lastMonthArrears = round2(override?.lastMonthArrears ?: 0.0)

        // 3. OT Amount = OT Hours x (Daily Rate / Hours per Day) x OT Multiple
        val safeHoursPerDay = if (rates.hoursPerDay > 0.0) rates.hoursPerDay else 8.0
        val normalHourlyRate = dailyRate / safeHoursPerDay
        val otAmount = round2(otHours * normalHourlyRate * rates.otMultiple)

        // 4. Gross = Sum of earning components
        val gross = round2(
            basic + basicArrear + vda + hra + specialAllowance +
                nhFhWage + otherAllowance + lastMonthArrears + otAmount
        )

        // 5. PF = PF Rate% x MIN(Basic + Basic Arrear + VDA, PF Ceiling)
        val pfEligibleBase = basic + basicArrear + vda
        val pfCappedBase = min(pfEligibleBase, rates.pfWageCeiling)
        val pf = roundWhole(pfCappedBase * (rates.pfRatePercent / 100.0))

        // 6. ESI = CEIL(ESI Rate% x Gross) if (Gross - OT Amount) <= ESI Wage Ceiling
        val grossExclOt = gross - otAmount
        val esiEligible = gross > 0.0 && grossExclOt <= rates.esiWageCeiling
        val esi = if (esiEligible) ceil(gross * (rates.esiRatePercent / 100.0)) else 0.0

        // 7. Jharkhand PTax slab lookup
        val ptax = calculateJharkhandPTax(gross, rates.parsedPtaxSlabs())
        val lwf = round2(override?.lwf ?: 0.0)
        val otherDeduction = round2(override?.otherDeduction ?: 0.0)

        // 8. Total Deduction & Net Payment
        val totalDeduction = round2(pf + esi + ptax + lwf + otherDeduction)
        val netPayment = round2(gross - totalDeduction)
        val monthlyEq = round2(dailyRate * rates.monthlyDays)

        val auditSteps = listOf(
            "Basic" to "₹${fmt(dailyRate)} × $workedDays days = ₹${fmt(basic)}",
            "NH/FH Wage" to "$nhFhDays days × ₹${fmt(dailyRate)} × ${rates.nhFhMultiple}x = ₹${fmt(nhFhWage)}",
            "OT Amount" to "${fmt(otHours)} hrs × (₹${fmt(dailyRate)} ÷ ${fmt(safeHoursPerDay)}) × ${rates.otMultiple}x = ₹${fmt(otAmount)}",
            "Gross Wages" to "Sum of all earnings = ₹${fmt(gross)}",
            "PF (${rates.pfRatePercent}%)" to "MIN(Basic+Arrear+VDA = ₹${fmt(pfEligibleBase)}, Ceiling ₹${fmt(rates.pfWageCeiling)}) × ${rates.pfRatePercent}% = ₹${fmt(pf)}",
            "ESI (${rates.esiRatePercent}%)" to if (esiEligible) "Gross excl. OT (₹${fmt(grossExclOt)}) ≤ ₹${fmt(rates.esiWageCeiling)} → CEIL(₹${fmt(gross)} × ${rates.esiRatePercent}%) = ₹${fmt(esi)}" else "Gross excl. OT (₹${fmt(grossExclOt)}) > ₹${fmt(rates.esiWageCeiling)} → ₹0.00",
            "Jharkhand PTax" to "Annualized ₹${fmt(gross * 12)} slab → ₹${fmt(ptax)}",
            "Total Deductions" to "PF + ESI + PTax + LWF + Other = ₹${fmt(totalDeduction)}",
            "Net Payment" to "₹${fmt(gross)} − ₹${fmt(totalDeduction)} = ₹${fmt(netPayment)}"
        )

        return WageRowCalculation(
            serialNo = serialNo,
            employee = employee,
            totalDaysWorked = workedDays,
            nhFhDaysWorked = nhFhDays,
            otHours = otHours,
            dailyRate = dailyRate,
            monthlyEquivalent = monthlyEq,
            basic = basic,
            basicArrear = basicArrear,
            vda = vda,
            hra = hra,
            specialAllowance = specialAllowance,
            nhFhWage = nhFhWage,
            otherAllowance = otherAllowance,
            lastMonthArrears = lastMonthArrears,
            otAmount = otAmount,
            gross = gross,
            pfWageBase = pfCappedBase,
            pf = pf,
            esiEligible = esiEligible,
            esi = esi,
            ptax = ptax,
            lwf = lwf,
            otherDeduction = otherDeduction,
            totalDeduction = totalDeduction,
            netPayment = netPayment,
            approved = override?.approved ?: false,
            auditSteps = auditSteps
        )
    }

    /**
     * FORM XXIII Overtime Register calculation.
     */
    fun calculateOvertimeRow(
        entry: OvertimeEntry,
        employee: Employee,
        rates: RateRevision
    ): OvertimeRowCalculation {
        val hoursPerDay = if (rates.hoursPerDay > 0.0) rates.hoursPerDay else 8.0
        val normalHourly = round2(employee.dailyRate / hoursPerDay)
        val otHourly = round2(normalHourly * rates.otMultiple)
        val normalDaily = round2(employee.dailyRate)
        val otEarning = round2(entry.durationHours * (employee.dailyRate / hoursPerDay) * rates.otMultiple)
        return OvertimeRowCalculation(
            entry = entry,
            employee = employee,
            normalHoursPerDay = hoursPerDay,
            normalHourlyRate = normalHourly,
            otHourlyRate = otHourly,
            normalDailyEarning = normalDaily,
            otEarning = otEarning,
            totalEarning = round2(normalDaily + otEarning)
        )
    }

    /**
     * Form No. 15 Leave with Wages formula:
     * leaveEarned = earnedPerFullMonth * MIN(1, daysWorked / daysWorkedThreshold), 0 if daysWorked <= 0
     */
    fun calculateLeaveEarned(daysWorked: Double, settings: LeaveSettings): Double {
        if (daysWorked <= 0.0 || settings.daysWorkedThreshold <= 0.0) return 0.0
        val ratio = min(1.0, daysWorked / settings.daysWorkedThreshold)
        return round2(settings.earnedPerFullMonth * ratio)
    }

    fun calculateLeaveRow(
        entry: LeaveLedgerEntry,
        employee: Employee,
        settings: LeaveSettings
    ): LeaveRowCalculation {
        val earned = calculateLeaveEarned(entry.daysWorked, settings)
        val totalAvailable = round2(entry.openingBalance + earned)
        val closing = round2((totalAvailable - entry.leaveEnjoyed).coerceAtLeast(0.0))
        val normalDailyWage = if (entry.daysWorked > 0.0 && entry.wagesEarned > 0.0) {
            round2(entry.wagesEarned / entry.daysWorked)
        } else {
            round2(employee.dailyRate)
        }
        val leaveWagesPayable = round2(entry.leaveEnjoyed * normalDailyWage)
        return LeaveRowCalculation(
            entry = entry,
            earnedDays = earned,
            totalAvailable = totalAvailable,
            closingBalance = closing,
            normalDailyWage = normalDailyWage,
            leaveWagesPayable = leaveWagesPayable
        )
    }

    /**
     * Form XXIV Calc half-yearly aggregation (Jan-Jun or Jul-Dec).
     * Distinguishes LIVE (current selected control month), SAVED (historical snapshot), and MISSING.
     */
    fun calculateForm24HalfYear(
        year: Int,
        isFirstHalf: Boolean,
        liveYear: Int,
        liveMonth: Int,
        liveMusters: List<MusterSummary>,
        liveWages: List<WageRowCalculation>,
        savedSnapshots: List<Form24Snapshot>
    ): Form24HalfYearSummary {
        val months = if (isFirstHalf) (1..6).toList() else (7..12).toList()
        val snapshotMap = savedSnapshots.filter { it.year == year }.associateBy { it.month }

        val rows = months.map { m ->
            val saved = snapshotMap[m]
            if (year == liveYear && m == liveMonth) {
                val liveRow = buildLiveForm24Row(year, m, liveMusters, liveWages)
                // If user already saved a snapshot for live month, show LIVE with live totals (or latest)
                liveRow
            } else if (saved != null) {
                Form24MonthRow(
                    year = year,
                    month = m,
                    status = Form24MonthStatus.SAVED,
                    estimatedDaysWorked = saved.estimatedDaysWorked,
                    maxWorkmenDay = saved.maxWorkmenDay,
                    otHours = saved.otHours,
                    mandays = saved.mandays,
                    grossWages = saved.grossWages,
                    pfDeducted = saved.pfDeducted,
                    esiDeducted = saved.esiDeducted
                )
            } else {
                Form24MonthRow(
                    year = year,
                    month = m,
                    status = Form24MonthStatus.MISSING,
                    estimatedDaysWorked = 0.0,
                    maxWorkmenDay = 0,
                    otHours = 0.0,
                    mandays = 0.0,
                    grossWages = 0.0,
                    pfDeducted = 0.0,
                    esiDeducted = 0.0
                )
            }
        }

        val missing = rows.filter { it.status == Form24MonthStatus.MISSING }.map { it.month }
        return Form24HalfYearSummary(
            year = year,
            isFirstHalf = isFirstHalf,
            rows = rows,
            totalEstimatedDays = round2(rows.sumOf { it.estimatedDaysWorked }),
            peakMaxWorkmen = rows.maxOfOrNull { it.maxWorkmenDay } ?: 0,
            totalOtHours = round2(rows.sumOf { it.otHours }),
            totalMandays = round2(rows.sumOf { it.mandays }),
            totalGrossWages = round2(rows.sumOf { it.grossWages }),
            totalPfDeducted = round2(rows.sumOf { it.pfDeducted }),
            totalEsiDeducted = round2(rows.sumOf { it.esiDeducted }),
            missingMonths = missing
        )
    }

    fun buildLiveForm24Row(
        year: Int,
        month: Int,
        musters: List<MusterSummary>,
        wages: List<WageRowCalculation>
    ): Form24MonthRow {
        val days = daysInMonth(year, month)
        var maxWorkmenOnAnyDay = 0
        var activeWorkDays = 0
        for (d in 0 until days) {
            val presentOnDay = musters.count { it.dailyCodes.getOrNull(d) == AttendanceCodes.PRESENT }
            if (presentOnDay > 0) activeWorkDays++
            if (presentOnDay > maxWorkmenOnAnyDay) maxWorkmenOnAnyDay = presentOnDay
        }
        val mandays = musters.sumOf { it.totalWorkedDays }.toDouble()
        val otHours = round2(wages.sumOf { it.otHours })
        val gross = round2(wages.sumOf { it.gross })
        val pf = round2(wages.sumOf { it.pf })
        val esi = round2(wages.sumOf { it.esi })

        return Form24MonthRow(
            year = year,
            month = month,
            status = Form24MonthStatus.LIVE,
            estimatedDaysWorked = activeWorkDays.toDouble(),
            maxWorkmenDay = maxWorkmenOnAnyDay,
            otHours = otHours,
            mandays = mandays,
            grossWages = gross,
            pfDeducted = pf,
            esiDeducted = esi
        )
    }

    fun maskSensitive(raw: String, visibleSuffix: Int = 4): String {
        val clean = raw.trim()
        if (clean.isEmpty()) return "—"
        if (clean.length <= visibleSuffix) return "••••"
        val maskedLen = (clean.length - visibleSuffix).coerceAtMost(10)
        return "•".repeat(maskedLen) + clean.takeLast(visibleSuffix)
    }

    fun fmt(value: Double): String = String.format(Locale.US, "%,.2f", value)
    fun fmtInt(value: Double): String = String.format(Locale.US, "%,d", value.roundToInt())
}
