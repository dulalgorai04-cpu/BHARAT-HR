package com.example.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.unit.dp
import com.example.i18n.MonthNames
import com.example.i18n.tr
import com.example.model.AppScreen
import com.example.model.HolidayEntry
import com.example.ui.theme.BharatBlue
import com.example.ui.theme.BharatNavy
import com.example.ui.theme.EditableBlueBg
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.TabularNumberStyle
import com.example.viewmodel.BharatHrUiSnapshot
import com.example.viewmodel.BharatHrViewModel

@Composable
fun ControlAndHolidaysScreen(
    state: BharatHrUiSnapshot,
    viewModel: BharatHrViewModel
) {
    BackHandler { viewModel.navigateTo(AppScreen.DASHBOARD) }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddHolidayDialog by remember { mutableStateOf(false) }
    var oneOffDate by remember { mutableStateOf("${state.periodMetrics.periodId}-20") }
    var oneOffName by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(tr("Control Sheet (22×9)", "कंट्रोल शीट")) },
                modifier = Modifier.testTag("tab_control_sheet")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text(tr("Holiday List (${state.workspace.holidays.size})", "अवकाश सूची")) },
                modifier = Modifier.testTag("tab_holiday_list")
            )
        }

        if (selectedTab == 0) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = tr("Global Payroll Period Selector", "वैश्विक वेतन माह चयनकर्ता"),
                                style = MaterialTheme.typography.titleMedium,
                                color = BharatNavy
                            )
                            Text(
                                text = tr(
                                    "Changing the Control Month automatically snapshots current live totals to Form XXIV Calc and refreshes Muster Roll, Wage Register, Wage Slips, and Overtime.",
                                    "माह बदलने पर सभी रजिस्टर व वेतन पर्ची स्वतः अपडेट हो जाती हैं और फॉर्म XXIV स्नैपशॉट सुरक्षित रहता है।"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            // Year selector pills
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(2025, 2026, 2027).forEach { y ->
                                    FilterChip(
                                        selected = state.selectedYear == y,
                                        onClick = { viewModel.changeControlPeriod(y, state.selectedMonth) },
                                        label = { Text("$y") },
                                        modifier = Modifier.testTag("year_chip_$y")
                                    )
                                }
                            }

                            // Month selector chips
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items((1..12).toList()) { m ->
                                    FilterChip(
                                        selected = state.selectedMonth == m,
                                        onClick = { viewModel.changeControlPeriod(state.selectedYear, m) },
                                        label = { Text(MonthNames.shortEn(m)) },
                                        modifier = Modifier.testTag("month_chip_$m")
                                    )
                                }
                            }
                        }
                    }
                }

                // Auto-derived Control Sheet outputs (read-only formula cells)
                item {
                    val m = state.periodMetrics
                    val locked = state.activeControlPeriod?.locked == true
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(tr("Auto-Derived Control Outputs", "स्वतः गणना आउटपुट"), style = MaterialTheme.typography.titleSmall, color = BharatNavy)
                                Surface(
                                    color = if (locked) StatusWarningBg else StatusSuccessBg,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = if (locked) tr("LOCKED", "लॉक") else tr("OPEN", "खुला"),
                                        color = if (locked) StatusWarning else StatusSuccess,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            ControlFormulaRow(tr("Selected Period", "चयनित अवधि"), MonthNames.display(m.month, m.year, state.language))
                            ControlFormulaRow(tr("Month Start Date", "प्रारंभ तिथि"), m.startDateIso)
                            ControlFormulaRow(tr("Month End Date", "अंतिम तिथि"), m.endDateIso)
                            ControlFormulaRow(tr("Total Days in Month", "माह में कुल दिन"), "${m.daysInMonth} days")
                            ControlFormulaRow(tr("NH / FH Holiday Count", "NH / FH अवकाश संख्या"), "${m.nhFhHolidayCount}")

                            Spacer(Modifier.height(6.dp))
                            Button(
                                onClick = { viewModel.togglePeriodLock() },
                                colors = ButtonDefaults.buttonColors(containerColor = if (locked) StatusSuccess else BharatNavy),
                                modifier = Modifier.fillMaxWidth().testTag("toggle_period_lock_button")
                            ) {
                                Icon(if (locked) Icons.Filled.LockOpen else Icons.Filled.Lock, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (locked) tr("Unlock Payroll Period", "अवधि अनलॉक करें") else tr("Lock Payroll Period", "वेतन अवधि लॉक करें"))
                            }
                        }
                    }
                }

                // Extra One-Off NH/FH Date entry
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = EditableBlueBg)
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(tr("Extra One-Off NH/FH Holiday", "अतिरिक्त एक-बारगी NH/FH अवकाश"), style = MaterialTheme.typography.titleSmall, color = BharatNavy)
                            OutlinedTextField(
                                value = oneOffDate,
                                onValueChange = { oneOffDate = it.take(10) },
                                label = { Text("Date (YYYY-MM-DD)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = oneOffName,
                                onValueChange = { oneOffName = it.take(100) },
                                label = { Text(tr("Holiday Name", "अवकाश का नाम")) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    if (oneOffDate.length == 10 && oneOffName.isNotBlank()) {
                                        viewModel.addOneOffHoliday(oneOffDate, oneOffName.trim())
                                        oneOffName = ""
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = BharatBlue),
                                modifier = Modifier.fillMaxWidth().testTag("add_oneoff_holiday_button")
                            ) {
                                Icon(Icons.Filled.Add, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(tr("Add One-Off NH/FH Date", "अतिरिक्त अवकाश जोड़ें"))
                            }
                        }
                    }
                }
            }
        } else {
            // Holiday List Tab (100x6 Jharkhand NH/FH calendar)
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tr("Jharkhand NH/FH Calendar", "झारखंड NH/FH अवकाश कैलेंडर"),
                            style = MaterialTheme.typography.titleMedium,
                            color = BharatNavy
                        )
                        Button(
                            onClick = { showAddHolidayDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = BharatBlue),
                            modifier = Modifier.testTag("add_holiday_button")
                        ) {
                            Icon(Icons.Filled.Add, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(tr("Add", "जोड़ें"))
                        }
                    }
                }

                items(state.workspace.holidays, key = { it.id }) { holiday ->
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(holiday.dateIso, style = TabularNumberStyle, color = BharatNavy)
                                    Spacer(Modifier.width(8.dp))
                                    Text(holiday.dayName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (holiday.oneOff) {
                                        Spacer(Modifier.width(6.dp))
                                        Surface(color = StatusWarningBg, shape = RoundedCornerShape(4.dp)) {
                                            Text("1-OFF", style = MaterialTheme.typography.labelSmall, color = StatusWarning, modifier = Modifier.padding(horizontal = 4.dp))
                                        }
                                    }
                                }
                                Text(holiday.holidayName, style = MaterialTheme.typography.titleSmall)
                                Text(holiday.basis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("NH/FH", style = MaterialTheme.typography.labelSmall)
                                    Checkbox(
                                        checked = holiday.countAsNhFh,
                                        onCheckedChange = { checked ->
                                            viewModel.saveHoliday(holiday.copy(countAsNhFh = checked))
                                        }
                                    )
                                }
                                IconButton(onClick = { viewModel.deleteHoliday(holiday.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete Holiday", tint = StatusError)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddHolidayDialog) {
        var date by remember { mutableStateOf("${state.periodMetrics.periodId}-25") }
        var name by remember { mutableStateOf("") }
        var basis by remember { mutableStateOf("Jharkhand Gazetted (FH)") }
        var countNh by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { showAddHolidayDialog = false },
            title = { Text(tr("Add Holiday Entry", "अवकाश प्रविष्टि जोड़ें")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = date, onValueChange = { date = it.take(10) }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true)
                    OutlinedTextField(value = name, onValueChange = { name = it.take(120) }, label = { Text("Holiday Name") }, singleLine = true)
                    OutlinedTextField(value = basis, onValueChange = { basis = it.take(60) }, label = { Text("Basis (NH/FH/Gazetted)") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = countNh, onCheckedChange = { countNh = it })
                        Text(tr("Count as NH/FH (Y/N)", "NH/FH के रूप में गिनें (Y/N)"))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (date.length == 10 && name.isNotBlank()) {
                        viewModel.saveHoliday(HolidayEntry(dateIso = date, holidayName = name.trim(), basis = basis.trim(), countAsNhFh = countNh))
                        showAddHolidayDialog = false
                    }
                }) { Text(tr("Save", "सहेजें")) }
            },
            dismissButton = {
                TextButton(onClick = { showAddHolidayDialog = false }) { Text(tr("Cancel", "रद्द करें")) }
            }
        )
    }
}

@Composable
private fun ControlFormulaRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = TabularNumberStyle.copy(fontWeight = FontWeight.Bold), color = BharatNavy)
    }
}
