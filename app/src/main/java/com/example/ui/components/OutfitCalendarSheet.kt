package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Garment
import com.example.model.OutfitCalendarEntry
import com.example.model.SavedOutfit
import com.example.ui.theme.AtelierSage
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private data class CalendarDayTile(
    val dateIso: String,
    val weekdayShort: String,
    val dayNumber: String,
    val monthShort: String,
    val isToday: Boolean,
    val isFuture: Boolean
)

/**
 * Interactive Outfit Calendar & Wear Diary sheet with auto-scroll to Today,
 * confirmation dialog on delete/overwrite, full saved outfits list, and theme tokens.
 */
@Composable
fun OutfitCalendarSheetContent(
    entries: List<OutfitCalendarEntry>,
    garments: List<Garment>,
    savedOutfits: List<SavedOutfit>,
    currentFittingGarments: List<Garment>,
    onAssignLookToDate: (dateIso: String, title: String, garmentIds: List<String>, outfitId: String?, isPlanned: Boolean) -> Unit,
    onOpenLookInFitting: (title: String, garmentIds: List<String>) -> Unit,
    onDeleteEntry: (String) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val days = remember { buildRollingCalendarDays() }
    val todayIndex = remember(days) { days.indexOfFirst { it.isToday }.coerceAtLeast(0) }
    val todayIso = remember(days) { days[todayIndex].dateIso }
    var selectedDateIso by rememberSaveable { mutableStateOf(todayIso) }
    var pendingDeleteEntry by remember { mutableStateOf<OutfitCalendarEntry?>(null) }
    var pendingOverwrite by remember { mutableStateOf<(() -> Unit)?>(null) }
    val stripState = rememberLazyListState()

    LaunchedEffect(todayIndex) {
        stripState.scrollToItem((todayIndex - 2).coerceAtLeast(0))
    }

    val entriesByDate = remember(entries) { entries.associateBy { it.dateIso } }
    val garmentsById = remember(garments) { garments.associateBy { it.id } }
    val selectedDay = days.firstOrNull { it.dateIso == selectedDateIso } ?: days[todayIndex]
    val selectedEntry = entriesByDate[selectedDateIso]

    fun assignWithOptionalConfirm(
        title: String,
        garmentIds: List<String>,
        outfitId: String?,
        isPlanned: Boolean
    ) {
        val action = {
            onAssignLookToDate(selectedDateIso, title, garmentIds, outfitId, isPlanned)
        }
        if (selectedEntry != null) {
            pendingOverwrite = action
        } else {
            action()
        }
    }

    pendingDeleteEntry?.let { entry ->
        VestiaConfirmDeleteDialog(
            title = "Rimuovere dal diario?",
            message = "Vuole rimuovere \"${entry.title}\" dalla data ${entry.dateIso}?",
            onConfirm = {
                onDeleteEntry(entry.id)
                pendingDeleteEntry = null
            },
            onDismiss = { pendingDeleteEntry = null }
        )
    }

    pendingOverwrite?.let { confirmAction ->
        VestiaConfirmDeleteDialog(
            title = "Sostituire il look?",
            message = "Per il ${selectedDateIso} è già presente \"${selectedEntry?.title.orEmpty()}\". Vuole sostituirlo?",
            confirmLabel = "SOSTITUISCI",
            onConfirm = {
                confirmAction()
                pendingOverwrite = null
            },
            onDismiss = { pendingOverwrite = null }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 32.dp)
            .testTag("outfit_calendar_sheet"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.CalendarMonth,
                contentDescription = null,
                tint = colorScheme.secondary,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = "CALENDARIO LOOK & DIARIO",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.secondary
                )
                Text(
                    text = "Pianifichi la settimana e registri i suoi abbinamenti",
                    style = MaterialTheme.typography.titleMedium,
                    color = colorScheme.onSurface
                )
            }
        }

        LazyRow(
            state = stripState,
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(days, key = { _, d -> d.dateIso }) { _, day ->
                val hasEntry = entriesByDate[day.dateIso]
                val isSelected = day.dateIso == selectedDateIso
                val statusLabel = when {
                    hasEntry == null -> "nessun look"
                    hasEntry.isPlanned -> "pianificato"
                    else -> "indossato"
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = when {
                        isSelected -> colorScheme.primary
                        day.isToday -> colorScheme.primaryContainer
                        else -> colorScheme.surface
                    },
                    border = BorderStroke(
                        width = if (isSelected || day.isToday) 1.2.dp else 0.9.dp,
                        color = if (isSelected) colorScheme.primary else colorScheme.outline
                    ),
                    modifier = Modifier
                        .width(56.dp)
                        .clickable { selectedDateIso = day.dateIso }
                        .semantics {
                            contentDescription = "${day.weekdayShort} ${day.dayNumber} ${day.monthShort}, $statusLabel"
                        }
                        .testTag("calendar_day_${day.dateIso}")
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = day.weekdayShort.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) colorScheme.tertiary else colorScheme.secondary
                        )
                        Text(
                            text = day.dayNumber,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isSelected) colorScheme.onPrimary else colorScheme.onSurface
                        )
                        Text(
                            text = day.monthShort.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) {
                                colorScheme.onPrimary.copy(alpha = 0.78f)
                            } else {
                                colorScheme.onSurfaceVariant
                            }
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        hasEntry == null -> Color.Transparent
                                        hasEntry.isPlanned -> colorScheme.tertiary
                                        else -> AtelierSage
                                    }
                                )
                        )
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(AtelierSage))
                Text("Indossato", style = MaterialTheme.typography.labelSmall, color = colorScheme.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(colorScheme.tertiary))
                Text("Pianificato", style = MaterialTheme.typography.labelSmall, color = colorScheme.onSurfaceVariant)
            }
        }

        HorizontalDivider(color = colorScheme.outline)

        VestiaCard(containerColor = colorScheme.surfaceVariant, shape = RoundedCornerShape(10.dp)) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (selectedDay.isToday) "OGGI • ${selectedDay.dateIso}" else selectedDay.dateIso,
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.secondary
                    )
                    if (selectedEntry != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = if (selectedEntry.isPlanned) {
                                    colorScheme.primaryContainer
                                } else {
                                    AtelierSage.copy(alpha = 0.14f)
                                }
                            ) {
                                Text(
                                    text = if (selectedEntry.isPlanned) "PIANIFICATO" else "INDOSSATO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selectedEntry.isPlanned) colorScheme.secondary else AtelierSage,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                            IconButton(
                                onClick = { pendingDeleteEntry = selectedEntry },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = "Rimuovi voce calendario",
                                    tint = colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                if (selectedEntry != null) {
                    val dayGarments = selectedEntry.garmentIds.mapNotNull { garmentsById[it] }
                    Text(
                        text = selectedEntry.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = colorScheme.onSurface
                    )
                    if (selectedEntry.weatherNote.isNotBlank()) {
                        Text(
                            text = selectedEntry.weatherNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        dayGarments.forEach { g ->
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = colorScheme.surface,
                                border = BorderStroke(0.8.dp, colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    GarmentThumbnail(
                                        garment = g,
                                        swatchSize = 18.dp,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Text(
                                        text = g.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    VestiaSecondaryButton(
                        onClick = { onOpenLookInFitting(selectedEntry.title, selectedEntry.garmentIds) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            Icons.Outlined.Checkroom,
                            contentDescription = null,
                            tint = colorScheme.secondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("APRI NEL CAMERINO 3D", style = MaterialTheme.typography.labelMedium)
                    }
                } else {
                    Text(
                        text = "Nessun outfit assegnato per questa data.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant
                    )
                }

                if (currentFittingGarments.isNotEmpty()) {
                    VestiaPrimaryButton(
                        onClick = {
                            assignWithOptionalConfirm(
                                title = "Look Camerino 3D",
                                garmentIds = currentFittingGarments.map { it.id },
                                outfitId = null,
                                isPlanned = selectedDay.isFuture
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("calendar_assign_current_button")
                    ) {
                        Icon(
                            Icons.Outlined.EventAvailable,
                            contentDescription = null,
                            tint = colorScheme.tertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (selectedDay.isFuture) "PIANIFICA LOOK DEL CAMERINO" else "REGISTRA LOOK DEL CAMERINO",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }

        if (savedOutfits.isNotEmpty()) {
            Text(
                text = "OPPURE ASSEGNA UN OUTFIT SALVATO (${savedOutfits.size})",
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.secondary
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                savedOutfits.forEach { outfit ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                assignWithOptionalConfirm(
                                    title = outfit.title,
                                    garmentIds = outfit.garmentIds,
                                    outfitId = outfit.id,
                                    isPlanned = selectedDay.isFuture
                                )
                            },
                        shape = RoundedCornerShape(8.dp),
                        color = colorScheme.surface,
                        border = BorderStroke(0.9.dp, colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = outfit.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${outfit.occasion} • ${outfit.garmentIds.size} capi • Armonia ${outfit.harmonyScore}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "ASSEGNA",
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.secondary,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun buildRollingCalendarDays(): List<CalendarDayTile> {
    val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val weekFmt = SimpleDateFormat("EEE", Locale.ITALIAN)
    val dayFmt = SimpleDateFormat("dd", Locale.US)
    val monthFmt = SimpleDateFormat("MMM", Locale.ITALIAN)

    return (-10..10).map { offset ->
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, offset) }
        val date = cal.time
        CalendarDayTile(
            dateIso = isoFmt.format(date),
            weekdayShort = weekFmt.format(date).take(3),
            dayNumber = dayFmt.format(date),
            monthShort = monthFmt.format(date).take(3),
            isToday = offset == 0,
            isFuture = offset > 0
        )
    }
}
