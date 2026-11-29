package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.model.GarmentCategory
import com.example.model.WardrobeInsights
import com.example.ui.theme.ArchitecturalInk
import com.example.ui.theme.AtelierSage
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneMist
import com.example.ui.theme.OpticalWhite
import com.example.ui.theme.PaleGoldHairline
import com.example.ui.theme.TuscanBronze
import com.example.ui.theme.WarmAlabaster

/**
 * Quiet Luxury Wardrobe Longevity & Rotation Analytics sheet:
 * - Zero consumerist price metrics; focuses on rotation, real color palette, and rediscovering
 *   forgotten garments directly inside the Filament 3D Fitting Room.
 */
@Composable
fun WardrobeAnalyticsSheetContent(
    insights: WardrobeInsights,
    onCreateLookWithForgotten: (Garment) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 32.dp)
            .testTag("wardrobe_analytics_sheet"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Insights,
                contentDescription = null,
                tint = TuscanBronze,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = "ANALISI GUARDAROBA & ROTAZIONE",
                    style = MaterialTheme.typography.labelSmall,
                    color = TuscanBronze
                )
                Text(
                    text = "Equilibrio cromatico e capi da riscoprire",
                    style = MaterialTheme.typography.titleMedium,
                    color = ArchitecturalInk
                )
            }
        }

        // Architectural KPI strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InsightKpiBox("CAPI ATTIVI", "${insights.totalActive}", Modifier.weight(1f))
            InsightKpiBox("ROTAZIONE", "${insights.rotationPercent}%", Modifier.weight(1f))
            InsightKpiBox("FOTO 3D", "${insights.photoCoveragePercent}%", Modifier.weight(1f))
            InsightKpiBox("LAVANDERIA", "${insights.inLaundryCount}", Modifier.weight(1f))
        }

        // Real Wardrobe Color Palette Distribution
        if (insights.colorPalette.isNotEmpty()) {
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
                    Text(
                        text = "PALETTE CROMATICA REALE",
                        style = MaterialTheme.typography.labelSmall,
                        color = TuscanBronze
                    )
                    // Proportional color bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .border(0.8.dp, PaleGoldHairline, RoundedCornerShape(4.dp))
                    ) {
                        insights.colorPalette.forEach { bucket ->
                            Box(
                                modifier = Modifier
                                    .weight(bucket.fraction.coerceAtLeast(0.05f))
                                    .height(14.dp)
                                    .background(ColorHarmonyEngine.parseHexColor(bucket.colorHex))
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        insights.colorPalette.forEach { bucket ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(ColorHarmonyEngine.parseHexColor(bucket.colorHex))
                                            .border(0.8.dp, PaleGoldHairline, CircleShape)
                                    )
                                    Text(bucket.colorName, style = MaterialTheme.typography.bodySmall, color = ArchitecturalInk)
                                }
                                Text(
                                    text = "${bucket.count} capi (${(bucket.fraction * 100).toInt()}%)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Most Worn Staples
        if (insights.mostWorn.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "I PIÙ INDOSSATI",
                    style = MaterialTheme.typography.labelSmall,
                    color = AtelierSage
                )
                insights.mostWorn.forEach { garment ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(6.dp),
                        color = OpticalWhite,
                        border = BorderStroke(0.9.dp, PaleGoldHairline)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(ColorHarmonyEngine.parseHexColor(garment.colorHex))
                                        .border(1.dp, ChampagneGold, CircleShape)
                                )
                                Text(
                                    text = garment.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ArchitecturalInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "${garment.wearCount}X",
                                style = MaterialTheme.typography.labelMedium,
                                color = AtelierSage
                            )
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = PaleGoldHairline)

        // Forgotten Garments with Direct 3D Outfit Creation CTA
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "CAPI DIMENTICATI DA VALORIZZARE (${insights.forgottenGarments.size})",
                style = MaterialTheme.typography.labelSmall,
                color = TuscanBronze
            )
            if (insights.forgottenGarments.isEmpty()) {
                Text(
                    text = "Ottima rotazione: stai indossando regolarmente tutti i tuoi capi attivi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                insights.forgottenGarments.forEach { garment ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(6.dp),
                        color = ChampagneMist,
                        border = BorderStroke(1.dp, PaleGoldHairline)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (!garment.photoUri.isNullOrBlank()) {
                                AsyncImage(
                                    model = garment.photoUri,
                                    contentDescription = garment.name,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.size(42.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(ColorHarmonyEngine.parseHexColor(garment.colorHex))
                                        .border(1.2.dp, ChampagneGold, CircleShape)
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
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ArchitecturalInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (garment.wearCount == 0) "Mai indossato" else "Fermo da oltre 30 giorni",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = { onCreateLookWithForgotten(garment) },
                                shape = RoundedCornerShape(4.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ArchitecturalInk,
                                    contentColor = OpticalWhite
                                ),
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("forgotten_look_${garment.id}")
                            ) {
                                Icon(
                                    Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = ChampagneGold,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("LOOK 3D", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InsightKpiBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(6.dp),
        color = OpticalWhite,
        border = BorderStroke(0.9.dp, PaleGoldHairline)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = ArchitecturalInk)
            Text(label, style = MaterialTheme.typography.labelSmall, color = TuscanBronze, maxLines = 1)
        }
    }
}
