package com.alaqel.station

import android.os.Bundle
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.ElectricMeter
import androidx.compose.material.icons.rounded.Engineering
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.alaqel.station.data.preferences.AppLanguage
import com.alaqel.station.data.preferences.PortalMode
import com.alaqel.station.data.preferences.ThemeMode
import com.alaqel.station.security.AppLock
import com.alaqel.station.security.TrialGuard
import com.alaqel.station.ui.screens.TrialExpiredScreen
import com.alaqel.station.ui.StationViewModel
import com.alaqel.station.ui.screens.LockScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.alaqel.station.ui.components.ThermalReceiptDialog
import com.alaqel.station.ui.i18n.ArabicStrings
import com.alaqel.station.ui.i18n.EnglishStrings
import com.alaqel.station.ui.i18n.LocalAppStrings
import com.alaqel.station.ui.screens.CustomerPortalScreen
import com.alaqel.station.ui.screens.DashboardScreen
import com.alaqel.station.ui.screens.MetersAndBillingScreen
import com.alaqel.station.ui.screens.OperationsScreen
import com.alaqel.station.ui.screens.SubscribersScreen
import com.alaqel.station.ui.theme.AlAqelPowerTheme

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_SUBSCRIBERS = "subscribers"
const val ROUTE_BILLING = "billing"
const val ROUTE_OPERATIONS = "operations"

/** Lock state lives outside the Activity so rotation does not re-lock the app. */
private object LockSession {
    var unlocked by mutableStateOf(false)
    var expired by mutableStateOf(false)
}

private const val AUTO_LOCK_MS = 2 * 60 * 1000L

