package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.ColorHarmonyEngine
import com.example.model.Garment
import com.example.model.OutfitCalendarEntry
import com.example.model.SavedOutfit
import com.example.ui.theme.ArchitecturalInk
import com.example.ui.theme.AtelierSage
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneMist
import com.example.ui.theme.OpticalWhite
import com.example.ui.theme.PaleGoldHairline
import com.example.ui.theme.TuscanBronze
import com.example.ui.theme.WarmAlabaster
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
 * Interactive Outfit Calendar & Wear Diary sheet:
 * - Rolling 21-day strip (past 10 days + today + next 10 days) with Indossato / Pianificato markers
 * - Assign either the current Fitting Room look or any Saved Outfit to any date
 * - Re-open any logged/planned look straight into the 3D Fitting Room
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
    val days = remember { buildRollingCalendarDays() }
    val todayIso = remember(days) { days.firstOrNull { it.isToday }?.dateIso ?: days.first().dateIso }
    var selectedDateIso by remember { mutableStateOf(todayIso) }

    val entriesByDate = remember(entries) { entries.associateBy { it.dateIso } }
    val garmentsById = remember(garments) { garments.associateBy { it.id } }
    val selectedDay = days.firstOrNull { it.dateIso == selectedDateIso } ?: days.first()
    val selectedEntry = entriesByDate[selectedDateIso]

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
                tint = TuscanBronze,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = "CALENDARIO LOOK & DIARIO",
                    style = MaterialTheme.typography.labelSmall,
                    color = TuscanBronze
                )
                Text(
                    text = "Pianifica la settimana e registra cosa indossi",
                    style = MaterialTheme.typography.titleMedium,
                    color = ArchitecturalInk
                )
            }
        }

        // Rolling 21-day selector strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            days.forEach { day ->
                val hasEntry = entriesByDate[day.dateIso]
                val isSelected = day.dateIso == selectedDateIso
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = when {
                        isSelected -> ArchitecturalInk
                        day.isToday -> ChampagneMist
                        else -> OpticalWhite
                    },
                    border = BorderStroke(
                        width = if (isSelected || day.isToday) 1.2.dp else 0.9.dp,
                        color = if (isSelected) ArchitecturalInk else PaleGoldHairline
                    ),
                    modifier = Modifier
                        .width(56.dp)
                        .clickable { selectedDateIso = day.dateIso }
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
                            color = if (isSelected) ChampagneGold else TuscanBronze
                        )
                        Text(
                            text = day.dayNumber,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isSelected) OpticalWhite else ArchitecturalInk
                        )
                        Text(
                            text = day.monthShort.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) OpticalWhite.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        hasEntry == null -> OpticalWhite.copy(alpha = 0f)
                                        hasEntry.isPlanned -> ChampagneGold
                                        else -> AtelierSage
                                    }
                                )
                        )
                    }
                }
            }
        }

        // Legend
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(AtelierSage))
                Text("Indossato", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(ChampagneGold))
                Text("Pianificato", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        HorizontalDivider(color = PaleGoldHairline)

        // Selected Date Detail Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            color = WarmAlabaster,
            border = BorderStroke(1.dp, PaleGoldHairline)
        ) {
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
                        color = TuscanBronze
                    )
                    if (selectedEntry != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(3.dp),
                                color = if (selectedEntry.isPlanned) ChampagneMist else AtelierSage.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = if (selectedEntry.isPlanned) "PIANIFICATO" else "INDOSSATO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selectedEntry.isPlanned) TuscanBronze else AtelierSage,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            IconButton(
                                onClick = { onDeleteEntry(selectedEntry.id) },
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = "Rimuovi giorno",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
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
                        color = ArchitecturalInk
                    )
                    if (selectedEntry.weatherNote.isNotBlank()) {
                        Text(
                            text = selectedEntry.weatherNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                color = OpticalWhite,
                                border = BorderStroke(0.8.dp, PaleGoldHairline)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (!g.photoUri.isNullOrBlank()) {
                                        AsyncImage(
                                            model = g.photoUri,
                                            contentDescription = g.name,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(ColorHarmonyEngine.parseHexColor(g.colorHex))
                                                .border(0.8.dp, ChampagneGold, CircleShape)
                                        )
                                    }
                                    Text(
                                        text = g.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { onOpenLookInFitting(selectedEntry.title, selectedEntry.garmentIds) },
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, TuscanBronze),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        Icon(Icons.Outlined.Checkroom, contentDescription = null, tint = TuscanBronze, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("APRI NEL CAMERINO 3D", style = MaterialTheme.typography.labelMedium, color = ArchitecturalInk)
                    }
                } else {
                    Text(
                        text = "Nessun outfit assegnato per questa data.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Quick Assign Current Fitting Room Look
                if (currentFittingGarments.isNotEmpty()) {
                    Button(
                        onClick = {
                            onAssignLookToDate(
                                selectedDateIso,
                                "Look Camerino 3D",
                                currentFittingGarments.map { it.id },
                                null,
                                selectedDay.isFuture
                            )
                        },
                        shape = RoundedCornerShape(4.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ArchitecturalInk,
                            contentColor = OpticalWhite
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .testTag("calendar_assign_current_button")
                    ) {
                        Icon(
                            Icons.Outlined.EventAvailable,
                            contentDescription = null,
                            tint = ChampagneGold,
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

        // Assign From Saved Outfits
        if (savedOutfits.isNotEmpty()) {
            Text(
                text = "OPPURE ASSEGNA UN OUTFIT SALVATO",
                style = MaterialTheme.typography.labelSmall,
                color = TuscanBronze
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                savedOutfits.take(6).forEach { outfit ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onAssignLookToDate(
                                    selectedDateIso,
                                    outfit.title,
                                    outfit.garmentIds,
                                    outfit.id,
                                    selectedDay.isFuture
                                )
                            },
                        shape = RoundedCornerShape(6.dp),
                        color = OpticalWhite,
                        border = BorderStroke(0.9.dp, PaleGoldHairline)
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
                                    color = ArchitecturalInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${outfit.occasion} • ${outfit.garmentIds.size} capi • Armonia ${outfit.harmonyScore}%",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "ASSEGNA",
                                style = MaterialTheme.typography.labelSmall,
                                color = TuscanBronze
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
