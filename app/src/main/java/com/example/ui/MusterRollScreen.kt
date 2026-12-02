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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.engine.MusterSummary
import com.example.engine.PayrollCalculationEngine
import com.example.export.PdfPrintEngine
import com.example.i18n.MonthNames
import com.example.i18n.tr
import com.example.model.AppScreen
import com.example.model.AttendanceCodes
import com.example.ui.theme.BharatBlue
import com.example.ui.theme.BharatNavy
import com.example.ui.theme.CalculatedBg
import com.example.ui.theme.EditableBlueBg
import com.example.ui.theme.EditableBlueBorder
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
fun MusterRollScreen(
    state: BharatHrUiSnapshot,
    viewModel: BharatHrViewModel
) {
    BackHandler { viewModel.navigateTo(AppScreen.DASHBOARD) }

    val company = state.activeCompany ?: return
    val days = state.periodMetrics.daysInMonth
    val horizontalScroll = rememberScrollState()

    var selectedCell by remember { mutableStateOf<Triple<String, Int, String>?>(null) } // empId, dayIdx0, currentCode
    var editingMetaEmp by remember { mutableStateOf<MusterSummary?>(null) }
    var showBulkDialog by remember { mutableStateOf(false) }

    val periodLabel = MonthNames.display(state.selectedMonth, state.selectedYear, state.language)

    Column(modifier = Modifier.fillMaxSize()) {
        // Header & Quick Tools Strip
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tr("Muster Roll — FORM XVI", "उपस्थिति रजिस्टर — फॉर्म XVI"),
                            style = MaterialTheme.typography.titleMedium,
                            color = BharatNavy
                        )
                        Text(
                            text = "${company.establishmentName.ifBlank { company.name }} • PO: ${company.poNumber.ifBlank { "—" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = {
                            val spec = PdfPrintEngine.buildMusterRollSpec(company, periodLabel, days, state.musterSummaries)
                            viewModel.openPrintPreview(spec)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = BharatNavy),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("print_muster_roll_button")
                    ) {
                        Icon(Icons.Filled.Print, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr("PDF", "PDF"))
                    }
                }

                // Quick Bulk Fill & Copy Previous Day actions
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(
                        onClick = { showBulkDialog = true },
                        leadingIcon = { Icon(Icons.Filled.FlashOn, null, Modifier.size(16.dp), tint = BharatBlue) },
                        label = { Text(tr("Bulk Fill Day", "बल्क भरें")) },
                        modifier = Modifier.testTag("bulk_fill_chip")
                    )
                    AssistChip(
                        onClick = { viewModel.copyPreviousDayAttendance((days - 1).coerceAtLeast(1)) },
                        leadingIcon = { Icon(Icons.Filled.ContentCopy, null, Modifier.size(16.dp), tint = BharatBlue) },
                        label = { Text(tr("Copy Prev Day", "पिछला दिन कॉपी")) },
                        modifier = Modifier.testTag("copy_prev_day_chip")
                    )
                }

                // Legend: Editable vs Calculated
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    LegendDot(EditableBlueBg, EditableBlueBorder, tr("Tap cell = Editable", "टैप करें = संपादन"))
                    LegendDot(CalculatedBg, Color(0xFF94A3B8), tr("Summary = Formula", "योग = फॉर्मूला"))
                }
            }
        }

        // Excel-like Grid with FROZEN Employee Column on left + Horizontal Scrollable Date & Summary Grid on right
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(BharatNavy)
                .padding(vertical = 8.dp)
        ) {
            Box(modifier = Modifier.width(128.dp).padding(horizontal = 8.dp)) {
                Text(
                    tr("Workman (Frozen)", "कर्मचारी"),
                    color = Color.White,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(modifier = Modifier.horizontalScroll(horizontalScroll)) {
                for (d in 1..days) {
                    val dow = PayrollCalculationEngine.dayOfWeekShort(state.selectedYear, state.selectedMonth, d)
                    Column(
                        modifier = Modifier.width(38.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("$d", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        Text(dow.take(2), color = Color(0xFFBDD8F5), style = MaterialTheme.typography.labelSmall)
                    }
                }
                listOf("P", "W/O", "NH", "LV", "A", "TOT", "OT", "Warn").forEach { col ->
                    Text(
                        text = col,
                        color = Color(0xFFFDE68A),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.width(46.dp)
                    )
                }
            }
        }

        // Employee Rows
        LazyColumn(modifier = Modifier.weight(1f)) {
            items(state.musterSummaries, key = { it.employee.id }) { summary ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Frozen Employee Column
                    Column(
                        modifier = Modifier
                            .width(128.dp)
                            .clickable { editingMetaEmp = summary }
                            .padding(horizontal = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = summary.employee.employeeCode,
                                style = MaterialTheme.typography.labelSmall,
                                color = BharatBlue,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Filled.Edit, null, Modifier.size(11.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            text = summary.employee.name,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (summary.continuousWorkWarning) {
                            Surface(color = StatusErrorBg, shape = RoundedCornerShape(4.dp)) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Filled.Warning, null, Modifier.size(10.dp), tint = StatusError)
                                    Spacer(Modifier.width(2.dp))
                                    Text(">6P (${summary.maxContinuousPresent}d)", style = MaterialTheme.typography.labelSmall, color = StatusError)
                                }
                            }
                        }
                    }

                    // Horizontally Scrollable Daily Attendance Cells + Calculated Summary Columns
                    Row(
                        modifier = Modifier.horizontalScroll(horizontalScroll),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (dIdx in 0 until days) {
                            val code = summary.dailyCodes.getOrElse(dIdx) { "" }
                            val (bg, fg) = attendanceBadgeColors(code)
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 2.dp)
                                    .size(width = 34.dp, height = 34.dp)
                                    .background(bg, RoundedCornerShape(6.dp))
                                    .border(0.8.dp, fg.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                                    .clickable {
                                        selectedCell = Triple(summary.employee.id, dIdx, code)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = code.ifBlank { "·" },
                                    color = fg,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }

                        // Calculated Read-Only Formula Columns
                        SummaryCell("${summary.totalWorkedDays}", StatusSuccess)
                        SummaryCell("${summary.weeklyOffDays}", BharatBlue)
                        SummaryCell("${summary.nhFhEhDays}", Color(0xFF7C3AED))
                        SummaryCell("${summary.leaveDays}", StatusWarning)
                        SummaryCell("${summary.absentDays}", StatusError)
                        SummaryCell("${summary.totalDays}", BharatNavy)
                        SummaryCell(PayrollCalculationEngine.fmt(summary.otHours), BharatNavy)
                        SummaryCell(
                            if (summary.continuousWorkWarning) "ALERT" else "OK",
                            if (summary.continuousWorkWarning) StatusError else StatusSuccess
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }

    // Attendance Code Picker Dialog
    if (selectedCell != null) {
        val (empId, dayIdx, curr) = selectedCell!!
        AlertDialog(
            onDismissRequest = { selectedCell = null },
            title = { Text("${tr("Attendance Code — Day", "उपस्थिति कोड — दिन")} ${dayIdx + 1}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AttendanceCodes.ALL.chunked(4).forEach { rowCodes ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            rowCodes.forEach { code ->
                                FilterChip(
                                    selected = curr == code,
                                    onClick = {
                                        viewModel.updateAttendanceCell(empId, dayIdx, code)
                                        selectedCell = null
                                    },
                                    label = { Text(code) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedCell = null }) { Text(tr("Close", "बंद करें")) }
            }
        )
    }

    // OT Hours & Remarks Edit Dialog
    if (editingMetaEmp != null) {
        val target = editingMetaEmp!!
        var otStr by remember { mutableStateOf(target.otHours.toString()) }
        var remarks by remember { mutableStateOf(target.remarks) }
        AlertDialog(
            onDismissRequest = { editingMetaEmp = null },
            title = { Text("${target.employee.employeeCode} — ${target.employee.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = otStr, onValueChange = { otStr = it }, label = { Text("Total OT Hours") }, singleLine = true)
                    OutlinedTextField(value = remarks, onValueChange = { remarks = it.take(250) }, label = { Text("Muster Roll Remarks") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateAttendanceMeta(target.employee.id, otStr.toDoubleOrNull() ?: 0.0, remarks.trim())
                    editingMetaEmp = null
                }) { Text(tr("Save", "सहेजें")) }
            },
            dismissButton = {
                TextButton(onClick = { editingMetaEmp = null }) { Text(tr("Cancel", "रद्द करें")) }
            }
        )
    }

    // Bulk Fill Day Dialog
    if (showBulkDialog) {
        var dayNum by remember { mutableIntStateOf(1) }
        var bulkCode by remember { mutableStateOf(AttendanceCodes.PRESENT) }
        AlertDialog(
            onDismissRequest = { showBulkDialog = false },
            title = { Text(tr("Bulk Fill Attendance Day", "सभी कर्मचारियों हेतु दिन भरें")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dayNum.toString(),
                        onValueChange = { dayNum = (it.toIntOrNull() ?: 1).coerceIn(1, days) },
                        label = { Text("Day of Month (1..$days)") },
                        singleLine = true
                    )
                    AttendanceCodes.ALL.chunked(4).forEach { rowCodes ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            rowCodes.forEach { code ->
                                FilterChip(selected = bulkCode == code, onClick = { bulkCode = code }, label = { Text(code) })
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.bulkFillAttendanceDay(dayNum - 1, bulkCode)
                    showBulkDialog = false
                }) { Text(tr("Apply to All", "सभी पर लागू करें")) }
            },
            dismissButton = {
                TextButton(onClick = { showBulkDialog = false }) { Text(tr("Cancel", "रद्द करें")) }
            }
        )
    }
}

@Composable
private fun SummaryCell(value: String, tint: Color) {
    Box(
        modifier = Modifier
            .padding(horizontal = 2.dp)
            .size(width = 42.dp, height = 34.dp)
            .background(CalculatedBg, RoundedCornerShape(6.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(value, style = TabularNumberStyle.copy(color = tint), maxLines = 1)
    }
}

@Composable
private fun LegendDot(bg: Color, border: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(12.dp)
                .background(bg, RoundedCornerShape(3.dp))
                .border(1.dp, border, RoundedCornerShape(3.dp))
        )
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun attendanceBadgeColors(code: String): Pair<Color, Color> = when (code) {
    AttendanceCodes.PRESENT -> StatusSuccessBg to StatusSuccess
    AttendanceCodes.WEEKLY_OFF -> EditableBlueBg to BharatBlue
    AttendanceCodes.NH, AttendanceCodes.FH, AttendanceCodes.EH -> Color(0xFFEDE9FE) to Color(0xFF6D28D9)
    AttendanceCodes.CL, AttendanceCodes.SL, AttendanceCodes.PL, AttendanceCodes.EL, AttendanceCodes.CO -> StatusWarningBg to StatusWarning
    AttendanceCodes.ABSENT -> StatusErrorBg to StatusError
    else -> CalculatedBg to Color(0xFF64748B)
}
