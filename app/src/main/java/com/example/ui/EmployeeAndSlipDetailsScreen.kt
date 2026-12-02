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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.example.engine.PayrollCalculationEngine
import com.example.i18n.tr
import com.example.model.AppScreen
import com.example.model.Employee
import com.example.model.SlipDetails
import com.example.ui.theme.BharatBlue
import com.example.ui.theme.BharatNavy
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.TabularNumberStyle
import com.example.viewmodel.BharatHrUiSnapshot
import com.example.viewmodel.BharatHrViewModel

@Composable
fun EmployeeAndSlipDetailsScreen(
    state: BharatHrUiSnapshot,
    viewModel: BharatHrViewModel
) {
    BackHandler { viewModel.navigateTo(AppScreen.DASHBOARD) }

    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var editingEmployee by remember { mutableStateOf<Employee?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var revealedEmpIds by remember { mutableStateOf(setOf<String>()) }

    val slipByEmpId = remember(state.workspace.slipDetails) {
        state.workspace.slipDetails.associateBy { it.employeeId.ifBlank { it.id } }
    }

    val filteredEmployees = remember(state.workspace.employees, searchQuery) {
        if (searchQuery.isBlank()) state.workspace.employees
        else state.workspace.employees.filter {
            it.name.contains(searchQuery, true) ||
                it.employeeCode.contains(searchQuery, true) ||
                it.skillCategory.contains(searchQuery, true) ||
                it.department.contains(searchQuery, true)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(tr("Employee Master (${state.workspace.employees.size})", "कर्मचारी मास्टर")) },
                modifier = Modifier.testTag("tab_employee_master")
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text(tr("Slip Details (Restricted)", "स्लिप विवरण (प्रतिबंधित)")) },
                modifier = Modifier.testTag("tab_slip_details")
            )
        }

        if (selectedTab == 0) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(tr("Search code, name, skill…", "कोड, नाम या कौशल खोजें…")) },
                            leadingIcon = { Icon(Icons.Filled.Search, null) },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("employee_search_input")
                        )
                        Button(
                            onClick = { showAddDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = BharatNavy),
                            modifier = Modifier.height(52.dp).testTag("add_employee_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Add Employee")
                        }
                    }
                }

                items(filteredEmployees, key = { it.id }) { emp ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(emp.employeeCode, style = TabularNumberStyle, color = BharatBlue)
                                        Spacer(Modifier.width(8.dp))
                                        Surface(
                                            color = if (emp.active) StatusSuccessBg else StatusWarningBg,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = if (emp.active) tr("Active", "सक्रिय") else tr("Inactive", "निष्क्रिय"),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (emp.active) StatusSuccess else StatusWarning,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(emp.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${emp.designation} • ${emp.department} • ${emp.gender}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { editingEmployee = emp },
                                    modifier = Modifier.testTag("edit_emp_${emp.employeeCode}")
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit Employee", tint = BharatNavy)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${emp.skillCategory} (${emp.grade})", style = MaterialTheme.typography.labelMedium, color = BharatNavy)
                                Text(
                                    text = "₹${PayrollCalculationEngine.fmt(emp.dailyRate)}/day",
                                    style = TabularNumberStyle.copy(fontWeight = FontWeight.Bold),
                                    color = StatusSuccess
                                )
                                Text("DOJ: ${emp.joiningDate}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        } else {
            // Slip Details Sheet (Restricted Sensitive PII: UAN, ESIC, Bank Account)
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = StatusWarningBg),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Lock, null, tint = StatusWarning)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = tr(
                                    "Slip Details (Restricted Sheet 14): UAN, ESIC, and Bank Accounts are masked by default. Unmasking is recorded in the Audit Log.",
                                    "स्लिप विवरण (प्रतिबंधित शीट 14): UAN, ESIC और बैंक खाते डिफ़ॉल्ट रूप से मास्क्ड हैं। देखने पर ऑडिट लॉग दर्ज होता है।"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF78350F)
                            )
                        }
                    }
                }

                items(state.workspace.employees, key = { it.id }) { emp ->
                    val slip = slipByEmpId[emp.id]
                    val revealed = emp.id in revealedEmpIds
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("${emp.employeeCode} — ${emp.name}", style = MaterialTheme.typography.titleSmall, color = BharatNavy)
                                    Text("S/o / W/o: ${emp.fatherHusbandName.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
                                }
                                IconButton(
                                    onClick = {
                                        if (!revealed) {
                                            revealedEmpIds = revealedEmpIds + emp.id
                                            viewModel.logSensitiveReveal(emp.employeeCode)
                                        } else {
                                            revealedEmpIds = revealedEmpIds - emp.id
                                        }
                                    },
                                    modifier = Modifier.testTag("reveal_pii_${emp.employeeCode}")
                                ) {
                                    Icon(
                                        imageVector = if (revealed) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = "Toggle Sensitive Values",
                                        tint = BharatBlue
                                    )
                                }
                            }
                            val uanTxt = if (revealed) slip?.uan.orEmpty().ifBlank { "—" } else PayrollCalculationEngine.maskSensitive(slip?.uan.orEmpty())
                            val esicTxt = if (revealed) slip?.esicNo.orEmpty().ifBlank { "—" } else PayrollCalculationEngine.maskSensitive(slip?.esicNo.orEmpty())
                            val bankTxt = if (revealed) slip?.bankAccount.orEmpty().ifBlank { "—" } else PayrollCalculationEngine.maskSensitive(slip?.bankAccount.orEmpty())
                            Text("UAN: $uanTxt   |   ESIC: $esicTxt", style = TabularNumberStyle)
                            Text("Bank A/C: $bankTxt   |   IFSC: ${slip?.ifsc.orEmpty().ifBlank { "—" }}", style = TabularNumberStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog || editingEmployee != null) {
        val base = editingEmployee ?: Employee(employeeCode = "EMP-${101 + state.workspace.employees.size}")
        val baseSlip = editingEmployee?.let { slipByEmpId[it.id] } ?: SlipDetails()
        EmployeeEditorDialog(
            employee = base,
            slipDetails = baseSlip,
            skilledRates = state.activeRateRevision.parsedSkilledRates().map { it.category to it.activeRate },
            onDismiss = {
                showAddDialog = false
                editingEmployee = null
            },
            onSave = { emp, slip ->
                viewModel.saveEmployee(emp, slip)
                showAddDialog = false
                editingEmployee = null
            }
        )
    }
}

