package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TextButton
import com.example.auth.BiometricCryptoManager
import com.example.auth.BiometricOutcome
import com.example.auth.PinSecurity
import com.example.auth.configureAppCheck
import com.example.auth.signOut
import com.example.data.AppLanguage
import com.example.data.AppScreen
import com.example.data.BiasharaRepository
import com.example.data.BusinessAnalytics
import com.example.data.TransactionRecord
import com.example.data.stringsFor
import com.example.ui.AiCoachViewModel
import com.example.ui.AuthScreen
import com.example.ui.BiasharaViewModel
import com.example.ui.PinLockScreen
import com.example.ui.screens.AiCoachScreen
import com.example.ui.components.TransactionFormDialog
import com.example.ui.screens.AssetsScreen
import com.example.ui.screens.CapitalScreen
import com.example.ui.screens.CashFlowScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LiabilitiesScreen
import com.example.ui.screens.PaymentAccountsScreen
import com.example.ui.screens.PrivacyPolicyScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.ReviewInboxScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SimulatePaymentScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.theme.BiasharaTheme
import com.example.ui.theme.EmeraldPrimary
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : FragmentActivity() {
    private var backgroundedAtMs: Long = 0L
    private var autoLockTrigger by mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure Firebase App Check before any UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)
        // Hide app content in recent-apps switcher in release builds;
        // skip in debug so the Streaming Emulator preview can render the screen.
        if (!BuildConfig.DEBUG) {
            window.setFlags(
                WindowManager.LayoutParams.FLAG_SECURE,
                WindowManager.LayoutParams.FLAG_SECURE
            )
        }
        enableEdgeToEdge()
        setContent {
            BiasharaTheme {
                AppContent(autoLockTrigger = autoLockTrigger)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        backgroundedAtMs = System.currentTimeMillis()
    }

    override fun onResume() {
        super.onResume()
        if (backgroundedAtMs > 0L) {
            val timeoutMs = PinSecurity.getAutoLockMinutes(this) * 60L * 1000L
            if (System.currentTimeMillis() - backgroundedAtMs >= timeoutMs) {
                autoLockTrigger++
            }
            backgroundedAtMs = 0L
        }
    }
}

@Composable
private fun AppContent(autoLockTrigger: Int) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var preAuthLanguage by remember { mutableStateOf(AppLanguage.SW) }
    var pendingBusinessName by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (currentUser == null) {
        AuthScreen(
            language = preAuthLanguage,
            onToggleLanguage = {
                preAuthLanguage = if (preAuthLanguage == AppLanguage.SW) AppLanguage.EN else AppLanguage.SW
            },
            onAuthSuccess = { bizName ->
                pendingBusinessName = bizName
                currentUser = Firebase.auth.currentUser
            }
        )
    } else {
        val uid = currentUser!!.uid
        val displayName = currentUser!!.displayName
        val userEmail = currentUser!!.email
        key(uid) {
            AuthenticatedBiasharaApp(
                currentUserId = uid,
                userDisplayName = displayName,
                userEmail = userEmail,
                initialBusinessName = pendingBusinessName,
                autoLockTrigger = autoLockTrigger
            )
        }
    }
}