class MainActivity : ComponentActivity() {
    private lateinit var appLock: AppLock
    private var stoppedAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Hide content from screenshots and the recent-apps preview.
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        appLock = AppLock(applicationContext)
        refreshTrial()
        setContent {
            if (LockSession.expired) {
                AlAqelPowerTheme(darkTheme = isSystemInDarkTheme()) { TrialExpiredScreen() }
            } else if (LockSession.unlocked) {
                val viewModel: StationViewModel = viewModel()
                AlAqelRootApp(viewModel = viewModel, appLock = appLock)
            } else {
                AlAqelPowerTheme(darkTheme = isSystemInDarkTheme()) {
                    LockScreen(
                        lock = appLock,
                        onUnlocked = { LockSession.unlocked = true },
                        trialDaysLeft = if (TrialGuard.hasExpiry) TrialGuard.daysLeft() else null
                    )
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        stoppedAt = SystemClock.elapsedRealtime()
    }

    private fun refreshTrial() {
        if (TrialGuard.isExpired(applicationContext)) {
            LockSession.expired = true
            LockSession.unlocked = false
        }
    }

    override fun onStart() {
        super.onStart()
        refreshTrial()
        if (LockSession.unlocked && stoppedAt != 0L &&
            SystemClock.elapsedRealtime() - stoppedAt > AUTO_LOCK_MS
        ) {
            LockSession.unlocked = false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlAqelRootApp(viewModel: StationViewModel, appLock: AppLock) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri -> if (uri != null) viewModel.backupTo(uri) }
    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) viewModel.restoreFrom(uri) }
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val stats by viewModel.summaryStats.collectAsStateWithLifecycle()
    val zones by viewModel.zones.collectAsStateWithLifecycle()
    val subscribers by viewModel.subscribers.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedZone by viewModel.selectedZone.collectAsStateWithLifecycle()
    val selectedStatus by viewModel.selectedStatus.collectAsStateWithLifecycle()
    val recentReadings by viewModel.recentReadings.collectAsStateWithLifecycle()
    val recentTransactions by viewModel.recentTransactions.collectAsStateWithLifecycle()
    val totalCollections by viewModel.totalCollections.collectAsStateWithLifecycle()
    val totalExpenses by viewModel.totalExpenses.collectAsStateWithLifecycle()
    val generators by viewModel.generators.collectAsStateWithLifecycle()
    val tickets by viewModel.maintenanceTickets.collectAsStateWithLifecycle()
    val staffAccounts by viewModel.staffAccounts.collectAsStateWithLifecycle()
    val activeStaff by viewModel.activeStaff.collectAsStateWithLifecycle()
    val supportTickets by viewModel.supportTickets.collectAsStateWithLifecycle()
    val latestSupportReply by viewModel.supportReply.collectAsStateWithLifecycle()
    val smartInsights by viewModel.smartInsights.collectAsStateWithLifecycle()
    val bulkImportState by viewModel.bulkImportState.collectAsStateWithLifecycle()
    val thermalPreview by viewModel.thermalPreview.collectAsStateWithLifecycle()
    val pairedPrinters by viewModel.pairedPrinters.collectAsStateWithLifecycle()
    val customerSub by viewModel.customerSubscriber.collectAsStateWithLifecycle()
    val customerReadings by viewModel.customerReadings.collectAsStateWithLifecycle()
    val customerTransactions by viewModel.customerTransactions.collectAsStateWithLifecycle()

    val isDark = when (preferences.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val strings = if (preferences.language == AppLanguage.ARABIC) ArabicStrings else EnglishStrings
    val layoutDirection = if (preferences.language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.shareUriEvent.collect { (uri, mime) ->
            val intent = viewModel.exporter.getShareIntent(uri, mime, strings.appTitle)
            context.startActivity(intent)
        }
    }

    CompositionLocalProvider(
        LocalAppStrings provides strings,
        LocalLayoutDirection provides layoutDirection
    ) {
        AlAqelPowerTheme(darkTheme = isDark) {
            if (preferences.portalMode == PortalMode.CUSTOMER) {
                CustomerPortalScreen(
                    currentMeterQuery = preferences.customerMeterNumber,
                    subscriber = customerSub,
                    readings = customerReadings,
                    transactions = customerTransactions,
                    latestSupportReply = latestSupportReply,
                    onSwitchCustomerMeter = { viewModel.setPortalMode(PortalMode.CUSTOMER, it) },
                    onPayViaGateway = { m, a, g, r ->
                        viewModel.collectPayment(m, a, g, r, fromCustomerPortal = true)
                    },
                    onReportFault = { m, z, desc ->
                        viewModel.addMaintenanceTicket(
                            title = "بلاغ مشترك: $m",
                            zone = z,
                            meter = m,
                            priority = "HIGH",
                            tech = "طارق",
                            cost = 0.0,
                            notes = desc
                        )
                    },
                    onShareInvoicePdf = { sub, read -> viewModel.shareSubscriberInvoicePdf(sub, read) },
                    onAskSupport = { msg ->
                        viewModel.askSupport(
                            senderName = customerSub?.name ?: "مشترك",
                            meterNumber = preferences.customerMeterNumber,
                            category = "CUSTOMER_PORTAL",
                            message = msg
                        )
                    },
                    onBackToStaffMode = { viewModel.setPortalMode(PortalMode.STAFF) }
                )
            } else {
                val navController = rememberNavController()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_DASHBOARD

                var openBulkOnSubscribers by remember { mutableStateOf(false) }
                var billingSubTab by remember { mutableIntStateOf(0) }
                var preselectedMeter by remember { mutableStateOf<String?>(null) }

                val navItems = listOf(
                    Triple(ROUTE_DASHBOARD, strings.navDashboard, Icons.Rounded.Dashboard),
                    Triple(ROUTE_SUBSCRIBERS, strings.navSubscribers, Icons.Rounded.Groups),
                    Triple(ROUTE_BILLING, strings.navBilling, Icons.Rounded.ElectricMeter),
                    Triple(ROUTE_OPERATIONS, strings.navOperations, Icons.Rounded.Engineering)
                )

                fun navigateTo(route: String) {
                    navController.navigate(route) {
                        popUpTo(ROUTE_DASHBOARD) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useNavRail = maxWidth >= 600.dp

                    Scaffold(
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        topBar = {
                            TopAppBar(
                                title = {
                                    Column {
                                        Text(
                                            text = strings.appTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = activeStaff?.fullName ?: strings.stationSubtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.surface
                                ),
                                actions = {
                                    IconButton(
                                        onClick = {
                                            val nextLang = if (preferences.language == AppLanguage.ARABIC) AppLanguage.ENGLISH else AppLanguage.ARABIC
                                            viewModel.setLanguage(nextLang)
                                        },
                                        modifier = Modifier.testTag("toggle_language_button")
                                    ) {
                                        Icon(Icons.Rounded.Translate, contentDescription = strings.switchLanguage)
                                    }
                                    IconButton(
                                        onClick = {
                                            viewModel.setThemeMode(if (isDark) ThemeMode.LIGHT else ThemeMode.DARK)
                                        },
                                        modifier = Modifier.testTag("toggle_theme_button")
                                    ) {
                                        Icon(
                                            imageVector = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                            contentDescription = strings.switchTheme
                                        )
                                    }
                                }
                            )
                        },
                        bottomBar = {
                            if (!useNavRail) {
                                NavigationBar {
                                    navItems.forEach { (route, label, icon) ->
                                        NavigationBarItem(
                                            selected = currentRoute == route,
                                            onClick = { navigateTo(route) },
                                            icon = { Icon(icon, contentDescription = label) },
                                            label = { Text(label, maxLines = 1) },
                                            modifier = Modifier.testTag("nav_$route")
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (useNavRail) {
                                NavigationRail(modifier = Modifier.fillMaxHeight()) {
                                    navItems.forEach { (route, label, icon) ->
                                        NavigationRailItem(
                                            selected = currentRoute == route,
                                            onClick = { navigateTo(route) },
                                            icon = { Icon(icon, contentDescription = label) },
                                            label = { Text(label) },
                                            modifier = Modifier.testTag("rail_$route")
                                        )
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                NavHost(
                                    navController = navController,
                                    startDestination = ROUTE_DASHBOARD,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .widthIn(max = 860.dp)
                                ) {
                                    composable(ROUTE_DASHBOARD) {
                                        DashboardScreen(
                                            stats = stats,
                                            totalCollections = totalCollections,
                                            totalExpenses = totalExpenses,
                                            generators = generators,
                                            insights = smartInsights,
                                            activeStaff = activeStaff,
                                            onOpenMeterReading = {
                                                billingSubTab = 0
                                                navigateTo(ROUTE_BILLING)
                                            },
                                            onOpenPayment = {
                                                billingSubTab = 1
                                                navigateTo(ROUTE_BILLING)
                                            },
                                            onOpenBulkImport = {
                                                openBulkOnSubscribers = true
                                                navigateTo(ROUTE_SUBSCRIBERS)
                                            },
                                            onExportPdf = { viewModel.exportFinancialPdf() },
                                            onExportExcel = { viewModel.exportExcelWorkbook() },
                                            onOpenCustomerPortal = {
                                                viewModel.setPortalMode(PortalMode.CUSTOMER, preferences.customerMeterNumber)
                                            }
                                        )
                                    }

                                    composable(ROUTE_SUBSCRIBERS) {
                                        SubscribersScreen(
                                            subscribers = subscribers,
                                            totalCount = stats.totalSubscribers,
                                            zones = zones,
                                            searchQuery = searchQuery,
                                            selectedZone = selectedZone,
                                            selectedStatus = selectedStatus,
                                            bulkImportState = bulkImportState,
                                            showBulkSheetInitially = openBulkOnSubscribers,
                                            onDismissBulkInitial = { openBulkOnSubscribers = false },
                                            onSearchChange = viewModel::setSearchQuery,
                                            onZoneChange = viewModel::setSelectedZone,
                                            onStatusChange = viewModel::setSelectedStatus,
                                            onAddSubscriber = viewModel::addSubscriber,
                                            onImportCsvUri = viewModel::importCsvUri,
                                            onRun10kBenchmark = viewModel::run10kSubscribersBenchmark,
                                            onExportTemplate = viewModel::exportImportTemplate,
                                            onReadMeterFor = { sub ->
                                                preselectedMeter = sub.meterNumber
                                                billingSubTab = 0
                                                navigateTo(ROUTE_BILLING)
                                            },
                                            onCollectFor = { sub ->
                                                preselectedMeter = sub.meterNumber
                                                billingSubTab = 1
                                                navigateTo(ROUTE_BILLING)
                                            },
                                            onThermalPrint = { sub -> viewModel.openThermalReceiptForSubscriber(sub) },
                                            onPdfInvoice = { sub -> viewModel.shareSubscriberInvoicePdf(sub) },
                                            onSendWhatsApp = { sub -> viewModel.sendWhatsAppNotice(sub) },
                                            onSendSms = { sub -> viewModel.sendSmsNotice(sub) }
                                        )
                                    }

                                    composable(ROUTE_BILLING) {
                                        MetersAndBillingScreen(
                                            subscribers = subscribers,
                                            recentReadings = recentReadings,
                                            recentTransactions = recentTransactions,
                                            totalCollections = totalCollections,
                                            totalExpenses = totalExpenses,
                                            totalDebt = stats.totalDebt,
                                            preselectedMeter = preselectedMeter,
                                            initialSubTab = billingSubTab,
                                            onSubmitReading = viewModel::submitMeterReading,
                                            onCollectPayment = { m, a, g, r, n ->
                                                viewModel.collectPayment(m, a, g, r, n, fromCustomerPortal = false)
                                            },
                                            onAddExpense = viewModel::addExpense,
                                            onExportPdf = viewModel::exportFinancialPdf,
                                            onExportExcel = viewModel::exportExcelWorkbook,
                                            onThermalPrint = viewModel::openThermalReceiptForSubscriber,
                                            onSendWhatsApp = viewModel::sendWhatsAppNotice
                                        )
                                    }

                                    composable(ROUTE_OPERATIONS) {
                                        OperationsScreen(
                                            generators = generators,
                                            tickets = tickets,
                                            staffAccounts = staffAccounts,
                                            activeStaff = activeStaff,
                                            preferences = preferences,
                                            supportTickets = supportTickets,
                                            latestSupportReply = latestSupportReply,
                                            onToggleGenerator = viewModel::toggleGenerator,
                                            onAdvanceTicket = viewModel::advanceMaintenanceTicket,
                                            onAddTicket = viewModel::addMaintenanceTicket,
                                            onSwitchStaff = viewModel::switchStaffWithPin,
                                            onChangePin = viewModel::changeStaffPin,
                                            onUpdateStaff = viewModel::updateStaffPermissions,
                                            onAddStaff = viewModel::addStaffAccount,
                                            onThemeChange = viewModel::setThemeMode,
                                            onLanguageChange = viewModel::setLanguage,
                                            onUpdateTariff = viewModel::updateTariff,
                                            onAskSupport = { msg ->
                                                viewModel.askSupport(
                                                    senderName = activeStaff?.fullName ?: "المشغل",
                                                    meterNumber = "",
                                                    category = "TECHNICAL",
                                                    message = msg
                                                )
                                            },
                                            onOpenCustomerPortal = {
                                                viewModel.setPortalMode(PortalMode.CUSTOMER, preferences.customerMeterNumber)
                                            },
                                            onChangeAppPassword = { old, new, done ->
                                                scope.launch {
                                                    val ok = withContext(Dispatchers.Default) { appLock.changePassword(old, new) }
                                                    done(ok)
                                                }
                                            },
                                            onBackup = { backupLauncher.launch("alaqel-backup-${java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US).format(java.util.Date())}.db") },
                                            onRestore = { restoreLauncher.launch(arrayOf("*/*")) },
                                            onClearDemoData = viewModel::clearDemoData
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            thermalPreview?.let { preview ->
                ThermalReceiptDialog(
                    preview = preview,
                    pairedPrinters = pairedPrinters,
                    savedPrinterAddress = preferences.savedPrinterAddress,
                    onRefreshPrinters = viewModel::refreshPairedPrinters,
                    onPrintBluetooth = viewModel::printToBluetooth,
                    onSharePdf = {
                        viewModel.shareSubscriberInvoicePdf(preview.subscriber, preview.reading)
                    },
                    onDismiss = viewModel::closeThermalPreview
                )
            }
        }
    }
}