@Composable
private fun EmployeeEditorDialog(
    employee: Employee,
    slipDetails: SlipDetails,
    skilledRates: List<Pair<String, Double>>,
    onDismiss: () -> Unit,
    onSave: (Employee, SlipDetails) -> Unit
) {
    var code by remember { mutableStateOf(employee.employeeCode) }
    var name by remember { mutableStateOf(employee.name) }
    var fatherName by remember { mutableStateOf(employee.fatherHusbandName) }
    var gender by remember { mutableStateOf(employee.gender) }
    var designation by remember { mutableStateOf(employee.designation) }
    var department by remember { mutableStateOf(employee.department) }
    var skillCategory by remember { mutableStateOf(employee.skillCategory) }
    var dailyRate by remember { mutableStateOf(employee.dailyRate.toString()) }
    var doj by remember { mutableStateOf(employee.joiningDate) }
    var address by remember { mutableStateOf(employee.residentialAddress) }
    var uan by remember { mutableStateOf(slipDetails.uan) }
    var esic by remember { mutableStateOf(slipDetails.esicNo) }
    var bankAcc by remember { mutableStateOf(slipDetails.bankAccount) }
    var ifsc by remember { mutableStateOf(slipDetails.ifsc) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (employee.id.isBlank()) tr("Add Employee", "नया कर्मचारी जोड़ें") else tr("Edit Employee", "कर्मचारी संपादित करें")) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = code, onValueChange = { code = it.uppercase().take(30) }, label = { Text("Employee Code *") }, singleLine = true)
                OutlinedTextField(value = name, onValueChange = { name = it.take(100) }, label = { Text("Workman Full Name *") }, singleLine = true)
                OutlinedTextField(value = fatherName, onValueChange = { fatherName = it.take(100) }, label = { Text("Father / Husband Name") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Male", "Female", "Other").forEach { g ->
                        FilterChip(selected = gender == g, onClick = { gender = g }, label = { Text(g) })
                    }
                }
                OutlinedTextField(value = designation, onValueChange = { designation = it.take(80) }, label = { Text("Designation") }, singleLine = true)
                OutlinedTextField(value = department, onValueChange = { department = it.take(80) }, label = { Text("Department") }, singleLine = true)
                Text("Skill Category (Auto-fills Active Daily Rate):", style = MaterialTheme.typography.labelSmall)
                skilledRates.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        pair.forEach { (cat, rate) ->
                            FilterChip(
                                selected = skillCategory == cat,
                                onClick = {
                                    skillCategory = cat
                                    dailyRate = rate.toString()
                                },
                                label = { Text(cat, maxLines = 1) }
                            )
                        }
                    }
                }
                OutlinedTextField(value = dailyRate, onValueChange = { dailyRate = it }, label = { Text("Daily Wage Rate (₹)") }, singleLine = true)
                OutlinedTextField(value = doj, onValueChange = { doj = it.take(10) }, label = { Text("Joining Date (YYYY-MM-DD)") }, singleLine = true)
                OutlinedTextField(value = address, onValueChange = { address = it.take(200) }, label = { Text("Residential Address") })

                Spacer(Modifier.height(4.dp))
                Text("Restricted Slip Details (Stored in Isolated PII Collection)", style = MaterialTheme.typography.labelMedium, color = StatusWarning)
                OutlinedTextField(value = uan, onValueChange = { uan = it.take(30) }, label = { Text("UAN") }, singleLine = true)
                OutlinedTextField(value = esic, onValueChange = { esic = it.take(30) }, label = { Text("ESIC Number") }, singleLine = true)
                OutlinedTextField(value = bankAcc, onValueChange = { bankAcc = it.take(30) }, label = { Text("Bank Account") }, singleLine = true)
                OutlinedTextField(value = ifsc, onValueChange = { ifsc = it.uppercase().take(20) }, label = { Text("IFSC") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (code.isNotBlank() && name.isNotBlank()) {
                    onSave(
                        employee.copy(
                            employeeCode = code.trim(),
                            name = name.trim(),
                            fatherHusbandName = fatherName.trim(),
                            gender = gender,
                            designation = designation.trim(),
                            department = department.trim(),
                            skillCategory = skillCategory,
                            dailyRate = dailyRate.toDoubleOrNull() ?: employee.dailyRate,
                            joiningDate = doj.trim(),
                            residentialAddress = address.trim()
                        ),
                        slipDetails.copy(
                            employeeCode = code.trim(),
                            fatherHusbandName = fatherName.trim(),
                            uan = uan.trim(),
                            esicNo = esic.trim(),
                            bankAccount = bankAcc.trim(),
                            ifsc = ifsc.trim()
                        )
                    )
                }
            }) { Text(tr("Save", "सहेजें")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("Cancel", "रद्द करें")) }
        }
    )
}
