package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.Form24MonthStatus
import com.example.engine.PayrollCalculationEngine
import com.example.export.PdfPrintEngine
import com.example.i18n.AppLanguage
import com.example.i18n.MonthNames
import com.example.i18n.tr
import com.example.model.AppScreen
import com.example.model.RegisterType
import com.example.model.StatutoryRecord
import com.example.model.WorkbookCatalog
import com.example.ui.theme.BharatBlue
import com.example.ui.theme.BharatBlueSoft
import com.example.ui.theme.BharatNavy
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorBg
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.TabularNumberStyle
import com.example.viewmodel.BharatHrUiSnapshot
import com.example.viewmodel.BharatHrViewModel

@Composable
fun StatutoryRegistersAndFormsScreen(
    state: BharatHrUiSnapshot,
    viewModel: BharatHrViewModel
) {
    BackHandler { viewModel.navigateTo(AppScreen.DASHBOARD) }

    var hubTab by remember { mutableIntStateOf(0) } // 0 = Statutory Registers & Certificates, 1 = All 37 Sheets Directory
    val activeRegister by viewModel.selectedStatutoryTab.collectAsStateWithLifecycle()
    var showAddDialog by remember { mutableStateOf(false) }

    val filteredRecords = state.workspace.statutoryRecords.filter { it.typeEnum() == activeRegister }
    val empById = remember(state.workspace.employees) { state.workspace.employees.associateBy { it.id } }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = hubTab) {
            Tab(
                selected = hubTab == 0,
                onClick = { hubTab = 0 },
                modifier = Modifier.testTag("tab_statutory_registers"),
                text = { Text(tr("Statutory Registers & Forms", "वैधानिक रजिस्टर व फॉर्म")) }
            )
            Tab(
                selected = hubTab == 1,
                onClick = { hubTab = 1 },
                modifier = Modifier.testTag("tab_all_37_sheets"),
                text = { Text(tr("All 37 Sheets Index", "सभी 37 शीट्स सूची")) }
            )
        }

        if (hubTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(RegisterType.entries) { reg ->
                            FilterChip(
                                selected = activeRegister == reg,
                                onClick = { viewModel.selectStatutoryTab(reg) },
                                label = { Text(reg.formCode) },
                                modifier = Modifier.testTag("chip_${reg.name.lowercase()}")
                            )
                        }
                    }
                }

                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = BharatNavy),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                if (state.language == AppLanguage.HI) activeRegister.titleHi else activeRegister.titleEn,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Text(
                                "${activeRegister.sheetName}  •  A4 ${if (activeRegister.landscape) "Landscape" else "Portrait"} PDF Ready",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCCE3FA)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        state.activeCompany?.let { comp ->
                                            viewModel.openPrintPreview(
                                                PdfPrintEngine.buildStatutoryRegisterSpec(
                                                    company = comp,
                                                    type = activeRegister,
                                                    records = filteredRecords,
                                                    employees = state.workspace.employees
                                                )
                                            )
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = BharatBlue),
                                    modifier = Modifier.testTag("print_statutory_pdf")
                                ) {
                                    Icon(Icons.Filled.Print, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(tr("Print / PDF", "प्रिंट / PDF"))
                                }
                                if (activeRegister !in setOf(RegisterType.ADULT_WORKERS_12, RegisterType.EQUAL_REMUNERATION_B, RegisterType.FORM_XV, RegisterType.FORM_XIV)) {
                                    OutlinedButton(
                                        onClick = { showAddDialog = true },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                        modifier = Modifier.testTag("add_statutory_record")
                                    ) {
                                        Icon(Icons.Filled.Add, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(tr("Add Record", "नई प्रविष्टि"))
                                    }
                                }
                            }
                        }
                    }
                }

                when (activeRegister) {
                    RegisterType.EQUAL_REMUNERATION_B -> {
                        val grouped = state.workspace.employees.groupBy { it.skillCategory }
                        items(grouped.entries.toList()) { (cat, list) ->
                            val men = list.count { it.gender == "Male" }
                            val women = list.count { it.gender == "Female" }
                            val minR = list.minOfOrNull { it.dailyRate } ?: 0.0
                            val maxR = list.maxOfOrNull { it.dailyRate } ?: 0.0
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(cat, style = MaterialTheme.typography.titleSmall, color = BharatNavy)
                                    Text("Men: $men  •  Women: $women  •  Total: ${list.size}", style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        "Daily Rate Range: ₹${PayrollCalculationEngine.fmt(minR)} – ₹${PayrollCalculationEngine.fmt(maxR)} (${if (minR == maxR) "Equal Parity" else "Check Grades"})",
                                        style = TabularNumberStyle.copy(color = StatusSuccess, fontWeight = FontWeight.SemiBold)
                                    )
                                }
                            }
                        }
                    }

                    RegisterType.ADULT_WORKERS_12 -> {
                        items(state.workspace.employees) { emp ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("${emp.serialNo}. ${emp.name} (${emp.employeeCode})", style = MaterialTheme.typography.titleSmall, color = BharatNavy)
                                    Text("Father/Husband: ${emp.fatherHusbandName.ifBlank { "—" }}  •  Gender: ${emp.gender}", style = MaterialTheme.typography.bodySmall)
                                    Text("Work: ${emp.designation}  •  Shift Group: ${emp.shiftGroup}  •  DOJ: ${emp.joiningDate}", style = MaterialTheme.typography.bodySmall)
                                    if (emp.residentialAddress.isNotBlank()) {
                                        Text("Address: ${emp.residentialAddress}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }

                    RegisterType.FORM_XV, RegisterType.FORM_XIV -> {
                        items(state.workspace.employees) { emp ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Row(
                                    Modifier.fillMaxWidth().padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text("${emp.employeeCode} • ${emp.name}", style = MaterialTheme.typography.titleSmall, color = BharatNavy)
                                        Text("${emp.designation} • ${emp.skillCategory} • ₹${PayrollCalculationEngine.fmt(emp.dailyRate)}/day", style = MaterialTheme.typography.bodySmall)
                                        Text("Joined: ${emp.joiningDate} • Status: ${if (emp.active) "Active" else emp.exitDate}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    OutlinedButton(onClick = {
                                        state.activeCompany?.let { comp ->
                                            viewModel.openPrintPreview(
                                                PdfPrintEngine.buildStatutoryRegisterSpec(comp, activeRegister, emptyList(), listOf(emp))
                                            )
                                        }
                                    }) {
                                        Icon(Icons.Filled.Print, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("PDF")
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        if (filteredRecords.isEmpty()) {
                            item {
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                    Text(
                                        tr("No entries logged yet for ${activeRegister.formCode}. Tap 'Add Record' above.", "${activeRegister.formCode} में अभी कोई प्रविष्टि नहीं है।"),
                                        modifier = Modifier.padding(18.dp),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                        items(filteredRecords) { rec ->
                            val empName = empById[rec.employeeId]?.let { "${it.employeeCode} • ${it.name}" } ?: tr("Company Record", "कंपनी प्रविष्टि")
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(rec.title, style = MaterialTheme.typography.titleSmall, color = BharatNavy)
                                            Text("$empName • ${rec.entryDate}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        if (rec.amount > 0.0) {
                                            Text("₹${PayrollCalculationEngine.fmt(rec.amount)}", style = TabularNumberStyle.copy(fontWeight = FontWeight.Bold, color = BharatBlue))
                                        }
                                        IconButton(onClick = { viewModel.deleteStatutoryRecord(rec.id) }) {
                                            Icon(Icons.Filled.Delete, "Delete Record", tint = StatusError, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    if (rec.fields.isNotEmpty()) {
                                        HorizontalDivider()
                                        rec.fields.forEach { (k, v) ->
                                            Text("$k: $v", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // TAB 1: All 37 Workbook Sheets Interactive Inventory
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = BharatBlueSoft), shape = RoundedCornerShape(12.dp)) {
                        Text(
                            tr(
                                "Complete 37-Worksheet BHARAT HR Mapping: Tap any sheet to jump straight to its live module. Sheets 15–23 map to Dynamic Form XIX Wage Slips; Sheets 25–33 map to Dynamic Form No. 15 Leave Ledgers.",
                                "सभी 37 BHARAT HR वर्कशीट मैपिंग: किसी भी शीट पर टैप कर सीधे उसके मॉड्यूल पर जाएँ।"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = BharatNavy,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                items(WorkbookCatalog.ALL_37_SHEETS) { sheet ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                viewModel.navigateTo(sheet.destination, sheet.registerType)
                                if (sheet.destination == AppScreen.STATUTORY_HUB) hubTab = 0
                            }
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(color = BharatNavy, shape = RoundedCornerShape(8.dp), modifier = Modifier.size(34.dp)) {
                                Column(verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("${sheet.index}", color = Color.White, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(sheet.sheetName, style = MaterialTheme.typography.titleSmall, color = BharatNavy)
                                    Spacer(Modifier.width(6.dp))
                                    Surface(color = BharatBlueSoft, shape = RoundedCornerShape(4.dp)) {
                                        Text(sheet.formCode, style = MaterialTheme.typography.labelSmall, color = BharatBlue, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                                    }
                                }
                                Text(
                                    if (state.language == AppLanguage.HI) sheet.purposeHi else sheet.purposeEn,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(Icons.Filled.Description, null, tint = BharatBlue, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    // Add Statutory Register Entry Dialog (Form XXII / XXI / XX / ESIC 66 / Notice)
    if (showAddDialog) {
        var empIdx by remember { mutableIntStateOf(0) }
        var title by remember { mutableStateOf("") }
        var entryDate by remember { mutableStateOf("${state.periodMetrics.periodId}-15") }
        var amountStr by remember { mutableStateOf("0") }
        var detail1 by remember { mutableStateOf("") }
        var detail2 by remember { mutableStateOf("") }

        val field1Label = when (activeRegister) {
            RegisterType.ADVANCE_XXII -> "Purpose / Installments"
            RegisterType.FINE_XXI -> "Act / Omission & Show-Cause Hearing"
            RegisterType.DEDUCTION_XX -> "Damage / Loss Particulars"
            RegisterType.ACCIDENT_66 -> "Injury, Place & Time of Accident"
            else -> "Notice / Circular Summary"
        }
        val field2Label = when (activeRegister) {
            RegisterType.ADVANCE_XXII -> "Recovery Schedule / Repaid Date"
            RegisterType.FINE_XXI -> "Witness / Realization Date"
            RegisterType.DEDUCTION_XX -> "Workman Explanation & Installments"
            RegisterType.ACCIDENT_66 -> "Witnesses & First Aid / ESIC Notice"
            else -> "Issued By / Effective Date"
        }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("${tr("Add", "जोड़ें")} ${activeRegister.formCode}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.workspace.employees.isNotEmpty() && activeRegister != RegisterType.NOTICE) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(state.workspace.employees.indices.toList()) { i ->
                                FilterChip(
                                    selected = empIdx == i,
                                    onClick = { empIdx = i },
                                    label = { Text(state.workspace.employees[i].employeeCode) }
                                )
                            }
                        }
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Entry Title") }, singleLine = true)
                    OutlinedTextField(value = entryDate, onValueChange = { entryDate = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true)
                    if (activeRegister in setOf(RegisterType.ADVANCE_XXII, RegisterType.FINE_XXI, RegisterType.DEDUCTION_XX)) {
                        OutlinedTextField(value = amountStr, onValueChange = { amountStr = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("Amount (₹)") }, singleLine = true)
                    }
                    OutlinedTextField(value = detail1, onValueChange = { detail1 = it }, label = { Text(field1Label) }, singleLine = true)
                    OutlinedTextField(value = detail2, onValueChange = { detail2 = it }, label = { Text(field2Label) }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val empId = if (activeRegister == RegisterType.NOTICE) "" else state.workspace.employees.getOrNull(empIdx)?.id.orEmpty()
                    val fields = buildMap {
                        if (detail1.isNotBlank()) put(field1Label, detail1)
                        if (detail2.isNotBlank()) put(field2Label, detail2)
                    }
                    viewModel.saveStatutoryRecord(
                        StatutoryRecord(
                            registerType = activeRegister.name,
                            employeeId = empId,
                            title = title.ifBlank { "${activeRegister.formCode} Entry" },
                            entryDate = entryDate,
                            amount = amountStr.toDoubleOrNull() ?: 0.0,
                            fields = fields
                        )
                    )
                    showAddDialog = false
                }) { Text(tr("Save", "सहेजें")) }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text(tr("Cancel", "रद्द")) } }
        )
    }
}

@Composable
fun FormXXIVScreen(
    state: BharatHrUiSnapshot,
    viewModel: BharatHrViewModel
) {
    BackHandler { viewModel.navigateTo(AppScreen.DASHBOARD) }

    val summary = state.form24Summary
    val halfLabel = if (summary.isFirstHalf) "Jan–Jun ${summary.year}" else "Jul–Dec ${summary.year}"

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Half-Year Selector & Snapshot Action
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = BharatNavy),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        tr("Form XXIV & Form XXIV Calc (Sheets 36–37)", "फॉर्म XXIV व अर्धवार्षिक गणना (शीट 36–37)"),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = summary.isFirstHalf,
                            onClick = { viewModel.setForm24Period(summary.year, true) },
                            label = { Text("H1: Jan–Jun ${summary.year}") },
                            modifier = Modifier.testTag("form24_h1_chip")
                        )
                        FilterChip(
                            selected = !summary.isFirstHalf,
                            onClick = { viewModel.setForm24Period(summary.year, false) },
                            label = { Text("H2: Jul–Dec ${summary.year}") },
                            modifier = Modifier.testTag("form24_h2_chip")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { viewModel.captureCurrentMonthForm24Snapshot() },
                            colors = ButtonDefaults.buttonColors(containerColor = BharatBlue),
                            modifier = Modifier.weight(1f).testTag("snapshot_month_button")
                        ) {
                            Icon(Icons.Filled.CameraAlt, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(tr("Snapshot ${state.periodMetrics.periodId}", "स्नैपशॉट सहेजें"))
                        }
                        OutlinedButton(
                            onClick = {
                                state.activeCompany?.let { comp ->
                                    viewModel.openPrintPreview(PdfPrintEngine.buildForm24Spec(comp, summary))
                                }
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            modifier = Modifier.testTag("print_form24_pdf")
                        ) {
                            Icon(Icons.Filled.Print, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Form XXIV PDF")
                        }
                    }
                }
            }
        }

        // Missing-Month Warning / Submission Guard
        if (summary.hasMissingMonths) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = StatusWarningBg),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                        Icon(Icons.Filled.Warning, null, tint = StatusWarning, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                tr("Incomplete Half-Year Return Warning", "अपूर्ण अर्धवार्षिक विवरणी चेतावनी"),
                                style = MaterialTheme.typography.titleSmall,
                                color = StatusWarning
                            )
                            Text(
                                "Missing snapshots: ${summary.missingMonths.joinToString(", ") { MonthNames.shortEn(it) }} ${summary.year}. Always capture a month snapshot before switching Control Month so Form XXIV aggregates remain complete.",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF78350F)
                            )
                        }
                    }
                }
            }
        }

        // Half-Year Totals Card
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Form XXIV Totals ($halfLabel)", style = MaterialTheme.typography.titleMedium, color = BharatNavy)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        SummaryPill(tr("Mandays", "मानव-दिवस"), PayrollCalculationEngine.fmtInt(summary.totalMandays))
                        SummaryPill(tr("Peak Staff", "अधिकतम कर्मी"), "${summary.peakMaxWorkmen}")
                        SummaryPill(tr("OT Hours", "OT घंटे"), PayrollCalculationEngine.fmt(summary.totalOtHours))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        SummaryPill(tr("Gross Wages", "सकल वेतन"), "₹${PayrollCalculationEngine.fmtInt(summary.totalGrossWages)}")
                        SummaryPill(tr("PF Deducted", "PF कटौती"), "₹${PayrollCalculationEngine.fmtInt(summary.totalPfDeducted)}")
                        SummaryPill(tr("ESI Deducted", "ESI कटौती"), "₹${PayrollCalculationEngine.fmtInt(summary.totalEsiDeducted)}")
                    }
                }
            }
        }

        // Month-by-Month LIVE / SAVED / MISSING Tracker
        items(summary.rows) { row ->
            val (badgeFg, badgeBg) = when (row.status) {
                Form24MonthStatus.LIVE -> StatusInfo to StatusInfoBg
                Form24MonthStatus.SAVED -> StatusSuccess to StatusSuccessBg
                Form24MonthStatus.MISSING -> StatusError to StatusErrorBg
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(MonthNames.display(row.month, row.year, state.language), style = MaterialTheme.typography.titleSmall, color = BharatNavy)
                        Surface(color = badgeBg, shape = RoundedCornerShape(6.dp)) {
                            Text(
                                row.status.name,
                                color = badgeFg,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (row.status != Form24MonthStatus.MISSING) {
                        HorizontalDivider()
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Days: ${PayrollCalculationEngine.fmtInt(row.estimatedDaysWorked)}", style = TabularNumberStyle)
                            Text("Max: ${row.maxWorkmenDay}", style = TabularNumberStyle)
                            Text("Mandays: ${PayrollCalculationEngine.fmtInt(row.mandays)}", style = TabularNumberStyle)
                            Text("Gross: ₹${PayrollCalculationEngine.fmtInt(row.grossWages)}", style = TabularNumberStyle.copy(fontWeight = FontWeight.Bold, color = BharatNavy))
                        }
                    } else {
                        Text(
                            tr("No snapshot recorded for this month. Switch Control Month or import workbook data.", "इस माह का कोई स्नैपशॉट नहीं मिला।"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryPill(label: String, value: String) {
    Column(
        modifier = Modifier
            .background(BharatBlueSoft, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = TabularNumberStyle.copy(fontWeight = FontWeight.Bold, color = BharatNavy))
    }
}
