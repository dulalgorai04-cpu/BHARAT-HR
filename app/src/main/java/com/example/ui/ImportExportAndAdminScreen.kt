package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.PayrollCalculationEngine
import com.example.export.PdfPrintEngine
import com.example.i18n.MonthNames
import com.example.i18n.tr
import com.example.model.AppScreen
import com.example.model.Company
import com.example.model.LeaveLedgerEntry
import com.example.model.RegisterType
import com.example.ui.theme.BharatBlue
import com.example.ui.theme.BharatBlueSoft
import com.example.ui.theme.BharatNavy
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.TabularNumberStyle
import com.example.viewmodel.BharatHrUiSnapshot
import com.example.viewmodel.BharatHrViewModel

@Composable
fun ExcelImportExportScreen(
    state: BharatHrUiSnapshot,
    viewModel: BharatHrViewModel
) {
    BackHandler { viewModel.navigateTo(AppScreen.DASHBOARD) }

    val context = LocalContext.current
    val preview by viewModel.importPreview.collectAsStateWithLifecycle()
    val rollback by viewModel.lastImportRollback.collectAsStateWithLifecycle()

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "workbook.xlsx"
            viewModel.inspectImportUri(context, uri, name)
        }
    }

    val createDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
    ) { uri ->
        if (uri != null) {
            viewModel.exportFullExcelToUri(context, uri)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Export Full Multi-Sheet .xlsx Workbook Card
        item {
            Card(colors = CardDefaults.cardColors(containerColor = BharatNavy), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr("Excel (.xlsx) Export & Import Wizard", "एक्सेल (.xlsx) निर्यात व आयात विज़ार्ड"), style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Text(
                        tr(
                            "Zero storage permissions required (Android SAF). Exports multi-sheet .xlsx preserving Control, Muster Roll, Wage Register, Holiday List, Rates, Skilled Rates, Overtime, Leave Settings, Form No. 15, Statutory Registers, and Form XXIV Calc.",
                            "स्टोरेज अनुमति के बिना (Android SAF) मल्टी-शीट .xlsx वर्कबुक निर्यात व आयात करें।"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCCE3FA)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                val fileName = "BHARAT_HR_${state.activeCompany?.companyCode ?: "COMP"}_${state.periodMetrics.periodId}.xlsx"
                                createDocLauncher.launch(fileName)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BharatBlue),
                            modifier = Modifier.weight(1f).testTag("export_xlsx_button")
                        ) {
                            Icon(Icons.Filled.CloudDownload, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("Export .xlsx", ".xlsx निर्यात"))
                        }
                        OutlinedButton(
                            onClick = {
                                openDocLauncher.launch(
                                    arrayOf(
                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                        "text/csv",
                                        "text/comma-separated-values",
                                        "*/*"
                                    )
                                )
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            modifier = Modifier.weight(1f).testTag("import_xlsx_button")
                        ) {
                            Icon(Icons.Filled.CloudUpload, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("Import .xlsx/.csv", "आयात करें"))
                        }
                    }
                }
            }
        }

        // Rollback Last Import Banner
        if (rollback != null) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = StatusWarningBg), shape = RoundedCornerShape(12.dp)) {
                    Row(
                        Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("Last Import Ready for Rollback", "अंतिम आयात वापस लेने योग्य"), style = MaterialTheme.typography.titleSmall, color = StatusWarning)
                            Text("${rollback!!.fileName}: ${rollback!!.employeeIds.size} emp, ${rollback!!.holidayIds.size} holidays", style = MaterialTheme.typography.bodySmall)
                        }
                        OutlinedButton(
                            onClick = { viewModel.rollbackLastImport() },
                            modifier = Modifier.testTag("rollback_import_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Undo, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(tr("Undo", "रोलबैक"))
                        }
                    }
                }
            }
        }

        // Import Preview Inspector
        if (preview != null) {
            val p = preview!!
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(14.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Import Preview: ${p.fileName}", style = MaterialTheme.typography.titleMedium, color = BharatNavy)
                        Text(
                            "Detected ${p.detectedSheets.size} sheet(s) • ${p.parsedEmployees.size} new employee(s) • ${p.parsedHolidays.size} holiday(s)",
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (p.duplicateWarnings.isNotEmpty()) {
                            Surface(color = StatusWarningBg, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(10.dp)) {
                                    Text("Duplicates Skipped (${p.duplicateWarnings.size})", fontWeight = FontWeight.Bold, color = StatusWarning)
                                    p.duplicateWarnings.take(5).forEach { w -> Text("• $w", style = MaterialTheme.typography.bodySmall) }
                                }
                            }
                        }
                        if (p.rowErrors.isNotEmpty()) {
                            Surface(color = StatusErrorBg, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(10.dp)) {
                                    Text("Validation Errors (${p.rowErrors.size})", fontWeight = FontWeight.Bold, color = StatusError)
                                    p.rowErrors.take(5).forEach { e -> Text("• $e", style = MaterialTheme.typography.bodySmall) }
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { viewModel.commitImportPreview() },
                                enabled = p.parsedEmployees.isNotEmpty() || p.parsedHolidays.isNotEmpty(),
                                colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                                modifier = Modifier.weight(1f).testTag("commit_import_button")
                            ) {
                                Icon(Icons.Filled.CheckCircle, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(tr("Commit Import", "आयात लागू करें"))
                            }
                            OutlinedButton(onClick = { viewModel.clearImportPreview() }) {
                                Text(tr("Discard", "रद्द"))
                            }
                        }
                    }
                }
            }

            items(p.detectedSheets) { sheet ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(sheet.sheetName, style = MaterialTheme.typography.titleSmall, color = BharatNavy)
                            Surface(color = BharatBlueSoft, shape = RoundedCornerShape(6.dp)) {
                                Text(sheet.mappedTarget, style = MaterialTheme.typography.labelSmall, color = BharatBlue, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                            }
                        }
                        Text(
                            "Rows: ${sheet.rowCount}  •  Formula (<f>) Cells Detected: ${sheet.formulaCellCount}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (sheet.headers.isNotEmpty()) {
                            Text("Columns: ${sheet.headers.joinToString(", ")}", style = MaterialTheme.typography.labelSmall, maxLines = 2)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SuperAdminAndAuditScreen(
    state: BharatHrUiSnapshot,
    viewModel: BharatHrViewModel
) {
    BackHandler { viewModel.navigateTo(AppScreen.DASHBOARD) }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Companies & Plans, 1 = Immutable Audit Logs
    var showCreateCompanyDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(tr("Companies & Plans", "कंपनियाँ व प्लान")) })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(tr("Audit Logs", "ऑडिट लॉग")) })
        }

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AdminPanelSettings, null, tint = BharatNavy)
                            Spacer(Modifier.width(8.dp))
                            Text(tr("Multi-Company Tenants (${state.companies.size})", "मल्टी-कंपनी टेनेंट्स (${state.companies.size})"), style = MaterialTheme.typography.titleMedium, color = BharatNavy)
                        }
                        Button(
                            onClick = { showCreateCompanyDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = BharatBlue),
                            modifier = Modifier.testTag("add_company_button")
                        ) {
                            Icon(Icons.Filled.AddBusiness, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(tr("New", "नई कंपनी"))
                        }
                    }
                }

                items(state.companies) { comp ->
                    val isCurrent = comp.id == state.activeCompany?.id
                    Card(
                        colors = CardDefaults.cardColors(containerColor = if (isCurrent) BharatBlueSoft else MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Business, null, tint = BharatNavy, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(comp.name, style = MaterialTheme.typography.titleSmall, color = BharatNavy)
                                        Text("${comp.companyCode} • ${comp.state} • Plan: ${comp.planName}", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                if (isCurrent) {
                                    Surface(color = StatusSuccessBg, shape = RoundedCornerShape(6.dp)) {
                                        Text("ACTIVE", color = StatusSuccess, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                    }
                                } else {
                                    OutlinedButton(onClick = { viewModel.switchCompany(comp.id) }) {
                                        Text(tr("Switch", "चुनें"))
                                    }
                                }
                            }
                            if (comp.principalEmployer.isNotBlank()) {
                                Text("Principal Employer: ${comp.principalEmployer} • PO: ${comp.poNumber}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Surface(color = BharatBlueSoft, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.History, null, tint = BharatNavy, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                tr("Append-only Firestore Audit Trail (updates & deletes blocked in security rules).", "अपरिवर्तनीय फ़ायरस्टोर ऑडिट लॉग।"),
                                style = MaterialTheme.typography.bodySmall,
                                color = BharatNavy
                            )
                        }
                    }
                }
                items(state.workspace.auditLogs) { log ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(log.action, style = MaterialTheme.typography.labelLarge, color = BharatBlue)
                                Text(log.targetCollection, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(log.summary, style = MaterialTheme.typography.bodySmall)
                            Text("Actor: ${log.actorEmail.ifBlank { log.actorUid }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    if (showCreateCompanyDialog) {
        var name by remember { mutableStateOf("") }
        var code by remember { mutableStateOf("") }
        var address by remember { mutableStateOf("Ranchi, Jharkhand") }
        var principal by remember { mutableStateOf("") }
        var po by remember { mutableStateOf("") }
        var plan by remember { mutableStateOf("Enterprise") }

        AlertDialog(
            onDismissRequest = { showCreateCompanyDialog = false },
            title = { Text(tr("Create New Company Tenant", "नई कंपनी बनाएँ")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Company Name") }, singleLine = true)
                    OutlinedTextField(value = code, onValueChange = { code = it.uppercase() }, label = { Text("Company Code (e.g. JH-CORP03)") }, singleLine = true)
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address / Location") }, singleLine = true)
                    OutlinedTextField(value = principal, onValueChange = { principal = it }, label = { Text("Principal Employer") }, singleLine = true)
                    OutlinedTextField(value = po, onValueChange = { po = it }, label = { Text("PO / Work Order No.") }, singleLine = true)
                    OutlinedTextField(value = plan, onValueChange = { plan = it }, label = { Text("Subscription Plan") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        viewModel.saveCompany(
                            Company(
                                name = name.trim(),
                                companyCode = code.ifBlank { "COMP-${(100..999).random()}" },
                                address = address,
                                establishmentName = name.trim(),
                                establishmentAddress = address,
                                principalEmployer = principal,
                                workLocation = address,
                                poNumber = po,
                                planName = plan,
                                active = true
                            )
                        )
                        showCreateCompanyDialog = false
                    }
                }) { Text(tr("Create", "बनाएँ")) }
            },
            dismissButton = { TextButton(onClick = { showCreateCompanyDialog = false }) { Text(tr("Cancel", "रद्द")) } }
        )
    }
}

@Composable
fun EmployeeSelfServiceScreen(
    state: BharatHrUiSnapshot,
    viewModel: BharatHrViewModel
) {
    BackHandler { viewModel.navigateTo(AppScreen.DASHBOARD) }

    val linkedEmp = state.workspace.employees.firstOrNull {
        it.linkedUserId == viewModel.currentUserId ||
            (!state.userProfile?.employeeCode.isNullOrBlank() && it.employeeCode.equals(state.userProfile?.employeeCode, ignoreCase = true))
    } ?: state.workspace.employees.firstOrNull()

    val myWage = state.wageCalculations.firstOrNull { it.employee.id == linkedEmp?.id }
    val myMuster = state.musterSummaries.firstOrNull { it.employee.id == linkedEmp?.id }
    val mySlip = state.workspace.slipDetails.firstOrNull { it.employeeId == linkedEmp?.id }
    val myLeaves = state.workspace.leaveLedgers.filter { it.employeeId == linkedEmp?.id }
    val notices = state.workspace.statutoryRecords.filter { it.typeEnum() == RegisterType.NOTICE }
    val periodLabel = MonthNames.display(state.selectedMonth, state.selectedYear, state.language)

    var showLeaveReqDialog by remember { mutableStateOf(false) }
    var phoneInput by remember(state.userProfile?.phone) { mutableStateOf(state.userProfile?.phone.orEmpty()) }
    var empCodeInput by remember(state.userProfile?.employeeCode) { mutableStateOf(state.userProfile?.employeeCode.orEmpty()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Employee Welcome Header Card
        item {
            Card(colors = CardDefaults.cardColors(containerColor = BharatNavy), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Person, null, tint = Color.White, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                linkedEmp?.name ?: viewModel.currentUserDisplayName,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Text(
                                "${linkedEmp?.employeeCode ?: "Self-Service"} • ${linkedEmp?.designation ?: "Workman"} • ${linkedEmp?.shiftGroup ?: "General"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCCE3FA)
                            )
                        }
                    }
                    HorizontalDivider(color = Color.White.copy(alpha = 0.2f))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(tr("Worked Days", "कार्यदिवस"), style = MaterialTheme.typography.labelSmall, color = Color(0xFFBDD8F5))
                            Text("${myMuster?.totalWorkedDays ?: 0} d", style = TabularNumberStyle.copy(color = Color.White, fontWeight = FontWeight.Bold))
                        }
                        Column {
                            Text(tr("OT Hours", "ओवरटाइम"), style = MaterialTheme.typography.labelSmall, color = Color(0xFFBDD8F5))
                            Text("${PayrollCalculationEngine.fmt(myMuster?.otHours ?: 0.0)} h", style = TabularNumberStyle.copy(color = Color(0xFFFDE68A), fontWeight = FontWeight.Bold))
                        }
                        Column {
                            Text(tr("Net Pay", "शुद्ध वेतन"), style = MaterialTheme.typography.labelSmall, color = Color(0xFFBDD8F5))
                            Text("₹${PayrollCalculationEngine.fmtInt(myWage?.netPayment ?: 0.0)}", style = TabularNumberStyle.copy(color = Color(0xFF86EFAC), fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }
        }

        // My Payslip (FORM XIX) Quick Download
        if (myWage != null) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(14.dp)) {
                    Row(
                        Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("My Wage Slip (FORM XIX)", "मेरी वेतन पर्ची (फॉर्म XIX)"), style = MaterialTheme.typography.titleSmall, color = BharatNavy)
                            Text("$periodLabel • Gross ₹${PayrollCalculationEngine.fmtInt(myWage.gross)} • Net ₹${PayrollCalculationEngine.fmtInt(myWage.netPayment)}", style = MaterialTheme.typography.bodySmall)
                        }
                        Button(
                            onClick = {
                                state.activeCompany?.let { comp ->
                                    viewModel.openPrintPreview(
                                        PdfPrintEngine.buildWageSlipSpec(comp, periodLabel, myWage, mySlip, revealSensitive = false)
                                    )
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = BharatBlue),
                            modifier = Modifier.testTag("emp_download_payslip")
                        ) {
                            Icon(Icons.Filled.Print, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PDF")
                        }
                    }
                }
            }
        }

        // My Leave Balance & Request Leave
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.EventAvailable, null, tint = BharatBlue)
                            Spacer(Modifier.width(8.dp))
                            Text(tr("My Leave (Form No. 15)", "मेरा अवकाश (फॉर्म सं. 15)"), style = MaterialTheme.typography.titleSmall, color = BharatNavy)
                        }
                        OutlinedButton(
                            onClick = { showLeaveReqDialog = true },
                            enabled = linkedEmp != null,
                            modifier = Modifier.testTag("emp_request_leave_button")
                        ) {
                            Text(tr("Apply Leave", "अवकाश आवेदन"))
                        }
                    }
                    if (myLeaves.isEmpty()) {
                        Text(tr("No leave ledger entries yet.", "अभी कोई अवकाश प्रविष्टि नहीं।"), style = MaterialTheme.typography.bodySmall)
                    } else {
                        myLeaves.take(4).forEach { l ->
                            val row = linkedEmp?.let { PayrollCalculationEngine.calculateLeaveRow(l, it, state.workspace.leaveSettings) }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(MonthNames.display(l.month, l.year, state.language), style = MaterialTheme.typography.bodySmall)
                                Text("Bal: ${PayrollCalculationEngine.fmt(row?.closingBalance ?: 0.0)}d • ${l.status}", style = TabularNumberStyle)
                            }
                        }
                    }
                }
            }
        }

        // Notices Feed
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Notifications, null, tint = StatusWarning)
                        Spacer(Modifier.width(8.dp))
                        Text(tr("Company Notices & Holidays", "कंपनी सूचनाएँ व अवकाश"), style = MaterialTheme.typography.titleSmall, color = BharatNavy)
                    }
                    if (notices.isEmpty()) {
                        Text(
                            tr("Upcoming NH/FH holidays in ${state.periodMetrics.periodId}: ${state.periodMetrics.matchingHolidays.joinToString { it.holidayName }.ifBlank { "Check Holiday List" }}", "अवकाश सूची देखें।"),
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else {
                        notices.take(4).forEach { n ->
                            Text("• ${n.title} (${n.entryDate})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }

        // Profile Identity Linking (Mobile + Employee Code)
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Badge, null, tint = BharatNavy)
                        Spacer(Modifier.width(8.dp))
                        Text(tr("My Profile & Employee ID Link", "मेरी प्रोफ़ाइल व कर्मचारी ID लिंक"), style = MaterialTheme.typography.titleSmall, color = BharatNavy)
                    }
                    OutlinedTextField(
                        value = phoneInput,
                        onValueChange = { phoneInput = it.filter { c -> c.isDigit() || c == '+' }.take(15) },
                        label = { Text(tr("Registered Mobile", "पंजीकृत मोबाइल")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = empCodeInput,
                        onValueChange = { empCodeInput = it.uppercase().take(24) },
                        label = { Text(tr("Employee Code (e.g. APX-101)", "कर्मचारी कोड")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { viewModel.linkMobileOrEmployeeId(phoneInput, empCodeInput) },
                        colors = ButtonDefaults.buttonColors(containerColor = BharatNavy),
                        modifier = Modifier.fillMaxWidth().testTag("save_profile_link_button")
                    ) {
                        Text(tr("Update Identity Link", "पहचान लिंक सहेजें"))
                    }
                }
            }
        }
    }

    if (showLeaveReqDialog && linkedEmp != null) {
        var daysStr by remember { mutableStateOf("1.0") }
        var fromStr by remember { mutableStateOf("${state.periodMetrics.periodId}-22") }
        var toStr by remember { mutableStateOf("${state.periodMetrics.periodId}-22") }
        var reason by remember { mutableStateOf("Personal / Family Leave") }

        AlertDialog(
            onDismissRequest = { showLeaveReqDialog = false },
            title = { Text(tr("Apply Leave Request", "अवकाश आवेदन")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = daysStr, onValueChange = { daysStr = it }, label = { Text("Days Requested") }, singleLine = true)
                    OutlinedTextField(value = fromStr, onValueChange = { fromStr = it }, label = { Text("From Date") }, singleLine = true)
                    OutlinedTextField(value = toStr, onValueChange = { toStr = it }, label = { Text("To Date") }, singleLine = true)
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val lastBal = myLeaves.firstOrNull()?.openingBalance ?: 1.5
                    viewModel.saveLeaveLedger(
                        LeaveLedgerEntry(
                            employeeId = linkedEmp.id,
                            year = state.selectedYear,
                            month = state.selectedMonth,
                            openingBalance = lastBal,
                            daysWorked = (myMuster?.totalWorkedDays ?: 20).toDouble(),
                            leaveEnjoyed = daysStr.toDoubleOrNull() ?: 1.0,
                            fromDate = fromStr,
                            toDate = toStr,
                            wagesEarned = (myMuster?.totalWorkedDays ?: 20) * linkedEmp.dailyRate,
                            status = "PENDING",
                            remarks = reason
                        )
                    )
                    showLeaveReqDialog = false
                }) { Text(tr("Submit", "जमा करें")) }
            },
            dismissButton = { TextButton(onClick = { showLeaveReqDialog = false }) { Text(tr("Cancel", "रद्द")) } }
        )
    }
}
