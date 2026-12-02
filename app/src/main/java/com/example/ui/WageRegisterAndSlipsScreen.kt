package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.PayrollCalculationEngine
import com.example.engine.WageRowCalculation
import com.example.export.PdfPrintEngine
import com.example.i18n.MonthNames
import com.example.i18n.tr
import com.example.model.AppScreen
import com.example.model.WageOverride
import com.example.ui.theme.BharatBlue
import com.example.ui.theme.BharatNavy
import com.example.ui.theme.CalculatedBg
import com.example.ui.theme.EditableAmberBg
import com.example.ui.theme.EditableAmberBorder
import com.example.ui.theme.EditableBlueBg
import com.example.ui.theme.EditableBlueBorder
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.TabularNumberStyle
import com.example.viewmodel.BharatHrUiSnapshot
import com.example.viewmodel.BharatHrViewModel

@Composable
fun WageRegisterAndSlipsScreen(
    state: BharatHrUiSnapshot,
    viewModel: BharatHrViewModel
) {
    BackHandler { viewModel.navigateTo(AppScreen.DASHBOARD) }

    val company = state.activeCompany ?: return
    val periodLabel = MonthNames.display(state.selectedMonth, state.selectedYear, state.language)
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = FORM XVII Wage Register, 1 = Dynamic FORM XIX Wage Slips
    var editingWageRow by remember { mutableStateOf<WageRowCalculation?>(null) }
    var auditRow by remember { mutableStateOf<WageRowCalculation?>(null) }
    val horizontalScroll = rememberScrollState()

    val slipByEmp = remember(state.workspace.slipDetails) {
        state.workspace.slipDetails.associateBy { it.employeeId.ifBlank { it.id } }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(tr("Wage Register (XVII)", "वेतन रजिस्टर (XVII)")) },
                modifier = Modifier.testTag("tab_wage_register")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text(tr("Wage Slips (FORM XIX)", "वेतन पर्ची (फॉर्म XIX)")) },
                modifier = Modifier.testTag("tab_wage_slips")
            )
        }

        if (selectedTab == 0) {
            // Action Bar
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(tr("FORM XVII — Gross to Net Register", "फॉर्म XVII — वेतन रजिस्टर"), style = MaterialTheme.typography.titleSmall, color = BharatNavy)
                            Text(
                                tr("Blue/Amber = Editable Inputs • Grey = Formula-Locked", "नीला/एम्बर = संपादन योग्य • ग्रे = फॉर्मूला लॉक"),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledTonalButton(
                                onClick = { viewModel.approveAllPayrollForMonth() },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("approve_payroll_button")
                            ) {
                                Icon(Icons.Filled.CheckCircle, null, Modifier.size(16.dp), tint = StatusSuccess)
                                Spacer(Modifier.width(4.dp))
                                Text(tr("Approve", "स्वीकृत"))
                            }
                            Button(
                                onClick = {
                                    val spec = PdfPrintEngine.buildWageRegisterSpec(company, periodLabel, state.wageCalculations)
                                    viewModel.openPrintPreview(spec)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = BharatNavy),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("print_wage_register_button")
                            ) {
                                Icon(Icons.Filled.Print, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("PDF")
                            }
                        }
                    }
                }
            }

            // Excel Table Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BharatNavy)
                    .padding(vertical = 8.dp)
            ) {
                Box(Modifier.width(126.dp).padding(horizontal = 8.dp)) {
                    Text(tr("Workman", "कर्मचारी"), color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
                Row(modifier = Modifier.horizontalScroll(horizontalScroll)) {
                    listOf(
                        "Rate", "Days", "NH", "OT(h)", "Basic", "Arrear*", "VDA*", "HRA*", "Spl*",
                        "NH Wg", "OT Amt", "Gross", "PF", "ESI", "PTax", "LWF*", "OthDed*", "TotDed", "Net Pay", "Audit"
                    ).forEach { col ->
                        val isInput = col.endsWith("*")
                        Text(
                            text = col,
                            color = if (isInput) Color(0xFFFDE68A) else Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(68.dp).padding(horizontal = 4.dp)
                        )
                    }
                }
            }

            LazyColumn(modifier = Modifier.weight(1f)) {
                items(state.wageCalculations, key = { it.employee.id }) { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .width(126.dp)
                                .clickable { editingWageRow = row }
                                .padding(horizontal = 8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(row.employee.employeeCode, style = MaterialTheme.typography.labelSmall, color = BharatBlue, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.Filled.Edit, null, Modifier.size(11.dp), tint = BharatBlue)
                            }
                            Text(row.employee.name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(row.employee.skillCategory, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }

                        Row(
                            modifier = Modifier.horizontalScroll(horizontalScroll),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            WageFormulaCell("₹${PayrollCalculationEngine.fmtInt(row.dailyRate)}")
                            WageFormulaCell("${row.totalDaysWorked}")
                            WageFormulaCell("${row.nhFhDaysWorked}")
                            WageFormulaCell(PayrollCalculationEngine.fmt(row.otHours))
                            WageFormulaCell("₹${PayrollCalculationEngine.fmtInt(row.basic)}", bold = true)
                            WageInputCell("₹${PayrollCalculationEngine.fmtInt(row.basicArrear)}", onClick = { editingWageRow = row })
                            WageInputCell("₹${PayrollCalculationEngine.fmtInt(row.vda)}", onClick = { editingWageRow = row })
                            WageInputCell("₹${PayrollCalculationEngine.fmtInt(row.hra)}", onClick = { editingWageRow = row })
                            WageInputCell("₹${PayrollCalculationEngine.fmtInt(row.specialAllowance)}", onClick = { editingWageRow = row })
                            WageFormulaCell("₹${PayrollCalculationEngine.fmtInt(row.nhFhWage)}")
                            WageFormulaCell("₹${PayrollCalculationEngine.fmtInt(row.otAmount)}")
                            WageFormulaCell("₹${PayrollCalculationEngine.fmtInt(row.gross)}", bold = true, tint = BharatNavy)
                            WageFormulaCell("₹${PayrollCalculationEngine.fmtInt(row.pf)}")
                            WageFormulaCell("₹${PayrollCalculationEngine.fmtInt(row.esi)}")
                            WageFormulaCell("₹${PayrollCalculationEngine.fmtInt(row.ptax)}")
                            WageInputCell("₹${PayrollCalculationEngine.fmtInt(row.lwf)}", amber = true, onClick = { editingWageRow = row })
                            WageInputCell("₹${PayrollCalculationEngine.fmtInt(row.otherDeduction)}", amber = true, onClick = { editingWageRow = row })
                            WageFormulaCell("₹${PayrollCalculationEngine.fmtInt(row.totalDeduction)}", bold = true)
                            WageFormulaCell("₹${PayrollCalculationEngine.fmtInt(row.netPayment)}", bold = true, tint = StatusSuccess)
                            Box(modifier = Modifier.width(68.dp), contentAlignment = Alignment.Center) {
                                IconButton(
                                    onClick = { auditRow = row },
                                    modifier = Modifier.testTag("formula_audit_${row.employee.employeeCode}")
                                ) {
                                    Icon(Icons.Filled.Calculate, contentDescription = "Formula Audit", tint = BharatBlue, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }

                // Totals Row
                item {
                    val calcs = state.wageCalculations
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFE6F0FC))
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.width(126.dp).padding(horizontal = 8.dp)) {
                            Text("TOTAL (${calcs.size})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = BharatNavy)
                        }
                        Row(modifier = Modifier.horizontalScroll(horizontalScroll)) {
                            WageTotalCell("—")
                            WageTotalCell("${calcs.sumOf { it.totalDaysWorked }}")
                            WageTotalCell("${calcs.sumOf { it.nhFhDaysWorked }}")
                            WageTotalCell(PayrollCalculationEngine.fmt(calcs.sumOf { it.otHours }))
                            WageTotalCell("₹${PayrollCalculationEngine.fmtInt(calcs.sumOf { it.basic })}")
                            WageTotalCell("₹${PayrollCalculationEngine.fmtInt(calcs.sumOf { it.basicArrear })}")
                            WageTotalCell("₹${PayrollCalculationEngine.fmtInt(calcs.sumOf { it.vda })}")
                            WageTotalCell("₹${PayrollCalculationEngine.fmtInt(calcs.sumOf { it.hra })}")
                            WageTotalCell("₹${PayrollCalculationEngine.fmtInt(calcs.sumOf { it.specialAllowance })}")
                            WageTotalCell("₹${PayrollCalculationEngine.fmtInt(calcs.sumOf { it.nhFhWage })}")
                            WageTotalCell("₹${PayrollCalculationEngine.fmtInt(calcs.sumOf { it.otAmount })}")
                            WageTotalCell("₹${PayrollCalculationEngine.fmtInt(calcs.sumOf { it.gross })}")
                            WageTotalCell("₹${PayrollCalculationEngine.fmtInt(calcs.sumOf { it.pf })}")
                            WageTotalCell("₹${PayrollCalculationEngine.fmtInt(calcs.sumOf { it.esi })}")
                            WageTotalCell("₹${PayrollCalculationEngine.fmtInt(calcs.sumOf { it.ptax })}")
                            WageTotalCell("₹${PayrollCalculationEngine.fmtInt(calcs.sumOf { it.lwf })}")
                            WageTotalCell("₹${PayrollCalculationEngine.fmtInt(calcs.sumOf { it.otherDeduction })}")
                            WageTotalCell("₹${PayrollCalculationEngine.fmtInt(calcs.sumOf { it.totalDeduction })}")
                            WageTotalCell("₹${PayrollCalculationEngine.fmtInt(calcs.sumOf { it.netPayment })}")
                            WageTotalCell("")
                        }
                    }
                }
            }
        } else {
            // Dynamic FORM XIX Individual Wage Slips (Replaces all 9 static workbook employee slip sheets dynamically for ANY employee!)
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = EditableBlueBg),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.ReceiptLong, null, tint = BharatNavy)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = tr(
                                    "Dynamic FORM XIX Wage Slips: Generated live for every employee in ${company.name} for $periodLabel.",
                                    "डायनामिक फॉर्म XIX वेतन पर्ची: कंपनी के हर कर्मचारी हेतु $periodLabel के लिए लाइव जनरेट की गई।"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = BharatNavy
                            )
                        }
                    }
                }

                items(state.wageCalculations, key = { it.employee.id }) { wage ->
                    val slip = slipByEmp[wage.employee.id]
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("${wage.employee.employeeCode} • ${wage.employee.name}", style = MaterialTheme.typography.titleMedium, color = BharatNavy)
                                    Text("${wage.employee.designation} • ${wage.employee.skillCategory}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Surface(color = StatusSuccessBg, shape = RoundedCornerShape(8.dp)) {
                                    Text(
                                        text = "₹${PayrollCalculationEngine.fmt(wage.netPayment)}",
                                        style = TabularNumberStyle.copy(fontWeight = FontWeight.Bold),
                                        color = StatusSuccess,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            HorizontalDivider()
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Days: ${wage.totalDaysWorked} | NH/FH: ${wage.nhFhDaysWorked} | OT: ${wage.otHours}h", style = MaterialTheme.typography.bodySmall)
                                Text("UAN: ${PayrollCalculationEngine.maskSensitive(slip?.uan.orEmpty())}", style = MaterialTheme.typography.labelSmall)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Gross: ₹${PayrollCalculationEngine.fmt(wage.gross)}", style = TabularNumberStyle)
                                Text("PF: ₹${PayrollCalculationEngine.fmtInt(wage.pf)} • ESI: ₹${PayrollCalculationEngine.fmtInt(wage.esi)} • PTax: ₹${PayrollCalculationEngine.fmtInt(wage.ptax)}", style = MaterialTheme.typography.labelSmall)
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        val spec = PdfPrintEngine.buildWageSlipSpec(company, periodLabel, wage, slip, revealSensitive = false)
                                        viewModel.openPrintPreview(spec)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = BharatNavy),
                                    modifier = Modifier.weight(1f).testTag("print_slip_${wage.employee.employeeCode}")
                                ) {
                                    Icon(Icons.Filled.Print, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(tr("FORM XIX PDF", "फॉर्म XIX PDF"))
                                }
                                FilledTonalButton(onClick = { auditRow = wage }) {
                                    Icon(Icons.Filled.Calculate, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(tr("Audit", "ऑडिट"))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Editable Wage Inputs Modal (Blue/Amber input fields only; formulas locked!)
    if (editingWageRow != null) {
        val row = editingWageRow!!
        val existing = state.workspace.wageOverrides.firstOrNull {
            it.periodId == state.periodMetrics.periodId && it.employeeId == row.employee.id
        } ?: WageOverride(periodId = state.periodMetrics.periodId, employeeId = row.employee.id)

        var basicArrear by remember { mutableStateOf(existing.basicArrear.toString()) }
        var vda by remember { mutableStateOf(existing.vda.toString()) }
        var hra by remember { mutableStateOf(existing.hra.toString()) }
        var special by remember { mutableStateOf(existing.specialAllowance.toString()) }
        var otherAllow by remember { mutableStateOf(existing.otherAllowance.toString()) }
        var lastArrears by remember { mutableStateOf(existing.lastMonthArrears.toString()) }
        var lwf by remember { mutableStateOf(existing.lwf.toString()) }
        var otherDed by remember { mutableStateOf(existing.otherDeduction.toString()) }

        AlertDialog(
            onDismissRequest = { editingWageRow = null },
            title = { Text("${tr("Edit Wage Inputs", "वेतन इनपुट संपादित करें")} — ${row.employee.employeeCode}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        tr("Calculated fields (Basic, NH/FH, OT, Gross, PF, ESI, PTax, Net) recalculate automatically.", "गणित फ़ील्ड स्वतः पुनः गणना होंगे।"),
                        style = MaterialTheme.typography.bodySmall,
                        color = BharatBlue
                    )
                    OutlinedTextField(value = basicArrear, onValueChange = { basicArrear = it }, label = { Text("Basic Arrear (₹)") }, singleLine = true)
                    OutlinedTextField(value = vda, onValueChange = { vda = it }, label = { Text("VDA (₹)") }, singleLine = true)
                    OutlinedTextField(value = hra, onValueChange = { hra = it }, label = { Text("HRA (₹)") }, singleLine = true)
                    OutlinedTextField(value = special, onValueChange = { special = it }, label = { Text("Special Allowance (₹)") }, singleLine = true)
                    OutlinedTextField(value = otherAllow, onValueChange = { otherAllow = it }, label = { Text("Other Allowance (₹)") }, singleLine = true)
                    OutlinedTextField(value = lastArrears, onValueChange = { lastArrears = it }, label = { Text("Last Month Arrears (₹)") }, singleLine = true)
                    OutlinedTextField(value = lwf, onValueChange = { lwf = it }, label = { Text("LWF Deduction (₹)") }, singleLine = true)
                    OutlinedTextField(value = otherDed, onValueChange = { otherDed = it }, label = { Text("Other Deduction (₹)") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.saveWageOverride(
                        existing.copy(
                            basicArrear = basicArrear.toDoubleOrNull() ?: 0.0,
                            vda = vda.toDoubleOrNull() ?: 0.0,
                            hra = hra.toDoubleOrNull() ?: 0.0,
                            specialAllowance = special.toDoubleOrNull() ?: 0.0,
                            otherAllowance = otherAllow.toDoubleOrNull() ?: 0.0,
                            lastMonthArrears = lastArrears.toDoubleOrNull() ?: 0.0,
                            lwf = lwf.toDoubleOrNull() ?: 0.0,
                            otherDeduction = otherDed.toDoubleOrNull() ?: 0.0
                        )
                    )
                    editingWageRow = null
                }) { Text(tr("Recalculate & Save", "सहेजें")) }
            },
            dismissButton = {
                TextButton(onClick = { editingWageRow = null }) { Text(tr("Cancel", "रद्द करें")) }
            }
        )
    }

    // Formula Audit Breakdown Modal
    if (auditRow != null) {
        val row = auditRow!!
        AlertDialog(
            onDismissRequest = { auditRow = null },
            title = { Text("${tr("Formula Audit Breakdown", "फॉर्मूला ऑडिट विवरण")} — ${row.employee.employeeCode}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    row.auditSteps.forEach { (step, expr) ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(10.dp)) {
                                Text(step, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = BharatNavy)
                                Text(expr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { auditRow = null }) { Text(tr("Close", "बंद करें")) }
            }
        )
    }
}

@Composable
private fun WageFormulaCell(text: String, bold: Boolean = false, tint: Color = Color(0xFF0F172A)) {
    Box(
        modifier = Modifier
            .padding(horizontal = 2.dp)
            .width(64.dp)
            .height(34.dp)
            .background(CalculatedBg, RoundedCornerShape(6.dp))
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.CenterEnd
    ) {
        Text(
            text = text,
            style = TabularNumberStyle.copy(
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
                color = tint
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun WageInputCell(text: String, amber: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .padding(horizontal = 2.dp)
            .width(64.dp)
            .height(34.dp)
            .background(if (amber) EditableAmberBg else EditableBlueBg, RoundedCornerShape(6.dp))
            .border(1.dp, if (amber) EditableAmberBorder else EditableBlueBorder, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.CenterEnd
    ) {
        Text(
            text = text,
            style = TabularNumberStyle.copy(color = if (amber) Color(0xFF92400E) else BharatNavy),
            maxLines = 1
        )
    }
}

@Composable
private fun WageTotalCell(text: String) {
    Box(
        modifier = Modifier.padding(horizontal = 2.dp).width(64.dp),
        contentAlignment = Alignment.CenterEnd
    ) {
        Text(text, style = TabularNumberStyle.copy(fontWeight = FontWeight.Bold, color = BharatNavy), maxLines = 1)
    }
}
