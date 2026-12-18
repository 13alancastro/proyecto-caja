package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CajaRepository
import com.example.data.CoinDenomination
import com.example.data.DailyRecord
import com.example.data.ThemeMode
import com.example.data.UserProfile
import com.example.data.WalletCategory
import com.example.data.WalletEntry
import com.example.security.PinSecurityHelper
import com.example.security.ThemePreferences
import com.example.ui.components.CurrencyUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class HistoryFilterPreset(val label: String) {
    ALL("Todo"),
    TODAY("Hoy"),
    LAST_7_DAYS("7 días"),
    THIS_MONTH("Este mes"),
    CUSTOM("Rango")
}

class CajaViewModel(
    private val repository: CajaRepository,
    private val themePreferences: ThemePreferences,
    private val currentUserId: String,
    private val defaultGoogleName: String
) : ViewModel() {

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing profile", rootError)
            emit(UiState.Error(rootError.message ?: "Error al cargar el perfil"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val dailyRecordsState: StateFlow<UiState<List<DailyRecord>>> = repository.observeDailyRecords(currentUserId)
        .map<List<DailyRecord>, UiState<List<DailyRecord>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing daily records", rootError)
            emit(UiState.Error(rootError.message ?: "Error al cargar registros de caja"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val walletEntriesState: StateFlow<UiState<List<WalletEntry>>> = repository.observeWalletEntries(currentUserId)
        .map<List<WalletEntry>, UiState<List<WalletEntry>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing wallet entries", rootError)
            emit(UiState.Error(rootError.message ?: "Error al cargar wallet"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _selectedDateKey = MutableStateFlow(CurrencyUtils.todayDateKey())
    val selectedDateKey: StateFlow<String> = _selectedDateKey.asStateFlow()

    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    private val _onboardingDismissed = MutableStateFlow(false)
    val onboardingDismissed: StateFlow<Boolean> = _onboardingDismissed.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _filterPreset = MutableStateFlow(HistoryFilterPreset.ALL)
    val filterPreset: StateFlow<HistoryFilterPreset> = _filterPreset.asStateFlow()

    private val _customStartDate = MutableStateFlow<String?>(null)
    val customStartDate: StateFlow<String?> = _customStartDate.asStateFlow()

    private val _customEndDate = MutableStateFlow<String?>(null)
    val customEndDate: StateFlow<String?> = _customEndDate.asStateFlow()

    fun selectDateKey(dateKey: String) {
        _selectedDateKey.value = dateKey
    }

    fun unlockSession() {
        _isUnlocked.value = true
    }

    fun lockSession() {
        _isUnlocked.value = false
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun showStatusMessage(msg: String) {
        _statusMessage.value = msg
    }

    fun setFilterPreset(preset: HistoryFilterPreset) {
        _filterPreset.value = preset
    }

    fun setCustomDateRange(start: String, end: String) {
        if (start <= end) {
            _customStartDate.value = start
            _customEndDate.value = end
        } else {
            _customStartDate.value = end
            _customEndDate.value = start
        }
        _filterPreset.value = HistoryFilterPreset.CUSTOM
    }

    fun completeOnboarding(
        displayName: String,
        pinEnabled: Boolean,
        rawPin: String,
        biometricEnabled: Boolean,
        currentTheme: ThemeMode
    ) {
        viewModelScope.launch {
            repository.ensureUserProfile(displayName, currentTheme).onFailure {
                _statusMessage.value = "No se pudo crear el perfil: ${it.localizedMessage}"
                return@launch
            }
            repository.updateDisplayName(displayName)
            if (pinEnabled && rawPin.length == 4) {
                val salt = PinSecurityHelper.generateSalt()
                val hash = PinSecurityHelper.hashPin(rawPin, salt)
                repository.updateSecuritySettings(
                    pinEnabled = true,
                    pinHash = hash,
                    pinSalt = salt,
                    biometricEnabled = biometricEnabled
                )
            } else {
                repository.updateSecuritySettings(
                    pinEnabled = false,
                    pinHash = "",
                    pinSalt = "",
                    biometricEnabled = biometricEnabled
                )
            }
            _onboardingDismissed.value = true
            _isUnlocked.value = true
            _statusMessage.value = "¡Listo, $displayName! Tu Caja está configurada."
        }
    }

    fun updateDisplayName(name: String) {
        viewModelScope.launch {
            repository.updateDisplayName(name).onSuccess {
                _statusMessage.value = "Nombre actualizado"
            }.onFailure {
                _statusMessage.value = "Error al guardar nombre: ${it.localizedMessage}"
            }
        }
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            themePreferences.setThemeMode(mode)
            repository.updateThemeMode(mode)
        }
    }

    fun configureSecurity(
        pinEnabled: Boolean,
        newPin: String?,
        existingHash: String,
        existingSalt: String,
        biometricEnabled: Boolean
    ) {
        viewModelScope.launch {
            val finalHash: String
            val finalSalt: String
            if (!pinEnabled) {
                finalHash = ""
                finalSalt = ""
            } else if (!newPin.isNullOrBlank()) {
                finalSalt = PinSecurityHelper.generateSalt()
                finalHash = PinSecurityHelper.hashPin(newPin, finalSalt)
            } else {
                finalHash = existingHash
                finalSalt = existingSalt
            }

            repository.updateSecuritySettings(
                pinEnabled = pinEnabled,
                pinHash = finalHash,
                pinSalt = finalSalt,
                biometricEnabled = biometricEnabled
            ).onSuccess {
                _statusMessage.value = "Configuración de seguridad guardada"
            }.onFailure {
                _statusMessage.value = "Error al actualizar seguridad: ${it.localizedMessage}"
            }
        }
    }

    fun saveCashAmount(dateKey: String, cashCents: Long, note: String, savedToHistory: Boolean) {
        viewModelScope.launch {
            repository.saveOrUpdateDailyCash(dateKey, cashCents, note, savedToHistory)
                .onSuccess {
                    _statusMessage.value = if (savedToHistory) {
                        "Cierre diario guardado en el historial"
                    } else {
                        "Monto en Caja actualizado"
                    }
                }
                .onFailure {
                    _statusMessage.value = "Error al guardar en Caja: ${it.localizedMessage}"
                }
        }
    }

    fun saveCoins(dateKey: String, counts: Map<String, Long>) {
        viewModelScope.launch {
            val totalCoins = CoinDenomination.calculateTotalCents(counts)
            repository.saveOrUpdateDailyCoins(dateKey, counts, totalCoins)
                .onSuccess {
                    _statusMessage.value = "Monedas guardadas en Caja (${CurrencyUtils.formatCents(totalCoins)})"
                }
                .onFailure {
                    _statusMessage.value = "Error al guardar monedas: ${it.localizedMessage}"
                }
        }
    }

    fun editDailyRecord(
        dateKey: String,
        cashCents: Long,
        coinsCents: Long,
        walletCents: Long,
        coinCounts: Map<String, Long>,
        savedToHistory: Boolean,
        note: String
    ) {
        viewModelScope.launch {
            repository.editDailyRecordFull(
                dateKey = dateKey,
                cashCents = cashCents,
                coinsCents = coinsCents,
                walletCents = walletCents,
                coinCounts = coinCounts,
                savedToHistory = savedToHistory,
                note = note
            ).onSuccess {
                _statusMessage.value = "Registro del ${CurrencyUtils.formatShortDateDisplay(dateKey)} actualizado"
            }.onFailure {
                _statusMessage.value = "Error al actualizar registro: ${it.localizedMessage}"
            }
        }
    }

    fun deleteDailyRecord(dateKey: String) {
        viewModelScope.launch {
            repository.deleteDailyRecord(dateKey)
                .onSuccess { _statusMessage.value = "Registro eliminado" }
                .onFailure { _statusMessage.value = "Error al eliminar: ${it.localizedMessage}" }
        }
    }

    fun saveWalletEntry(
        entryId: String?,
        oldDateKey: String?,
        dateKey: String,
        title: String,
        amountCents: Long,
        category: WalletCategory,
        note: String
    ) {
        viewModelScope.launch {
            repository.saveWalletEntry(
                entryId = entryId,
                oldDateKey = oldDateKey,
                dateKey = dateKey,
                title = title,
                amountCents = amountCents,
                category = category,
                note = note
            ).onSuccess {
                _statusMessage.value = "Wallet guardada y sumada al recaudo de Caja"
            }.onFailure {
                _statusMessage.value = "Error al guardar Wallet: ${it.localizedMessage}"
            }
        }
    }

    fun deleteWalletEntry(entryId: String, dateKey: String) {
        viewModelScope.launch {
            repository.deleteWalletEntry(entryId, dateKey)
                .onSuccess { _statusMessage.value = "Movimiento eliminado de Wallet y Caja" }
                .onFailure { _statusMessage.value = "Error al eliminar Wallet: ${it.localizedMessage}" }
        }
    }

    private companion object {
        const val TAG = "CajaViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