private data class NavDest(val screen: AppScreen, val label: String, val icon: ImageVector)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedBiasharaApp(
    currentUserId: String,
    userDisplayName: String?,
    userEmail: String?,
    initialBusinessName: String?,
    autoLockTrigger: Int
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val resolvedName = remember(userDisplayName) {
        userDisplayName?.takeIf { it.isNotBlank() } ?: PinSecurity.getDisplayName(context)
    }
    val resolvedPhone = remember(userEmail) {
        PinSecurity.getRememberedPhone(context).takeIf { it.isNotBlank() }
            ?: userEmail?.substringBefore("@")
    }

    val vm: BiasharaViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                BiasharaViewModel(BiasharaRepository(context.applicationContext))
            }
        }
    )

    val coachVm: AiCoachViewModel = viewModel(
        key = "coach_$currentUserId",
        factory = viewModelFactory {
            initializer {
                AiCoachViewModel(context.applicationContext)
            }
        }
    )

    val currentScreen by vm.currentScreen.collectAsStateWithLifecycle()
    val language by vm.language.collectAsStateWithLifecycle()
    val period by vm.period.collectAsStateWithLifecycle()
    val businesses by vm.businesses.collectAsStateWithLifecycle()
    val activeBusiness by vm.activeBusiness.collectAsStateWithLifecycle()
    val transactions by vm.transactions.collectAsStateWithLifecycle()
    val capitalEntries by vm.capitalEntries.collectAsStateWithLifecycle()
    val assets by vm.assets.collectAsStateWithLifecycle()
    val liabilities by vm.liabilities.collectAsStateWithLifecycle()
    val paymentAccounts by vm.paymentAccounts.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val summary by vm.summary.collectAsStateWithLifecycle()
    val importedTransactions = remember(transactions) {
        transactions.filter { it.status == "imported" }
    }
    val isUnlocked by vm.isUnlocked.collectAsStateWithLifecycle()
    val errorBanner by vm.errorBanner.collectAsStateWithLifecycle()

    val strings = remember(language) { stringsFor(language) }
    val snackbarHostState = remember { SnackbarHostState() }

    var showTxDialog by remember { mutableStateOf(false) }
    var txDialogInitialType by remember { mutableStateOf("income") }
    var editingTx by remember { mutableStateOf<TransactionRecord?>(null) }

    LaunchedEffect(businesses) {
        if (businesses.isEmpty()) vm.ensureDefaultBusinessExists(initialBusinessName)
    }

    LaunchedEffect(autoLockTrigger) {
        if (autoLockTrigger > 0) vm.lockApp()
    }

    LaunchedEffect(Unit) {
        vm.message.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }

    LaunchedEffect(errorBanner) {
        errorBanner?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearError()
        }
    }

    var showBiometricEnrollDialog by remember {
        mutableStateOf(
            BiometricCryptoManager.isBiometricAvailable(context) &&
                !PinSecurity.isBiometricEnabled(context) &&
                !PinSecurity.hasOfferedBiometric(context)
        )
    }

    if (!isUnlocked && settings?.pinEnabled == true) {
        PinLockScreen(
            strings = strings,
            onVerifyPin = vm::verifyPin,
            onBiometricUnlocked = vm::unlockWithBiometric
        )
        return
    }

    if (showBiometricEnrollDialog) {
        val fragmentActivity = context as? FragmentActivity
        val isSw = strings.isSwahili
        AlertDialog(
            onDismissRequest = {
                PinSecurity.markOfferedBiometric(context)
                showBiometricEnrollDialog = false
            },
            title = {
                Text(if (isSw) "Washa alama ya kidole/uso?" else "Enable fingerprint / face unlock?")
            },
            text = {
                Text(
                    if (isSw)
                        "Fungua Biashara Yangu kwa haraka zaidi. Vitendo nyeti (kubadili PIN, kufuta akaunti) vitaendelea kuhitaji PIN yako."
                    else
                        "Unlock Biashara Yangu faster. Sensitive actions (changing PIN, deleting account) will always still require your PIN."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showBiometricEnrollDialog = false
                        if (fragmentActivity != null) {
                            BiometricCryptoManager.enrollWithPrompt(fragmentActivity, isSw) { _, _ ->
                                PinSecurity.markOfferedBiometric(context)
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) {
                    Text(if (isSw) "Washa" else "Enable")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        PinSecurity.markOfferedBiometric(context)
                        showBiometricEnrollDialog = false
                    }
                ) {
                    Text(if (isSw) "Si sasa" else "Not now")
                }
            }
        )
    }

    if (currentScreen != AppScreen.DASHBOARD) {
        BackHandler { vm.navigateTo(AppScreen.DASHBOARD) }
    }

    val navDestinations = remember(strings) {
        listOf(
            NavDest(AppScreen.DASHBOARD, strings.navHome, Icons.Rounded.Home),
            NavDest(AppScreen.TRANSACTIONS, strings.navTx, Icons.AutoMirrored.Rounded.ReceiptLong),
            NavDest(AppScreen.ASSETS, strings.navAssets, Icons.Rounded.Inventory2),
            NavDest(AppScreen.LIABILITIES, strings.navDebts, Icons.Rounded.CreditCard),
            NavDest(AppScreen.SETTINGS, strings.settings, Icons.Rounded.Settings)
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = activeBusiness?.name ?: strings.appName,
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = { vm.navigateTo(AppScreen.AI_COACH) },
                            modifier = Modifier.testTag("topbar_ai_coach_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = if (strings.isSwahili) "Mshauri wa Biashara" else "AI Business Coach",
                                tint = EmeraldPrimary
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.CloudDone,
                            contentDescription = if (strings.isSwahili) "Imehifadhiwa" else "Synced",
                            tint = EmeraldPrimary,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                        IconButton(
                            onClick = vm::toggleLanguage,
                            modifier = Modifier.testTag("topbar_language_toggle")
                        ) {
                            Icon(Icons.Rounded.Language, contentDescription = strings.language)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        navDestinations.forEach { dest ->
                            val selected = currentScreen == dest.screen ||
                                (dest.screen == AppScreen.DASHBOARD && currentScreen in listOf(
                                    AppScreen.CAPITAL, AppScreen.CASH_FLOW, AppScreen.REPORTS,
                                    AppScreen.PAYMENT_ACCOUNTS, AppScreen.REVIEW_INBOX, AppScreen.SIMULATE_PAYMENT,
                                    AppScreen.PRIVACY_POLICY, AppScreen.AI_COACH
                                ))
                            NavigationBarItem(
                                selected = selected,
                                onClick = { vm.navigateTo(dest.screen) },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = EmeraldPrimary,
                                    selectedTextColor = EmeraldPrimary
                                ),
                                modifier = Modifier.testTag("nav_${dest.screen.name.lowercase()}")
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
                if (useRail) {
                    NavigationRail {
                        navDestinations.forEach { dest ->
                            NavigationRailItem(
                                selected = currentScreen == dest.screen,
                                onClick = { vm.navigateTo(dest.screen) },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (currentScreen) {
                        AppScreen.DASHBOARD -> DashboardScreen(
                            businessName = activeBusiness?.name ?: strings.appName,
                            summary = summary,
                            period = period,
                            strings = strings,
                            onSelectPeriod = vm::selectPeriod,
                            onAddIncome = {
                                editingTx = null
                                txDialogInitialType = "income"
                                showTxDialog = true
                            },
                            onAddExpense = {
                                editingTx = null
                                txDialogInitialType = "expense"
                                showTxDialog = true
                            },
                            onNavigate = vm::navigateTo,
                            pendingReviewCount = importedTransactions.size,
                            userDisplayName = resolvedName
                        )

                        AppScreen.PAYMENT_ACCOUNTS -> PaymentAccountsScreen(
                            accounts = paymentAccounts,
                            strings = strings,
                            onAddAccount = { label, provider, number, aggregator ->
                                vm.savePaymentAccount(null, label, provider, number, aggregator, "connected")
                            },
                            onDisconnect = vm::disconnectPaymentAccount,
                            onSimulateWebhook = { acc -> vm.simulateSandboxWebhook(acc, 50000.0) },
                            onImportSms = vm::importFromSms,
                            onOpenSimulator = if (com.example.data.ClickPesaWebhookSimulator.isEnabled()) {
                                { vm.navigateTo(AppScreen.SIMULATE_PAYMENT) }
                            } else null
                        )

                        AppScreen.SIMULATE_PAYMENT -> SimulatePaymentScreen(
                            businessId = activeBusiness?.id ?: "default",
                            strings = strings,
                            onDispatchWebhook = vm::dispatchSimulatedWebhook
                        )

                        AppScreen.REVIEW_INBOX -> ReviewInboxScreen(
                            importedTransactions = importedTransactions,
                            strings = strings,
                            onReview = vm::reviewImportedTransaction,
                            onDelete = vm::deleteTransaction,
                            onOpenConnectPayments = { vm.navigateTo(AppScreen.PAYMENT_ACCOUNTS) }
                        )

                        AppScreen.TRANSACTIONS -> TransactionsScreen(
                            transactions = transactions,
                            strings = strings,
                            onAddClick = { type ->
                                editingTx = null
                                txDialogInitialType = type
                                showTxDialog = true
                            },
                            onEditClick = { tx ->
                                editingTx = tx
                                txDialogInitialType = tx.type
                                showTxDialog = true
                            },
                            onDelete = vm::deleteTransaction
                        )

                        AppScreen.CAPITAL -> CapitalScreen(
                            entries = capitalEntries,
                            totalCapital = summary.totalCapital,
                            strings = strings,
                            onSave = { entryType, amount, date, note ->
                                vm.saveCapital(null, entryType, amount, date, note)
                            },
                            onDelete = vm::deleteCapital
                        )

                        AppScreen.ASSETS -> AssetsScreen(
                            assets = assets,
                            strings = strings,
                            onSave = { id, name, type, value, qty, thresh, date, note ->
                                vm.saveAsset(id, name, type, value, qty, thresh, date, note)
                            },
                            onDelete = vm::deleteAsset
                        )

                        AppScreen.LIABILITIES -> LiabilitiesScreen(
                            liabilities = liabilities,
                            totalAssets = summary.totalAssets,
                            cashBalance = summary.cashBalance,
                            strings = strings,
                            onSave = { id, name, type, amt, paid, due, pays, note ->
                                vm.saveLiability(id, name, type, amt, paid, due, pays, note)
                            },
                            onRecordPayment = vm::recordLiabilityPayment,
                            onDelete = vm::deleteLiability
                        )

                        AppScreen.CASH_FLOW -> CashFlowScreen(
                            summary = summary,
                            strings = strings
                        )

                        AppScreen.REPORTS -> ReportsScreen(
                            businessName = activeBusiness?.name ?: strings.appName,
                            summary = summary,
                            transactions = transactions,
                            period = period,
                            strings = strings,
                            onSelectPeriod = vm::selectPeriod
                        )

                        AppScreen.PRIVACY_POLICY -> PrivacyPolicyScreen(strings = strings)

                        AppScreen.AI_COACH -> {
                            val aggregates = remember(transactions, summary, strings.isSwahili) {
                                BusinessAnalytics.compute(transactions, summary, strings.isSwahili)
                            }
                            AiCoachScreen(
                                businessId = activeBusiness?.id ?: "default",
                                aggregates = aggregates,
                                strings = strings,
                                coachVm = coachVm
                            )
                        }

                        AppScreen.SETTINGS -> SettingsScreen(
                            businesses = businesses,
                            activeBusiness = activeBusiness,
                            settings = settings,
                            language = language,
                            userPhone = resolvedPhone,
                            strings = strings,
                            onSelectBusiness = vm::selectBusiness,
                            onAddBusiness = vm::addBusiness,
                            onToggleLanguage = vm::toggleLanguage,
                            onSavePin = vm::savePinSettings,
                            onLockNow = vm::lockApp,
                            onOpenPrivacyPolicy = { vm.navigateTo(AppScreen.PRIVACY_POLICY) },
                            onSignOut = { signOut(context, scope) }
                        )
                    }
                }
            }
        }
    }

    if (showTxDialog) {
        TransactionFormDialog(
            initialType = txDialogInitialType,
            existing = editingTx,
            strings = strings,
            onSave = { type, amount, category, date, method, note ->
                vm.saveTransaction(editingTx?.id, type, amount, category, date, method, note)
                showTxDialog = false
                editingTx = null
            },
            onDismiss = {
                showTxDialog = false
                editingTx = null
            }
        )
    }
}
