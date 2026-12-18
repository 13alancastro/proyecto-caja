package com.example

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.CajaRepository
import com.example.data.DailyRecord
import com.example.data.ThemeMode
import com.example.data.UserProfile
import com.example.data.WalletEntry
import com.example.export.PdfReportGenerator
import com.example.security.ThemePreferences
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.components.SettingsBottomSheet
import com.example.ui.screens.CajaTabScreen
import com.example.ui.screens.HistorialTabScreen
import com.example.ui.screens.MonedasTabScreen
import com.example.ui.screens.WalletTabScreen
import com.example.ui.security.SecurityLockScreen
import com.example.ui.security.WelcomeSetupScreen
import com.example.ui.theme.CajaTheme
import com.example.ui.viewmodel.CajaViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class CajaTab(
    val label: String,
    val icon: ImageVector
) {
    CAJA("Caja", Icons.Rounded.Payments),
    MONEDAS("Monedas", Icons.Rounded.MonetizationOn),
    WALLET("Wallet", Icons.Rounded.AccountBalanceWallet),
    HISTORIAL("Historial", Icons.Rounded.CalendarMonth)
}

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val themePrefs = ThemePreferences(applicationContext)
        setContent {
            val storedTheme by themePrefs.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.LIGHT)
            val isDark = when (storedTheme) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            CajaTheme(darkTheme = isDark) {
                AppContent(themePrefs = themePrefs, storedTheme = storedTheme, isDarkTheme = isDark)
            }
        }
    }
}

@Composable
private fun AppContent(
    themePrefs: ThemePreferences,
    storedTheme: ThemeMode,
    isDarkTheme: Boolean
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
            }
        )
    } else {
        val uid = user.uid
        val defaultName = user.displayName?.takeIf { it.isNotBlank() } ?: "Usuario"
        key(uid) {
            AuthenticatedCajaApp(
                currentUserId = uid,
                defaultGoogleName = defaultName,
                themePrefs = themePrefs,
                storedTheme = storedTheme,
                isDarkTheme = isDarkTheme
            )
        }
    }
}

