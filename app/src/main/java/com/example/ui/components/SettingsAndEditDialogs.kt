package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.DailyRecord
import com.example.data.ThemeMode
import com.example.data.UserProfile
import com.example.security.BiometricAuthHelper
import com.example.security.BiometricStatus

@Composable
fun AddOrSetCashDialog(
    dateKey: String,
    currentCashCents: Long,
    currentNote: String,
    isAddMode: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (newCashCents: Long, note: String, saveHistory: Boolean) -> Unit
) {
    var amountInput by remember {
        mutableStateOf(if (isAddMode) "" else CurrencyUtils.formatCentsForInput(currentCashCents))
    }
    var noteInput by remember { mutableStateOf(currentNote) }
    var saveHistory by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isAddMode) "Agregar dinero a Caja" else "Editar efectivo en Caja",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Fecha: ${CurrencyUtils.formatDateDisplay(dateKey)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = it
                        errorMsg = null
                    },
                    label = {
                        Text(if (isAddMode) "Monto a sumar ($)" else "Nuevo monto en Caja ($)")
                    },
                    placeholder = { Text("0.00") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cash_amount_input")
                )
                if (isAddMode && currentCashCents > 0L) {
                    val parsed = CurrencyUtils.parseAmountToCents(amountInput) ?: 0L
                    Text(
                        text = "Nuevo efectivo proyectado: ${CurrencyUtils.formatCents(currentCashCents + parsed)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                OutlinedTextField(
                    value = noteInput,
                    onValueChange = { noteInput = it.take(200) },
                    label = { Text("Nota opcional") },
                    placeholder = { Text("Ej. Ventas del turno") },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("cash_note_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Guardar cierre diario en historial",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = saveHistory,
                        onCheckedChange = { saveHistory = it },
                        modifier = Modifier.testTag("cash_save_history_switch")
                    )
                }
                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = CurrencyUtils.parseAmountToCents(amountInput)
                    if (parsed == null || (isAddMode && parsed <= 0L)) {
                        errorMsg = "Ingresa un monto válido mayor o igual a 0."
                        return@Button
                    }
                    val finalCash = if (isAddMode) currentCashCents + parsed else parsed
                    onConfirm(finalCash, noteInput, saveHistory)
                },
                modifier = Modifier.testTag("confirm_cash_dialog_button")
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun EditDailyRecordDialog(
    record: DailyRecord,
    onDismiss: () -> Unit,
    onSave: (
        cashCents: Long,
        coinsCents: Long,
        walletCents: Long,
        savedToHistory: Boolean,
        note: String
    ) -> Unit
) {
    var cashText by remember { mutableStateOf(CurrencyUtils.formatCentsForInput(record.cashCents)) }
    var coinsText by remember { mutableStateOf(CurrencyUtils.formatCentsForInput(record.coinsCents)) }
    var walletText by remember { mutableStateOf(CurrencyUtils.formatCentsForInput(record.walletCents)) }
    var noteText by remember { mutableStateOf(record.note) }
    var savedToHistory by remember { mutableStateOf(record.savedToHistory) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Editar registro del día",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = CurrencyUtils.formatDateDisplay(record.dateKey),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = cashText,
                    onValueChange = { cashText = it; errorMsg = null },
                    label = { Text("Efectivo en Caja ($)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_record_cash_input")
                )
                OutlinedTextField(
                    value = coinsText,
                    onValueChange = { coinsText = it; errorMsg = null },
                    label = { Text("Monedas ($)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_record_coins_input")
                )
                OutlinedTextField(
                    value = walletText,
                    onValueChange = { walletText = it; errorMsg = null },
                    label = { Text("Wallet ($)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_record_wallet_input")
                )
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it.take(200) },
                    label = { Text("Notas") },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_record_note_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Marcado como cierre diario", style = MaterialTheme.typography.bodyMedium)
                    Switch(
                        checked = savedToHistory,
                        onCheckedChange = { savedToHistory = it }
                    )
                }
                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cash = CurrencyUtils.parseAmountToCents(cashText)
                    val coins = CurrencyUtils.parseAmountToCents(coinsText)
                    val wallet = CurrencyUtils.parseAmountToCents(walletText)
                    if (cash == null || coins == null || wallet == null) {
                        errorMsg = "Revisa que todos los montos sean números válidos."
                        return@Button
                    }
                    onSave(cash, coins, wallet, savedToHistory, noteText)
                },
                modifier = Modifier.testTag("save_edited_record_button")
            ) {
                Text("Guardar cambios")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsBottomSheet(
    profile: UserProfile,
    currentThemeMode: ThemeMode,
    onDismiss: () -> Unit,
    onUpdateName: (String) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSaveSecurity: (pinEnabled: Boolean, newPin: String?, biometricEnabled: Boolean) -> Unit,
    onLockNow: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val biometricStatus = remember(context) { BiometricAuthHelper.checkBiometricStatus(context) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var nameInput by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    var pinEnabled by remember(profile.pinEnabled) { mutableStateOf(profile.pinEnabled) }
    var changePinMode by remember { mutableStateOf(false) }
    var newPinInput by remember { mutableStateOf("") }
    var confirmPinInput by remember { mutableStateOf("") }
    var biometricEnabled by remember(profile.biometricEnabled) { mutableStateOf(profile.biometricEnabled) }
    var securityError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Perfil, Apariencia y Seguridad",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            // User name
            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it.take(50) },
                label = { Text("Tu nombre en el saludo") },
                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                singleLine = true,
                trailingIcon = {
                    TextButton(
                        onClick = {
                            if (nameInput.isNotBlank()) onUpdateName(nameInput.trim())
                        },
                        modifier = Modifier.testTag("settings_save_name_button")
                    ) {
                        Text("Guardar")
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_name_input")
            )

            HorizontalDivider()

            // Theme selector
            Text(
                text = "Tema de la aplicación",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemeMode.entries.forEach { mode ->
                    val icon = when (mode) {
                        ThemeMode.LIGHT -> Icons.Rounded.LightMode
                        ThemeMode.DARK -> Icons.Rounded.DarkMode
                        ThemeMode.SYSTEM -> Icons.Rounded.SettingsBrightness
                    }
                    FilterChip(
                        selected = currentThemeMode == mode,
                        onClick = { onSelectTheme(mode) },
                        label = { Text(mode.label) },
                        leadingIcon = { Icon(icon, contentDescription = null) },
                        modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                    )
                }
            }

            HorizontalDivider()

            // Security section
            Text(
                text = "Seguridad de acceso",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Bloqueo con PIN (4 dígitos)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (profile.pinEnabled) "PIN activo" else "Desactivado",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = pinEnabled,
                            onCheckedChange = { checked ->
                                pinEnabled = checked
                                securityError = null
                                if (checked && profile.pinHash.isBlank()) {
                                    changePinMode = true
                                } else if (!checked) {
                                    changePinMode = false
                                }
                            },
                            modifier = Modifier.testTag("settings_pin_switch")
                        )
                    }

                    if (pinEnabled && profile.pinHash.isNotBlank() && !changePinMode) {
                        TextButton(
                            onClick = { changePinMode = true },
                            modifier = Modifier.testTag("settings_change_pin_button")
                        ) {
                            Text("Cambiar PIN actual")
                        }
                    }

                    if (pinEnabled && (changePinMode || profile.pinHash.isBlank())) {
                        OutlinedTextField(
                            value = newPinInput,
                            onValueChange = { v ->
                                if (v.all { it.isDigit() } && v.length <= 4) {
                                    newPinInput = v
                                    securityError = null
                                }
                            },
                            label = { Text("Nuevo PIN (4 dígitos)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_new_pin_input")
                        )
                        OutlinedTextField(
                            value = confirmPinInput,
                            onValueChange = { v ->
                                if (v.all { it.isDigit() } && v.length <= 4) {
                                    confirmPinInput = v
                                    securityError = null
                                }
                            },
                            label = { Text("Confirmar PIN") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_confirm_pin_input")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Fingerprint,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Huella o reconocimiento facial",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Text(
                                text = when (biometricStatus) {
                                    BiometricStatus.AVAILABLE -> "Disponible en este dispositivo"
                                    BiometricStatus.NONE_ENROLLED -> "Registra tu huella o rostro en Ajustes del teléfono"
                                    BiometricStatus.UNAVAILABLE -> "Sensor biométrico no disponible"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = biometricEnabled,
                            enabled = biometricStatus == BiometricStatus.AVAILABLE,
                            onCheckedChange = { biometricEnabled = it },
                            modifier = Modifier.testTag("settings_bio_switch")
                        )
                    }

                    if (securityError != null) {
                        Text(
                            text = securityError!!,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Button(
                        onClick = {
                            if (pinEnabled && (changePinMode || profile.pinHash.isBlank())) {
                                if (newPinInput.length != 4) {
                                    securityError = "El PIN debe tener 4 dígitos."
                                    return@Button
                                }
                                if (newPinInput != confirmPinInput) {
                                    securityError = "Los PIN no coinciden."
                                    return@Button
                                }
                                onSaveSecurity(true, newPinInput, biometricEnabled)
                                changePinMode = false
                                newPinInput = ""
                                confirmPinInput = ""
                            } else {
                                onSaveSecurity(pinEnabled, null, biometricEnabled)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_save_security_button")
                    ) {
                        Text("Guardar seguridad")
                    }
                }
            }

            if (profile.pinEnabled || profile.biometricEnabled) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onLockNow()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_lock_now_button")
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null)
                    Spacer(modifier = Modifier.size(8.dp))
                    Text("Bloquear aplicación ahora")
                }
            }

            OutlinedButton(
                onClick = onSignOut,
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("settings_sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                Spacer(modifier = Modifier.size(8.dp))
                Text("Cerrar sesión")
            }
        }
    }
}
