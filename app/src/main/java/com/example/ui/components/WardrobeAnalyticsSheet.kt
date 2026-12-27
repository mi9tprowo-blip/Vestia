package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.ColorHarmonyEngine
import com.example.model.Garment
import com.example.model.GarmentCategory
import com.example.model.WardrobeInsights
import com.example.ui.theme.AtelierSage

/**
 * Quiet Luxury Wardrobe Longevity & Rotation Analytics sheet using theme tokens
 * and shared GarmentThumbnail components.
 */
@Composable
fun WardrobeAnalyticsSheetContent(
    insights: WardrobeInsights,
    onCreateLookWithForgotten: (Garment) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val paletteDescription = if (insights.colorPalette.isEmpty()) {
        "Palette cromatica vuota"
    } else {
        insights.colorPalette.joinToString(", ") { "${it.colorName} ${(it.fraction * 100).toInt()}%" }
    }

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
                tint = colorScheme.secondary,
                modifier = Modifier.size(20.dp)
            )
            Column {
                Text(
                    text = "ANALISI GUARDAROBA & ROTAZIONE",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.secondary
                )
                Text(
                    text = "Equilibrio cromatico e capi da riscoprire",
                    style = MaterialTheme.typography.titleMedium,
                    color = colorScheme.onSurface
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InsightKpiBox("ATTIVI", "${insights.totalActive}", Modifier.weight(1f))
            InsightKpiBox("ROTAZIONE", "${insights.rotationPercent}%", Modifier.weight(1f))
            InsightKpiBox("FOTO 3D", "${insights.photoCoveragePercent}%", Modifier.weight(1f))
            InsightKpiBox("LAVAGGIO", "${insights.inLaundryCount}", Modifier.weight(1f))
        }

        if (insights.colorPalette.isNotEmpty()) {
            VestiaCard(containerColor = colorScheme.surfaceVariant) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "PALETTE CROMATICA REALE",
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.secondary
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .border(0.8.dp, colorScheme.outline, RoundedCornerShape(4.dp))
                            .semantics { contentDescription = "Distribuzione colori: $paletteDescription" }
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
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(ColorHarmonyEngine.parseHexColor(bucket.colorHex))
                                            .border(0.8.dp, colorScheme.outline, CircleShape)
                                    )
                                    Text(
                                        bucket.colorName,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${bucket.count} capi (${(bucket.fraction * 100).toInt()}%)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        if (insights.mostWorn.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "I PIÙ INDOSSATI",
                    style = MaterialTheme.typography.labelSmall,
                    color = AtelierSage
                )
                insights.mostWorn.forEach { garment ->
                    VestiaCard(shape = RoundedCornerShape(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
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
                                        .border(1.dp, colorScheme.tertiary, CircleShape)
                                )
                                Text(
                                    text = garment.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colorScheme.onSurface,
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

        HorizontalDivider(color = colorScheme.outline)

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "CAPI DIMENTICATI DA VALORIZZARE (${insights.forgottenGarments.size})",
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.secondary
            )
            when {
                insights.totalActive == 0 -> {
                    Text(
                        text = "L'armadio è ancora vuoto. Aggiunga i suoi primi capi per visualizzare la rotazione e i suggerimenti cromatici.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
                insights.forgottenGarments.isEmpty() -> {
                    Text(
                        text = "Ottima rotazione: sta indossando regolarmente tutti i suoi capi attivi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
                else -> {
                    insights.forgottenGarments.forEach { garment ->
                        VestiaCard(
                            containerColor = colorScheme.primaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                GarmentThumbnail(
                                    garment = garment,
                                    swatchSize = 28.dp,
                                    modifier = Modifier.size(44.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = GarmentCategory.fromRaw(garment.category).labelIt.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colorScheme.secondary
                                    )
                                    Text(
                                        text = garment.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (garment.wearCount == 0) "Mai indossato" else "Fermo da oltre 30 giorni",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colorScheme.onSurfaceVariant
                                    )
                                }
                                VestiaPrimaryButton(
                                    onClick = { onCreateLookWithForgotten(garment) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier
                                        .heightIn(min = 44.dp)
                                        .testTag("forgotten_look_${garment.id}")
                                ) {
                                    Icon(
                                        Icons.Outlined.AutoAwesome,
                                        contentDescription = null,
                                        tint = colorScheme.tertiary,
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
}

@Composable
private fun InsightKpiBox(label: String, value: String, modifier: Modifier = Modifier) {
    val colorScheme = MaterialTheme.colorScheme
    androidx.compose.material3.Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                value,
                style = com.example.ui.theme.EditorialKpiStyle,
                color = colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
