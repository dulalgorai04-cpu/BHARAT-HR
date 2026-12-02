package com.example.data

import android.content.Context
import com.example.R
import com.example.engine.PayrollCalculationEngine
import com.example.model.AppRole
import com.example.model.AttendanceCodes
import com.example.model.AttendanceRecord
import com.example.model.AuditLog
import com.example.model.Company
import com.example.model.ControlPeriod
import com.example.model.Employee
import com.example.model.Form24Snapshot
import com.example.model.HolidayEntry
import com.example.model.LeaveLedgerEntry
import com.example.model.LeaveSettings
import com.example.model.OvertimeEntry
import com.example.model.RateRevision
import com.example.model.RegisterType
import com.example.model.SlipDetails
import com.example.model.StatutoryRecord
import com.example.model.UserProfile
import com.example.model.WageOverride
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Multi-tenant Firestore repository for Bharat HR.
 * Always connects strictly to R.string.firestore_database_id (never default DB).
 */
class BharatHrRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun currentEmail(): String = auth.currentUser?.email.orEmpty()

    private fun <T> observeTypedQuery(
        path: String,
        uid: String,
        query: Query,
        clazz: Class<T>
    ): Flow<List<T>> = query.snapshots()
        .map { snap -> snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val ex = firestoreError ?: (error as? Exception)
            if (ex != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(ex, OperationType.LIST, path)
            }
            throw error
        }

    // --- User Profile ---
    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid).snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    else null
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    val ex = fe ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(
        uid: String,
        displayName: String,
        email: String
    ): Result<UserProfile> = runCatchingFirestore(OperationType.WRITE, "users/$uid") {
        val signedUid = requireUserId()
        check(signedUid == uid)
        val docRef = db.collection("users").document(uid)
        val existing = docRef.get().await()
        if (existing.exists()) {
            existing.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: UserProfile(id = uid, userId = uid, displayName = displayName, email = email)
        } else {
            val defaultRole = if (email.equals("dulalgorai04@gmail.com", ignoreCase = true)) {
                AppRole.SUPER_ADMIN.name
            } else {
                AppRole.COMPANY_ADMIN.name
            }
            val profile = UserProfile(
                userId = uid,
                displayName = displayName.ifBlank { "Bharat HR Admin" },
                email = email,
                activeRole = defaultRole,
                language = "en"
            )
            docRef.set(profile.toCreateMap()).await()
            profile.copy(id = uid)
        }
    }

    suspend fun updateUserPreferences(
        uid: String,
        activeRole: String? = null,
        activeCompanyId: String? = null,
        language: String? = null,
        phone: String? = null,
        employeeCode: String? = null
    ): Result<Unit> = runCatchingFirestore(OperationType.UPDATE, "users/$uid") {
        val signedUid = requireUserId()
        check(signedUid == uid)
        val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
        if (activeRole != null) updates["activeRole"] = AppRole.fromRaw(activeRole).name
        if (activeCompanyId != null) updates["activeCompanyId"] = activeCompanyId
        if (language != null) updates["language"] = if (language == "hi") "hi" else "en"
        if (phone != null) updates["phone"] = phone.take(30)
        if (employeeCode != null) updates["employeeCode"] = employeeCode.take(60)
        db.collection("users").document(uid).update(updates).await()
    }

    // --- Companies (Multi-Tenant Root) ---
    fun observeCompanies(uid: String): Flow<List<Company>> = flow {
        require(uid.isNotBlank())
        emitAll(
            observeTypedQuery(
                path = "companies",
                uid = uid,
                query = db.collection("companies").whereArrayContains("memberUids", uid),
                clazz = Company::class.java
            )
        )
    }

    suspend fun saveCompany(company: Company): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val docId = company.id.ifBlank { "comp_${UUID.randomUUID().toString().take(8)}" }
        val path = "companies/$docId"
        return runCatchingFirestore(OperationType.WRITE, path) {
            requireUserId()
            val ref = db.collection("companies").document(docId)
            val snap = ref.get().await()
            val normalized = company.copy(
                ownerUid = if (company.ownerUid.isBlank()) uid else company.ownerUid,
                memberUids = (company.memberUids + uid).distinct()
            )
            if (snap.exists()) {
                ref.update(normalized.toUpdateMap()).await()
            } else {
                ref.set(normalized.toCreateMap()).await()
            }
            docId
        }
    }

    // --- Company-Scoped Streams ---
    private fun companySub(companyId: String, sub: String) =
        db.collection("companies").document(companyId).collection(sub)

    fun observeEmployees(companyId: String, uid: String): Flow<List<Employee>> =
        observeTypedQuery(
            "companies/$companyId/employees", uid,
            companySub(companyId, "employees")
                .whereArrayContains("memberUids", uid)
                .whereEqualTo("companyId", companyId),
            Employee::class.java
        )

    fun observeSlipDetails(companyId: String, uid: String): Flow<List<SlipDetails>> =
        observeTypedQuery(
            "companies/$companyId/slip_details", uid,
            companySub(companyId, "slip_details")
                .whereEqualTo("companyId", companyId)
                .whereEqualTo("ownerUid", uid),
            SlipDetails::class.java
        )

    fun observeControlPeriods(companyId: String, uid: String): Flow<List<ControlPeriod>> =
        observeTypedQuery(
            "companies/$companyId/control_periods", uid,
            companySub(companyId, "control_periods")
                .whereArrayContains("memberUids", uid)
                .whereEqualTo("companyId", companyId),
            ControlPeriod::class.java
        )

    fun observeAttendance(companyId: String, uid: String): Flow<List<AttendanceRecord>> =
        observeTypedQuery(
            "companies/$companyId/attendance", uid,
            companySub(companyId, "attendance")
                .whereArrayContains("memberUids", uid)
                .whereEqualTo("companyId", companyId),
            AttendanceRecord::class.java
        )

    fun observeHolidays(companyId: String, uid: String): Flow<List<HolidayEntry>> =
        observeTypedQuery(
            "companies/$companyId/holidays", uid,
            companySub(companyId, "holidays")
                .whereArrayContains("memberUids", uid)
                .whereEqualTo("companyId", companyId),
            HolidayEntry::class.java
        )

    fun observeRateRevisions(companyId: String, uid: String): Flow<List<RateRevision>> =
        observeTypedQuery(
            "companies/$companyId/rate_revisions", uid,
            companySub(companyId, "rate_revisions")
                .whereArrayContains("memberUids", uid)
                .whereEqualTo("companyId", companyId),
            RateRevision::class.java
        )

    fun observeWageOverrides(companyId: String, uid: String): Flow<List<WageOverride>> =
        observeTypedQuery(
            "companies/$companyId/wage_overrides", uid,
            companySub(companyId, "wage_overrides")
                .whereArrayContains("memberUids", uid)
                .whereEqualTo("companyId", companyId),
            WageOverride::class.java
        )

    fun observeOvertimeEntries(companyId: String, uid: String): Flow<List<OvertimeEntry>> =
        observeTypedQuery(
            "companies/$companyId/overtime_entries", uid,
            companySub(companyId, "overtime_entries")
                .whereArrayContains("memberUids", uid)
                .whereEqualTo("companyId", companyId),
            OvertimeEntry::class.java
        )

    fun observeLeaveSettings(companyId: String, uid: String): Flow<List<LeaveSettings>> =
        observeTypedQuery(
            "companies/$companyId/leave_settings", uid,
            companySub(companyId, "leave_settings")
                .whereArrayContains("memberUids", uid)
                .whereEqualTo("companyId", companyId),
            LeaveSettings::class.java
        )

    fun observeLeaveLedger(companyId: String, uid: String): Flow<List<LeaveLedgerEntry>> =
        observeTypedQuery(
            "companies/$companyId/leave_ledger", uid,
            companySub(companyId, "leave_ledger")
                .whereArrayContains("memberUids", uid)
                .whereEqualTo("companyId", companyId),
            LeaveLedgerEntry::class.java
        )

    fun observeStatutoryRecords(companyId: String, uid: String): Flow<List<StatutoryRecord>> =
        observeTypedQuery(
            "companies/$companyId/statutory_records", uid,
            companySub(companyId, "statutory_records")
                .whereArrayContains("memberUids", uid)
                .whereEqualTo("companyId", companyId),
            StatutoryRecord::class.java
        )

    fun observeForm24Snapshots(companyId: String, uid: String): Flow<List<Form24Snapshot>> =
        observeTypedQuery(
            "companies/$companyId/form24_snapshots", uid,
            companySub(companyId, "form24_snapshots")
                .whereArrayContains("memberUids", uid)
                .whereEqualTo("companyId", companyId),
            Form24Snapshot::class.java
        )

    fun observeAuditLogs(companyId: String, uid: String): Flow<List<AuditLog>> =
        observeTypedQuery(
            "companies/$companyId/audit_logs", uid,
            companySub(companyId, "audit_logs")
                .whereArrayContains("memberUids", uid)
                .whereEqualTo("companyId", companyId),
            AuditLog::class.java
        )

    // --- Mutations ---
    suspend fun saveEmployee(companyId: String, employee: Employee, slip: SlipDetails? = null): Result<String> {
        val docId = employee.id.ifBlank { "emp_${UUID.randomUUID().toString().take(8)}" }
        val path = "companies/$companyId/employees/$docId"
        return runCatchingFirestore(OperationType.WRITE, path) {
            val uid = requireUserId()
            val ref = companySub(companyId, "employees").document(docId)
            val snap = ref.get().await()
            val model = employee.copy(
                companyId = companyId,
                ownerUid = uid,
                memberUids = (employee.memberUids + uid).distinct()
            )
            if (snap.exists()) ref.update(model.toUpdateMap()).await()
            else ref.set(model.toCreateMap()).await()

            if (slip != null) {
                val slipRef = companySub(companyId, "slip_details").document(docId)
                val slipSnap = slipRef.get().await()
                val slipModel = slip.copy(
                    companyId = companyId,
                    ownerUid = uid,
                    employeeId = docId,
                    employeeCode = model.employeeCode,
                    fatherHusbandName = model.fatherHusbandName
                )
                if (slipSnap.exists()) slipRef.update(slipModel.toUpdateMap()).await()
                else slipRef.set(slipModel.toCreateMap()).await()
            }

            appendAuditLog(companyId, "SAVE_EMPLOYEE", "employees", docId, "Saved ${model.employeeCode} - ${model.name}")
            docId
        }
    }

    suspend fun saveSlipDetails(companyId: String, slip: SlipDetails): Result<Unit> {
        val docId = slip.employeeId.ifBlank { slip.id }
        val path = "companies/$companyId/slip_details/$docId"
        return runCatchingFirestore(OperationType.WRITE, path) {
            val uid = requireUserId()
            require(docId.isNotBlank())
            val ref = companySub(companyId, "slip_details").document(docId)
            val snap = ref.get().await()
            val model = slip.copy(companyId = companyId, ownerUid = uid, employeeId = docId)
            if (snap.exists()) ref.update(model.toUpdateMap()).await()
            else ref.set(model.toCreateMap()).await()
            appendAuditLog(companyId, "UPDATE_SLIP_DETAILS", "slip_details", docId, "Updated restricted Slip Details for ${model.employeeCode}")
        }
    }

    suspend fun saveControlPeriod(companyId: String, period: ControlPeriod): Result<Unit> {
        val docId = period.periodId
        val path = "companies/$companyId/control_periods/$docId"
        return runCatchingFirestore(OperationType.WRITE, path) {
            val uid = requireUserId()
            val ref = companySub(companyId, "control_periods").document(docId)
            val snap = ref.get().await()
            val model = period.copy(companyId = companyId, ownerUid = uid, memberUids = (period.memberUids + uid).distinct())
            if (snap.exists()) ref.update(model.toUpdateMap()).await()
            else ref.set(model.toCreateMap()).await()
            appendAuditLog(companyId, "UPDATE_CONTROL_MONTH", "control_periods", docId, "Control month ${period.periodId} locked=${period.locked}")
        }
    }

    suspend fun saveAttendance(companyId: String, record: AttendanceRecord): Result<Unit> {
        val docId = "${record.periodId}_${record.employeeId}"
        val path = "companies/$companyId/attendance/$docId"
        return runCatchingFirestore(OperationType.WRITE, path) {
            val uid = requireUserId()
            val ref = companySub(companyId, "attendance").document(docId)
            val snap = ref.get().await()
            val model = record.copy(companyId = companyId, ownerUid = uid, memberUids = (record.memberUids + uid).distinct())
            if (snap.exists()) ref.update(model.toUpdateMap()).await()
            else ref.set(model.toCreateMap()).await()
        }
    }

    suspend fun saveHoliday(companyId: String, holiday: HolidayEntry): Result<Unit> {
        val docId = holiday.id.ifBlank { "hol_${holiday.dateIso.replace("-", "")}_${UUID.randomUUID().toString().take(4)}" }
        val path = "companies/$companyId/holidays/$docId"
        return runCatchingFirestore(OperationType.WRITE, path) {
            val uid = requireUserId()
            val ref = companySub(companyId, "holidays").document(docId)
            val snap = ref.get().await()
            val model = holiday.copy(companyId = companyId, ownerUid = uid, memberUids = (holiday.memberUids + uid).distinct())
            if (snap.exists()) ref.update(model.toUpdateMap()).await()
            else ref.set(model.toCreateMap()).await()
            appendAuditLog(companyId, "SAVE_HOLIDAY", "holidays", docId, "Saved holiday ${model.dateIso}: ${model.holidayName}")
        }
    }

    suspend fun deleteHoliday(companyId: String, holidayId: String): Result<Unit> =
        runCatchingFirestore(OperationType.DELETE, "companies/$companyId/holidays/$holidayId") {
            requireUserId()
            companySub(companyId, "holidays").document(holidayId).delete().await()
        }

    suspend fun saveRateRevision(companyId: String, revision: RateRevision): Result<Unit> {
        val docId = revision.id.ifBlank { "rate_${UUID.randomUUID().toString().take(8)}" }
        val path = "companies/$companyId/rate_revisions/$docId"
        return runCatchingFirestore(OperationType.WRITE, path) {
            val uid = requireUserId()
            val ref = companySub(companyId, "rate_revisions").document(docId)
            val snap = ref.get().await()
            val model = revision.copy(companyId = companyId, ownerUid = uid, memberUids = (revision.memberUids + uid).distinct())
            if (snap.exists()) ref.update(model.toUpdateMap()).await()
            else ref.set(model.toCreateMap()).await()
            appendAuditLog(companyId, "SAVE_RATE_REVISION", "rate_revisions", docId, "Saved rate revision ${model.revisionLabel} (${model.effectiveDate})")
        }
    }

    suspend fun saveWageOverride(companyId: String, wageOverride: WageOverride): Result<Unit> {
        val docId = "${wageOverride.periodId}_${wageOverride.employeeId}"
        val path = "companies/$companyId/wage_overrides/$docId"
        return runCatchingFirestore(OperationType.WRITE, path) {
            val uid = requireUserId()
            val ref = companySub(companyId, "wage_overrides").document(docId)
            val snap = ref.get().await()
            val model = wageOverride.copy(companyId = companyId, ownerUid = uid, memberUids = (wageOverride.memberUids + uid).distinct())
            if (snap.exists()) ref.update(model.toUpdateMap()).await()
            else ref.set(model.toCreateMap()).await()
        }
    }

    suspend fun saveOvertimeEntry(companyId: String, entry: OvertimeEntry): Result<Unit> {
        val docId = entry.id.ifBlank { "ot_${UUID.randomUUID().toString().take(8)}" }
        val path = "companies/$companyId/overtime_entries/$docId"
        return runCatchingFirestore(OperationType.CREATE, path) {
            val uid = requireUserId()
            val model = entry.copy(companyId = companyId, ownerUid = uid, memberUids = (entry.memberUids + uid).distinct())
            companySub(companyId, "overtime_entries").document(docId).set(model.toCreateMap()).await()
            appendAuditLog(companyId, "ADD_OVERTIME", "overtime_entries", docId, "OT ${model.durationHours}h on ${model.dateIso}")
        }
    }

    suspend fun saveLeaveSettings(companyId: String, settings: LeaveSettings): Result<Unit> {
        val docId = "default_leave_settings"
        val path = "companies/$companyId/leave_settings/$docId"
        return runCatchingFirestore(OperationType.WRITE, path) {
            val uid = requireUserId()
            val ref = companySub(companyId, "leave_settings").document(docId)
            val snap = ref.get().await()
            val model = settings.copy(companyId = companyId, ownerUid = uid, memberUids = (settings.memberUids + uid).distinct())
            if (snap.exists()) ref.update(model.toUpdateMap()).await()
            else ref.set(model.toCreateMap()).await()
            appendAuditLog(companyId, "UPDATE_LEAVE_SETTINGS", "leave_settings", docId, "Leave accrual ${model.earnedPerFullMonth}/${model.daysWorkedThreshold}d")
        }
    }

    suspend fun saveLeaveLedger(companyId: String, entry: LeaveLedgerEntry): Result<Unit> {
        val docId = entry.id.ifBlank { "${entry.year}-${String.format("%02d", entry.month)}_${entry.employeeId}" }
        val path = "companies/$companyId/leave_ledger/$docId"
        return runCatchingFirestore(OperationType.WRITE, path) {
            val uid = requireUserId()
            val ref = companySub(companyId, "leave_ledger").document(docId)
            val snap = ref.get().await()
            val model = entry.copy(companyId = companyId, ownerUid = uid, memberUids = (entry.memberUids + uid).distinct())
            if (snap.exists()) ref.update(model.toUpdateMap()).await()
            else ref.set(model.toCreateMap()).await()
        }
    }

    suspend fun saveStatutoryRecord(companyId: String, record: StatutoryRecord): Result<Unit> {
        val docId = record.id.ifBlank { "stat_${UUID.randomUUID().toString().take(8)}" }
        val path = "companies/$companyId/statutory_records/$docId"
        return runCatchingFirestore(OperationType.WRITE, path) {
            val uid = requireUserId()
            val model = record.copy(companyId = companyId, ownerUid = uid, memberUids = (record.memberUids + uid).distinct())
            companySub(companyId, "statutory_records").document(docId).set(model.toCreateMap()).await()
            appendAuditLog(companyId, "SAVE_STATUTORY_RECORD", "statutory_records", docId, "${model.registerType}: ${model.title}")
        }
    }

    suspend fun deleteStatutoryRecord(companyId: String, recordId: String): Result<Unit> =
        runCatchingFirestore(OperationType.DELETE, "companies/$companyId/statutory_records/$recordId") {
            requireUserId()
            companySub(companyId, "statutory_records").document(recordId).delete().await()
        }

    suspend fun saveForm24Snapshot(companyId: String, snapshot: Form24Snapshot): Result<Unit> {
        val docId = String.format("%04d-%02d", snapshot.year, snapshot.month)
        val path = "companies/$companyId/form24_snapshots/$docId"
        return runCatchingFirestore(OperationType.WRITE, path) {
            val uid = requireUserId()
            val ref = companySub(companyId, "form24_snapshots").document(docId)
            val model = snapshot.copy(companyId = companyId, ownerUid = uid, memberUids = (snapshot.memberUids + uid).distinct())
            ref.set(model.toCreateMap()).await()
            appendAuditLog(companyId, "SNAPSHOT_FORM24", "form24_snapshots", docId, "Saved Form XXIV Calc snapshot for $docId (Gross ₹${PayrollCalculationEngine.fmt(model.grossWages)})")
        }
    }

    suspend fun appendAuditLog(
        companyId: String,
        action: String,
        targetCollection: String,
        targetId: String,
        summary: String
    ): Result<Unit> {
        val logId = "log_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
        val path = "companies/$companyId/audit_logs/$logId"
        return runCatchingFirestore(OperationType.CREATE, path) {
            val uid = requireUserId()
            val log = AuditLog(
                companyId = companyId,
                ownerUid = uid,
                memberUids = listOf(uid),
                actorUid = uid,
                actorEmail = currentEmail(),
                action = action.take(80),
                targetCollection = targetCollection.take(80),
                targetId = targetId.take(128),
                summary = summary.take(400)
            )
            companySub(companyId, "audit_logs").document(logId).set(log.toCreateMap()).await()
        }
    }

    suspend fun deleteBatchDocumentIds(companyId: String, subCollection: String, docIds: List<String>): Result<Unit> =
        runCatchingFirestore(OperationType.DELETE, "companies/$companyId/$subCollection") {
            requireUserId()
            for (id in docIds) {
                companySub(companyId, subCollection).document(id).delete().await()
            }
        }

    /**
     * Seeds 100% FICTIONAL demo workspaces (zero real employee data!) for first-run onboarding
     * so every single one of the 37 workbook sheets is immediately interactive and verifiable.
     */
    suspend fun seedFictionalMultiCompanyWorkspace(): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return runCatchingFirestore(OperationType.CREATE, "companies") {
            requireUserId()
            val comp1Id = "comp_apex_${uid.take(6)}"
            val comp2Id = "comp_surya_${uid.take(6)}"

            val comp1 = Company(
                id = comp1Id,
                ownerUid = uid,
                memberUids = listOf(uid),
                companyCode = "APEX-JH01",
                name = "Apex Industrial Services Pvt. Ltd.",
                address = "Plot 14, Industrial Area, Bokaro, Jharkhand - 827014",
                state = "Jharkhand",
                establishmentName = "Apex Steel & Fabrication Unit - II",
                establishmentAddress = "Sector 4 Industrial Zone, Bokaro, Jharkhand",
                principalEmployer = "Jharkhand Integrated Steel Works Ltd.",
                workLocation = "Maintenance & Utility Plant, Zone B",
                poNumber = "PO/2026-27/44019",
                department = "Mechanical Maintenance",
                planName = "Enterprise Multi-Site",
                active = true
            )
            val comp2 = Company(
                id = comp2Id,
                ownerUid = uid,
                memberUids = listOf(uid),
                companyCode = "SURYA-JH02",
                name = "Surya Engineering Contractors",
                address = "Main Road, Chas, Bokaro, Jharkhand - 827013",
                state = "Jharkhand",
                establishmentName = "Surya Electrical Works Division",
                establishmentAddress = "Phase III Power Substation, Bokaro, Jharkhand",
                principalEmployer = "Eastern Power Utility Corp.",
                workLocation = "Electrical Operations Bay",
                poNumber = "PO/2026-27/88210",
                department = "Electrical Operations",
                planName = "Professional",
                active = true
            )

            db.collection("companies").document(comp1Id).set(comp1.toCreateMap()).await()
            db.collection("companies").document(comp2Id).set(comp2.toCreateMap()).await()

            // Seed default Control Period (Nov 2026 matching blueprint workbook period)
            saveControlPeriod(comp1Id, ControlPeriod(year = 2026, month = 11, locked = false, notes = "Primary monthly payroll control period"))
            saveControlPeriod(comp2Id, ControlPeriod(year = 2026, month = 11, locked = false))

            // Seed Rates & Skilled Rates (April 2026 revision, exact workbook assumptions)
            saveRateRevision(comp1Id, RateRevision(id = "rev_apr_2026", revisionLabel = "April 2026", effectiveDate = "2026-04-01", active = true))
            saveRateRevision(comp2Id, RateRevision(id = "rev_apr_2026", revisionLabel = "April 2026", effectiveDate = "2026-04-01", active = true))

            // Seed Leave Settings (1.5 days/month, 20 days worked threshold)
            saveLeaveSettings(comp1Id, LeaveSettings())
            saveLeaveSettings(comp2Id, LeaveSettings())

            // Seed Jharkhand NH/FH Holiday Calendar
            val holidays = listOf(
                HolidayEntry(dateIso = "2026-01-26", dayName = "Mon", holidayName = "Republic Day", basis = "National Holiday (NH)", countAsNhFh = true),
                HolidayEntry(dateIso = "2026-03-04", dayName = "Wed", holidayName = "Holi", basis = "Jharkhand Festival (FH)", countAsNhFh = true),
                HolidayEntry(dateIso = "2026-05-01", dayName = "Fri", holidayName = "May Day / Labour Day", basis = "Statutory Holiday", countAsNhFh = true),
                HolidayEntry(dateIso = "2026-08-15", dayName = "Sat", holidayName = "Independence Day", basis = "National Holiday (NH)", countAsNhFh = true),
                HolidayEntry(dateIso = "2026-10-02", dayName = "Fri", holidayName = "Gandhi Jayanti", basis = "National Holiday (NH)", countAsNhFh = true),
                HolidayEntry(dateIso = "2026-11-08", dayName = "Sun", holidayName = "Diwali / Deepavali", basis = "Jharkhand Festival (FH)", countAsNhFh = true),
                HolidayEntry(dateIso = "2026-11-15", dayName = "Sun", holidayName = "Jharkhand Foundation Day (Birsa Munda Jayanti)", basis = "State Gazetted (FH)", countAsNhFh = true),
                HolidayEntry(dateIso = "2026-11-16", dayName = "Mon", holidayName = "Chhath Puja", basis = "Jharkhand Festival (FH)", countAsNhFh = true)
            )
            holidays.forEach { saveHoliday(comp1Id, it) }

            // Seed 6 100% FICTIONAL Employees in Company 1 (NO real employee data!)
            val fictionalEmps = listOf(
                Triple(
                    Employee(id = "emp_101", serialNo = 1, employeeCode = "EMP-101", name = "Rajesh Kumar Verma", fatherHusbandName = "Sohan Lal Verma", gender = "Male", designation = "Senior Fitter", department = "Mechanical", skillCategory = "Skilled-1", grade = "SK-1", dailyRate = 650.0, joiningDate = "2023-06-15", residentialAddress = "Sector 2C, Qtr 412, Bokaro", shiftGroup = "Shift A", linkedUserId = uid),
                    SlipDetails(employeeId = "emp_101", employeeCode = "EMP-101", fatherHusbandName = "Sohan Lal Verma", uan = "100199990101", esicNo = "3100990101", bankAccount = "309900001101", ifsc = "SBIN0001024", linkedUserId = uid),
                    listOf(25, 4.0)
                ),
                Triple(
                    Employee(id = "emp_102", serialNo = 2, employeeCode = "EMP-102", name = "Sunita Devi", fatherHusbandName = "Ramesh Prasad", gender = "Female", designation = "Safety Assistant", department = "EHS & Safety", skillCategory = "Semi-Skilled-2", grade = "SS-2", dailyRate = 568.0, joiningDate = "2024-01-10", residentialAddress = "Chas Colony, Lane 3, Bokaro", shiftGroup = "General"),
                    SlipDetails(employeeId = "emp_102", employeeCode = "EMP-102", fatherHusbandName = "Ramesh Prasad", uan = "100199990102", esicNo = "3100990102", bankAccount = "309900001102", ifsc = "SBIN0001024"),
                    listOf(24, 2.0)
                ),
                Triple(
                    Employee(id = "emp_103", serialNo = 3, employeeCode = "EMP-103", name = "Manoj Kumar Tiwari", fatherHusbandName = "Brijesh Tiwari", gender = "Male", designation = "Master Welder", department = "Fabrication", skillCategory = "Highly Skilled", grade = "HS-1", dailyRate = 795.0, joiningDate = "2022-09-01", residentialAddress = "Sector 6A, Bokaro", shiftGroup = "Shift A"),
                    SlipDetails(employeeId = "emp_103", employeeCode = "EMP-103", fatherHusbandName = "Brijesh Tiwari", uan = "100199990103", esicNo = "3100990103", bankAccount = "309900001103", ifsc = "PUNB0012400"),
                    listOf(26, 6.0)
                ),
                Triple(
                    Employee(id = "emp_104", serialNo = 4, employeeCode = "EMP-104", name = "Priya Kumari", fatherHusbandName = "Dinesh Mahato", gender = "Female", designation = "Store Clerk", department = "Stores", skillCategory = "Skilled-1", grade = "SK-1", dailyRate = 650.0, joiningDate = "2024-07-01", residentialAddress = "Sector 4F, Bokaro", shiftGroup = "General"),
                    SlipDetails(employeeId = "emp_104", employeeCode = "EMP-104", fatherHusbandName = "Dinesh Mahato", uan = "100199990104", esicNo = "3100990104", bankAccount = "309900001104", ifsc = "BKID0004701"),
                    listOf(22, 0.0)
                ),
                Triple(
                    Employee(id = "emp_105", serialNo = 5, employeeCode = "EMP-105", name = "Deepak Mahto", fatherHusbandName = "Kailash Mahto", gender = "Male", designation = "Plant Helper", department = "Utility", skillCategory = "Unskilled", grade = "US-1", dailyRate = 495.0, joiningDate = "2025-02-01", residentialAddress = "Bari Co-operative, Bokaro", shiftGroup = "Shift B"),
                    SlipDetails(employeeId = "emp_105", employeeCode = "EMP-105", fatherHusbandName = "Kailash Mahto", uan = "100199990105", esicNo = "3100990105", bankAccount = "309900001105", ifsc = "SBIN0001024"),
                    listOf(25, 4.0)
                ),
                Triple(
                    Employee(id = "emp_106", serialNo = 6, employeeCode = "EMP-106", name = "Anita Oraon", fatherHusbandName = "Birsa Oraon", gender = "Female", designation = "Junior Technician", department = "Electrical", skillCategory = "Semi-Skilled-1", grade = "SS-1", dailyRate = 532.0, joiningDate = "2024-11-12", residentialAddress = "Sector 9B, Bokaro", shiftGroup = "Shift A"),
                    SlipDetails(employeeId = "emp_106", employeeCode = "EMP-106", fatherHusbandName = "Birsa Oraon", uan = "100199990106", esicNo = "3100990106", bankAccount = "309900001106", ifsc = "SBIN0001024"),
                    listOf(23, 2.0)
                )
            )

            fictionalEmps.forEachIndexed { index, (emp, slip, stats) ->
                saveEmployee(comp1Id, emp, slip)
                // Build realistic 30-day Nov 2026 daily attendance grid; give EMP-103 7 continuous P days to showcase >6P compliance warning!
                val codes = (1..30).map { day ->
                    when {
                        day == 16 -> AttendanceCodes.FH
                        index == 2 && day in 1..7 -> AttendanceCodes.PRESENT // triggers >6 continuous P warning
                        day % 7 == 0 -> AttendanceCodes.WEEKLY_OFF
                        index == 3 && day in listOf(18, 19) -> AttendanceCodes.CL
                        index == 5 && day == 25 -> AttendanceCodes.SL
                        else -> AttendanceCodes.PRESENT
                    }
                }
                val otHrs = (stats[1] as Double)
                saveAttendance(
                    comp1Id,
                    AttendanceRecord(
                        periodId = "2026-11",
                        employeeId = emp.id,
                        dailyCodes = codes,
                        otHours = otHrs,
                        remarks = if (index == 2) "Emergency shutdown coverage" else "Regular duty"
                    )
                )
                saveWageOverride(
                    comp1Id,
                    WageOverride(
                        periodId = "2026-11",
                        employeeId = emp.id,
                        vda = if (index % 2 == 0) 450.0 else 300.0,
                        hra = 800.0,
                        specialAllowance = if (index == 2) 1200.0 else 400.0,
                        lwf = 10.0,
                        approved = index < 4
                    )
                )
                if (otHrs > 0.0) {
                    saveOvertimeEntry(
                        comp1Id,
                        OvertimeEntry(
                            periodId = "2026-11",
                            employeeId = emp.id,
                            dateIso = "2026-11-${10 + index}",
                            occasion = "Line preventive maintenance",
                            durationHours = otHrs,
                            paymentDate = "2026-12-05",
                            remarks = "Approved by site engineer"
                        )
                    )
                }
                saveLeaveLedger(
                    comp1Id,
                    LeaveLedgerEntry(
                        employeeId = emp.id,
                        year = 2026,
                        month = 11,
                        openingBalance = 4.5 + index * 0.5,
                        daysWorked = codes.count { it == AttendanceCodes.PRESENT }.toDouble(),
                        leaveEnjoyed = if (index == 3) 2.0 else if (index == 5) 1.0 else 0.0,
                        fromDate = if (index == 3) "2026-11-18" else "",
                        toDate = if (index == 3) "2026-11-19" else "",
                        wagesEarned = emp.dailyRate * codes.count { it == AttendanceCodes.PRESENT },
                        status = "APPROVED",
                        remarks = "Synced with Form XVI Muster Roll"
                    )
                )
            }

            // Seed fictional employee in Company 2 to showcase true multi-company switching
            saveEmployee(
                comp2Id,
                Employee(id = "emp_201", serialNo = 1, employeeCode = "SEC-201", name = "Vikram Singh", fatherHusbandName = "Mahendra Singh", gender = "Male", designation = "Lineman", department = "Electrical", skillCategory = "Skilled-2", grade = "SK-2", dailyRate = 705.0, joiningDate = "2024-03-01", shiftGroup = "General"),
                SlipDetails(employeeId = "emp_201", employeeCode = "SEC-201", fatherHusbandName = "Mahendra Singh", uan = "100288880201", esicNo = "3100880201", bankAccount = "409900002201", ifsc = "HDFC0001122")
            )

            // Seed Historical Saved Snapshots for Form XXIV Calc (Jul..Oct 2026 SAVED, Nov 2026 LIVE, Dec 2026 MISSING)
            listOf(7, 8, 9, 10).forEach { m ->
                saveForm24Snapshot(
                    comp1Id,
                    Form24Snapshot(
                        year = 2026,
                        month = m,
                        estimatedDaysWorked = 26.0,
                        maxWorkmenDay = 6,
                        otHours = 14.0 + m,
                        mandays = 148.0 + (m % 3) * 2,
                        grossWages = 101200.0 + m * 450.0,
                        pfDeducted = 11640.0 + m * 50.0,
                        esiDeducted = 762.0 + m * 4.0,
                        sourceStatus = "SAVED"
                    )
                )
            }

            // Seed Statutory Registers (Form XXII, XXI, XX, ESIC Reg 66, Notice)
            saveStatutoryRecord(
                comp1Id,
                StatutoryRecord(
                    registerType = RegisterType.ADVANCE_XXII.name,
                    periodId = "2026-11",
                    employeeId = "emp_105",
                    title = "Festival Advance - Deepak Mahto",
                    entryDate = "2026-11-02",
                    amount = 3000.0,
                    fields = mapOf(
                        "workmanName" to "Deepak Mahto",
                        "fatherName" to "Kailash Mahto",
                        "designation" to "Plant Helper",
                        "purpose" to "Diwali / Chhath family expense",
                        "installments" to "3 monthly installments (₹1,000 each)",
                        "repaidSchedule" to "Nov 2026: ₹1,000 repaid",
                        "lastInstallmentDate" to "2027-01-05",
                        "remarks" to "Approved by Site HR"
                    )
                )
            )
            saveStatutoryRecord(
                comp1Id,
                StatutoryRecord(
                    registerType = RegisterType.FINE_XXI.name,
                    periodId = "2026-11",
                    employeeId = "emp_101",
                    title = "PPE Helmet Non-Compliance (Nil Fine Warning)",
                    entryDate = "2026-11-09",
                    amount = 0.0,
                    fields = mapOf(
                        "workmanName" to "Rajesh Kumar Verma",
                        "actOmission" to "Entered zone without chin-strap fastened",
                        "showedCause" to "Yes - Verbal & written safety briefing acknowledged",
                        "hearingOfficer" to "Safety Officer (EHS)",
                        "wagePeriod" to "Nov 2026",
                        "realizationDate" to "N/A (Warning)",
                        "remarks" to "Zero monetary fine; compliance logged"
                    )
                )
            )
            saveStatutoryRecord(
                comp1Id,
                StatutoryRecord(
                    registerType = RegisterType.DEDUCTION_XX.name,
                    periodId = "2026-11",
                    employeeId = "emp_103",
                    title = "Damaged Clamp Tool Replacement",
                    entryDate = "2026-11-12",
                    amount = 250.0,
                    fields = mapOf(
                        "workmanName" to "Manoj Kumar Tiwari",
                        "particulars" to "Replacement cost for mishandled welding clamp",
                        "showedCause" to "Yes - Accepted in writing",
                        "personPresent" to "Workshop Supervisor",
                        "installments" to "1 installment",
                        "firstInstallmentDate" to "2026-12-05",
                        "totalRecovered" to "250.00",
                        "remarks" to "Deducted in Nov 2026 payroll"
                    )
                )
            )
            saveStatutoryRecord(
                comp1Id,
                StatutoryRecord(
                    registerType = RegisterType.ACCIDENT_66.name,
                    periodId = "2026-11",
                    employeeId = "emp_105",
                    title = "Minor Abrasion - Utility Bay",
                    entryDate = "2026-11-14",
                    amount = 0.0,
                    fields = mapOf(
                        "noticeDateTime" to "2026-11-14 10:45 AM",
                        "injuredPerson" to "Deepak Mahto (Male, 28 yrs)",
                        "esicNo" to "••••••0105",
                        "placeTime" to "Utility Bay #2, 10:30 AM",
                        "causeNature" to "Minor skin abrasion on left forearm from pipe edge",
                        "activity" to "Material shifting",
                        "firstAid" to "Plant First-Aid Room; returned to light duty",
                        "witnesses" to "Rajesh Kumar Verma (EMP-101)",
                        "remarks" to "No lost-time injury (LTI)"
                    )
                )
            )
            saveStatutoryRecord(
                comp1Id,
                StatutoryRecord(
                    registerType = RegisterType.NOTICE.name,
                    periodId = "2026-11",
                    title = "November 2026 Payroll & Wage Slip Schedule",
                    entryDate = "2026-11-25",
                    fields = mapOf(
                        "body" to "Muster Roll closes on 30 Nov 2026. FORM XIX Wage Slips will be available for download by 5 Dec 2026. Please verify overtime entries with your supervisor.",
                        "category" to "Payroll Notice"
                    )
                )
            )

            updateUserPreferences(uid, activeCompanyId = comp1Id)
            comp1Id
        }
    }

    private suspend fun <T> runCatchingFirestore(
        op: OperationType,
        path: String,
        block: suspend () -> T
    ): Result<T> {
        return try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, path)
            Result.failure(e)
        }
    }
}
