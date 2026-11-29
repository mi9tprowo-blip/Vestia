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
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.Luggage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.SupportedAtelierCities
import com.example.domain.ColorHarmonyEngine
import com.example.model.GarmentCategory
import com.example.model.GarmentStyleTag
import com.example.model.PackingCapsuleResult
import com.example.ui.theme.ArchitecturalInk
import com.example.ui.theme.AtelierSage
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneMist
import com.example.ui.theme.OpticalWhite
import com.example.ui.theme.PaleGoldHairline
import com.example.ui.theme.TuscanBronze
import com.example.ui.theme.WarmAlabaster

private val TripDayOptions = listOf(2, 3, 5, 7, 10)
private val TripMoodOptions = listOf(
    null to "Versatile",
    GarmentStyleTag.BUSINESS.name to "Business",
    GarmentStyleTag.CASUAL.name to "Leisure",
    GarmentStyleTag.FORMAL.name to "Formale"
)

/**
 * Smart Travel Packing Capsule sheet:
 * Combines live Open-Meteo destination weather with the user's local Room wardrobe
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
    var selectedCity by remember { mutableStateOf(defaultCity.ifBlank { "Milano" }) }
    var selectedDays by remember { mutableIntStateOf(4) }
    var selectedMood by remember { mutableStateOf<String?>(null) }
    val packedIds = remember { mutableStateMapOf<String, Boolean>() }

    LaunchedEffect(Unit) {
        if (capsule == null) {
            onGenerateCapsule(selectedCity, selectedDays, selectedMood)
        }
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
                tint = TuscanBronze,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = "VALIGIA CAPSULE INTELLIGENTE",
                    style = MaterialTheme.typography.labelSmall,
                    color = TuscanBronze
                )
                Text(
                    text = "Massimi abbinamenti, minimo ingombro",
                    style = MaterialTheme.typography.titleMedium,
                    color = ArchitecturalInk
                )
            }
        }

        // Destination selector
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("DESTINAZIONE (METEO LIVE)", style = MaterialTheme.typography.labelSmall, color = TuscanBronze)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SupportedAtelierCities.forEach { city ->
                    FilterChip(
                        selected = selectedCity.equals(city.name, ignoreCase = true),
                        onClick = { selectedCity = city.name },
                        label = { Text(city.name, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ArchitecturalInk,
                            selectedLabelColor = OpticalWhite,
                            containerColor = WarmAlabaster
                        )
                    )
                }
            }
        }

        // Duration & Style selectors
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TripDayOptions.forEach { d ->
                    FilterChip(
                        selected = selectedDays == d,
                        onClick = { selectedDays = d },
                        label = { Text("${d}gg", style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TuscanBronze,
                            selectedLabelColor = OpticalWhite,
                            containerColor = WarmAlabaster
                        )
                    )
                }
            }
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TripMoodOptions.forEach { (tag, label) ->
                FilterChip(
                    selected = selectedMood == tag,
                    onClick = { selectedMood = tag },
                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ArchitecturalInk,
                        selectedLabelColor = OpticalWhite,
                        containerColor = OpticalWhite
                    )
                )
            }
        }

        Button(
            onClick = {
                packedIds.clear()
                onGenerateCapsule(selectedCity, selectedDays, selectedMood)
            },
            enabled = !isLoading,
            shape = RoundedCornerShape(4.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ArchitecturalInk,
                contentColor = OpticalWhite
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("generate_packing_capsule_button")
        ) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), color = ChampagneGold, strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text("CALCOLO CAPSULE E METEO...", style = MaterialTheme.typography.labelMedium)
            } else {
                Text("GENERA VALIGIA CAPSULE", style = MaterialTheme.typography.labelMedium)
            }
        }

        if (capsule != null) {
            val packedCount = capsule.garments.count { packedIds[it.id] == true }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = ChampagneMist,
                border = BorderStroke(1.dp, PaleGoldHairline)
            ) {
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
                            color = TuscanBronze
                        )
                        Text(
                            text = "$packedCount / ${capsule.garments.size} IN VALIGIA",
                            style = MaterialTheme.typography.labelSmall,
                            color = AtelierSage
                        )
                    }
                    Text(
                        text = "${capsule.garments.size} capi → fino a ${capsule.estimatedOutfitsCount} outfit combinabili",
                        style = MaterialTheme.typography.titleMedium,
                        color = ArchitecturalInk
                    )
                    Text(
                        text = capsule.advice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Armonia Capsule CIEDE2000: ${capsule.harmonyScore}% (${capsule.harmonyType})",
                        style = MaterialTheme.typography.labelSmall,
                        color = TuscanBronze
                    )
                }
            }

            HorizontalDivider(color = PaleGoldHairline)

            // Interactive Packing Checklist
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                capsule.garments.forEach { garment ->
                    val checked = packedIds[garment.id] == true
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { packedIds[garment.id] = !checked },
                        shape = RoundedCornerShape(6.dp),
                        color = if (checked) WarmAlabaster else OpticalWhite,
                        border = BorderStroke(0.9.dp, if (checked) AtelierSage.copy(alpha = 0.5f) else PaleGoldHairline)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (checked) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                                contentDescription = if (checked) "In valigia" else "Da inserire",
                                tint = if (checked) AtelierSage else TuscanBronze,
                                modifier = Modifier.size(20.dp)
                            )
                            if (!garment.photoUri.isNullOrBlank()) {
                                AsyncImage(
                                    model = garment.photoUri,
                                    contentDescription = garment.name,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(36.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(ColorHarmonyEngine.parseHexColor(garment.colorHex))
                                        .border(1.dp, ChampagneGold, CircleShape)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = GarmentCategory.fromRaw(garment.category).labelIt.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TuscanBronze
                                )
                                Text(
                                    text = garment.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    color = ArchitecturalInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (capsule.garments.isNotEmpty()) {
                OutlinedButton(
                    onClick = {
                        onLoadCapsuleInFitting(
                            "Capsule ${capsule.destination}",
                            capsule.garments.map { it.id }
                        )
                    },
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, TuscanBronze),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                ) {
                    Icon(Icons.Outlined.Checkroom, contentDescription = null, tint = TuscanBronze, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("PROVA CAPSULE NEL CAMERINO 3D", style = MaterialTheme.typography.labelMedium, color = ArchitecturalInk)
                }
            }
        }
    }
}
