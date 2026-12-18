package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DailyRecord
import com.example.ui.components.CurrencyUtils
import com.example.ui.components.EditDailyRecordDialog
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.HistoryFilterPreset
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private enum class HistoryViewMode(val label: String) {
    CALENDAR("Calendario"),
    LIST("Lista completa")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistorialTabScreen(
    records: List<DailyRecord>,
    selectedDateKey: String,
    filterPreset: HistoryFilterPreset,
    customStartDate: String?,
    customEndDate: String?,
    onSelectDateKey: (String) -> Unit,
    onSelectFilterPreset: (HistoryFilterPreset) -> Unit,
    onSetCustomRange: (start: String, end: String) -> Unit,
    onEditRecord: (
        dateKey: String,
        cashCents: Long,
        coinsCents: Long,
        walletCents: Long,
        coinCounts: Map<String, Long>,
        savedToHistory: Boolean,
        note: String
    ) -> Unit,
    onDeleteRecord: (dateKey: String) -> Unit,
    onExportPdf: (filteredRecords: List<DailyRecord>, filterLabel: String) -> Unit
) {
    var viewMode by remember { mutableStateOf(HistoryViewMode.CALENDAR) }
    var showDateRangePicker by remember { mutableStateOf(false) }
    var recordToEdit by remember { mutableStateOf<DailyRecord?>(null) }

    val initialCal = remember { Calendar.getInstance() }
    var displayYear by remember { mutableIntStateOf(initialCal.get(Calendar.YEAR)) }
    var displayMonth by remember { mutableIntStateOf(initialCal.get(Calendar.MONTH)) }

    val todayKey = remember { CurrencyUtils.todayDateKey() }

    val filteredRecords = remember(records, filterPreset, customStartDate, customEndDate, todayKey) {
        when (filterPreset) {
            HistoryFilterPreset.ALL -> records
            HistoryFilterPreset.TODAY -> records.filter { it.dateKey == todayKey }
            HistoryFilterPreset.LAST_7_DAYS -> {
                val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -6) }
                val startKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
                records.filter { it.dateKey >= startKey && it.dateKey <= todayKey }
            }
            HistoryFilterPreset.THIS_MONTH -> {
                val prefix = todayKey.substring(0, 7)
                records.filter { it.dateKey.startsWith(prefix) }
            }
            HistoryFilterPreset.CUSTOM -> {
                if (customStartDate != null && customEndDate != null) {
                    records.filter { it.dateKey >= customStartDate && it.dateKey <= customEndDate }
                } else {
                    records
                }
            }
        }
    }

    val filterLabel = remember(filterPreset, customStartDate, customEndDate) {
        when (filterPreset) {
            HistoryFilterPreset.CUSTOM -> {
                if (customStartDate != null && customEndDate != null) {
                    "${CurrencyUtils.formatShortDateDisplay(customStartDate)} - ${CurrencyUtils.formatShortDateDisplay(customEndDate)}"
                } else "Rango personalizado"
            }
            else -> filterPreset.label
        }
    }

    val recordMap = remember(records) { records.associateBy { it.dateKey } }
    val selectedRecord = recordMap[selectedDateKey] ?: DailyRecord(dateKey = selectedDateKey)

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar with Export PDF button
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Historial",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${filteredRecords.size} registros • ${CurrencyUtils.formatCents(filteredRecords.sumOf { it.totalCents })}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = { onExportPdf(filteredRecords, filterLabel) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("export_pdf_button")
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null)
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("PDF")
                    }
                }
            }

            // View Mode Switcher (Calendar vs Full List)
            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    HistoryViewMode.entries.forEachIndexed { index, mode ->
                        SegmentedButton(
                            selected = viewMode == mode,
                            onClick = { viewMode = mode },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = HistoryViewMode.entries.size
                            ),
                            icon = {
                                Icon(
                                    imageVector = if (mode == HistoryViewMode.CALENDAR) {
                                        Icons.Rounded.CalendarMonth
                                    } else {
                                        Icons.AutoMirrored.Rounded.ViewList
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.testTag("history_mode_${mode.name.lowercase()}")
                        ) {
                            Text(mode.label)
                        }
                    }
                }
            }

            // Date Filter Chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(HistoryFilterPreset.entries) { preset ->
                        FilterChip(
                            selected = filterPreset == preset,
                            onClick = {
                                if (preset == HistoryFilterPreset.CUSTOM) {
                                    showDateRangePicker = true
                                } else {
                                    onSelectFilterPreset(preset)
                                }
                            },
                            leadingIcon = if (preset == HistoryFilterPreset.CUSTOM) {
                                { Icon(Icons.Rounded.DateRange, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            } else null,
                            label = {
                                Text(
                                    if (preset == HistoryFilterPreset.CUSTOM && customStartDate != null && customEndDate != null) {
                                        "${CurrencyUtils.formatShortDateDisplay(customStartDate)} - ${CurrencyUtils.formatShortDateDisplay(customEndDate)}"
                                    } else preset.label
                                )
                            },
                            modifier = Modifier.testTag("filter_chip_${preset.name.lowercase()}")
                        )
                    }
                }
            }

            if (viewMode == HistoryViewMode.CALENDAR) {
                // Calendar Card
                item {
                    CalendarMonthCard(
                        year = displayYear,
                        month = displayMonth,
                        selectedDateKey = selectedDateKey,
                        todayKey = todayKey,
                        recordMap = recordMap,
                        onPrevMonth = {
                            if (displayMonth == 0) {
                                displayMonth = 11
                                displayYear--
                            } else {
                                displayMonth--
                            }
                        },
                        onNextMonth = {
                            if (displayMonth == 11) {
                                displayMonth = 0
                                displayYear++
                            } else {
                                displayMonth++
                            }
                        },
                        onSelectDay = onSelectDateKey
                    )
                }

                // Selected Day Detail Card
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = CurrencyUtils.formatDateDisplay(selectedDateKey),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (recordMap.containsKey(selectedDateKey)) {
                                            if (selectedRecord.savedToHistory) "Cierre diario guardado" else "Registro abierto"
                                        } else {
                                            "Sin movimientos en este día"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = CurrencyUtils.formatCents(selectedRecord.totalCents),
                                    style = TextStyle(
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 20.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DayStatBox(
                                    label = "Caja",
                                    value = CurrencyUtils.formatCents(selectedRecord.cashCents),
                                    modifier = Modifier.weight(1f)
                                )
                                DayStatBox(
                                    label = "Monedas",
                                    value = CurrencyUtils.formatCents(selectedRecord.coinsCents),
                                    modifier = Modifier.weight(1f)
                                )
                                DayStatBox(
                                    label = "Wallet",
                                    value = CurrencyUtils.formatCents(selectedRecord.walletCents),
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (selectedRecord.note.isNotBlank()) {
                                Text(
                                    text = "Nota: ${selectedRecord.note}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = { recordToEdit = selectedRecord },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("calendar_edit_day_button")
                                ) {
                                    Icon(Icons.Rounded.Edit, contentDescription = null)
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text(if (recordMap.containsKey(selectedDateKey)) "Editar montos" else "Agregar registro")
                                }
                                if (recordMap.containsKey(selectedDateKey)) {
                                    IconButton(
                                        onClick = { onDeleteRecord(selectedDateKey) },
                                        modifier = Modifier.testTag("calendar_delete_day_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Delete,
                                            contentDescription = "Eliminar registro",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Full filtered list view
                if (filteredRecords.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(40.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Sin registros en este rango",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Prueba cambiando el filtro de fechas o agrega un monto en Caja.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(filteredRecords, key = { it.dateKey }) { record ->
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = CurrencyUtils.formatDateDisplay(record.dateKey),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (record.savedToHistory) "Cierre diario guardado" else "Registro abierto",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = CurrencyUtils.formatCents(record.totalCents),
                                            style = TextStyle(
                                                fontFamily = JetBrainsMono,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 16.sp,
                                                fontFeatureSettings = "tnum"
                                            ),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        IconButton(
                                            onClick = { recordToEdit = record },
                                            modifier = Modifier.testTag("list_edit_${record.dateKey}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = "Editar ${record.dateKey}",
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeleteRecord(record.dateKey) },
                                            modifier = Modifier.testTag("list_delete_${record.dateKey}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Delete,
                                                contentDescription = "Eliminar ${record.dateKey}",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    DayStatBox(
                                        label = "Caja",
                                        value = CurrencyUtils.formatCents(record.cashCents),
                                        modifier = Modifier.weight(1f)
                                    )
                                    DayStatBox(
                                        label = "Monedas",
                                        value = CurrencyUtils.formatCents(record.coinsCents),
                                        modifier = Modifier.weight(1f)
                                    )
                                    DayStatBox(
                                        label = "Wallet",
                                        value = CurrencyUtils.formatCents(record.walletCents),
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                if (record.note.isNotBlank()) {
                                    Text(
                                        text = "Nota: ${record.note}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDateRangePicker) {
        val pickerState = rememberDateRangePickerState()
        DatePickerDialog(
            onDismissRequest = { showDateRangePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val start = pickerState.selectedStartDateMillis
                        val end = pickerState.selectedEndDateMillis ?: start
                        if (start != null && end != null) {
                            onSetCustomRange(
                                CurrencyUtils.dateKeyFromMillis(start),
                                CurrencyUtils.dateKeyFromMillis(end)
                            )
                        }
                        showDateRangePicker = false
                    },
                    enabled = pickerState.selectedStartDateMillis != null
                ) {
                    Text("Aplicar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangePicker = false }) {
                    Text("Cancelar")
                }
            }
        ) {
            DateRangePicker(
                state = pickerState,
                title = {
                    Text(
                        text = "Filtrar historial por fechas",
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                modifier = Modifier.height(460.dp)
            )
        }
    }

    recordToEdit?.let { target ->
        EditDailyRecordDialog(
            record = target,
            onDismiss = { recordToEdit = null },
            onSave = { cash, coins, wallet, saved, note ->
                onEditRecord(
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
private fun DayStatBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = TextStyle(
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    fontFeatureSettings = "tnum"
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CalendarMonthCard(
    year: Int,
    month: Int,
    selectedDateKey: String,
    todayKey: String,
    recordMap: Map<String, DailyRecord>,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDay: (String) -> Unit
) {
    val monthTitle = remember(year, month) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        SimpleDateFormat("MMMM yyyy", Locale("es", "ES"))
            .format(cal.time)
            .replaceFirstChar { it.uppercase() }
    }

    val daysGrid = remember(year, month) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        // Monday = 0 .. Sunday = 6
        val firstDayOfWeek = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val cells = mutableListOf<Int?>()
        repeat(firstDayOfWeek) { cells.add(null) }
        for (d in 1..daysInMonth) cells.add(d)
        while (cells.size % 7 != 0) cells.add(null)
        cells.chunked(7)
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onPrevMonth,
                    modifier = Modifier.testTag("calendar_prev_month")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Mes anterior",
                        modifier = Modifier.size(24.dp)
                    )
                }
                Text(
                    text = monthTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(
                    onClick = onNextMonth,
                    modifier = Modifier.testTag("calendar_next_month")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Mes siguiente",
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // Weekday headers
            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("L", "M", "X", "J", "V", "S", "D").forEach { dayName ->
                    Text(
                        text = dayName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Weeks
            daysGrid.forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    week.forEach { dayNum ->
                        if (dayNum == null) {
                            Spacer(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            )
                        } else {
                            val dateKey = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayNum)
                            val record = recordMap[dateKey]
                            val isSelected = dateKey == selectedDateKey
                            val isToday = dateKey == todayKey
                            val hasMoney = record != null && record.totalCents > 0L

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        when {
                                            isSelected -> MaterialTheme.colorScheme.primary
                                            hasMoney -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                        }
                                    )
                                    .then(
                                        if (isToday && !isSelected) {
                                            Modifier.border(
                                                1.5.dp,
                                                MaterialTheme.colorScheme.primary,
                                                RoundedCornerShape(12.dp)
                                            )
                                        } else Modifier
                                    )
                                    .clickable { onSelectDay(dateKey) }
                                    .testTag("calendar_day_$dateKey"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = dayNum.toString(),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                                        color = when {
                                            isSelected -> MaterialTheme.colorScheme.onPrimary
                                            hasMoney -> MaterialTheme.colorScheme.onPrimaryContainer
                                            else -> MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    if (hasMoney) {
                                        Box(
                                            modifier = Modifier
                                                .size(5.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                    else MaterialTheme.colorScheme.primary
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
