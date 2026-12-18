package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DailyRecord
import com.example.data.ThemeMode
import com.example.data.UserProfile
import com.example.ui.components.AddOrSetCashDialog
import com.example.ui.components.CurrencyUtils
import com.example.ui.components.EditDailyRecordDialog
import com.example.ui.theme.JetBrainsMono

@Composable
fun CajaTabScreen(
    profile: UserProfile,
    selectedDateKey: String,
    records: List<DailyRecord>,
    isDarkTheme: Boolean,
    onToggleDarkMode: (ThemeMode) -> Unit,
    onOpenSettings: () -> Unit,
    onSaveCash: (dateKey: String, cashCents: Long, note: String, savedToHistory: Boolean) -> Unit,
    onEditFullRecord: (
        dateKey: String,
        cashCents: Long,
        coinsCents: Long,
        walletCents: Long,
        coinCounts: Map<String, Long>,
        savedToHistory: Boolean,
        note: String
    ) -> Unit,
    onGoToCoins: () -> Unit,
    onGoToWallet: () -> Unit
) {
    val activeRecord = remember(records, selectedDateKey) {
        records.firstOrNull { it.dateKey == selectedDateKey }
            ?: DailyRecord(dateKey = selectedDateKey)
    }
    val allTimeTotalCents = remember(records) { records.sumOf { it.totalCents } }

    var showAddCashDialog by remember { mutableStateOf(false) }
    var showEditCashDialog by remember { mutableStateOf(false) }
    var recordToEdit by remember { mutableStateOf<DailyRecord?>(null) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Personalized Greeting Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${CurrencyUtils.greetingForHour()}, ${profile.displayName}",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = CurrencyUtils.formatDateDisplay(selectedDateKey),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                onToggleDarkMode(if (isDarkTheme) ThemeMode.LIGHT else ThemeMode.DARK)
                            },
                            modifier = Modifier.testTag("toggle_theme_button")
                        ) {
                            Icon(
                                imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = if (isDarkTheme) "Cambiar a modo claro" else "Cambiar a modo oscuro",
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("open_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Ajustes y seguridad",
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // Hero Vault Card
            item {
                val gradientColors = if (isDarkTheme) {
                    listOf(Color(0xFF064E3B), Color(0xFF0D3B2E))
                } else {
                    listOf(Color(0xFF0C6B4F), Color(0xFF084B37))
                }
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .background(Brush.linearGradient(gradientColors))
                            .padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "RECAUDO PRINCIPAL EN CAJA",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFB7F4DF),
                                    letterSpacing = 1.sp
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = CurrencyUtils.formatCents(activeRecord.totalCents),
                                    style = TextStyle(
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 34.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = Color.White,
                                    modifier = Modifier.testTag("caja_hero_total")
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.16f),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Payments,
                                        contentDescription = "Caja",
                                        tint = Color.White,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                        }

                        // Breakdown row: Cash + Monedas + Wallet
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            VaultBreakdownPill(
                                title = "Efectivo",
                                amount = CurrencyUtils.formatCents(activeRecord.cashCents),
                                icon = Icons.Rounded.Payments,
                                onClick = { showEditCashDialog = true },
                                modifier = Modifier.weight(1f)
                            )
                            VaultBreakdownPill(
                                title = "Monedas",
                                amount = CurrencyUtils.formatCents(activeRecord.coinsCents),
                                icon = Icons.Rounded.MonetizationOn,
                                onClick = onGoToCoins,
                                modifier = Modifier.weight(1f)
                            )
                            VaultBreakdownPill(
                                title = "Wallet",
                                amount = CurrencyUtils.formatCents(activeRecord.walletCents),
                                icon = Icons.Rounded.AccountBalanceWallet,
                                onClick = onGoToWallet,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Black.copy(alpha = 0.20f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Acumulado total (${records.size} días)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFD1FAE5)
                                )
                                Text(
                                    text = CurrencyUtils.formatCents(allTimeTotalCents),
                                    style = TextStyle(
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            // Primary Actions Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { showAddCashDialog = true },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("add_cash_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Agregar a Caja")
                    }
                    FilledTonalButton(
                        onClick = { showEditCashDialog = true },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("edit_cash_button")
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null)
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Editar")
                    }
                }
            }

            // Quick Add Chips
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Suma rápida a Caja",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val quickAmounts = listOf(
                            5000L to "+$50",
                            10000L to "+$100",
                            20000L to "+$200",
                            50000L to "+$500",
                            100000L to "+$1,000"
                        )
                        items(quickAmounts) { (cents, label) ->
                            AssistChip(
                                onClick = {
                                    onSaveCash(
                                        selectedDateKey,
                                        activeRecord.cashCents + cents,
                                        activeRecord.note,
                                        activeRecord.savedToHistory
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        style = TextStyle(
                                            fontFamily = JetBrainsMono,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp
                                        )
                                    )
                                },
                                modifier = Modifier.testTag("quick_add_$cents")
                            )
                        }
                    }
                }
            }

            // Daily History Save Banner
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (activeRecord.savedToHistory) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (activeRecord.savedToHistory) {
                                        Icons.Rounded.CheckCircle
                                    } else {
                                        Icons.Rounded.BookmarkAdded
                                    },
                                    contentDescription = null,
                                    tint = if (activeRecord.savedToHistory) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = if (activeRecord.savedToHistory) {
                                        "Cierre diario guardado"
                                    } else {
                                        "Guardar historial del día"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (activeRecord.savedToHistory) {
                                    "Incluye Caja + Monedas + Wallet. Puedes editarlo cuando quieras."
                                } else {
                                    "Confirma el monto de hoy para marcarlo en tu calendario."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.size(12.dp))
                        Button(
                            onClick = {
                                onSaveCash(
                                    selectedDateKey,
                                    activeRecord.cashCents,
                                    activeRecord.note,
                                    true
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("save_daily_history_button")
                        ) {
                            Text(if (activeRecord.savedToHistory) "Actualizar" else "Guardar")
                        }
                    }
                }
            }

            // Recent Days Section
            item {
                Text(
                    text = "Registros recientes",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            if (records.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Payments,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Aún no hay registros en Caja",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Toca \"Agregar a Caja\" para empezar el recaudo de hoy.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(records.take(5), key = { it.dateKey }) { record ->
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = CurrencyUtils.formatDateDisplay(record.dateKey),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Caja ${CurrencyUtils.formatCents(record.cashCents)} • Monedas ${CurrencyUtils.formatCents(record.coinsCents)} • Wallet ${CurrencyUtils.formatCents(record.walletCents)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = CurrencyUtils.formatCents(record.totalCents),
                                    style = TextStyle(
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                IconButton(
                                    onClick = { recordToEdit = record },
                                    modifier = Modifier.testTag("edit_recent_${record.dateKey}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Editar monto del ${record.dateKey}",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddCashDialog) {
        AddOrSetCashDialog(
            dateKey = selectedDateKey,
            currentCashCents = activeRecord.cashCents,
            currentNote = activeRecord.note,
            isAddMode = true,
            onDismiss = { showAddCashDialog = false },
            onConfirm = { newCash, note, saveHistory ->
                onSaveCash(selectedDateKey, newCash, note, saveHistory || activeRecord.savedToHistory)
                showAddCashDialog = false
            }
        )
    }

    if (showEditCashDialog) {
        AddOrSetCashDialog(
            dateKey = selectedDateKey,
            currentCashCents = activeRecord.cashCents,
            currentNote = activeRecord.note,
            isAddMode = false,
            onDismiss = { showEditCashDialog = false },
            onConfirm = { newCash, note, saveHistory ->
                onSaveCash(selectedDateKey, newCash, note, saveHistory || activeRecord.savedToHistory)
                showEditCashDialog = false
            }
        )
    }

    recordToEdit?.let { target ->
        EditDailyRecordDialog(
            record = target,
            onDismiss = { recordToEdit = null },
            onSave = { cash, coins, wallet, saved, note ->
                onEditFullRecord(
                    target.dateKey,
                    cash,
                    coins,
                    wallet,
                    target.coinCounts,
                    saved,
                    note
                )
                recordToEdit = null
            }
        )
    }
}

@Composable
private fun VaultBreakdownPill(
    title: String,
    amount: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.14f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color(0xFFB7F4DF),
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFD1FAE5)
                )
            }
            Text(
                text = amount,
                style = TextStyle(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = Color.White,
                maxLines = 1
            )
        }
    }
}