@Composable
private fun AuthenticatedCajaApp(
    currentUserId: String,
    defaultGoogleName: String,
    themePrefs: ThemePreferences,
    storedTheme: ThemeMode,
    isDarkTheme: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: CajaViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                CajaViewModel(
                    repository = CajaRepository(db),
                    themePreferences = themePrefs,
                    currentUserId = currentUserId,
                    defaultGoogleName = defaultGoogleName
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val dailyRecordsState by viewModel.dailyRecordsState.collectAsStateWithLifecycle()
    val walletEntriesState by viewModel.walletEntriesState.collectAsStateWithLifecycle()
    val selectedDateKey by viewModel.selectedDateKey.collectAsStateWithLifecycle()
    val isUnlocked by viewModel.isUnlocked.collectAsStateWithLifecycle()
    val onboardingDismissed by viewModel.onboardingDismissed.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val filterPreset by viewModel.filterPreset.collectAsStateWithLifecycle()
    val customStartDate by viewModel.customStartDate.collectAsStateWithLifecycle()
    val customEndDate by viewModel.customEndDate.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    when (val state = profileState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.size(12.dp))
                    Text("Cargando tu Caja...", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "No se pudo conectar con Caja",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    Button(onClick = {
                        signOutUser(credentialManager, scope)
                    }) {
                        Text("Cerrar sesión")
                    }
                }
            }
        }
        is UiState.Success -> {
            val profile = state.data
            if (profile == null && !onboardingDismissed) {
                WelcomeSetupScreen(
                    initialName = defaultGoogleName,
                    onCompleteSetup = { name, pinEnabled, rawPin, bioEnabled ->
                        viewModel.completeOnboarding(
                            displayName = name,
                            pinEnabled = pinEnabled,
                            rawPin = rawPin,
                            biometricEnabled = bioEnabled,
                            currentTheme = storedTheme
                        )
                    }
                )
            } else {
                val activeProfile = profile ?: UserProfile(
                    userId = currentUserId,
                    displayName = defaultGoogleName
                )
                val requiresLock = activeProfile.pinEnabled || activeProfile.biometricEnabled
                if (requiresLock && !isUnlocked) {
                    SecurityLockScreen(
                        profile = activeProfile,
                        onUnlocked = { viewModel.unlockSession() },
                        onSignOut = { signOutUser(credentialManager, scope) }
                    )
                } else {
                    MainWorkspace(
                        profile = activeProfile,
                        dailyRecords = (dailyRecordsState as? UiState.Success)?.data ?: emptyList(),
                        walletEntries = (walletEntriesState as? UiState.Success)?.data ?: emptyList(),
                        selectedDateKey = selectedDateKey,
                        storedTheme = storedTheme,
                        isDarkTheme = isDarkTheme,
                        filterPreset = filterPreset,
                        customStartDate = customStartDate,
                        customEndDate = customEndDate,
                        snackbarHostState = snackbarHostState,
                        onSelectDateKey = viewModel::selectDateKey,
                        onToggleDarkMode = viewModel::updateThemeMode,
                        onUpdateName = viewModel::updateDisplayName,
                        onSaveSecurity = { pinEnabled, newPin, bioEnabled ->
                            viewModel.configureSecurity(
                                pinEnabled = pinEnabled,
                                newPin = newPin,
                                existingHash = activeProfile.pinHash,
                                existingSalt = activeProfile.pinSalt,
                                biometricEnabled = bioEnabled
                            )
                        },
                        onLockNow = viewModel::lockSession,
                        onSignOut = { signOutUser(credentialManager, scope) },
                        onSaveCash = viewModel::saveCashAmount,
                        onSaveCoins = viewModel::saveCoins,
                        onEditFullRecord = viewModel::editDailyRecord,
                        onDeleteRecord = viewModel::deleteDailyRecord,
                        onSaveWalletEntry = viewModel::saveWalletEntry,
                        onDeleteWalletEntry = viewModel::deleteWalletEntry,
                        onSelectFilterPreset = viewModel::setFilterPreset,
                        onSetCustomRange = viewModel::setCustomDateRange,
                        onExportPdf = { filtered, filterLabel ->
                            PdfReportGenerator.generateAndSharePdf(
                                context = context,
                                userName = activeProfile.displayName,
                                records = filtered,
                                filterLabel = filterLabel
                            ).onSuccess {
                                viewModel.showStatusMessage("PDF generado y listo para compartir")
                            }.onFailure { err ->
                                viewModel.showStatusMessage("Error al exportar PDF: ${err.localizedMessage}")
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MainWorkspace(
    profile: UserProfile,
    dailyRecords: List<DailyRecord>,
    walletEntries: List<WalletEntry>,
    selectedDateKey: String,
    storedTheme: ThemeMode,
    isDarkTheme: Boolean,
    filterPreset: com.example.ui.viewmodel.HistoryFilterPreset,
    customStartDate: String?,
    customEndDate: String?,
    snackbarHostState: SnackbarHostState,
    onSelectDateKey: (String) -> Unit,
    onToggleDarkMode: (ThemeMode) -> Unit,
    onUpdateName: (String) -> Unit,
    onSaveSecurity: (pinEnabled: Boolean, newPin: String?, biometricEnabled: Boolean) -> Unit,
    onLockNow: () -> Unit,
    onSignOut: () -> Unit,
    onSaveCash: (dateKey: String, cashCents: Long, note: String, savedToHistory: Boolean) -> Unit,
    onSaveCoins: (dateKey: String, counts: Map<String, Long>) -> Unit,
    onEditFullRecord: (
        dateKey: String,
        cashCents: Long,
        coinsCents: Long,
        walletCents: Long,
        coinCounts: Map<String, Long>,
        savedToHistory: Boolean,
        note: String
    ) -> Unit,
    onDeleteRecord: (dateKey: String) -> Unit,
    onSaveWalletEntry: (
        entryId: String?,
        oldDateKey: String?,
        dateKey: String,
        title: String,
        amountCents: Long,
        category: com.example.data.WalletCategory,
        note: String
    ) -> Unit,
    onDeleteWalletEntry: (entryId: String, dateKey: String) -> Unit,
    onSelectFilterPreset: (com.example.ui.viewmodel.HistoryFilterPreset) -> Unit,
    onSetCustomRange: (String, String) -> Unit,
    onExportPdf: (List<DailyRecord>, String) -> Unit
) {
    var activeTab by remember { mutableStateOf(CajaTab.CAJA) }
    var showSettings by remember { mutableStateOf(false) }

    // Return to primary Caja tab when pressing system Back from secondary tabs
    BackHandler(enabled = activeTab != CajaTab.CAJA) {
        activeTab = CajaTab.CAJA
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        CajaTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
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
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        Spacer(modifier = Modifier.size(12.dp))
                        CajaTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (activeTab) {
                        CajaTab.CAJA -> CajaTabScreen(
                            profile = profile,
                            selectedDateKey = selectedDateKey,
                            records = dailyRecords,
                            isDarkTheme = isDarkTheme,
                            onToggleDarkMode = onToggleDarkMode,
                            onOpenSettings = { showSettings = true },
                            onSaveCash = onSaveCash,
                            onEditFullRecord = onEditFullRecord,
                            onGoToCoins = { activeTab = CajaTab.MONEDAS },
                            onGoToWallet = { activeTab = CajaTab.WALLET }
                        )
                        CajaTab.MONEDAS -> MonedasTabScreen(
                            selectedDateKey = selectedDateKey,
                            records = dailyRecords,
                            onSaveCoins = onSaveCoins
                        )
                        CajaTab.WALLET -> WalletTabScreen(
                            selectedDateKey = selectedDateKey,
                            walletEntries = walletEntries,
                            onSaveWalletEntry = onSaveWalletEntry,
                            onDeleteWalletEntry = onDeleteWalletEntry
                        )
                        CajaTab.HISTORIAL -> HistorialTabScreen(
                            records = dailyRecords,
                            selectedDateKey = selectedDateKey,
                            filterPreset = filterPreset,
                            customStartDate = customStartDate,
                            customEndDate = customEndDate,
                            onSelectDateKey = onSelectDateKey,
                            onSelectFilterPreset = onSelectFilterPreset,
                            onSetCustomRange = onSetCustomRange,
                            onEditRecord = onEditFullRecord,
                            onDeleteRecord = onDeleteRecord,
                            onExportPdf = onExportPdf
                        )
                    }
                }
            }
        }
    }

    if (showSettings) {
        SettingsBottomSheet(
            profile = profile,
            currentThemeMode = storedTheme,
            onDismiss = { showSettings = false },
            onUpdateName = onUpdateName,
            onSelectTheme = onToggleDarkMode,
            onSaveSecurity = onSaveSecurity,
            onLockNow = onLockNow,
            onSignOut = {
                showSettings = false
                onSignOut()
            }
        )
    }
}
