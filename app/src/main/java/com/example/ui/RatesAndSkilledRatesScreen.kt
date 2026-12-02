package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.engine.PayrollCalculationEngine
import com.example.i18n.tr
import com.example.model.AppScreen
import com.example.model.PtaxSlab
import com.example.model.RateRevision
import com.example.model.SkilledRateItem
import com.example.ui.theme.BharatBlue
import com.example.ui.theme.BharatNavy
import com.example.ui.theme.CalculatedBg
import com.example.ui.theme.EditableAmberBg
import com.example.ui.theme.EditableAmberBorder
import com.example.ui.theme.EditableBlueBg
import com.example.ui.theme.EditableBlueBorder
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.TabularNumberStyle
import com.example.viewmodel.BharatHrUiSnapshot
import com.example.viewmodel.BharatHrViewModel

@Composable
fun RatesAndSkilledRatesScreen(
    state: BharatHrUiSnapshot,
    viewModel: BharatHrViewModel
) {
    BackHandler { viewModel.navigateTo(AppScreen.DASHBOARD) }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Rates, 1 = Skilled Rates
    val activeRev = state.activeRateRevision

    var revLabel by remember(activeRev.id) { mutableStateOf(activeRev.revisionLabel) }
    var effDate by remember(activeRev.id) { mutableStateOf(activeRev.effectiveDate) }
    var pfRate by remember(activeRev.id) { mutableStateOf(activeRev.pfRatePercent.toString()) }
    var pfCeiling by remember(activeRev.id) { mutableStateOf(activeRev.pfWageCeiling.toString()) }
    var esiRate by remember(activeRev.id) { mutableStateOf(activeRev.esiRatePercent.toString()) }
    var esiCeiling by remember(activeRev.id) { mutableStateOf(activeRev.esiWageCeiling.toString()) }
    var otMult by remember(activeRev.id) { mutableStateOf(activeRev.otMultiple.toString()) }
    var hoursDay by remember(activeRev.id) { mutableStateOf(activeRev.hoursPerDay.toString()) }
    var nhMult by remember(activeRev.id) { mutableStateOf(activeRev.nhFhMultiple.toString()) }
    var monthlyDays by remember(activeRev.id) { mutableStateOf(activeRev.monthlyDays.toString()) }

    var ptaxSlabs by remember(activeRev.id, activeRev.ptaxSlabs) {
        mutableStateOf(activeRev.parsedPtaxSlabs())
    }
    var skilledRates by remember(activeRev.id, activeRev.skilledRates) {
        mutableStateOf(activeRev.parsedSkilledRates())
    }

    var editingSlabIndex by remember { mutableStateOf<Int?>(null) }
    var editingSkillIndex by remember { mutableStateOf<Int?>(null) }
    var showNewRevisionDialog by remember { mutableStateOf(false) }

    fun persistCurrentRevision(asNewRevision: Boolean = false, customLabel: String? = null, customDate: String? = null) {
        val slabMaps: List<Map<String, Any>> = ptaxSlabs.map {
            mapOf(
                "minAnnualIncome" to it.minAnnualIncome,
                "maxAnnualIncome" to it.maxAnnualIncome,
                "annualTax" to it.annualTax,
                "monthlyTax" to it.monthlyTax
            )
        }
        val skillMaps: List<Map<String, Any>> = skilledRates.map {
            mapOf(
                "category" to it.category,
                "grade" to it.grade,
                "earlierRate" to it.earlierRate,
                "revisedRate" to it.revisedRate,
                "activeRate" to it.activeRate,
                "revisionName" to (customLabel ?: revLabel)
            )
        }
        val target = activeRev.copy(
            id = if (asNewRevision) "" else activeRev.id,
            revisionLabel = customLabel ?: revLabel.ifBlank { "April 2026" },
            effectiveDate = customDate ?: effDate.ifBlank { "2026-04-01" },
            pfRatePercent = pfRate.toDoubleOrNull() ?: 12.0,
            pfWageCeiling = pfCeiling.toDoubleOrNull() ?: 25000.0,
            esiRatePercent = esiRate.toDoubleOrNull() ?: 0.75,
            esiWageCeiling = esiCeiling.toDoubleOrNull() ?: 21000.0,
            otMultiple = otMult.toDoubleOrNull() ?: 2.0,
            hoursPerDay = (hoursDay.toDoubleOrNull() ?: 8.0).coerceAtLeast(1.0),
            nhFhMultiple = nhMult.toDoubleOrNull() ?: 1.0,
            monthlyDays = (monthlyDays.toIntOrNull() ?: 26).coerceIn(1, 31),
            ptaxSlabs = slabMaps,
            skilledRates = skillMaps,
            active = true
        )
        viewModel.saveRateRevision(target)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                modifier = Modifier.testTag("tab_rates"),
                text = { Text(tr("Rates & PTax (Sheet 5)", "दरें व पी-टैक्स (शीट 5)")) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                modifier = Modifier.testTag("tab_skilled_rates"),
                text = { Text(tr("Skilled Rates (Sheet 6)", "कौशल दरें (शीट 6)")) }
            )
        }

        if (selectedTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Statutory Reference Disclaimer (Non-Legal-Advice Notice)
                item {
                    Surface(
                        color = StatusInfoBg,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                            Icon(Icons.Filled.Info, null, tint = StatusInfo, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = tr(
                                    "Configurable Statutory Inputs (Not Legal Advice): Default PF, ESI, OT, and Jharkhand Professional Tax slabs match the BHARAT HR workbook. Verify notifications with your legal/compliance advisor before filing.",
                                    "संपादन योग्य वैधानिक इनपुट (कानूनी सलाह नहीं): डिफ़ॉल्ट PF, ESI, OT और झारखंड प्रोफेशनल टैक्स स्लैब वर्कबुक के अनुसार हैं। दाखिल करने से पहले नवीनतम अधिसूचना की पुष्टि करें।"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = BharatNavy
                            )
                        }
                    }
                }

                // Active Revision Header & Core Statutory Parameters
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Tune, null, tint = BharatBlue)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        tr("Workbook Rates Configuration", "वर्कबुक दर विन्यास"),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = BharatNavy
                                    )
                                }
                                OutlinedButton(
                                    onClick = { showNewRevisionDialog = true },
                                    modifier = Modifier.testTag("new_revision_button")
                                ) {
                                    Icon(Icons.Filled.Add, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(tr("New Rev", "नया संशोधन"))
                                }
                            }

                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = revLabel,
                                    onValueChange = { revLabel = it },
                                    label = { Text(tr("Revision Label", "संशोधन नाम")) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = effDate,
                                    onValueChange = { effDate = it },
                                    label = { Text(tr("Effective Date", "प्रभावी तिथि")) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                EditableRateField(tr("PF Rate (%)", "PF दर (%)"), pfRate, { pfRate = it }, Modifier.weight(1f))
                                EditableRateField(tr("PF Ceiling (₹)", "PF सीमा (₹)"), pfCeiling, { pfCeiling = it }, Modifier.weight(1f))
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                EditableRateField(tr("ESI Rate (%)", "ESI दर (%)"), esiRate, { esiRate = it }, Modifier.weight(1f))
                                EditableRateField(tr("ESI Ceiling (₹)", "ESI सीमा (₹)"), esiCeiling, { esiCeiling = it }, Modifier.weight(1f))
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                EditableRateField(tr("OT Multiple (x)", "OT गुणक (x)"), otMult, { otMult = it }, Modifier.weight(1f))
                                EditableRateField(tr("Hours / Day", "घंटे / दिन"), hoursDay, { hoursDay = it }, Modifier.weight(1f))
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                EditableRateField(tr("NH/FH Multiple (x)", "NH/FH गुणक"), nhMult, { nhMult = it }, Modifier.weight(1f))
                                EditableRateField(tr("Monthly Days", "मासिक दिवस"), monthlyDays, { monthlyDays = it }, Modifier.weight(1f))
                            }

                            Button(
                                onClick = { persistCurrentRevision(asNewRevision = false) },
                                colors = ButtonDefaults.buttonColors(containerColor = BharatNavy),
                                modifier = Modifier.fillMaxWidth().testTag("save_rates_button")
                            ) {
                                Icon(Icons.Filled.Save, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(tr("Save & Recalculate Payroll", "सहेजें व वेतन पुनः गणना करें"))
                            }
                        }
                    }
                }

                // Jharkhand Professional Tax Slabs Table
                item {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            tr("Jharkhand Professional Tax Slabs", "झारखंड प्रोफेशनल टैक्स स्लैब"),
                            style = MaterialTheme.typography.titleMedium,
                            color = BharatNavy
                        )
                        TextButton(onClick = {
                            ptaxSlabs = ptaxSlabs + PtaxSlab(1000001.0, 99999999.0, 2500.0, 208.0)
                        }) {
                            Text(tr("+ Add Slab", "+ स्लैब जोड़ें"))
                        }
                    }
                }

                itemsIndexed(ptaxSlabs) { idx, slab ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = EditableAmberBg),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, EditableAmberBorder.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                val maxStr = if (slab.maxAnnualIncome >= 90000000.0) "Above" else "₹${PayrollCalculationEngine.fmtInt(slab.maxAnnualIncome)}"
                                Text(
                                    "₹${PayrollCalculationEngine.fmtInt(slab.minAnnualIncome)} – $maxStr / yr",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = BharatNavy
                                )
                                Text(
                                    "Annual: ₹${PayrollCalculationEngine.fmtInt(slab.annualTax)}  •  Monthly Deduction: ₹${PayrollCalculationEngine.fmt(slab.monthlyTax)}",
                                    style = TabularNumberStyle.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
                                )
                            }
                            TextButton(onClick = { editingSlabIndex = idx }) {
                                Text(tr("Edit", "संपादित"))
                            }
                        }
                    }
                }

                // Effective-Dated Revision History
                if (state.workspace.rateRevisions.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.History, null, tint = BharatNavy, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                tr("Effective-Dated Revision History", "प्रभावी तिथि संशोधन इतिहास"),
                                style = MaterialTheme.typography.titleMedium,
                                color = BharatNavy
                            )
                        }
                    }
                    itemsIndexed(state.workspace.rateRevisions) { _, rev ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(rev.revisionLabel, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "Eff: ${rev.effectiveDate} • PF ${rev.pfRatePercent}% • ESI ${rev.esiRatePercent}% • OT ${rev.otMultiple}x",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (rev.active) {
                                    Surface(color = StatusSuccessBg, shape = RoundedCornerShape(6.dp)) {
                                        Text(
                                            "ACTIVE",
                                            color = StatusSuccess,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // TAB 1: Skilled Rates (Sheet 6) — Unskilled to Highly Skilled, April 2026 Revision, 26-day Monthly Equivalent
            val mDays = (monthlyDays.toIntOrNull() ?: 26).coerceIn(1, 31)
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = BharatNavy),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Text(
                                tr("Skilled Rates Table — ${activeRev.revisionLabel}", "कौशल दर तालिका — ${activeRev.revisionLabel}"),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Text(
                                tr(
                                    "Daily rates map directly to Employee Master & Wage Register. Monthly equivalent = Active Daily Rate × $mDays days.",
                                    "दैनिक दरें कर्मचारी मास्टर व वेतन रजिस्टर से जुड़ी हैं। मासिक समतुल्य = सक्रिय दैनिक दर × $mDays दिन।"
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCCE3FA)
                            )
                        }
                    }
                }

                itemsIndexed(skilledRates) { idx, item ->
                    val monthlyEq = PayrollCalculationEngine.round2(item.activeRate * mDays)
                    val delta = PayrollCalculationEngine.round2(item.revisedRate - item.earlierRate)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("${item.category} (${item.grade})", style = MaterialTheme.typography.titleSmall, color = BharatNavy)
                                    Text(
                                        "${tr("Revision", "संशोधन")}: ${item.revisionName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = { editingSkillIndex = idx }) {
                                    Text(tr("Edit Rate", "दर बदलें"))
                                }
                            }
                            HorizontalDivider(Modifier.padding(vertical = 8.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                RateChip(tr("Earlier", "पूर्व"), "₹${PayrollCalculationEngine.fmt(item.earlierRate)}", CalculatedBg)
                                RateChip(tr("Revised", "संशोधित"), "₹${PayrollCalculationEngine.fmt(item.revisedRate)} (+₹${PayrollCalculationEngine.fmtInt(delta)})", EditableBlueBg)
                                RateChip(tr("$mDays-Day Mo.", "$mDays-दिन माह"), "₹${PayrollCalculationEngine.fmtInt(monthlyEq)}", StatusSuccessBg)
                            }
                        }
                    }
                }

                item {
                    Button(
                        onClick = { persistCurrentRevision(asNewRevision = false) },
                        colors = ButtonDefaults.buttonColors(containerColor = BharatBlue),
                        modifier = Modifier.fillMaxWidth().testTag("save_skilled_rates_button")
                    ) {
                        Icon(Icons.Filled.Save, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tr("Save Skilled Rates Revision", "कौशल दर संशोधन सहेजें"))
                    }
                }
            }
        }
    }

    // Edit PTax Slab Dialog
    if (editingSlabIndex != null) {
        val idx = editingSlabIndex!!
        val slab = ptaxSlabs[idx]
        var minStr by remember(idx) { mutableStateOf(slab.minAnnualIncome.toString()) }
        var maxStr by remember(idx) { mutableStateOf(slab.maxAnnualIncome.toString()) }
        var annualStr by remember(idx) { mutableStateOf(slab.annualTax.toString()) }
        var monthlyStr by remember(idx) { mutableStateOf(slab.monthlyTax.toString()) }

        AlertDialog(
            onDismissRequest = { editingSlabIndex = null },
            title = { Text(tr("Edit Jharkhand PTax Slab", "पी-टैक्स स्लैब संपादित करें")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = minStr, onValueChange = { minStr = it }, label = { Text("Min Annual Income (₹)") }, singleLine = true)
                    OutlinedTextField(value = maxStr, onValueChange = { maxStr = it }, label = { Text("Max Annual Income (₹)") }, singleLine = true)
                    OutlinedTextField(value = annualStr, onValueChange = { annualStr = it }, label = { Text("Annual Tax (₹)") }, singleLine = true)
                    OutlinedTextField(value = monthlyStr, onValueChange = { monthlyStr = it }, label = { Text("Monthly Deduction (₹)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val updated = PtaxSlab(
                        minAnnualIncome = minStr.toDoubleOrNull() ?: slab.minAnnualIncome,
                        maxAnnualIncome = maxStr.toDoubleOrNull() ?: slab.maxAnnualIncome,
                        annualTax = annualStr.toDoubleOrNull() ?: slab.annualTax,
                        monthlyTax = monthlyStr.toDoubleOrNull() ?: slab.monthlyTax
                    )
                    ptaxSlabs = ptaxSlabs.toMutableList().also { it[idx] = updated }
                    editingSlabIndex = null
                }) { Text(tr("Apply", "लागू करें")) }
            },
            dismissButton = {
                TextButton(onClick = { editingSlabIndex = null }) { Text(tr("Cancel", "रद्द")) }
            }
        )
    }

    // Edit Skilled Rate Dialog
    if (editingSkillIndex != null) {
        val idx = editingSkillIndex!!
        val item = skilledRates[idx]
        var earlierStr by remember(idx) { mutableStateOf(item.earlierRate.toString()) }
        var revisedStr by remember(idx) { mutableStateOf(item.revisedRate.toString()) }
        var activeStr by remember(idx) { mutableStateOf(item.activeRate.toString()) }

        AlertDialog(
            onDismissRequest = { editingSkillIndex = null },
            title = { Text("${item.category} (${item.grade})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = earlierStr, onValueChange = { earlierStr = it }, label = { Text("Earlier Daily Rate (₹)") }, singleLine = true)
                    OutlinedTextField(value = revisedStr, onValueChange = { revisedStr = it }, label = { Text("Revised Daily Rate (₹)") }, singleLine = true)
                    OutlinedTextField(value = activeStr, onValueChange = { activeStr = it }, label = { Text("Active Daily Rate (₹)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val updated = item.copy(
                        earlierRate = earlierStr.toDoubleOrNull() ?: item.earlierRate,
                        revisedRate = revisedStr.toDoubleOrNull() ?: item.revisedRate,
                        activeRate = activeStr.toDoubleOrNull() ?: item.activeRate
                    )
                    skilledRates = skilledRates.toMutableList().also { it[idx] = updated }
                    editingSkillIndex = null
                }) { Text(tr("Apply", "लागू करें")) }
            },
            dismissButton = {
                TextButton(onClick = { editingSkillIndex = null }) { Text(tr("Cancel", "रद्द")) }
            }
        )
    }

    // Create New Effective-Dated Rate Revision Dialog
    if (showNewRevisionDialog) {
        var newLabel by remember { mutableStateOf("October 2026 Revision") }
        var newDate by remember { mutableStateOf("2026-10-01") }
        AlertDialog(
            onDismissRequest = { showNewRevisionDialog = false },
            title = { Text(tr("New Effective-Dated Revision", "नया प्रभावी संशोधन बनाएँ")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newLabel, onValueChange = { newLabel = it }, label = { Text("Revision Name") }, singleLine = true)
                    OutlinedTextField(value = newDate, onValueChange = { newDate = it }, label = { Text("Effective Date (YYYY-MM-DD)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    persistCurrentRevision(asNewRevision = true, customLabel = newLabel, customDate = newDate)
                    showNewRevisionDialog = false
                }) { Text(tr("Create Revision", "संशोधन सहेजें")) }
            },
            dismissButton = {
                TextButton(onClick = { showNewRevisionDialog = false }) { Text(tr("Cancel", "रद्द")) }
            }
        )
    }
}

@Composable
private fun EditableRateField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .background(EditableBlueBg, RoundedCornerShape(10.dp))
            .border(1.dp, EditableBlueBorder.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(6.dp)
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = { onValueChange(it.filter { ch -> ch.isDigit() || ch == '.' }) },
            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun RateChip(label: String, value: String, bg: Color) {
    Column(
        modifier = Modifier
            .background(bg, RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = TabularNumberStyle.copy(fontWeight = FontWeight.Bold, color = BharatNavy))
    }
}
