package com.example.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BharatHrRepository
import com.example.engine.Form24HalfYearSummary
import com.example.engine.MusterSummary
import com.example.engine.OvertimeRowCalculation
import com.example.engine.PayrollCalculationEngine
import com.example.engine.PeriodMetrics
import com.example.engine.WageRowCalculation
import com.example.export.ExcelWorkbookEngine
import com.example.export.PrintableFormSpec
import com.example.export.WorkbookImportPreview
import com.example.i18n.AppLanguage
import com.example.model.AppRole
import com.example.model.AppScreen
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
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class LastImportRollback(
    val companyId: String,
    val employeeIds: List<String>,
    val holidayIds: List<String>,
    val fileName: String
)

data class CompanyWorkspaceData(
    val employees: List<Employee> = emptyList(),
    val slipDetails: List<SlipDetails> = emptyList(),
    val controlPeriods: List<ControlPeriod> = emptyList(),
    val attendance: List<AttendanceRecord> = emptyList(),
    val holidays: List<HolidayEntry> = emptyList(),
    val rateRevisions: List<RateRevision> = emptyList(),
    val wageOverrides: List<WageOverride> = emptyList(),
    val overtimeEntries: List<OvertimeEntry> = emptyList(),
    val leaveSettings: LeaveSettings = LeaveSettings(),
    val leaveLedgers: List<LeaveLedgerEntry> = emptyList(),
    val statutoryRecords: List<StatutoryRecord> = emptyList(),
    val form24Snapshots: List<Form24Snapshot> = emptyList(),
    val auditLogs: List<AuditLog> = emptyList()
)

data class BharatHrUiSnapshot(
    val loading: Boolean = true,
    val errorMessage: String? = null,
    val userProfile: UserProfile? = null,
    val companies: List<Company> = emptyList(),
    val activeCompany: Company? = null,
    val activeRole: AppRole = AppRole.COMPANY_ADMIN,
    val language: AppLanguage = AppLanguage.EN,
    val selectedYear: Int = 2026,
    val selectedMonth: Int = 11,
    val form24Year: Int = 2026,
    val form24FirstHalf: Boolean = false, // Jul-Dec 2026
    val workspace: CompanyWorkspaceData = CompanyWorkspaceData(),
    val periodMetrics: PeriodMetrics = PayrollCalculationEngine.calculateControlMetrics(2026, 11, emptyList()),
    val activeControlPeriod: ControlPeriod? = null,
    val activeRateRevision: RateRevision = RateRevision(),
    val musterSummaries: List<MusterSummary> = emptyList(),
    val wageCalculations: List<WageRowCalculation> = emptyList(),
    val overtimeCalculations: List<OvertimeRowCalculation> = emptyList(),
    val form24Summary: Form24HalfYearSummary = PayrollCalculationEngine.calculateForm24HalfYear(
        2026, false, 2026, 11, emptyList(), emptyList(), emptyList()
    )
)

