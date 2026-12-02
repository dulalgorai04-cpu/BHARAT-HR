package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

enum class AppRole(val labelEn: String, val labelHi: String) {
    SUPER_ADMIN("Super Admin", "सुपर एडमिन"),
    COMPANY_ADMIN("Company Admin / HR", "कंपनी एडमिन / एचआर"),
    EMPLOYEE("Employee", "कर्मचारी");

    companion object {
        fun fromRaw(raw: String?): AppRole =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: COMPANY_ADMIN
    }
}

enum class RegisterType(
    val sheetName: String,
    val formCode: String,
    val titleEn: String,
    val titleHi: String,
    val landscape: Boolean
) {
    EQUAL_REMUNERATION_B(
        "Equal Remuneration Form B", "FORM B",
        "Equal Remuneration Register (Form B)", "समान पारिश्रमिक रजिस्टर (फॉर्म B)", true
    ),
    ADULT_WORKERS_12(
        "Adult Workers Register", "FORM NO. 12",
        "Register of Adult Workers (Form No. 12)", "वयस्क कर्मकार रजिस्टर (फॉर्म सं. 12)", true
    ),
    ADVANCE_XXII(
        "Advance Register", "FORM XXII",
        "Register of Advances (Form XXII)", "अग्रिम रजिस्टर (फॉर्म XXII)", true
    ),
    FINE_XXI(
        "Fine Register", "FORM XXI",
        "Register of Fines (Form XXI)", "जुर्माना रजिस्टर (फॉर्म XXI)", true
    ),
    DEDUCTION_XX(
        "Deduction Register", "FORM XX",
        "Register of Deductions for Damage/Loss (Form XX)", "क्षति/हानि कटौती रजिस्टर (फॉर्म XX)", true
    ),
    ACCIDENT_66(
        "Accident Book", "ESIC REG 66",
        "Accident Book (ESIC Regulation 66)", "दुर्घटना पुस्तिका (ESIC विनियम 66)", true
    ),
    FORM_XV(
        "Form XV Certificates", "FORM XV",
        "Service Certificate (Form XV)", "सेवा प्रमाण-पत्र (फॉर्म XV)", false
    ),
    FORM_XIV(
        "Form XIV Employment Card", "FORM XIV",
        "Employment Card (Form XIV)", "रोजगार कार्ड (फॉर्म XIV)", false
    ),
    NOTICE(
        "Notices", "NOTICE",
        "Company & Statutory Notices", "कंपनी एवं वैधानिक सूचनाएँ", false
    );

    companion object {
        fun fromRaw(raw: String?): RegisterType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: ADVANCE_XXII
    }
}

object AttendanceCodes {
    const val PRESENT = "P"
    const val WEEKLY_OFF = "W/O"
    const val NH = "NH"
    const val FH = "FH"
    const val EH = "EH"
    const val CL = "CL"
    const val SL = "SL"
    const val PL = "PL"
    const val EL = "EL"
    const val CO = "CO"
    const val ABSENT = "A"

