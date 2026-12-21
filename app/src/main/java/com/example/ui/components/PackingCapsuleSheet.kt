package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.Luggage
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SupportedAtelierCities
import com.example.model.GarmentCategory
import com.example.model.GarmentStyleTag
import com.example.model.PackingCapsuleResult
import com.example.ui.theme.AtelierSage

private val TripDayOptions = listOf(2, 3, 5, 7, 10)
private val TripMoodOptions = listOf(
    null to "Versatile",
    GarmentStyleTag.BUSINESS.name to "Business",
    GarmentStyleTag.CASUAL.name to "Leisure",
    GarmentStyleTag.FORMAL.name to "Formale"
)

/**
 * Smart Travel Packing Capsule sheet using destination weather and the local wardrobe
 * to assemble a compact high-harmony capsule and interactive packing checklist.
 */
@Composable
fun PackingCapsuleSheetContent(
    defaultCity: String,
    capsule: PackingCapsuleResult?,
    isLoading: Boolean,
    onGenerateCapsule: (destination: String, days: Int, styleTag: String?) -> Unit,
    onLoadCapsuleInFitting: (title: String, garmentIds: List<String>) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    var selectedCity by rememberSaveable { mutableStateOf(defaultCity.ifBlank { "Milano" }) }
    var selectedDays by rememberSaveable { mutableIntStateOf(3) } // Matches TripDayOptions
    var selectedMood by rememberSaveable { mutableStateOf<String?>(null) }
    val packedIds = remember { mutableStateMapOf<String, Boolean>() }

    LaunchedEffect(Unit) {
        if (capsule == null) {
            onGenerateCapsule(selectedCity, selectedDays, selectedMood)
        }
    }

    LaunchedEffect(capsule?.destination, capsule?.days, capsule?.garments?.map { it.id }) {
        packedIds.clear()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 32.dp)
            .testTag("packing_capsule_sheet"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Luggage,
                contentDescription = null,
                tint = colorScheme.secondary,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = "VALIGIA CAPSULE INTELLIGENTE",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.secondary
                )
                Text(
                    text = "Massimi abbinamenti, minimo ingombro",
                    style = MaterialTheme.typography.titleMedium,
                    color = colorScheme.onSurface
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("DESTINAZIONE (METEO LIVE)", style = MaterialTheme.typography.labelSmall, color = colorScheme.secondary)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SupportedAtelierCities.forEach { city ->
                    VestiaFilterChip(
                        selected = selectedCity.equals(city.name, ignoreCase = true),
                        onClick = { selectedCity = city.name },
                        label = city.name
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TripDayOptions.forEach { d ->
                VestiaFilterChip(
                    selected = selectedDays == d,
                    onClick = { selectedDays = d },
                    label = "${d}gg"
                )
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TripMoodOptions.forEach { (tag, label) ->
                VestiaFilterChip(
                    selected = selectedMood == tag,
                    onClick = { selectedMood = tag },
                    label = label
                )
            }
        }

        VestiaPrimaryButton(
            onClick = {
                packedIds.clear()
                onGenerateCapsule(selectedCity, selectedDays, selectedMood)
            },
            enabled = !isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("generate_packing_capsule_button")
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = colorScheme.tertiary,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("CALCOLO CAPSULE E METEO...", style = MaterialTheme.typography.labelMedium)
            } else {
                Text("GENERA VALIGIA CAPSULE", style = MaterialTheme.typography.labelMedium)
            }
        }

        if (capsule != null) {
            if (capsule.garments.isEmpty()) {
                VestiaCard(containerColor = colorScheme.surfaceVariant) {
                    Text(
                        text = "Nessun capo disponibile al momento per preparare la valigia. Aggiunga capi attivi non in lavanderia.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                val packedCount = capsule.garments.count { packedIds[it.id] == true }

                VestiaCard(containerColor = colorScheme.primaryContainer) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${capsule.destination.uppercase()} • ${capsule.days} GIORNI",
                                style = MaterialTheme.typography.labelMedium,
                                color = colorScheme.secondary
                            )
                            Text(
                                text = "$packedCount / ${capsule.garments.size} IN VALIGIA",
                                style = MaterialTheme.typography.labelSmall,
                                color = AtelierSage
                            )
                        }
                        Text(
                            text = if (capsule.estimatedOutfitsCount > 0) {
                                "${capsule.garments.size} capi → fino a ${capsule.estimatedOutfitsCount} outfit combinabili"
                            } else {
                                "${capsule.garments.size} capi selezionati"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = colorScheme.onSurface
                        )
                        Text(
                            text = capsule.advice,
                            style = MaterialTheme.typography.bodySmall,
                            color = colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Armonia Capsule CIEDE2000: ${capsule.harmonyScore}% (${capsule.harmonyType})",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.secondary
                        )
                    }
                }

                HorizontalDivider(color = colorScheme.outline)

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    capsule.garments.forEach { garment ->
                        val checked = packedIds[garment.id] == true
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { packedIds[garment.id] = !checked },
                            shape = RoundedCornerShape(8.dp),
                            color = if (checked) colorScheme.surfaceVariant else colorScheme.surface,
                            border = BorderStroke(
                                0.9.dp,
                                if (checked) AtelierSage.copy(alpha = 0.5f) else colorScheme.outline
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (checked) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                                    contentDescription = if (checked) "In valigia" else "Da inserire",
                                    tint = if (checked) AtelierSage else colorScheme.secondary,
                                    modifier = Modifier.size(22.dp)
                                )
                                GarmentThumbnail(
                                    garment = garment,
                                    swatchSize = 24.dp,
                                    modifier = Modifier.size(40.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = GarmentCategory.fromRaw(garment.category).labelIt.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colorScheme.secondary
                                    )
                                    Text(
                                        text = garment.name,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None
                                        ),
                                        color = colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                VestiaSecondaryButton(
                    onClick = {
                        onLoadCapsuleInFitting(
                            "Capsule ${capsule.destination}",
                            capsule.garments.map { it.id }
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        Icons.Outlined.Checkroom,
                        contentDescription = null,
                        tint = colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("PROVA CAPSULE NEL CAMERINO 3D", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
