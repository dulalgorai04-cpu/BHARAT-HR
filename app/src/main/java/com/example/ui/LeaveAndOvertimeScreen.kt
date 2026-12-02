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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.PayrollCalculationEngine
import com.example.export.PdfPrintEngine
import com.example.i18n.MonthNames
import com.example.i18n.tr
import com.example.model.AppScreen
import com.example.model.LeaveLedgerEntry
import com.example.model.OvertimeEntry
import com.example.ui.theme.BharatBlue
import com.example.ui.theme.BharatBlueSoft
import com.example.ui.theme.BharatNavy
import com.example.ui.theme.EditableBlueBg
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
fun LeaveAndOvertimeScreen(
    state: BharatHrUiSnapshot,
    viewModel: BharatHrViewModel
) {
    BackHandler { viewModel.navigateTo(AppScreen.DASHBOARD) }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Form XXIII OT, 1 = Leave Settings, 2 = Form No. 15 Dynamic Leave Ledgers
    var showAddOtDialog by remember { mutableStateOf(false) }
    var showAddLeaveDialog by remember { mutableStateOf(false) }
    var selectedEmpId by remember(state.workspace.employees) {
        mutableStateOf(state.workspace.employees.firstOrNull()?.id.orEmpty())
    }

    val periodLabel = MonthNames.display(state.selectedMonth, state.selectedYear, state.language)

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                modifier = Modifier.testTag("tab_overtime_xxiii"),
                text = { Text(tr("OT (Form XXIII)", "ओवरटाइम (XXIII)"), maxLines = 1) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                modifier = Modifier.testTag("tab_leave_settings"),
                text = { Text(tr("Leave Rules", "अवकाश नियम"), maxLines = 1) }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                modifier = Modifier.testTag("tab_leave_form15"),
                text = { Text(tr("Form No. 15", "फॉर्म सं. 15"), maxLines = 1) }
            )
        }

        when (selectedTab) {
            0 -> {
                // FORM XXIII Overtime Register (Sheet 7)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(tr("Overtime Register (FORM XXIII)", "ओवरटाइम रजिस्टर (फॉर्म XXIII)"), style = MaterialTheme.typography.titleMedium, color = BharatNavy)
                                Text(
                                    "${state.overtimeCalculations.size} ${tr("occasions", "प्रविष्टियाँ")} • ${PayrollCalculationEngine.fmt(state.overtimeCalculations.sumOf { it.entry.durationHours })} hrs",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        state.activeCompany?.let { comp ->
                                            viewModel.openPrintPreview(
                                                PdfPrintEngine.buildOvertimeSpec(comp, periodLabel, state.overtimeCalculations)
                                            )
                                        }
                                    },
                                    modifier = Modifier.testTag("print_overtime_button")
                                ) {
                                    Icon(Icons.Filled.Print, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("PDF")
                                }
                                Button(
                                    onClick = { showAddOtDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = BharatBlue),
                                    modifier = Modifier.testTag("add_overtime_button")
                                ) {
                                    Icon(Icons.Filled.Add, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(tr("Add OT", "OT जोड़ें"))
                                }
                            }
                        }
                    }

                    if (state.overtimeCalculations.isEmpty()) {
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Filled.Schedule, null, tint = BharatBlue, modifier = Modifier.size(32.dp))
                                    Spacer(Modifier.height(6.dp))
                                    Text(tr("No overtime entries for $periodLabel", "$periodLabel में कोई ओवरटाइम प्रविष्टि नहीं"))
                                }
                            }
                        }
                    }

                    items(state.overtimeCalculations) { ot ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column {
                                        Text("${ot.employee.employeeCode} • ${ot.employee.name}", fontWeight = FontWeight.Bold, color = BharatNavy)
                                        Text("${ot.entry.dateIso} — ${ot.entry.occasion}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Surface(color = BharatBlueSoft, shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            "${PayrollCalculationEngine.fmt(ot.entry.durationHours)} hrs",
                                            color = BharatNavy,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                HorizontalDivider()
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Norm/Hr: ₹${PayrollCalculationEngine.fmt(ot.normalHourlyRate)}", style = TabularNumberStyle)
                                    Text("OT/Hr (${state.activeRateRevision.otMultiple}x): ₹${PayrollCalculationEngine.fmt(ot.otHourlyRate)}", style = TabularNumberStyle)
                                    Text("OT Pay: ₹${PayrollCalculationEngine.fmt(ot.otEarning)}", style = TabularNumberStyle.copy(fontWeight = FontWeight.Bold, color = StatusSuccess))
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                // Leave Settings (Sheet 24): 1.5 days/month, 20 days worked threshold
                val ls = state.workspace.leaveSettings
                var earnedStr by remember(ls.id, ls.earnedPerFullMonth) { mutableStateOf(ls.earnedPerFullMonth.toString()) }
                var threshStr by remember(ls.id, ls.daysWorkedThreshold) { mutableStateOf(ls.daysWorkedThreshold.toString()) }
                var instrStr by remember(ls.id, ls.instructions) { mutableStateOf(ls.instructions) }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(tr("Leave Settings (Sheet 24)", "अवकाश नियम सेटिंग्स (शीट 24)"), style = MaterialTheme.typography.titleMedium, color = BharatNavy)
                                Surface(color = EditableBlueBg, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        text = "Formula: Leave Earned = Earned/Month × MIN(1, Days Worked ÷ Threshold)\n(Returns 0.00 if no days worked are entered)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BharatNavy,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                                OutlinedTextField(
                                    value = earnedStr,
                                    onValueChange = { earnedStr = it.filter { c -> c.isDigit() || c == '.' } },
                                    label = { Text(tr("Leave Earned per Full Month (Workbook: 1.5)", "पूर्ण माह अर्जित अवकाश (1.5)")) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = threshStr,
                                    onValueChange = { threshStr = it.filter { c -> c.isDigit() || c == '.' } },
                                    label = { Text(tr("Days Worked Threshold (Workbook: 20)", "कार्यदिवस सीमा (20 दिन)")) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = instrStr,
                                    onValueChange = { instrStr = it },
                                    label = { Text(tr("Policy Instructions", "नीति निर्देश")) },
                                    minLines = 3,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = {
                                        viewModel.saveLeaveSettings(
                                            ls.copy(
                                                earnedPerFullMonth = earnedStr.toDoubleOrNull() ?: 1.5,
                                                daysWorkedThreshold = threshStr.toDoubleOrNull() ?: 20.0,
                                                instructions = instrStr
                                            )
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = BharatNavy),
                                    modifier = Modifier.fillMaxWidth().testTag("save_leave_settings_button")
                                ) {
                                    Icon(Icons.Filled.Save, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(tr("Save Leave Settings", "अवकाश नियम सहेजें"))
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                // Dynamic Form No. 15 Leave with Wages Ledgers (Replaces 9 fixed employee leave sheets)
                val selectedEmp = state.workspace.employees.firstOrNull { it.id == selectedEmpId }
                    ?: state.workspace.employees.firstOrNull()
                val empLedgers = state.workspace.leaveLedgers
                    .filter { it.employeeId == selectedEmp?.id }
                    .sortedWith(compareBy<LeaveLedgerEntry> { it.year }.thenBy { it.month })
                val calcRows = if (selectedEmp != null) {
                    empLedgers.map { PayrollCalculationEngine.calculateLeaveRow(it, selectedEmp, state.workspace.leaveSettings) }
                } else emptyList()

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text(
                            tr("Dynamic Form No. 15 — Select Workman (Replaces Sheets 25–33)", "डायनामिक फॉर्म सं. 15 — कर्मचारी चुनें"),
                            style = MaterialTheme.typography.titleSmall,
                            color = BharatNavy
                        )
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.workspace.employees) { emp ->
                                FilterChip(
                                    selected = emp.id == selectedEmp?.id,
                                    onClick = { selectedEmpId = emp.id },
                                    label = { Text("${emp.employeeCode} • ${emp.name}") }
                                )
                            }
                        }
                    }

                    if (selectedEmp != null) {
                        item {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${selectedEmp.name} (${selectedEmp.employeeCode})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = BharatNavy
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            state.activeCompany?.let { comp ->
                                                viewModel.openPrintPreview(
                                                    PdfPrintEngine.buildLeaveLedgerSpec(comp, selectedEmp, calcRows)
                                                )
                                            }
                                        },
                                        modifier = Modifier.testTag("print_form15_button")
                                    ) {
                                        Icon(Icons.Filled.Print, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("PDF")
                                    }
                                    Button(
                                        onClick = { showAddLeaveDialog = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = BharatBlue),
                                        modifier = Modifier.testTag("add_leave_entry_button")
                                    ) {
                                        Icon(Icons.Filled.Add, null, Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(tr("Entry", "प्रविष्टि"))
                                    }
                                }
                            }
                        }
                    }

                    items(calcRows) { row ->
                        val statusColor = when (row.entry.status) {
                            "APPROVED" -> StatusSuccess to StatusSuccessBg
                            "REJECTED" -> StatusError to StatusErrorBg
                            else -> StatusWarning to StatusWarningBg
                        }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        MonthNames.display(row.entry.month, row.entry.year, state.language),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = BharatNavy
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Surface(color = statusColor.second, shape = RoundedCornerShape(6.dp)) {
                                            Text(
                                                row.entry.status,
                                                color = statusColor.first,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        if (row.entry.status == "PENDING") {
                                            Surface(
                                                color = BharatBlue,
                                                shape = RoundedCornerShape(6.dp),
                                                modifier = Modifier.clickable {
                                                    viewModel.saveLeaveLedger(row.entry.copy(status = "APPROVED"))
                                                }
                                            ) {
                                                Row(Modifier.padding(horizontal = 8.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(Icons.Filled.CheckCircle, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(tr("Approve", "स्वीकृत"), color = Color.White, style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                        }
                                    }
                                }
                                HorizontalDivider()
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Open: ${PayrollCalculationEngine.fmt(row.entry.openingBalance)}", style = TabularNumberStyle)
                                    Text("Worked: ${PayrollCalculationEngine.fmt(row.entry.daysWorked)}d", style = TabularNumberStyle)
                                    Text("Earned: +${PayrollCalculationEngine.fmt(row.earnedDays)}", style = TabularNumberStyle.copy(color = StatusSuccess, fontWeight = FontWeight.Bold))
                                    Text("Enjoyed: ${PayrollCalculationEngine.fmt(row.entry.leaveEnjoyed)}", style = TabularNumberStyle)
                                    Text("Close: ${PayrollCalculationEngine.fmt(row.closingBalance)}", style = TabularNumberStyle.copy(fontWeight = FontWeight.Bold, color = BharatNavy))
                                }
                                if (row.entry.leaveEnjoyed > 0.0 || row.entry.remarks.isNotBlank()) {
                                    Text(
                                        "Leave Wages: ₹${PayrollCalculationEngine.fmt(row.leaveWagesPayable)}  •  ${row.entry.fromDate}..${row.entry.toDate}  ${row.entry.remarks}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Add Overtime Dialog
    if (showAddOtDialog && state.workspace.employees.isNotEmpty()) {
        var empIdx by remember { mutableIntStateOf(0) }
        var dateIso by remember { mutableStateOf("${state.periodMetrics.periodId}-15") }
        var occasion by remember { mutableStateOf("Shutdown Maintenance / Urgent Dispatch") }
        var hoursStr by remember { mutableStateOf("3.0") }
        var payDate by remember { mutableStateOf("${state.periodMetrics.periodId}-30") }

        AlertDialog(
            onDismissRequest = { showAddOtDialog = false },
            title = { Text(tr("Add Overtime Occasion (Form XXIII)", "ओवरटाइम प्रविष्टि जोड़ें")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(state.workspace.employees.indices.toList()) { i ->
                            val e = state.workspace.employees[i]
                            FilterChip(selected = empIdx == i, onClick = { empIdx = i }, label = { Text(e.employeeCode) })
                        }
                    }
                    OutlinedTextField(value = dateIso, onValueChange = { dateIso = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true)
                    OutlinedTextField(value = occasion, onValueChange = { occasion = it }, label = { Text("Occasion / Reason") }, singleLine = true)
                    OutlinedTextField(value = hoursStr, onValueChange = { hoursStr = it.filter { c -> c.isDigit() || c == '.' } }, label = { Text("OT Duration (Hours)") }, singleLine = true)
                    OutlinedTextField(value = payDate, onValueChange = { payDate = it }, label = { Text("Payment Date") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val emp = state.workspace.employees[empIdx]
                    viewModel.addOvertimeEntry(
                        OvertimeEntry(
                            employeeId = emp.id,
                            dateIso = dateIso,
                            occasion = occasion,
                            durationHours = (hoursStr.toDoubleOrNull() ?: 2.0).coerceIn(0.5, 24.0),
                            paymentDate = payDate
                        )
                    )
                    showAddOtDialog = false
                }) { Text(tr("Save OT", "सहेजें")) }
            },
            dismissButton = { TextButton(onClick = { showAddOtDialog = false }) { Text(tr("Cancel", "रद्द")) } }
        )
    }

    // Add Leave Ledger Entry Dialog
    if (showAddLeaveDialog && state.workspace.employees.isNotEmpty()) {
        val emp = state.workspace.employees.firstOrNull { it.id == selectedEmpId } ?: state.workspace.employees.first()
        var openingStr by remember { mutableStateOf("2.0") }
        var workedStr by remember { mutableStateOf("24") }
        var enjoyedStr by remember { mutableStateOf("1.0") }
        var fromDate by remember { mutableStateOf("${state.periodMetrics.periodId}-18") }
        var toDate by remember { mutableStateOf("${state.periodMetrics.periodId}-18") }
        var remarks by remember { mutableStateOf("Earned leave availed") }

        AlertDialog(
            onDismissRequest = { showAddLeaveDialog = false },
            title = { Text("Form No. 15 Entry — ${emp.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = openingStr, onValueChange = { openingStr = it }, label = { Text("Opening Balance (Days)") }, singleLine = true)
                    OutlinedTextField(value = workedStr, onValueChange = { workedStr = it }, label = { Text("Days Worked in Month") }, singleLine = true)
                    OutlinedTextField(value = enjoyedStr, onValueChange = { enjoyedStr = it }, label = { Text("Leave Enjoyed (Days)") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = fromDate, onValueChange = { fromDate = it }, label = { Text("From") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = toDate, onValueChange = { toDate = it }, label = { Text("To") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = remarks, onValueChange = { remarks = it }, label = { Text("Remarks") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val worked = workedStr.toDoubleOrNull() ?: 0.0
                    viewModel.saveLeaveLedger(
                        LeaveLedgerEntry(
                            employeeId = emp.id,
                            year = state.selectedYear,
                            month = state.selectedMonth,
                            openingBalance = openingStr.toDoubleOrNull() ?: 0.0,
                            daysWorked = worked,
                            leaveEnjoyed = enjoyedStr.toDoubleOrNull() ?: 0.0,
                            fromDate = fromDate,
                            toDate = toDate,
                            wagesEarned = worked * emp.dailyRate,
                            status = "APPROVED",
                            remarks = remarks
                        )
                    )
                    showAddLeaveDialog = false
                }) { Text(tr("Save Ledger", "खाता सहेजें")) }
            },
            dismissButton = { TextButton(onClick = { showAddLeaveDialog = false }) { Text(tr("Cancel", "रद्द")) } }
        )
    }
}
