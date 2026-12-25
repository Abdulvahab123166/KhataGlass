package com.khataglass.offline

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.khataglass.offline.ui.screens.HomeScreen
import com.khataglass.offline.ui.screens.LedgerScreen
import com.khataglass.offline.ui.screens.LockScreen
import com.khataglass.offline.ui.screens.PinMode
import com.khataglass.offline.ui.screens.ReportsScreen
import com.khataglass.offline.ui.screens.SettingsScreen
import com.khataglass.offline.ui.theme.AuroraBackground
import com.khataglass.offline.ui.theme.GlassBottomNavBar
import com.khataglass.offline.ui.theme.GlassIcons
import com.khataglass.offline.ui.theme.GlassNavItem
import com.khataglass.offline.ui.theme.KhataGlassTheme
import com.khataglass.offline.ui.viewmodel.AppViewModelFactory
import com.khataglass.offline.ui.viewmodel.HomeViewModel
import com.khataglass.offline.ui.viewmodel.LedgerViewModel
import com.khataglass.offline.ui.viewmodel.LedgerViewModelFactory
import com.khataglass.offline.ui.viewmodel.ReportsViewModel

private object Routes {
    const val HOME = "home"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"
    const val LEDGER = "ledger/{partyId}"
    fun ledger(partyId: Long) = "ledger/$partyId"
}

class MainActivity : AppCompatActivity() {

    private lateinit var app: KhataApp

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        app = application as KhataApp

        applyScreenshotFlag(app.preferences.hideScreenshots.value)

        setContent {
            val themeMode by app.preferences.themeMode.collectAsState()
            val bookName by app.preferences.bookName.collectAsState()
            val isPinEnabled by app.security.isPinEnabled.collectAsState()
            val biometricEnabled by app.preferences.biometricEnabled.collectAsState()
            val autoLock by app.preferences.autoLockDuration.collectAsState()

            var isLocked by remember { mutableStateOf(app.security.hasPin()) }
            var activePinOverlay by remember { mutableStateOf<PinMode?>(null) }

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner, autoLock, isPinEnabled) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_STOP -> {
                            app.security.markAppBackgrounded()
                        }
                        Lifecycle.Event.ON_START -> {
                            if (app.security.shouldLockOnResume(autoLock.millis)) {
                                isLocked = true
                            }
                            app.security.clearBackgroundMarker()
                        }
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            KhataGlassTheme(themeMode = themeMode) {
                when {
                    isLocked && isPinEnabled -> {
                        LockScreen(
                            mode = PinMode.UNLOCK,
                            securityManager = app.security,
                            biometricEnabled = biometricEnabled && app.security.isBiometricAvailable(),
                            onSuccess = { isLocked = false },
                            onRequestBiometric = {
                                showBiometricPrompt(
                                    onAuthenticated = { isLocked = false }
                                )
                            }
                        )
                    }
                    activePinOverlay != null -> {
                        val mode = activePinOverlay!!
                        LockScreen(
                            mode = mode,
                            securityManager = app.security,
                            biometricEnabled = false,
                            onSuccess = {
                                if (mode == PinMode.VERIFY_TO_DISABLE) {
                                    app.security.clearPin()
                                    app.preferences.setBiometricEnabled(false)
                                }
                                activePinOverlay = null
                            },
                            onCancel = { activePinOverlay = null }
                        )
                    }
                    else -> {
                        KhataMainContent(
                            app = app,
                            bookName = bookName,
                            isPinEnabled = isPinEnabled,
                            onLockNow = { if (isPinEnabled) isLocked = true },
                            onOpenPinSetup = { activePinOverlay = PinMode.SETUP },
                            onOpenPinDisable = { activePinOverlay = PinMode.VERIFY_TO_DISABLE },
                            onHideScreenshotsChanged = { applyScreenshotFlag(it) }
                        )
                    }
                }
            }
        }
    }

    private fun applyScreenshotFlag(hide: Boolean) {
        if (hide) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private fun showBiometricPrompt(onAuthenticated: () -> Unit) {
        val executor = ContextCompat.getMainExecutor(this)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onAuthenticated()
            }
        }
        val prompt = BiometricPrompt(this, executor, callback)
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(R.string.app_name))
            .setSubtitle(getString(R.string.biometric_prompt_subtitle))
            .setNegativeButtonText(getString(R.string.use_pin))
            .build()
        runCatching { prompt.authenticate(info) }
    }
}