@OptIn(ExperimentalCoroutinesApi::class)
class BharatHrViewModel(
    private val repository: BharatHrRepository,
    val currentUserId: String,
    val currentUserDisplayName: String,
    val currentUserEmail: String
) : ViewModel() {

    private val _selectedCompanyId = MutableStateFlow<String?>(null)
    private val _selectedYear = MutableStateFlow(2026)
    private val _selectedMonth = MutableStateFlow(11)
    private val _form24Year = MutableStateFlow(2026)
    private val _form24FirstHalf = MutableStateFlow(false)
    private val _currentScreen = MutableStateFlow(AppScreen.DASHBOARD)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _selectedStatutoryTab = MutableStateFlow(RegisterType.EQUAL_REMUNERATION_B)
    val selectedStatutoryTab: StateFlow<RegisterType> = _selectedStatutoryTab.asStateFlow()

    private val _printPreviewSpec = MutableStateFlow<PrintableFormSpec?>(null)
    val printPreviewSpec: StateFlow<PrintableFormSpec?> = _printPreviewSpec.asStateFlow()

    private val _importPreview = MutableStateFlow<WorkbookImportPreview?>(null)
    val importPreview: StateFlow<WorkbookImportPreview?> = _importPreview.asStateFlow()

    private val _lastImportRollback = MutableStateFlow<LastImportRollback?>(null)
    val lastImportRollback: StateFlow<LastImportRollback?> = _lastImportRollback.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _seedingAttempted = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserId, currentUserDisplayName, currentUserEmail)
        }
    }

    private fun <T> Flow<T>.safeCatch(tag: String, fallback: T): Flow<T> = this.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Stream error [$tag]", rootError)
        _statusBanner.value = rootError.message ?: "Sync error in $tag"
        emit(fallback)
    }

    private val userProfileFlow: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .safeCatch("userProfile", null)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val companiesFlow: StateFlow<UiState<List<Company>>> = repository.observeCompanies(currentUserId)
        .map<List<Company>, UiState<List<Company>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val root = firestoreError ?: error
            Log.w(TAG, "Error observing companies", root)
            emit(UiState.Error(root.message ?: "Failed to load companies"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val resolvedCompanyIdFlow: Flow<String?> = combine(
        companiesFlow,
        userProfileFlow,
        _selectedCompanyId
    ) { companiesState, profile, explicit ->
        val list = (companiesState as? UiState.Success)?.data ?: emptyList()
        when {
            explicit != null && list.any { it.id == explicit } -> explicit
            !profile?.activeCompanyId.isNullOrBlank() && list.any { it.id == profile?.activeCompanyId } -> profile?.activeCompanyId
            list.isNotEmpty() -> list.first().id
            else -> null
        }
    }

    private val workspaceFlow: Flow<CompanyWorkspaceData> = resolvedCompanyIdFlow.flatMapLatest { companyId ->
        if (companyId.isNullOrBlank()) {
            flowOf(CompanyWorkspaceData())
        } else {
            val part1 = combine(
                repository.observeEmployees(companyId, currentUserId).safeCatch("employees", emptyList()),
                repository.observeSlipDetails(companyId, currentUserId).safeCatch("slipDetails", emptyList()),
                repository.observeControlPeriods(companyId, currentUserId).safeCatch("controlPeriods", emptyList()),
                repository.observeAttendance(companyId, currentUserId).safeCatch("attendance", emptyList()),
                repository.observeHolidays(companyId, currentUserId).safeCatch("holidays", emptyList())
            ) { emps, slips, periods, att, hols ->
                Quintuple(emps, slips, periods, att, hols)
            }
            val part2 = combine(
                repository.observeRateRevisions(companyId, currentUserId).safeCatch("rates", emptyList()),
                repository.observeWageOverrides(companyId, currentUserId).safeCatch("wageOverrides", emptyList()),
                repository.observeOvertimeEntries(companyId, currentUserId).safeCatch("overtime", emptyList()),
                repository.observeLeaveSettings(companyId, currentUserId).safeCatch("leaveSettings", emptyList()),
                repository.observeLeaveLedger(companyId, currentUserId).safeCatch("leaveLedger", emptyList())
            ) { rates, overrides, ot, lSettings, lLedgers ->
                Quintuple(rates, overrides, ot, lSettings, lLedgers)
            }
            val part3 = combine(
                repository.observeStatutoryRecords(companyId, currentUserId).safeCatch("statutory", emptyList()),
                repository.observeForm24Snapshots(companyId, currentUserId).safeCatch("form24", emptyList()),
                repository.observeAuditLogs(companyId, currentUserId).safeCatch("auditLogs", emptyList())
            ) { stat, f24, logs ->
                Triple(stat, f24, logs)
            }
            combine(part1, part2, part3) { p1, p2, p3 ->
                CompanyWorkspaceData(
                    employees = p1.a.sortedBy { it.serialNo },
                    slipDetails = p1.b,
                    controlPeriods = p1.c,
                    attendance = p1.d,
                    holidays = p1.e.sortedBy { it.dateIso },
                    rateRevisions = p2.a.sortedByDescending { it.effectiveDate },
                    wageOverrides = p2.b,
                    overtimeEntries = p2.c.sortedByDescending { it.dateIso },
                    leaveSettings = p2.d.firstOrNull() ?: LeaveSettings(),
                    leaveLedgers = p2.e.sortedWith(compareByDescending<LeaveLedgerEntry> { it.year }.thenByDescending { it.month }),
                    statutoryRecords = p3.first.sortedByDescending { it.entryDate },
                    form24Snapshots = p3.second,
                    auditLogs = p3.third.sortedByDescending { it.createdAt?.seconds ?: 0L }
                )
            }
        }
    }

    val uiState: StateFlow<BharatHrUiSnapshot> = combine(
        combine(companiesFlow, userProfileFlow, resolvedCompanyIdFlow) { c, p, id -> Triple(c, p, id) },
        combine(_selectedYear, _selectedMonth, _form24Year, _form24FirstHalf) { y, m, f24y, f24h -> Quad(y, m, f24y, f24h) },
        workspaceFlow
    ) { (companiesState, profile, activeCompId), (year, month, f24Year, f24Half), ws ->
        val isLoading = companiesState is UiState.Loading
        val errorMsg = (companiesState as? UiState.Error)?.message
        val companies = (companiesState as? UiState.Success)?.data ?: emptyList()
        val activeCompany = companies.firstOrNull { it.id == activeCompId }

        val periodId = "%04d-%02d".format(year, month)
        val activeControl = ws.controlPeriods.firstOrNull { it.year == year && it.month == month }
        val periodMetrics = PayrollCalculationEngine.calculateControlMetrics(
            year = year,
            month = month,
            holidays = ws.holidays,
            extraOneOffDates = activeControl?.extraHolidayDates ?: emptyList()
        )
        val activeRates = ws.rateRevisions.firstOrNull { it.active } ?: ws.rateRevisions.firstOrNull() ?: RateRevision()

        val periodAttendance = ws.attendance.filter { it.periodId == periodId }.associateBy { it.employeeId }
        val periodOt = ws.overtimeEntries.filter { it.periodId == periodId }.groupBy { it.employeeId }
        val periodOverrides = ws.wageOverrides.filter { it.periodId == periodId }.associateBy { it.employeeId }

        val musters = ws.employees.filter { it.active }.map { emp ->
            PayrollCalculationEngine.calculateMusterSummary(
                employee = emp,
                attendance = periodAttendance[emp.id],
                daysInMonth = periodMetrics.daysInMonth,
                overtimeEntriesForEmp = periodOt[emp.id].orEmpty()
            )
        }

        val wages = musters.mapIndexed { idx, muster ->
            PayrollCalculationEngine.calculateWageRow(
                serialNo = idx + 1,
                employee = muster.employee,
                muster = muster,
                override = periodOverrides[muster.employee.id],
                rates = activeRates
            )
        }

        val empMap = ws.employees.associateBy { it.id }
        val otRows = ws.overtimeEntries
            .filter { it.periodId == periodId }
            .mapNotNull { entry ->
                val emp = empMap[entry.employeeId] ?: return@mapNotNull null
                PayrollCalculationEngine.calculateOvertimeRow(entry, emp, activeRates)
            }

        val f24Summary = PayrollCalculationEngine.calculateForm24HalfYear(
            year = f24Year,
            isFirstHalf = f24Half,
            liveYear = year,
            liveMonth = month,
            liveMusters = musters,
            liveWages = wages,
            savedSnapshots = ws.form24Snapshots
        )

        BharatHrUiSnapshot(
            loading = isLoading,
            errorMessage = errorMsg,
            userProfile = profile,
            companies = companies,
            activeCompany = activeCompany,
            activeRole = profile?.roleEnum() ?: AppRole.COMPANY_ADMIN,
            language = AppLanguage.fromCode(profile?.language),
            selectedYear = year,
            selectedMonth = month,
            form24Year = f24Year,
            form24FirstHalf = f24Half,
            workspace = ws,
            periodMetrics = periodMetrics,
            activeControlPeriod = activeControl,
            activeRateRevision = activeRates,
            musterSummaries = musters,
            wageCalculations = wages,
            overtimeCalculations = otRows,
            form24Summary = f24Summary
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), BharatHrUiSnapshot())

    // --- Navigation & Preferences ---
    fun navigateTo(screen: AppScreen, statutoryType: RegisterType? = null) {
        if (statutoryType != null) _selectedStatutoryTab.value = statutoryType
        _currentScreen.value = screen
    }

    fun selectStatutoryTab(type: RegisterType) {
        _selectedStatutoryTab.value = type
    }

    fun openPrintPreview(spec: PrintableFormSpec) {
        _printPreviewSpec.value = spec
    }

    fun dismissPrintPreview() {
        _printPreviewSpec.value = null
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun toggleLanguage() {
        val next = if (uiState.value.language == AppLanguage.EN) "hi" else "en"
        viewModelScope.launch {
            repository.updateUserPreferences(currentUserId, language = next)
        }
    }

    fun switchRole(role: AppRole) {
        viewModelScope.launch {
            repository.updateUserPreferences(currentUserId, activeRole = role.name)
            _currentScreen.value = if (role == AppRole.EMPLOYEE) AppScreen.EMPLOYEE_SELF_SERVICE else AppScreen.DASHBOARD
        }
    }

    fun linkMobileOrEmployeeId(phone: String, employeeCode: String) {
        viewModelScope.launch {
            repository.updateUserPreferences(currentUserId, phone = phone, employeeCode = employeeCode)
                .onSuccess { _statusBanner.value = "Account identity details updated" }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    fun switchCompany(companyId: String) {
        _selectedCompanyId.value = companyId
        viewModelScope.launch {
            repository.updateUserPreferences(currentUserId, activeCompanyId = companyId)
        }
    }

    fun changeControlPeriod(year: Int, month: Int) {
        val prevState = uiState.value
        val companyId = prevState.activeCompany?.id
        // Auto-snapshot current month into Form XXIV Calc if it has payroll data so historical data is preserved
        if (companyId != null && prevState.wageCalculations.isNotEmpty()) {
            val liveRow = PayrollCalculationEngine.buildLiveForm24Row(
                prevState.selectedYear, prevState.selectedMonth,
                prevState.musterSummaries, prevState.wageCalculations
            )
            if (liveRow.mandays > 0.0) {
                viewModelScope.launch {
                    repository.saveForm24Snapshot(
                        companyId,
                        Form24Snapshot(
                            year = liveRow.year,
                            month = liveRow.month,
                            estimatedDaysWorked = liveRow.estimatedDaysWorked,
                            maxWorkmenDay = liveRow.maxWorkmenDay,
                            otHours = liveRow.otHours,
                            mandays = liveRow.mandays,
                            grossWages = liveRow.grossWages,
                            pfDeducted = liveRow.pfDeducted,
                            esiDeducted = liveRow.esiDeducted,
                            sourceStatus = "SAVED"
                        )
                    )
                }
            }
        }
        _selectedYear.value = year
        _selectedMonth.value = month
    }

    fun setForm24Period(year: Int, firstHalf: Boolean) {
        _form24Year.value = year
        _form24FirstHalf.value = firstHalf
    }

    // --- Seeding Fictional Demo Companies ---
    fun seedSampleCompanies() {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            _seedingAttempted.value = true
            repository.seedFictionalMultiCompanyWorkspace()
                .onSuccess { compId ->
                    _selectedCompanyId.value = compId
                    _statusBanner.value = "Loaded fictional multi-company demo workspace (Apex Industrial & Surya Engineering)"
                }
                .onFailure { _statusBanner.value = it.message ?: "Failed to initialize demo workspace" }
            _busy.value = false
        }
    }

    // --- Company CRUD ---
    fun saveCompany(company: Company) {
        viewModelScope.launch {
            _busy.value = true
            repository.saveCompany(company)
                .onSuccess { id ->
                    _selectedCompanyId.value = id
                    _statusBanner.value = "Company saved: ${company.name}"
                }
                .onFailure { _statusBanner.value = it.message }
            _busy.value = false
        }
    }

    // --- Control Period & Holiday Actions ---
    fun togglePeriodLock() {
        val state = uiState.value
        val compId = state.activeCompany?.id ?: return
        val current = state.activeControlPeriod ?: ControlPeriod(year = state.selectedYear, month = state.selectedMonth)
        viewModelScope.launch {
            repository.saveControlPeriod(compId, current.copy(locked = !current.locked))
                .onSuccess { _statusBanner.value = if (!current.locked) "Payroll period locked" else "Payroll period unlocked" }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    fun addOneOffHoliday(dateIso: String, name: String) {
        val compId = uiState.value.activeCompany?.id ?: return
        val dayName = parseDayName(dateIso)
        viewModelScope.launch {
            repository.saveHoliday(
                compId,
                HolidayEntry(
                    dateIso = dateIso,
                    dayName = dayName,
                    holidayName = name,
                    basis = "One-off Control Holiday",
                    countAsNhFh = true,
                    oneOff = true
                )
            ).onSuccess { _statusBanner.value = "Added one-off NH/FH holiday: $name" }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    fun saveHoliday(holiday: HolidayEntry) {
        val compId = uiState.value.activeCompany?.id ?: return
        val withDay = if (holiday.dayName.isBlank()) holiday.copy(dayName = parseDayName(holiday.dateIso)) else holiday
        viewModelScope.launch {
            repository.saveHoliday(compId, withDay)
                .onSuccess { _statusBanner.value = "Holiday saved: ${withDay.holidayName}" }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    fun deleteHoliday(holidayId: String) {
        val compId = uiState.value.activeCompany?.id ?: return
        viewModelScope.launch {
            repository.deleteHoliday(compId, holidayId)
        }
    }

    // --- Employee & Restricted Slip Details ---
    fun saveEmployee(employee: Employee, slip: SlipDetails?) {
        val compId = uiState.value.activeCompany?.id ?: return
        val nextSerial = if (employee.serialNo > 0) employee.serialNo else (uiState.value.workspace.employees.size + 1)
        viewModelScope.launch {
            repository.saveEmployee(compId, employee.copy(serialNo = nextSerial), slip)
                .onSuccess { _statusBanner.value = "Employee saved: ${employee.employeeCode}" }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    fun saveSlipDetails(slip: SlipDetails) {
        val compId = uiState.value.activeCompany?.id ?: return
        viewModelScope.launch {
            repository.saveSlipDetails(compId, slip)
                .onSuccess { _statusBanner.value = "Restricted Slip Details updated" }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    fun logSensitiveReveal(employeeCode: String) {
        val compId = uiState.value.activeCompany?.id ?: return
        viewModelScope.launch {
            repository.appendAuditLog(
                compId, "REVEAL_SENSITIVE_PII", "slip_details", employeeCode,
                "Authorized user unmasked UAN/ESIC/Bank identifiers for $employeeCode"
            )
        }
    }

    // --- Muster Roll (Form XVI) ---
    fun updateAttendanceCell(employeeId: String, dayIndex0: Int, newCode: String) {
        val state = uiState.value
        if (state.activeControlPeriod?.locked == true) {
            _statusBanner.value = "Period is locked in Control sheet"
            return
        }
        val compId = state.activeCompany?.id ?: return
        val periodId = state.periodMetrics.periodId
        val days = state.periodMetrics.daysInMonth
        val existing = state.workspace.attendance.firstOrNull { it.periodId == periodId && it.employeeId == employeeId }
        val mutable = MutableList(days) { idx -> existing?.dailyCodes?.getOrNull(idx) ?: AttendanceCodes.PRESENT }
        if (dayIndex0 in 0 until days) mutable[dayIndex0] = newCode
        val updated = (existing ?: AttendanceRecord(periodId = periodId, employeeId = employeeId))
            .copy(dailyCodes = mutable)
        viewModelScope.launch {
            repository.saveAttendance(compId, updated)
                .onFailure { _statusBanner.value = it.message }
        }
    }

    fun updateAttendanceMeta(employeeId: String, otHours: Double, remarks: String) {
        val state = uiState.value
        val compId = state.activeCompany?.id ?: return
        val periodId = state.periodMetrics.periodId
        val days = state.periodMetrics.daysInMonth
        val existing = state.workspace.attendance.firstOrNull { it.periodId == periodId && it.employeeId == employeeId }
        val codes = existing?.dailyCodes?.ifEmpty { List(days) { AttendanceCodes.PRESENT } } ?: List(days) { AttendanceCodes.PRESENT }
        val updated = (existing ?: AttendanceRecord(periodId = periodId, employeeId = employeeId))
            .copy(dailyCodes = codes, otHours = otHours.coerceAtLeast(0.0), remarks = remarks)
        viewModelScope.launch {
            repository.saveAttendance(compId, updated)
                .onSuccess { _statusBanner.value = "Updated OT & remarks" }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    fun bulkFillAttendanceDay(dayIndex0: Int, code: String) {
        val state = uiState.value
        val compId = state.activeCompany?.id ?: return
        if (state.activeControlPeriod?.locked == true) {
            _statusBanner.value = "Period is locked"
            return
        }
        val periodId = state.periodMetrics.periodId
        val days = state.periodMetrics.daysInMonth
        viewModelScope.launch {
            state.workspace.employees.filter { it.active }.forEach { emp ->
                val existing = state.workspace.attendance.firstOrNull { it.periodId == periodId && it.employeeId == emp.id }
                val mutable = MutableList(days) { idx -> existing?.dailyCodes?.getOrNull(idx) ?: "" }
                if (dayIndex0 in 0 until days) mutable[dayIndex0] = code
                repository.saveAttendance(
                    compId,
                    (existing ?: AttendanceRecord(periodId = periodId, employeeId = emp.id)).copy(dailyCodes = mutable)
                )
            }
            _statusBanner.value = "Bulk filled Day ${dayIndex0 + 1} with $code"
        }
    }

    fun copyPreviousDayAttendance(targetDayIndex0: Int) {
        if (targetDayIndex0 <= 0) return
        val state = uiState.value
        val compId = state.activeCompany?.id ?: return
        val periodId = state.periodMetrics.periodId
        val days = state.periodMetrics.daysInMonth
        viewModelScope.launch {
            state.workspace.employees.filter { it.active }.forEach { emp ->
                val existing = state.workspace.attendance.firstOrNull { it.periodId == periodId && it.employeeId == emp.id }
                val mutable = MutableList(days) { idx -> existing?.dailyCodes?.getOrNull(idx) ?: AttendanceCodes.PRESENT }
                mutable[targetDayIndex0] = mutable[targetDayIndex0 - 1]
                repository.saveAttendance(
                    compId,
                    (existing ?: AttendanceRecord(periodId = periodId, employeeId = emp.id)).copy(dailyCodes = mutable)
                )
            }
            _statusBanner.value = "Copied Day $targetDayIndex0 to Day ${targetDayIndex0 + 1}"
        }
    }

    // --- Wage Register Overrides (Form XVII) ---
    fun saveWageOverride(override: WageOverride) {
        val compId = uiState.value.activeCompany?.id ?: return
        viewModelScope.launch {
            repository.saveWageOverride(compId, override)
                .onSuccess { _statusBanner.value = "Wage Register inputs recalculated & saved" }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    fun approveAllPayrollForMonth() {
        val state = uiState.value
        val compId = state.activeCompany?.id ?: return
        val periodId = state.periodMetrics.periodId
        viewModelScope.launch {
            state.workspace.employees.filter { it.active }.forEach { emp ->
                val existing = state.workspace.wageOverrides.firstOrNull { it.periodId == periodId && it.employeeId == emp.id }
                    ?: WageOverride(periodId = periodId, employeeId = emp.id)
                repository.saveWageOverride(compId, existing.copy(approved = true))
            }
            repository.appendAuditLog(compId, "APPROVE_PAYROLL", "wage_overrides", periodId, "Approved Wage Register for $periodId")
            _statusBanner.value = "Payroll approved for $periodId"
        }
    }

    // --- Rates & Skilled Rates ---
    fun saveRateRevision(revision: RateRevision) {
        val compId = uiState.value.activeCompany?.id ?: return
        viewModelScope.launch {
            repository.saveRateRevision(compId, revision)
                .onSuccess { _statusBanner.value = "Rate revision saved: ${revision.revisionLabel}" }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    // --- Overtime & Leave ---
    fun addOvertimeEntry(entry: OvertimeEntry) {
        val compId = uiState.value.activeCompany?.id ?: return
        viewModelScope.launch {
            repository.saveOvertimeEntry(compId, entry.copy(periodId = uiState.value.periodMetrics.periodId))
                .onSuccess { _statusBanner.value = "Overtime occasion added (Form XXIII)" }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    fun saveLeaveSettings(settings: LeaveSettings) {
        val compId = uiState.value.activeCompany?.id ?: return
        viewModelScope.launch {
            repository.saveLeaveSettings(compId, settings)
                .onSuccess { _statusBanner.value = "Leave Settings saved" }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    fun saveLeaveLedger(entry: LeaveLedgerEntry) {
        val compId = uiState.value.activeCompany?.id ?: return
        viewModelScope.launch {
            repository.saveLeaveLedger(compId, entry)
                .onSuccess { _statusBanner.value = "Form No. 15 leave ledger updated" }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    // --- Statutory Registers ---
    fun saveStatutoryRecord(record: StatutoryRecord) {
        val compId = uiState.value.activeCompany?.id ?: return
        viewModelScope.launch {
            repository.saveStatutoryRecord(compId, record.copy(periodId = uiState.value.periodMetrics.periodId))
                .onSuccess { _statusBanner.value = "Saved ${record.typeEnum().formCode} record" }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    fun deleteStatutoryRecord(recordId: String) {
        val compId = uiState.value.activeCompany?.id ?: return
        viewModelScope.launch {
            repository.deleteStatutoryRecord(compId, recordId)
        }
    }

    // --- Form XXIV Snapshot ---
    fun captureCurrentMonthForm24Snapshot() {
        val state = uiState.value
        val compId = state.activeCompany?.id ?: return
        val live = PayrollCalculationEngine.buildLiveForm24Row(
            state.selectedYear, state.selectedMonth,
            state.musterSummaries, state.wageCalculations
        )
        viewModelScope.launch {
            repository.saveForm24Snapshot(
                compId,
                Form24Snapshot(
                    year = live.year,
                    month = live.month,
                    estimatedDaysWorked = live.estimatedDaysWorked,
                    maxWorkmenDay = live.maxWorkmenDay,
                    otHours = live.otHours,
                    mandays = live.mandays,
                    grossWages = live.grossWages,
                    pfDeducted = live.pfDeducted,
                    esiDeducted = live.esiDeducted,
                    sourceStatus = "SAVED"
                )
            ).onSuccess { _statusBanner.value = "Captured Form XXIV snapshot for ${state.periodMetrics.periodId}" }
                .onFailure { _statusBanner.value = it.message }
        }
    }

    // --- Excel Import / Export ---
    fun inspectImportUri(context: Context, uri: Uri, fileName: String) {
        viewModelScope.launch {
            _busy.value = true
            val existingCodes = uiState.value.workspace.employees.map { it.employeeCode }.toSet()
            val preview = withContext(Dispatchers.IO) {
                ExcelWorkbookEngine.inspectXlsxOrCsv(context, uri, fileName, existingCodes)
            }
            _importPreview.value = preview
            _busy.value = false
        }
    }

    fun commitImportPreview() {
        val preview = _importPreview.value ?: return
        val compId = uiState.value.activeCompany?.id ?: return
        viewModelScope.launch {
            _busy.value = true
            val createdEmpIds = mutableListOf<String>()
            val createdHolIds = mutableListOf<String>()
            var serial = uiState.value.workspace.employees.size + 1

            preview.parsedEmployees.forEach { emp ->
                repository.saveEmployee(compId, emp.copy(serialNo = serial++), null)
                    .onSuccess { createdEmpIds.add(it) }
            }
            preview.parsedHolidays.forEach { hol ->
                val holId = "imp_${hol.dateIso.replace("-", "")}_${createdHolIds.size}"
                repository.saveHoliday(compId, hol.copy(id = holId))
                    .onSuccess { createdHolIds.add(holId) }
            }
            repository.appendAuditLog(
                compId, "EXCEL_IMPORT", "workbook", preview.fileName,
                "Imported ${createdEmpIds.size} employees & ${createdHolIds.size} holidays from ${preview.fileName}"
            )
            _lastImportRollback.value = LastImportRollback(compId, createdEmpIds, createdHolIds, preview.fileName)
            _importPreview.value = null
            _statusBanner.value = "Imported ${createdEmpIds.size} employees & ${createdHolIds.size} holidays"
            _busy.value = false
        }
    }

    fun rollbackLastImport() {
        val rb = _lastImportRollback.value ?: return
        viewModelScope.launch {
            _busy.value = true
            repository.deleteBatchDocumentIds(rb.companyId, "employees", rb.employeeIds)
            repository.deleteBatchDocumentIds(rb.companyId, "holidays", rb.holidayIds)
            repository.appendAuditLog(rb.companyId, "EXCEL_IMPORT_ROLLBACK", "workbook", rb.fileName, "Rolled back ${rb.employeeIds.size} employees")
            _lastImportRollback.value = null
            _statusBanner.value = "Rolled back last import (${rb.fileName})"
            _busy.value = false
        }
    }

    fun clearImportPreview() {
        _importPreview.value = null
    }

    fun exportFullExcelToUri(context: Context, uri: Uri) {
        val state = uiState.value
        val company = state.activeCompany ?: return
        viewModelScope.launch {
            _busy.value = true
            try {
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        ExcelWorkbookEngine.exportFullWorkbookXlsx(
                            output = out,
                            company = company,
                            periodLabel = state.periodMetrics.periodId,
                            daysInMonth = state.periodMetrics.daysInMonth,
                            nhFhCount = state.periodMetrics.nhFhHolidayCount,
                            employees = state.workspace.employees,
                            musters = state.musterSummaries,
                            wages = state.wageCalculations,
                            holidays = state.workspace.holidays,
                            rates = state.activeRateRevision,
                            overtime = state.workspace.overtimeEntries,
                            leaveSettings = state.workspace.leaveSettings,
                            leaveLedgers = state.workspace.leaveLedgers,
                            statutoryRecords = state.workspace.statutoryRecords,
                            form24 = state.form24Summary
                        )
                    }
                }
                repository.appendAuditLog(company.id, "EXCEL_EXPORT", "workbook", state.periodMetrics.periodId, "Exported multi-sheet .xlsx workbook")
                _statusBanner.value = "Exported BHARAT HR multi-sheet Excel (.xlsx) workbook"
            } catch (e: Exception) {
                _statusBanner.value = "Export failed: ${e.message}"
            }
            _busy.value = false
        }
    }

    private fun parseDayName(dateIso: String): String {
        val parts = dateIso.split("-")
        if (parts.size != 3) return ""
        val y = parts[0].toIntOrNull() ?: return ""
        val m = parts[1].toIntOrNull() ?: return ""
        val d = parts[2].toIntOrNull() ?: return ""
        return PayrollCalculationEngine.dayOfWeekShort(y, m, d)
    }

    private data class Quintuple<A, B, C, D, E>(val a: A, val b: B, val c: C, val d: D, val e: E)
    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    private companion object {
        const val TAG = "BharatHrVM"
    }
}
