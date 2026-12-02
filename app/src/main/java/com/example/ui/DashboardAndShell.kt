package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.engine.PayrollCalculationEngine
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppLanguage
import com.example.i18n.MonthNames
import com.example.i18n.tr
import com.example.model.AppRole
import com.example.model.AppScreen
import com.example.model.WorkbookCatalog
import com.example.ui.theme.BharatBlue
import com.example.ui.theme.BharatBlueSoft
import com.example.ui.theme.BharatNavy
import com.example.ui.theme.BharatNavyDark
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.TabularKpiStyle
import com.example.ui.theme.TabularNumberStyle
import com.example.viewmodel.BharatHrUiSnapshot
import com.example.viewmodel.BharatHrViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BharatHrShell(
    viewModel: BharatHrViewModel,
    onSignOut: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val printSpec by viewModel.printPreviewSpec.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showMoreSheet by remember { mutableStateOf(false) }
    var companyMenuExpanded by remember { mutableStateOf(false) }
    var roleMenuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(statusBanner) {
        if (!statusBanner.isNullOrBlank()) {
            snackbarHostState.showSnackbar(statusBanner!!)
            viewModel.clearStatusBanner()
        }
    }

    CompositionLocalProvider(LocalAppLanguage provides state.language) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpandedScreen = maxWidth >= 760.dp

            val primaryDestinations = when (state.activeRole) {
                AppRole.SUPER_ADMIN -> listOf(
                    NavItem(AppScreen.DASHBOARD, tr("Platform", "प्लेटफ़ॉर्म"), Icons.Filled.Dashboard),
                    NavItem(AppScreen.ADMIN_AUDIT, tr("Companies", "कंपनियाँ"), Icons.Filled.Business),
                    NavItem(AppScreen.MUSTER_ROLL, tr("Muster", "हाज़िरी"), Icons.Filled.TableChart),
                    NavItem(AppScreen.WAGE_REGISTER_SLIPS, tr("Wages", "वेतन"), Icons.Filled.Payments),
                    NavItem(AppScreen.STATUTORY_HUB, tr("37 Sheets", "37 शीट्स"), Icons.Filled.Apps)
                )
                AppRole.EMPLOYEE -> listOf(
                    NavItem(AppScreen.EMPLOYEE_SELF_SERVICE, tr("My Home", "मेरा होम"), Icons.Filled.Person),
                    NavItem(AppScreen.WAGE_REGISTER_SLIPS, tr("Payslips", "वेतन पर्ची"), Icons.Filled.AccountBalanceWallet),
                    NavItem(AppScreen.LEAVE_OVERTIME, tr("My Leave", "अवकाश"), Icons.Filled.EventAvailable),
                    NavItem(AppScreen.CONTROL_HOLIDAYS, tr("Holidays", "अवकाश सूची"), Icons.Filled.CalendarMonth)
                )
                AppRole.COMPANY_ADMIN -> listOf(
                    NavItem(AppScreen.DASHBOARD, tr("Home", "डैशबोर्ड"), Icons.Filled.Dashboard),
                    NavItem(AppScreen.MUSTER_ROLL, tr("Muster", "हाज़िरी"), Icons.Filled.TableChart),
                    NavItem(AppScreen.WAGE_REGISTER_SLIPS, tr("Wages", "वेतन"), Icons.Filled.Payments),
                    NavItem(AppScreen.STATUTORY_HUB, tr("Forms", "रजिस्टर"), Icons.Filled.Description)
                )
            }

            Row(modifier = Modifier.fillMaxSize()) {
                // Tablet / Foldable NavigationRail
                if (isExpandedScreen) {
                    NavigationRail(
                        containerColor = BharatNavyDark,
                        contentColor = Color.White,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.height(14.dp))
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(BharatBlue),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("BH", color = Color.White, fontWeight = FontWeight.ExtraBold)
                        }
                        Spacer(Modifier.height(16.dp))
                        primaryDestinations.forEach { item ->
                            NavigationRailItem(
                                selected = currentScreen == item.screen,
                                onClick = { viewModel.navigateTo(item.screen) },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label, maxLines = 1) }
                            )
                        }
                        NavigationRailItem(
                            selected = false,
                            onClick = { showMoreSheet = true },
                            icon = { Icon(Icons.Filled.MoreHoriz, contentDescription = tr("More", "अधिक")) },
                            label = { Text(tr("More", "अधिक")) }
                        )
                    }
                }

                Scaffold(
                    modifier = Modifier.weight(1f),
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        Column {
                            TopAppBar(
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = BharatNavy,
                                    titleContentColor = Color.White,
                                    actionIconContentColor = Color.White
                                ),
                                title = {
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "BHARAT HR",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            // Role Switcher Pill
                                            Box {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = Color.White.copy(alpha = 0.16f),
                                                    modifier = Modifier
                                                        .clickable { roleMenuExpanded = true }
                                                        .testTag("role_switcher_chip")
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = if (state.language == AppLanguage.HI) state.activeRole.labelHi else state.activeRole.labelEn,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = Color.White,
                                                            maxLines = 1
                                                        )
                                                        Icon(Icons.Filled.KeyboardArrowDown, null, Modifier.size(14.dp), tint = Color.White)
                                                    }
                                                }
                                                DropdownMenu(
                                                    expanded = roleMenuExpanded,
                                                    onDismissRequest = { roleMenuExpanded = false }
                                                ) {
                                                    AppRole.entries.forEach { role ->
                                                        DropdownMenuItem(
                                                            text = { Text(if (state.language == AppLanguage.HI) role.labelHi else role.labelEn) },
                                                            onClick = {
                                                                roleMenuExpanded = false
                                                                viewModel.switchRole(role)
                                                            }
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        // Company Selector (Multi-Tenant Switcher)
                                        val companyTitle = state.activeCompany?.name ?: tr("No company selected", "कोई कंपनी चयनित नहीं")
                                        Box {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .clickable(enabled = state.companies.size > 1) { companyMenuExpanded = true }
                                                    .testTag("company_switcher")
                                            ) {
                                                Text(
                                                    text = companyTitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = Color(0xFFCCE3FA),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.widthIn(max = 210.dp)
                                                )
                                                if (state.companies.size > 1) {
                                                    Icon(Icons.Filled.KeyboardArrowDown, "Switch Company", Modifier.size(16.dp), tint = Color(0xFFCCE3FA))
                                                }
                                            }
                                            DropdownMenu(
                                                expanded = companyMenuExpanded,
                                                onDismissRequest = { companyMenuExpanded = false }
                                            ) {
                                                state.companies.forEach { comp ->
                                                    DropdownMenuItem(
                                                        text = {
                                                            Column {
                                                                Text(comp.name, fontWeight = FontWeight.SemiBold)
                                                                Text("${comp.companyCode} • ${comp.state}", style = MaterialTheme.typography.bodySmall)
                                                            }
                                                        },
                                                        onClick = {
                                                            companyMenuExpanded = false
                                                            viewModel.switchCompany(comp.id)
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                },
                                actions = {
                                    IconButton(
                                        onClick = { viewModel.toggleLanguage() },
                                        modifier = Modifier.testTag("toggle_language_button")
                                    ) {
                                        Icon(Icons.Filled.Language, contentDescription = "Switch English/Hindi")
                                    }
                                    IconButton(
                                        onClick = onSignOut,
                                        modifier = Modifier.testTag("sign_out_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Sign Out")
                                    }
                                }
                            )

                            // Persistent "Selected Payroll Month" Control Banner across all screens
                            if (state.activeCompany != null) {
                                SelectedPayrollMonthBanner(
                                    state = state,
                                    onOpenControl = { viewModel.navigateTo(AppScreen.CONTROL_HOLIDAYS) }
                                )
                            }
                        }
                    },
                    bottomBar = {
                        if (!isExpandedScreen) {
                            NavigationBar(
                                windowInsets = WindowInsets.navigationBars,
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                primaryDestinations.forEach { item ->
                                    NavigationBarItem(
                                        selected = currentScreen == item.screen,
                                        onClick = { viewModel.navigateTo(item.screen) },
                                        icon = { Icon(item.icon, contentDescription = item.label) },
                                        label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        modifier = Modifier.testTag("nav_${item.screen.name.lowercase()}")
                                    )
                                }
                                NavigationBarItem(
                                    selected = false,
                                    onClick = { showMoreSheet = true },
                                    icon = { Icon(Icons.Filled.MoreHoriz, contentDescription = tr("More", "अधिक")) },
                                    label = { Text(tr("More", "अधिक")) },
                                    modifier = Modifier.testTag("nav_more")
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .background(MaterialTheme.colorScheme.background)
                    ) {
                        when {
                            state.loading -> {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    CircularProgressIndicator(color = BharatBlue)
                                    Spacer(Modifier.height(12.dp))
                                    Text(tr("Syncing Bharat HR workspace…", "Bharat HR कार्यक्षेत्र सिंक हो रहा है…"))
                                }
                            }
                            state.errorMessage != null -> {
                                EmptyOrErrorState(
                                    title = tr("Sync Error", "सिंक त्रुटि"),
                                    subtitle = state.errorMessage!!,
                                    buttonLabel = tr("Initialize Workspace", "कार्यक्षेत्र प्रारंभ करें"),
                                    onAction = { viewModel.seedSampleCompanies() }
                                )
                            }
                            state.activeCompany == null -> {
                                EmptyWorkspaceOnboarding(
                                    busy = busy,
                                    onSeedDemo = { viewModel.seedSampleCompanies() },
                                    onCreateCustom = { viewModel.navigateTo(AppScreen.ADMIN_AUDIT) }
                                )
                            }
                            else -> {
                                when (currentScreen) {
                                    AppScreen.DASHBOARD -> HrDashboardScreen(state, viewModel)
                                    AppScreen.CONTROL_HOLIDAYS -> ControlAndHolidaysScreen(state, viewModel)
                                    AppScreen.EMPLOYEES_SLIP_DETAILS -> EmployeeAndSlipDetailsScreen(state, viewModel)
                                    AppScreen.MUSTER_ROLL -> MusterRollScreen(state, viewModel)
                                    AppScreen.WAGE_REGISTER_SLIPS -> WageRegisterAndSlipsScreen(state, viewModel)
                                    AppScreen.RATES_SKILLED -> RatesAndSkilledRatesScreen(state, viewModel)
                                    AppScreen.LEAVE_OVERTIME -> LeaveAndOvertimeScreen(state, viewModel)
                                    AppScreen.STATUTORY_HUB -> StatutoryRegistersAndFormsScreen(state, viewModel)
                                    AppScreen.FORM_XXIV -> FormXXIVScreen(state, viewModel)
                                    AppScreen.IMPORT_EXPORT -> ExcelImportExportScreen(state, viewModel)
                                    AppScreen.ADMIN_AUDIT -> SuperAdminAndAuditScreen(state, viewModel)
                                    AppScreen.EMPLOYEE_SELF_SERVICE -> EmployeeSelfServiceScreen(state, viewModel)
                                }
                            }
                        }
                    }
                }
            }

            // More Menu Sheet (All Modules & 37 Sheets Quick Jump)
            if (showMoreSheet) {
                ModalBottomSheet(onDismissRequest = { showMoreSheet = false }) {
                    MoreMenuContent(
                        activeRole = state.activeRole,
                        onSelect = { screen ->
                            showMoreSheet = false
                            viewModel.navigateTo(screen)
                        }
                    )
                }
            }

            // Global A4 Print Preview Modal
            if (printSpec != null) {
                PrintPreviewDialog(
                    spec = printSpec!!,
                    onDismiss = { viewModel.dismissPrintPreview() }
                )
            }
        }
    }
}

private data class NavItem(val screen: AppScreen, val label: String, val icon: ImageVector)

@Composable
private fun SelectedPayrollMonthBanner(
    state: BharatHrUiSnapshot,
    onOpenControl: () -> Unit
) {
    val locked = state.activeControlPeriod?.locked == true
    Surface(
        color = if (locked) StatusWarningBg else BharatBlueSoft,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenControl)
            .testTag("payroll_month_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.CalendarMonth,
                    contentDescription = null,
                    tint = if (locked) StatusWarning else BharatNavy,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "${tr("Control Month", "नियंत्रण माह")}: ${MonthNames.display(state.selectedMonth, state.selectedYear, state.language)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (locked) StatusWarning else BharatNavy
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${state.periodMetrics.daysInMonth}d • ${state.periodMetrics.nhFhHolidayCount} NH/FH",
                    style = MaterialTheme.typography.labelSmall,
                    color = BharatNavy
                )
                Spacer(Modifier.width(6.dp))
                Icon(
                    imageVector = if (locked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                    contentDescription = if (locked) "Locked" else "Open",
                    tint = if (locked) StatusWarning else StatusSuccess,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun MoreMenuContent(
    activeRole: AppRole,
    onSelect: (AppScreen) -> Unit
) {
    val items = listOf(
        Triple(AppScreen.CONTROL_HOLIDAYS, tr("Control Month & Holiday List", "कंट्रोल माह व अवकाश सूची"), Icons.Filled.CalendarMonth),
        Triple(AppScreen.EMPLOYEES_SLIP_DETAILS, tr("Employee Master & Slip Details", "कर्मचारी मास्टर व स्लिप विवरण"), Icons.Filled.Groups),
        Triple(AppScreen.RATES_SKILLED, tr("Rates & Skilled Rates", "दरें एवं कौशल दर तालिका"), Icons.Filled.Tune),
        Triple(AppScreen.LEAVE_OVERTIME, tr("Overtime (XXIII) & Leave (Form 15)", "ओवरटाइम (XXIII) व अवकाश (फॉर्म 15)"), Icons.Filled.EventAvailable),
        Triple(AppScreen.STATUTORY_HUB, tr("All 37 Sheets & Statutory Registers", "सभी 37 शीट्स व वैधानिक रजिस्टर"), Icons.Filled.Gavel),
        Triple(AppScreen.FORM_XXIV, tr("Form XXIV & Half-Yearly Calc", "फॉर्म XXIV व अर्धवार्षिक गणना"), Icons.AutoMirrored.Filled.Assignment),
        Triple(AppScreen.IMPORT_EXPORT, tr("Excel Import / Export Wizard", "एक्सेल आयात / निर्यात विज़ार्ड"), Icons.Filled.CloudUpload),
        Triple(AppScreen.ADMIN_AUDIT, tr("Companies, Plans & Audit Logs", "कंपनियाँ, प्लान व ऑडिट लॉग"), Icons.Filled.AdminPanelSettings),
        Triple(AppScreen.EMPLOYEE_SELF_SERVICE, tr("Employee Self-Service Portal", "कर्मचारी स्व-सेवा पोर्टल"), Icons.Filled.Person)
    )

    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            text = "${tr("Bharat HR Modules", "भारत एचआर मॉड्यूल")} (${activeRole.labelEn})",
            style = MaterialTheme.typography.titleMedium,
            color = BharatNavy,
            modifier = Modifier.padding(bottom = 10.dp)
        )
        items.forEach { (screen, label, icon) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelect(screen) }
                    .padding(horizontal = 12.dp, vertical = 12.dp)
                    .testTag("more_${screen.name.lowercase()}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(icon, null, tint = BharatBlue, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(14.dp))
                Text(label, style = MaterialTheme.typography.bodyLarge)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun EmptyWorkspaceOnboarding(
    busy: Boolean,
    onSeedDemo: () -> Unit,
    onCreateCustom: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(listOf(BharatNavy, BharatBlue))),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Business, null, tint = Color.White, modifier = Modifier.size(38.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = tr("Welcome to BHARAT HR", "BHARAT HR में आपका स्वागत है"),
            style = MaterialTheme.typography.headlineSmall,
            color = BharatNavy
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = tr(
                "Initialize your private multi-company workspace with fictional sample data (all 37 workbook modules pre-wired), or import your Excel workbook.",
                "सभी 37 वर्कशीट मॉड्यूल के साथ काल्पनिक सैंपल डेटा लोड करें या अपनी नई कंपनी बनाएँ।"
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(22.dp))
        Button(
            onClick = onSeedDemo,
            enabled = !busy,
            colors = ButtonDefaults.buttonColors(containerColor = BharatNavy),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("seed_demo_button")
        ) {
            if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
            else Text(tr("Load Fictional Multi-Company Demo Workspace", "काल्पनिक मल्टी-कंपनी डेमो कार्यक्षेत्र लोड करें"))
        }
        Spacer(Modifier.height(10.dp))
        AssistChip(
            onClick = onCreateCustom,
            label = { Text(tr("Or Create Custom Company", "या नई कंपनी बनाएँ")) }
        )
    }
}

@Composable
private fun EmptyOrErrorState(
    title: String,
    subtitle: String,
    buttonLabel: String,
    onAction: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Filled.Warning, null, tint = StatusError, modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(10.dp))
        Text(title, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(16.dp))
        Button(onClick = onAction) { Text(buttonLabel) }
    }
}

@Composable
fun HrDashboardScreen(
    state: BharatHrUiSnapshot,
    viewModel: BharatHrViewModel
) {
    val totalEmp = state.workspace.employees.count { it.active }
    val totalGross = state.wageCalculations.sumOf { it.gross }
    val totalDed = state.wageCalculations.sumOf { it.totalDeduction }
    val totalNet = state.wageCalculations.sumOf { it.netPayment }
    val totalOt = state.wageCalculations.sumOf { it.otHours }
    val totalWorkedDays = state.musterSummaries.sumOf { it.totalWorkedDays }
    val continuousWarnings = state.musterSummaries.count { it.continuousWorkWarning }
    val pendingLeaves = state.workspace.leaveLedgers.count { it.status == "PENDING" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Super Admin Banner when activeRole == SUPER_ADMIN
        if (state.activeRole == AppRole.SUPER_ADMIN) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = BharatNavyDark),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            tr("Super Admin Platform Overview", "सुपर एडमिन प्लेटफ़ॉर्म अवलोकन"),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            MiniStat("Companies", "${state.companies.size}", Color(0xFF93C5FD))
                            MiniStat("Active Tenants", "${state.companies.count { it.active }}", Color(0xFF86EFAC))
                            MiniStat("Workbook Modules", "${WorkbookCatalog.ALL_37_SHEETS.size}", Color(0xFFFDE68A))
                        }
                    }
                }
            }
        }

        // Primary Payroll Summary Hero Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = BharatNavy),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = tr("NET PAYROLL PAYABLE", "शुद्ध देय वेतन"),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFBDD8F5)
                            )
                            Text(
                                text = "₹${PayrollCalculationEngine.fmt(totalNet)}",
                                style = TabularKpiStyle.copy(color = Color.White)
                            )
                        }
                        Surface(
                            color = Color.White.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                text = "${state.activeCompany?.companyCode ?: ""} • $totalEmp ${tr("Staff", "कर्मचारी")}",
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        MiniStat(tr("Gross Wages", "सकल वेतन"), "₹${PayrollCalculationEngine.fmtInt(totalGross)}", Color.White)
                        MiniStat(tr("Deductions", "कुल कटौती"), "₹${PayrollCalculationEngine.fmtInt(totalDed)}", Color(0xFFFCA5A5))
                        MiniStat(tr("OT Hours", "ओवरटाइम"), "${PayrollCalculationEngine.fmt(totalOt)}h", Color(0xFFFDE68A))
                    }
                }
            }
        }

        // Compliance Alerts Strip (>6 Continuous P, Missing Form XXIV months)
        if (continuousWarnings > 0 || state.form24Summary.hasMissingMonths) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = StatusWarningBg),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Warning, null, tint = StatusWarning, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                tr("Compliance & Workbook Alerts", "अनुपालन एवं वर्कबुक चेतावनी"),
                                style = MaterialTheme.typography.titleSmall,
                                color = StatusWarning
                            )
                        }
                        if (continuousWarnings > 0) {
                            Text(
                                text = "• $continuousWarnings ${tr("workman(s) exceeded 6 continuous Present (P) days in Form XVI Muster Roll.", "कर्मचारी ने फॉर्म XVI हाज़िरी में लगातार 6 से अधिक 'P' दिन पूरे किए।")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF78350F),
                                modifier = Modifier.clickable { viewModel.navigateTo(AppScreen.MUSTER_ROLL) }
                            )
                        }
                        if (state.form24Summary.hasMissingMonths) {
                            Text(
                                text = "• Form XXIV (${if (state.form24FirstHalf) "Jan-Jun" else "Jul-Dec"} ${state.form24Year}): ${state.form24Summary.missingMonths.size} ${tr("month(s) MISSING snapshot.", "माह का स्नैपशॉट अनुपलब्ध है।")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF78350F),
                                modifier = Modifier.clickable { viewModel.navigateTo(AppScreen.FORM_XXIV) }
                            )
                        }
                    }
                }
            }
        }

        // KPI Grid (2x2)
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiTile(
                    title = tr("Worked Mandays", "कुल कार्यदिवस"),
                    value = "$totalWorkedDays",
                    sub = "${state.periodMetrics.nhFhHolidayCount} NH/FH",
                    accent = BharatBlue,
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.navigateTo(AppScreen.MUSTER_ROLL) }
                )
                KpiTile(
                    title = tr("PF + ESI Statutory", "PF + ESI वैधानिक"),
                    value = "₹${PayrollCalculationEngine.fmtInt(state.wageCalculations.sumOf { it.pf + it.esi })}",
                    sub = "PF ${state.activeRateRevision.pfRatePercent}% • ESI ${state.activeRateRevision.esiRatePercent}%",
                    accent = StatusSuccess,
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.navigateTo(AppScreen.RATES_SKILLED) }
                )
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiTile(
                    title = tr("Pending Leave", "लंबित अवकाश"),
                    value = "$pendingLeaves",
                    sub = "Form No. 15",
                    accent = StatusWarning,
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.navigateTo(AppScreen.LEAVE_OVERTIME) }
                )
                KpiTile(
                    title = tr("Workbook Parity", "वर्कबुक कवरेज"),
                    value = "37 / 37",
                    sub = tr("All sheets mapped", "सभी शीट्स मैप्ड"),
                    accent = BharatNavy,
                    modifier = Modifier.weight(1f),
                    onClick = { viewModel.navigateTo(AppScreen.STATUTORY_HUB) }
                )
            }
        }

        // Attendance Breakdown Canvas Chart
        item {
            AttendanceChartCard(state = state)
        }

        // Quick Actions Horizontal Row
        item {
            Text(
                text = tr("Quick Modules", "त्वरित मॉड्यूल"),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(Modifier.height(8.dp))
            val quickList = listOf(
                Triple(AppScreen.CONTROL_HOLIDAYS, tr("Control Sheet", "कंट्रोल शीट"), Icons.Filled.CalendarMonth),
                Triple(AppScreen.EMPLOYEES_SLIP_DETAILS, tr("Employees & UAN", "कर्मचारी व UAN"), Icons.Filled.Groups),
                Triple(AppScreen.MUSTER_ROLL, tr("Muster XVI", "हाज़िरी XVI"), Icons.Filled.TableChart),
                Triple(AppScreen.WAGE_REGISTER_SLIPS, tr("Wages & XIX", "वेतन व पर्ची"), Icons.Filled.Payments),
                Triple(AppScreen.RATES_SKILLED, tr("Rates & Skill", "दरें व कौशल"), Icons.Filled.Tune),
                Triple(AppScreen.LEAVE_OVERTIME, tr("OT & Leave 15", "OT व अवकाश 15"), Icons.Filled.EventAvailable),
                Triple(AppScreen.FORM_XXIV, tr("Form XXIV", "फॉर्म XXIV"), Icons.AutoMirrored.Filled.Assignment),
                Triple(AppScreen.IMPORT_EXPORT, tr("Excel Import", "एक्सेल आयात"), Icons.Filled.CloudUpload)
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(quickList) { (screen, label, icon) ->
                    FilterChip(
                        selected = false,
                        onClick = { viewModel.navigateTo(screen) },
                        leadingIcon = { Icon(icon, null, Modifier.size(18.dp), tint = BharatBlue) },
                        label = { Text(label) },
                        modifier = Modifier.testTag("quick_${screen.name.lowercase()}")
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, valueColor: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.72f))
        Text(value, style = TabularNumberStyle.copy(color = valueColor))
    }
}

@Composable
private fun KpiTile(
    title: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(accent))
                Spacer(Modifier.width(6.dp))
                Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Spacer(Modifier.height(6.dp))
            Text(value, style = TabularKpiStyle, color = MaterialTheme.colorScheme.onSurface)
            Text(sub, style = MaterialTheme.typography.labelSmall, color = accent, maxLines = 1)
        }
    }
}

