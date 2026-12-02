package com.example

import com.example.engine.Form24MonthStatus
import com.example.engine.PayrollCalculationEngine
import com.example.model.AttendanceCodes
import com.example.model.AttendanceRecord
import com.example.model.Employee
import com.example.model.Form24Snapshot
import com.example.model.HolidayEntry
import com.example.model.LeaveLedgerEntry
import com.example.model.LeaveSettings
import com.example.model.RateRevision
import com.example.model.WageOverride
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PayrollCalculationEngineTest {

    @Test
    fun controlMetrics_countsDaysAndNhFhHolidays() {
        val holidays = listOf(
            HolidayEntry(dateIso = "2026-11-15", holidayName = "Jharkhand Foundation Day", countAsNhFh = true),
            HolidayEntry(dateIso = "2026-11-24", holidayName = "Guru Nanak Jayanti", countAsNhFh = true),
            HolidayEntry(dateIso = "2026-11-10", holidayName = "Restricted Local", countAsNhFh = false),
            HolidayEntry(dateIso = "2026-10-02", holidayName = "Gandhi Jayanti", countAsNhFh = true)
        )
        val metrics = PayrollCalculationEngine.calculateControlMetrics(2026, 11, holidays, listOf("2026-11-28"))
        assertEquals(30, metrics.daysInMonth)
        assertEquals("2026-11-01", metrics.startDateIso)
        assertEquals("2026-11-30", metrics.endDateIso)
        assertEquals(3, metrics.nhFhHolidayCount)
    }

    @Test
    fun musterSummary_flagsContinuousPresentOverSixDays() {
        val emp = Employee(id = "e1", employeeCode = "APX-101", name = "Fictional Worker", dailyRate = 650.0)
        val sevenP = List(7) { AttendanceCodes.PRESENT } + listOf(AttendanceCodes.WEEKLY_OFF, AttendanceCodes.NH, AttendanceCodes.CL, AttendanceCodes.ABSENT)
        val rec = AttendanceRecord(periodId = "2026-11", employeeId = "e1", dailyCodes = sevenP, otHours = 4.0)
        val summary = PayrollCalculationEngine.calculateMusterSummary(emp, rec, 11)
        assertEquals(7, summary.totalWorkedDays)
        assertEquals(1, summary.weeklyOffDays)
        assertEquals(1, summary.nhFhEhDays)
        assertEquals(1, summary.leaveDays)
        assertEquals(1, summary.absentDays)
        assertEquals(7, summary.maxContinuousPresent)
        assertTrue(summary.continuousWorkWarning)
    }

    @Test
    fun wageCalculation_matchesWorkbookFormulas_pfCeiling_esiCeil_andPtax() {
        val rates = RateRevision(
            pfRatePercent = 12.0,
            pfWageCeiling = 25000.0,
            esiRatePercent = 0.75,
            esiWageCeiling = 21000.0,
            otMultiple = 2.0,
            hoursPerDay = 8.0,
            nhFhMultiple = 1.0,
            monthlyDays = 26
        )
        val emp = Employee(id = "e1", employeeCode = "APX-101", name = "Aarav Kumar", dailyRate = 650.0)
        // 24 P + 1 NH + 4 OT hrs
        val codes = List(24) { AttendanceCodes.PRESENT } + listOf(AttendanceCodes.NH) + List(5) { AttendanceCodes.WEEKLY_OFF }
        val muster = PayrollCalculationEngine.calculateMusterSummary(
            emp, AttendanceRecord(dailyCodes = codes, otHours = 4.0), 30
        )
        val override = WageOverride(vda = 500.0, hra = 1000.0, specialAllowance = 400.0, lwf = 20.0)
        val row = PayrollCalculationEngine.calculateWageRow(1, emp, muster, override, rates)

        // Basic = 650 * 24 = 15600
        assertEquals(15600.0, row.basic, 0.01)
        // NH/FH = 1 * 650 * 1 = 650
        assertEquals(650.0, row.nhFhWage, 0.01)
        // OT = 4 * (650 / 8) * 2 = 650
        assertEquals(650.0, row.otAmount, 0.01)
        // Gross = 15600 + 500 + 1000 + 400 + 650 + 650 = 18800
        assertEquals(18800.0, row.gross, 0.01)
        // PF = 12% of MIN(15600 + 500 = 16100, 25000) = 1932
        assertEquals(1932.0, row.pf, 0.01)
        // ESI eligible since Gross - OT = 18150 <= 21000 -> CEIL(18800 * 0.75%) = CEIL(141.0) = 141
        assertTrue(row.esiEligible)
        assertEquals(141.0, row.esi, 0.01)
        // PTax: 18800 * 12 = 225600 <= 300000 -> 0
        assertEquals(0.0, row.ptax, 0.01)
        // Total Deductions = 1932 + 141 + 0 + 20 = 2093; Net = 18800 - 2093 = 16707
        assertEquals(2093.0, row.totalDeduction, 0.01)
        assertEquals(16707.0, row.netPayment, 0.01)
    }

    @Test
    fun esiEligibility_excludesOvertimeWhenCheckingCeiling() {
        val rates = RateRevision(esiRatePercent = 0.75, esiWageCeiling = 21000.0)
        val emp = Employee(id = "e2", employeeCode = "APX-102", name = "Meera Devi", dailyRate = 800.0)
        // 26 days * 800 = 20800 (<= 21000), plus 8 hrs OT = 1600 -> Gross = 22400 (> 21000), but Gross - OT = 20800 <= 21000!
        val codes = List(26) { AttendanceCodes.PRESENT } + List(4) { AttendanceCodes.WEEKLY_OFF }
        val muster = PayrollCalculationEngine.calculateMusterSummary(emp, AttendanceRecord(dailyCodes = codes, otHours = 8.0), 30)
        val row = PayrollCalculationEngine.calculateWageRow(1, emp, muster, null, rates)
        assertTrue(row.esiEligible)
        assertEquals(168.0, row.esi, 0.01) // ceil(22400 * 0.0075) = 168

        // High earner whose Gross - OT > 21000 must have ESI = 0 and Jharkhand PTax applied
        val seniorEmp = Employee(id = "e3", employeeCode = "APX-103", name = "Rohan Das", dailyRate = 1200.0)
        val seniorMuster = PayrollCalculationEngine.calculateMusterSummary(seniorEmp, AttendanceRecord(dailyCodes = codes), 30)
        val seniorRow = PayrollCalculationEngine.calculateWageRow(2, seniorEmp, seniorMuster, null, rates)
        assertFalse(seniorRow.esiEligible)
        assertEquals(0.0, seniorRow.esi, 0.01)
        // 31200 * 12 = 374,400 -> Jharkhand PTax slab 300,001..500,000 = ₹100/mo
        assertEquals(100.0, seniorRow.ptax, 0.01)
    }

    @Test
    fun leaveAccrual_exactWorkbookFormula() {
        val settings = LeaveSettings(earnedPerFullMonth = 1.5, daysWorkedThreshold = 20.0)
        assertEquals(0.0, PayrollCalculationEngine.calculateLeaveEarned(0.0, settings), 0.001)
        assertEquals(0.75, PayrollCalculationEngine.calculateLeaveEarned(10.0, settings), 0.001)
        assertEquals(1.5, PayrollCalculationEngine.calculateLeaveEarned(20.0, settings), 0.001)
        assertEquals(1.5, PayrollCalculationEngine.calculateLeaveEarned(26.0, settings), 0.001)

        val emp = Employee(id = "e1", dailyRate = 600.0)
        val ledger = PayrollCalculationEngine.calculateLeaveRow(
            LeaveLedgerEntry(openingBalance = 2.0, daysWorked = 20.0, leaveEnjoyed = 1.0, wagesEarned = 12000.0),
            emp,
            settings
        )
        assertEquals(1.5, ledger.earnedDays, 0.001)
        assertEquals(3.5, ledger.totalAvailable, 0.001)
        assertEquals(2.5, ledger.closingBalance, 0.001)
        assertEquals(600.0, ledger.leaveWagesPayable, 0.01)
    }

    @Test
    fun form24HalfYear_tracksLiveSavedAndMissingMonths() {
        val saved = listOf(
            Form24Snapshot(year = 2026, month = 7, mandays = 100.0, maxWorkmenDay = 5, grossWages = 60000.0),
            Form24Snapshot(year = 2026, month = 8, mandays = 110.0, maxWorkmenDay = 5, grossWages = 65000.0)
        )
        val summary = PayrollCalculationEngine.calculateForm24HalfYear(
            year = 2026, isFirstHalf = false, liveYear = 2026, liveMonth = 11,
            liveMusters = emptyList(), liveWages = emptyList(), savedSnapshots = saved
        )
        assertEquals(Form24MonthStatus.SAVED, summary.rows.first { it.month == 7 }.status)
        assertEquals(Form24MonthStatus.LIVE, summary.rows.first { it.month == 11 }.status)
        assertEquals(Form24MonthStatus.MISSING, summary.rows.first { it.month == 9 }.status)
        assertTrue(summary.hasMissingMonths)
        assertEquals(listOf(9, 10, 12), summary.missingMonths)
    }

    @Test
    fun sensitiveIdentifierMasking_hidesPrefix() {
        assertEquals("••••••••4321", PayrollCalculationEngine.maskSensitive("101987654321"))
        assertEquals("—", PayrollCalculationEngine.maskSensitive(""))
    }
}