@Composable
private fun KhataMainContent(
    app: KhataApp,
    bookName: String,
    isPinEnabled: Boolean,
    onLockNow: () -> Unit,
    onOpenPinSetup: () -> Unit,
    onOpenPinDisable: () -> Unit,
    onHideScreenshotsChanged: (Boolean) -> Unit
) {
    val navController = rememberNavController()
    val factory = remember { AppViewModelFactory(app) }
    val homeVm: HomeViewModel = viewModel(factory = factory)
    val reportsVm: ReportsViewModel = viewModel(factory = factory)

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: Routes.HOME
    val showBottomBar = currentRoute in setOf(Routes.HOME, Routes.REPORTS, Routes.SETTINGS)

    val navItems = listOf(
        GlassNavItem(Routes.HOME, stringResource(R.string.nav_ledger), GlassIcons.Book),
        GlassNavItem(Routes.REPORTS, stringResource(R.string.nav_reports), GlassIcons.Chart),
        GlassNavItem(Routes.SETTINGS, stringResource(R.string.nav_settings), GlassIcons.Sliders)
    )

    AuroraBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                enterTransition = { fadeIn(tween(220)) + slideInHorizontally(tween(240)) { it / 8 } },
                exitTransition = { fadeOut(tween(180)) },
                popEnterTransition = { fadeIn(tween(200)) },
                popExitTransition = { fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { it / 8 } }
            ) {
                composable(Routes.HOME) {
                    val state by homeVm.uiState.collectAsState()
                    HomeScreen(
                        uiState = state,
                        bookName = bookName,
                        isPinEnabled = isPinEnabled,
                        onSelectTab = homeVm::selectTab,
                        onSearchChange = homeVm::updateSearch,
                        onApplyFilter = { filter, sort ->
                            homeVm.setBalanceFilter(filter)
                            homeVm.setSortOrder(sort)
                        },
                        onResetFilter = homeVm::resetFilters,
                        onAddParty = { name, phone, type, address, note, dueDate ->
                            homeVm.saveParty(
                                name = name,
                                phone = phone,
                                type = type,
                                address = address,
                                note = note,
                                dueDateMillis = dueDate
                            )
                        },
                        onOpenLedger = { partyId ->
                            navController.navigate(Routes.ledger(partyId))
                        },
                        onOpenReports = {
                            navController.navigate(Routes.REPORTS) {
                                launchSingleTop = true
                                restoreState = true
                                popUpTo(Routes.HOME) { saveState = true }
                            }
                        },
                        onOpenSettings = {
                            navController.navigate(Routes.SETTINGS) {
                                launchSingleTop = true
                                restoreState = true
                                popUpTo(Routes.HOME) { saveState = true }
                            }
                        },
                        onLockNow = onLockNow
                    )
                }

                composable(Routes.REPORTS) {
                    val state by reportsVm.uiState.collectAsState()
                    ReportsScreen(
                        uiState = state,
                        bookName = bookName,
                        pdfGenerator = app.pdfGenerator,
                        onSelectPeriod = reportsVm::setPeriod,
                        onOpenLedger = { partyId ->
                            navController.navigate(Routes.ledger(partyId))
                        }
                    )
                }

                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        preferences = app.preferences,
                        securityManager = app.security,
                        backupManager = app.backupManager,
                        receiptStorage = app.receiptStorage,
                        onOpenPinSetup = onOpenPinSetup,
                        onOpenPinDisable = onOpenPinDisable,
                        onHideScreenshotsChanged = onHideScreenshotsChanged
                    )
                }

                composable(
                    route = Routes.LEDGER,
                    arguments = listOf(navArgument("partyId") { type = NavType.LongType })
                ) { entry ->
                    val partyId = entry.arguments?.getLong("partyId") ?: 0L
                    val ledgerVm: LedgerViewModel = viewModel(
                        key = "ledger_$partyId",
                        factory = LedgerViewModelFactory(app, partyId)
                    )
                    val state by ledgerVm.uiState.collectAsState()
                    LedgerScreen(
                        uiState = state,
                        bookName = bookName,
                        receiptStorage = app.receiptStorage,
                        pdfGenerator = app.pdfGenerator,
                        onBack = { navController.popBackStack() },
                        onSaveTransaction = { txId, type, amountPaise, note, receiptFileName, timestamp ->
                            ledgerVm.saveTransaction(
                                txId = txId,
                                type = type,
                                amountPaise = amountPaise,
                                note = note,
                                receiptFileName = receiptFileName,
                                timestampMillis = timestamp
                            )
                        },
                        onDeleteTransaction = ledgerVm::deleteTransaction,
                        onUpdateParty = { name, phone, type, address, note, dueDate ->
                            ledgerVm.updateParty(name, phone, type, address, note, dueDate)
                        },
                        onDeleteParty = {
                            ledgerVm.deleteParty { navController.popBackStack() }
                        },
                        onUpdateDueDate = ledgerVm::updateDueDate
                    )
                }
            }

            if (showBottomBar) {
                GlassBottomNavBar(
                    items = navItems,
                    currentRoute = currentRoute,
                    onSelect = { route ->
                        if (route != currentRoute) {
                            navController.navigate(route) {
                                launchSingleTop = true
                                restoreState = true
                                popUpTo(Routes.HOME) { saveState = true }
                            }
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                )
            }
        }
    }
}