@Composable
private fun AttendanceChartCard(state: BharatHrUiSnapshot) {
    val pCount = state.musterSummaries.sumOf { it.totalWorkedDays }.toFloat()
    val woCount = state.musterSummaries.sumOf { it.weeklyOffDays }.toFloat()
    val holCount = state.musterSummaries.sumOf { it.nhFhEhDays }.toFloat()
    val lvCount = state.musterSummaries.sumOf { it.leaveDays }.toFloat()
    val absCount = state.musterSummaries.sumOf { it.absentDays }.toFloat()
    val maxVal = listOf(pCount, woCount, holCount, lvCount, absCount, 1f).max()

    val bars = listOf(
        Triple("Present", pCount, StatusSuccess),
        Triple("W/O", woCount, BharatBlue),
        Triple("NH/FH", holCount, Color(0xFF7C3AED)),
        Triple("Leave", lvCount, StatusWarning),
        Triple("Absent", absCount, StatusError)
    )

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = tr("Attendance Distribution (FORM XVI)", "उपस्थिति वितरण (फॉर्म XVI)"),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(12.dp))
            Canvas(modifier = Modifier.fillMaxWidth().height(110.dp)) {
                val barSpacing = 18.dp.toPx()
                val totalGap = barSpacing * (bars.size - 1)
                val barWidth = ((size.width - totalGap) / bars.size).coerceAtLeast(16f)
                bars.forEachIndexed { idx, (_, value, color) ->
                    val ratio = (value / maxVal).coerceIn(0.04f, 1f)
                    val h = size.height * ratio
                    val x = idx * (barWidth + barSpacing)
                    drawRoundRect(
                        color = color.copy(alpha = 0.14f),
                        topLeft = Offset(x, 0f),
                        size = Size(barWidth, size.height),
                        cornerRadius = CornerRadius(12f, 12f)
                    )
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, size.height - h),
                        size = Size(barWidth, h),
                        cornerRadius = CornerRadius(12f, 12f)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                bars.forEach { (lbl, v, col) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${v.toInt()}", style = TabularNumberStyle, color = col)
                        Text(lbl, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