    val ALL = listOf(PRESENT, WEEKLY_OFF, NH, FH, EH, CL, SL, PL, EL, CO, ABSENT)
    val LEAVE_CODES = setOf(CL, SL, PL, EL, CO)
    val HOLIDAY_CODES = setOf(NH, FH, EH)
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phone: String = "",
    val employeeCode: String = "",
    val activeRole: String = AppRole.COMPANY_ADMIN.name,
    val activeCompanyId: String = "",
    val language: String = "en",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun roleEnum(): AppRole = AppRole.fromRaw(activeRole)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "displayName" to displayName.ifBlank { "Bharat HR User" },
        "email" to email.ifBlank { null },
        "phone" to phone.ifBlank { null },
        "employeeCode" to employeeCode.ifBlank { null },
        "activeRole" to AppRole.fromRaw(activeRole).name,
        "activeCompanyId" to activeCompanyId.ifBlank { null },
        "language" to if (language == "hi") "hi" else "en",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class Company(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val companyCode: String = "",
    val name: String = "",
    val address: String = "",
    val state: String = "Jharkhand",
    val establishmentName: String = "",
    val establishmentAddress: String = "",
    val principalEmployer: String = "",
    val workLocation: String = "",
    val poNumber: String = "",
    val department: String = "",
    val planName: String = "Enterprise",
    val active: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "ownerUid" to ownerUid,
        "memberUids" to memberUids.distinct().take(50),
        "companyCode" to companyCode,
        "name" to name,
        "address" to address.ifBlank { null },
        "state" to state.ifBlank { null },
        "establishmentName" to establishmentName.ifBlank { null },
        "establishmentAddress" to establishmentAddress.ifBlank { null },
        "principalEmployer" to principalEmployer.ifBlank { null },
        "workLocation" to workLocation.ifBlank { null },
        "poNumber" to poNumber.ifBlank { null },
        "department" to department.ifBlank { null },
        "planName" to planName.ifBlank { null },
        "active" to active,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "memberUids" to memberUids.distinct().take(50),
        "companyCode" to companyCode,
        "name" to name,
        "address" to address.ifBlank { null },
        "state" to state.ifBlank { null },
        "establishmentName" to establishmentName.ifBlank { null },
        "establishmentAddress" to establishmentAddress.ifBlank { null },
        "principalEmployer" to principalEmployer.ifBlank { null },
        "workLocation" to workLocation.ifBlank { null },
        "poNumber" to poNumber.ifBlank { null },
        "department" to department.ifBlank { null },
        "planName" to planName.ifBlank { null },
        "active" to active,
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class Employee(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val serialNo: Int = 1,
    val employeeCode: String = "",
    val name: String = "",
    val fatherHusbandName: String = "",
    val gender: String = "Male",
    val designation: String = "",
    val department: String = "",
    val skillCategory: String = "Skilled-1",
    val grade: String = "G1",
    val dailyRate: Double = 650.0,
    val joiningDate: String = "2024-04-01",
    val exitDate: String = "",
    val residentialAddress: String = "",
    val shiftGroup: String = "General (A)",
    val linkedUserId: String = "",
    val active: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "companyId" to companyId,
        "ownerUid" to ownerUid,
        "memberUids" to memberUids.distinct().take(50),
        "serialNo" to serialNo,
        "employeeCode" to employeeCode,
        "name" to name,
        "fatherHusbandName" to fatherHusbandName.ifBlank { null },
        "gender" to if (gender in listOf("Male", "Female", "Other")) gender else "Male",
        "designation" to designation.ifBlank { null },
        "department" to department.ifBlank { null },
        "skillCategory" to skillCategory.ifBlank { "Unskilled" },
        "grade" to grade.ifBlank { null },
        "dailyRate" to dailyRate.coerceAtLeast(0.0),
        "joiningDate" to joiningDate.ifBlank { null },
        "exitDate" to exitDate.ifBlank { null },
        "residentialAddress" to residentialAddress.ifBlank { null },
        "shiftGroup" to shiftGroup.ifBlank { null },
        "linkedUserId" to linkedUserId.ifBlank { null },
        "active" to active,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "memberUids" to memberUids.distinct().take(50),
        "serialNo" to serialNo,
        "employeeCode" to employeeCode,
        "name" to name,
        "fatherHusbandName" to fatherHusbandName.ifBlank { null },
        "gender" to if (gender in listOf("Male", "Female", "Other")) gender else "Male",
        "designation" to designation.ifBlank { null },
        "department" to department.ifBlank { null },
        "skillCategory" to skillCategory.ifBlank { "Unskilled" },
        "grade" to grade.ifBlank { null },
        "dailyRate" to dailyRate.coerceAtLeast(0.0),
        "joiningDate" to joiningDate.ifBlank { null },
        "exitDate" to exitDate.ifBlank { null },
        "residentialAddress" to residentialAddress.ifBlank { null },
        "shiftGroup" to shiftGroup.ifBlank { null },
        "linkedUserId" to linkedUserId.ifBlank { null },
        "active" to active,
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class SlipDetails(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val ownerUid: String = "",
    val linkedUserId: String = "",
    val employeeId: String = "",
    val employeeCode: String = "",
    val fatherHusbandName: String = "",
    val uan: String = "",
    val esicNo: String = "",
    val bankAccount: String = "",
    val ifsc: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "companyId" to companyId,
        "ownerUid" to ownerUid,
        "linkedUserId" to linkedUserId.ifBlank { null },
        "employeeId" to employeeId,
        "employeeCode" to employeeCode,
        "fatherHusbandName" to fatherHusbandName.ifBlank { null },
        "uan" to uan.ifBlank { null },
        "esicNo" to esicNo.ifBlank { null },
        "bankAccount" to bankAccount.ifBlank { null },
        "ifsc" to ifsc.ifBlank { null },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "linkedUserId" to linkedUserId.ifBlank { null },
        "employeeCode" to employeeCode,
        "fatherHusbandName" to fatherHusbandName.ifBlank { null },
        "uan" to uan.ifBlank { null },
        "esicNo" to esicNo.ifBlank { null },
        "bankAccount" to bankAccount.ifBlank { null },
        "ifsc" to ifsc.ifBlank { null },
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class ControlPeriod(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val year: Int = 2026,
    val month: Int = 11,
    val locked: Boolean = false,
    val extraHolidayDates: List<String> = emptyList(),
    val notes: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    val periodId: String get() = "%04d-%02d".format(year, month)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "companyId" to companyId,
        "ownerUid" to ownerUid,
        "memberUids" to memberUids.distinct().take(50),
        "year" to year,
        "month" to month,
        "locked" to locked,
        "extraHolidayDates" to extraHolidayDates.take(31),
        "notes" to notes.ifBlank { null },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "memberUids" to memberUids.distinct().take(50),
        "year" to year,
        "month" to month,
        "locked" to locked,
        "extraHolidayDates" to extraHolidayDates.take(31),
        "notes" to notes.ifBlank { null },
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val periodId: String = "2026-11",
    val employeeId: String = "",
    val dailyCodes: List<String> = emptyList(),
    val otHours: Double = 0.0,
    val remarks: String = "",
    val sourceRef: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "companyId" to companyId,
        "ownerUid" to ownerUid,
        "memberUids" to memberUids.distinct().take(50),
        "periodId" to periodId,
        "employeeId" to employeeId,
        "dailyCodes" to dailyCodes.take(31),
        "otHours" to otHours.coerceAtLeast(0.0),
        "remarks" to remarks.ifBlank { null },
        "sourceRef" to sourceRef.ifBlank { null },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "memberUids" to memberUids.distinct().take(50),
        "dailyCodes" to dailyCodes.take(31),
        "otHours" to otHours.coerceAtLeast(0.0),
        "remarks" to remarks.ifBlank { null },
        "sourceRef" to sourceRef.ifBlank { null },
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class HolidayEntry(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val dateIso: String = "",
    val dayName: String = "",
    val holidayName: String = "",
    val basis: String = "Jharkhand Gazetted",
    val countAsNhFh: Boolean = true,
    val oneOff: Boolean = false,
    val notes: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "companyId" to companyId,
        "ownerUid" to ownerUid,
        "memberUids" to memberUids.distinct().take(50),
        "dateIso" to dateIso,
        "dayName" to dayName.ifBlank { null },
        "holidayName" to holidayName,
        "basis" to basis.ifBlank { null },
        "countAsNhFh" to countAsNhFh,
        "oneOff" to oneOff,
        "notes" to notes.ifBlank { null },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "memberUids" to memberUids.distinct().take(50),
        "dateIso" to dateIso,
        "dayName" to dayName.ifBlank { null },
        "holidayName" to holidayName,
        "basis" to basis.ifBlank { null },
        "countAsNhFh" to countAsNhFh,
        "oneOff" to oneOff,
        "notes" to notes.ifBlank { null },
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class PtaxSlab(
    val minAnnualIncome: Double = 0.0,
    val maxAnnualIncome: Double = 300000.0,
    val annualTax: Double = 0.0,
    val monthlyTax: Double = 0.0
)

@Keep
@IgnoreExtraProperties
data class SkilledRateItem(
    val category: String = "Unskilled",
    val grade: String = "G1",
    val earlierRate: Double = 460.0,
    val revisedRate: Double = 495.0,
    val activeRate: Double = 495.0,
    val revisionName: String = "April 2026"
)

@Keep
@IgnoreExtraProperties
data class RateRevision(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val revisionLabel: String = "April 2026",
    val effectiveDate: String = "2026-04-01",
    val pfRatePercent: Double = 12.0,
    val pfWageCeiling: Double = 25000.0,
    val esiRatePercent: Double = 0.75,
    val esiWageCeiling: Double = 21000.0,
    val otMultiple: Double = 2.0,
    val hoursPerDay: Double = 8.0,
    val nhFhMultiple: Double = 1.0,
    val monthlyDays: Int = 26,
    val ptaxSlabs: List<Map<String, Any>> = defaultPtaxSlabMaps(),
    val skilledRates: List<Map<String, Any>> = defaultSkilledRateMaps(),
    val active: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun parsedPtaxSlabs(): List<PtaxSlab> = ptaxSlabs.map { m ->
        PtaxSlab(
            minAnnualIncome = (m["minAnnualIncome"] as? Number)?.toDouble() ?: 0.0,
            maxAnnualIncome = (m["maxAnnualIncome"] as? Number)?.toDouble() ?: Double.MAX_VALUE,
            annualTax = (m["annualTax"] as? Number)?.toDouble() ?: 0.0,
            monthlyTax = (m["monthlyTax"] as? Number)?.toDouble() ?: 0.0
        )
    }

    fun parsedSkilledRates(): List<SkilledRateItem> = skilledRates.map { m ->
        SkilledRateItem(
            category = m["category"] as? String ?: "Unskilled",
            grade = m["grade"] as? String ?: "G1",
            earlierRate = (m["earlierRate"] as? Number)?.toDouble() ?: 0.0,
            revisedRate = (m["revisedRate"] as? Number)?.toDouble() ?: 0.0,
            activeRate = (m["activeRate"] as? Number)?.toDouble() ?: 0.0,
            revisionName = m["revisionName"] as? String ?: revisionLabel
        )
    }

    fun toCreateMap(): Map<String, Any> = mapOf(
        "companyId" to companyId,
        "ownerUid" to ownerUid,
        "memberUids" to memberUids.distinct().take(50),
        "revisionLabel" to revisionLabel,
        "effectiveDate" to effectiveDate,
        "pfRatePercent" to pfRatePercent,
        "pfWageCeiling" to pfWageCeiling,
        "esiRatePercent" to esiRatePercent,
        "esiWageCeiling" to esiWageCeiling,
        "otMultiple" to otMultiple,
        "hoursPerDay" to hoursPerDay,
        "nhFhMultiple" to nhFhMultiple,
        "monthlyDays" to monthlyDays,
        "ptaxSlabs" to ptaxSlabs.take(20),
        "skilledRates" to skilledRates.take(50),
        "active" to active,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "memberUids" to memberUids.distinct().take(50),
        "revisionLabel" to revisionLabel,
        "effectiveDate" to effectiveDate,
        "pfRatePercent" to pfRatePercent,
        "pfWageCeiling" to pfWageCeiling,
        "esiRatePercent" to esiRatePercent,
        "esiWageCeiling" to esiWageCeiling,
        "otMultiple" to otMultiple,
        "hoursPerDay" to hoursPerDay,
        "nhFhMultiple" to nhFhMultiple,
        "monthlyDays" to monthlyDays,
        "ptaxSlabs" to ptaxSlabs.take(20),
        "skilledRates" to skilledRates.take(50),
        "active" to active,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    companion object {
        // Workbook Jharkhand Professional Tax Slabs (editable inputs, not legal advice)
        fun defaultPtaxSlabMaps(): List<Map<String, Any>> = listOf(
            mapOf("minAnnualIncome" to 0.0, "maxAnnualIncome" to 300000.0, "annualTax" to 0.0, "monthlyTax" to 0.0),
            mapOf("minAnnualIncome" to 300001.0, "maxAnnualIncome" to 500000.0, "annualTax" to 1200.0, "monthlyTax" to 100.0),
            mapOf("minAnnualIncome" to 500001.0, "maxAnnualIncome" to 800000.0, "annualTax" to 1800.0, "monthlyTax" to 150.0),
            mapOf("minAnnualIncome" to 800001.0, "maxAnnualIncome" to 1000000.0, "annualTax" to 2100.0, "monthlyTax" to 175.0),
            mapOf("minAnnualIncome" to 1000001.0, "maxAnnualIncome" to 99999999.0, "annualTax" to 2500.0, "monthlyTax" to 208.0)
        )

        // Workbook Skilled Rates table (Unskilled through Highly Skilled, April 2026 revision, 26 days monthly)
        fun defaultSkilledRateMaps(): List<Map<String, Any>> = listOf(
            mapOf("category" to "Unskilled", "grade" to "US-1", "earlierRate" to 468.0, "revisedRate" to 495.0, "activeRate" to 495.0, "revisionName" to "April 2026"),
            mapOf("category" to "Semi-Skilled-1", "grade" to "SS-1", "earlierRate" to 502.0, "revisedRate" to 532.0, "activeRate" to 532.0, "revisionName" to "April 2026"),
            mapOf("category" to "Semi-Skilled-2", "grade" to "SS-2", "earlierRate" to 535.0, "revisedRate" to 568.0, "activeRate" to 568.0, "revisionName" to "April 2026"),
            mapOf("category" to "Skilled-1", "grade" to "SK-1", "earlierRate" to 612.0, "revisedRate" to 650.0, "activeRate" to 650.0, "revisionName" to "April 2026"),
            mapOf("category" to "Skilled-2", "grade" to "SK-2", "earlierRate" to 665.0, "revisedRate" to 705.0, "activeRate" to 705.0, "revisionName" to "April 2026"),
            mapOf("category" to "Highly Skilled", "grade" to "HS-1", "earlierRate" to 748.0, "revisedRate" to 795.0, "activeRate" to 795.0, "revisionName" to "April 2026")
        )
    }
}

@Keep
@IgnoreExtraProperties
data class WageOverride(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val periodId: String = "2026-11",
    val employeeId: String = "",
    val basicArrear: Double = 0.0,
    val vda: Double = 0.0,
    val hra: Double = 0.0,
    val specialAllowance: Double = 0.0,
    val otherAllowance: Double = 0.0,
    val lastMonthArrears: Double = 0.0,
    val lwf: Double = 0.0,
    val otherDeduction: Double = 0.0,
    val approved: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "companyId" to companyId,
        "ownerUid" to ownerUid,
        "memberUids" to memberUids.distinct().take(50),
        "periodId" to periodId,
        "employeeId" to employeeId,
        "basicArrear" to basicArrear,
        "vda" to vda,
        "hra" to hra,
        "specialAllowance" to specialAllowance,
        "otherAllowance" to otherAllowance,
        "lastMonthArrears" to lastMonthArrears,
        "lwf" to lwf,
        "otherDeduction" to otherDeduction,
        "approved" to approved,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "memberUids" to memberUids.distinct().take(50),
        "basicArrear" to basicArrear,
        "vda" to vda,
        "hra" to hra,
        "specialAllowance" to specialAllowance,
        "otherAllowance" to otherAllowance,
        "lastMonthArrears" to lastMonthArrears,
        "lwf" to lwf,
        "otherDeduction" to otherDeduction,
        "approved" to approved,
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class OvertimeEntry(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val periodId: String = "2026-11",
    val employeeId: String = "",
    val dateIso: String = "",
    val occasion: String = "",
    val durationHours: Double = 2.0,
    val paymentDate: String = "",
    val remarks: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "companyId" to companyId,
        "ownerUid" to ownerUid,
        "memberUids" to memberUids.distinct().take(50),
        "periodId" to periodId,
        "employeeId" to employeeId,
        "dateIso" to dateIso,
        "occasion" to occasion.ifBlank { null },
        "durationHours" to durationHours.coerceIn(0.5, 24.0),
        "paymentDate" to paymentDate.ifBlank { null },
        "remarks" to remarks.ifBlank { null },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class LeaveSettings(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val earnedPerFullMonth: Double = 1.5,
    val daysWorkedThreshold: Double = 20.0,
    val instructions: String = "Leave earned = 1.5 x MIN(1, days worked / 20); zero if no days entered. Carry forward previous balance into Form No. 15 ledger.",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "companyId" to companyId,
        "ownerUid" to ownerUid,
        "memberUids" to memberUids.distinct().take(50),
        "earnedPerFullMonth" to earnedPerFullMonth,
        "daysWorkedThreshold" to daysWorkedThreshold,
        "instructions" to instructions.ifBlank { null },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "memberUids" to memberUids.distinct().take(50),
        "earnedPerFullMonth" to earnedPerFullMonth,
        "daysWorkedThreshold" to daysWorkedThreshold,
        "instructions" to instructions.ifBlank { null },
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class LeaveLedgerEntry(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val employeeId: String = "",
    val year: Int = 2026,
    val month: Int = 11,
    val openingBalance: Double = 0.0,
    val daysWorked: Double = 0.0,
    val leaveEnjoyed: Double = 0.0,
    val fromDate: String = "",
    val toDate: String = "",
    val wagesEarned: Double = 0.0,
    val status: String = "APPROVED",
    val remarks: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "companyId" to companyId,
        "ownerUid" to ownerUid,
        "memberUids" to memberUids.distinct().take(50),
        "employeeId" to employeeId,
        "year" to year,
        "month" to month,
        "openingBalance" to openingBalance.coerceAtLeast(0.0),
        "daysWorked" to daysWorked.coerceIn(0.0, 31.0),
        "leaveEnjoyed" to leaveEnjoyed.coerceAtLeast(0.0),
        "fromDate" to fromDate.ifBlank { null },
        "toDate" to toDate.ifBlank { null },
        "wagesEarned" to wagesEarned,
        "status" to if (status in listOf("APPROVED", "PENDING", "REJECTED")) status else "APPROVED",
        "remarks" to remarks.ifBlank { null },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "memberUids" to memberUids.distinct().take(50),
        "openingBalance" to openingBalance.coerceAtLeast(0.0),
        "daysWorked" to daysWorked.coerceIn(0.0, 31.0),
        "leaveEnjoyed" to leaveEnjoyed.coerceAtLeast(0.0),
        "fromDate" to fromDate.ifBlank { null },
        "toDate" to toDate.ifBlank { null },
        "wagesEarned" to wagesEarned,
        "status" to if (status in listOf("APPROVED", "PENDING", "REJECTED")) status else "APPROVED",
        "remarks" to remarks.ifBlank { null },
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class StatutoryRecord(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val registerType: String = RegisterType.ADVANCE_XXII.name,
    val periodId: String = "2026-11",
    val employeeId: String = "",
    val title: String = "",
    val entryDate: String = "",
    val amount: Double = 0.0,
    val fields: Map<String, String> = emptyMap(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun typeEnum(): RegisterType = RegisterType.fromRaw(registerType)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "companyId" to companyId,
        "ownerUid" to ownerUid,
        "memberUids" to memberUids.distinct().take(50),
        "registerType" to RegisterType.fromRaw(registerType).name,
        "periodId" to periodId.ifBlank { null },
        "employeeId" to employeeId.ifBlank { null },
        "title" to title,
        "entryDate" to entryDate.ifBlank { null },
        "amount" to amount,
        "fields" to fields,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class Form24Snapshot(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val year: Int = 2026,
    val month: Int = 11,
    val estimatedDaysWorked: Double = 0.0,
    val maxWorkmenDay: Int = 0,
    val otHours: Double = 0.0,
    val mandays: Double = 0.0,
    val grossWages: Double = 0.0,
    val pfDeducted: Double = 0.0,
    val esiDeducted: Double = 0.0,
    val sourceStatus: String = "SAVED",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "companyId" to companyId,
        "ownerUid" to ownerUid,
        "memberUids" to memberUids.distinct().take(50),
        "year" to year,
        "month" to month,
        "estimatedDaysWorked" to estimatedDaysWorked.coerceAtLeast(0.0),
        "maxWorkmenDay" to maxWorkmenDay.coerceAtLeast(0),
        "otHours" to otHours.coerceAtLeast(0.0),
        "mandays" to mandays.coerceAtLeast(0.0),
        "grossWages" to grossWages.coerceAtLeast(0.0),
        "pfDeducted" to pfDeducted.coerceAtLeast(0.0),
        "esiDeducted" to esiDeducted.coerceAtLeast(0.0),
        "sourceStatus" to if (sourceStatus == "LIVE") "LIVE" else "SAVED",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val companyId: String = "",
    val ownerUid: String = "",
    val memberUids: List<String> = emptyList(),
    val actorUid: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val targetCollection: String = "",
    val targetId: String = "",
    val summary: String = "",
    val createdAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "companyId" to companyId,
        "ownerUid" to ownerUid,
        "memberUids" to memberUids.distinct().take(50),
        "actorUid" to actorUid,
        "actorEmail" to actorEmail.ifBlank { null },
        "action" to action,
        "targetCollection" to targetCollection.ifBlank { null },
        "targetId" to targetId.ifBlank { null },
        "summary" to summary,
        "createdAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null }.mapValues { it.value!! }
}
