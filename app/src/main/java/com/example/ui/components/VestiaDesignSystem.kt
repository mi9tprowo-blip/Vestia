package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.ColorHarmonyEngine
import com.example.model.Garment

/**
 * Returns a high-contrast foreground color (dark ink or white) over an arbitrary garment swatch color.
 */
fun contrastColorForHex(hex: String): Color {
    val bg = ColorHarmonyEngine.parseHexColor(hex)
    return if (bg.luminance() > 0.52f) Color(0xFF111111) else Color(0xFFFFFFFF)
}

/**
 * Shared garment visual thumbnail: renders the local cutout PNG/JPG when present,
 * otherwise a refined color-swatch studio frame with a contrast-aware icon.
 */
@Composable
fun GarmentThumbnail(
    garment: Garment,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(8.dp),
    contentScale: ContentScale = ContentScale.Fit,
    imagePadding: Dp = 4.dp,
    swatchSize: Dp = 36.dp,
    showBorder: Boolean = true
) {
    val colorScheme = MaterialTheme.colorScheme
    val borderModifier = if (showBorder) {
        Modifier.border(0.75.dp, colorScheme.outline, shape)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(colorScheme.surfaceVariant)
            .then(borderModifier),
        contentAlignment = Alignment.Center
    ) {
        val uri = garment.photoUri
        if (!uri.isNullOrBlank()) {
            AsyncImage(
                model = uri,
                contentDescription = garment.name,
                contentScale = contentScale,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(imagePadding)
            )
        } else {
            val swatchColor = ColorHarmonyEngine.parseHexColor(garment.colorHex)
            Box(
                modifier = Modifier
                    .size(swatchSize)
                    .clip(CircleShape)
                    .background(swatchColor)
                    .border(0.8.dp, colorScheme.outline.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Checkroom,
                    contentDescription = null,
                    tint = contrastColorForHex(garment.colorHex).copy(alpha = 0.85f),
                    modifier = Modifier.size(swatchSize * 0.5f)
                )
            }
        }
    }
}

@Composable
fun VestiaCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outline,
    shape: Shape = RoundedCornerShape(10.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = containerColor,
        border = BorderStroke(0.85.dp, borderColor)
    ) {
        androidx.compose.foundation.layout.Column(content = content)
    }
}

@Composable
fun VestiaFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1
            )
        },
        leadingIcon = leadingIcon,
        shape = RoundedCornerShape(6.dp),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = colorScheme.outline,
            selectedBorderColor = colorScheme.primary,
            borderWidth = 0.8.dp
        ),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = colorScheme.surface,
            labelColor = colorScheme.onSurfaceVariant,
            selectedContainerColor = colorScheme.primary,
            selectedLabelColor = colorScheme.onPrimary,
            selectedLeadingIconColor = colorScheme.tertiary
        ),
        modifier = modifier.heightIn(min = 38.dp)
    )
}

@Composable
fun VestiaPrimaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(6.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = colorScheme.primary,
            contentColor = colorScheme.onPrimary,
            disabledContainerColor = colorScheme.outline.copy(alpha = 0.65f),
            disabledContentColor = colorScheme.onSurfaceVariant
        ),
        contentPadding = contentPadding,
        modifier = modifier.heightIn(min = 48.dp),
        content = content
    )
}

@Composable
fun VestiaSecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(0.9.dp, colorScheme.outline),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = colorScheme.onSurface
        ),
        contentPadding = contentPadding,
        modifier = modifier.heightIn(min = 48.dp),
        content = content
    )
}

/**
 * Reusable confirmation dialog for destructive user actions (delete garment, outfit, or calendar entry).
 */
@Composable
fun VestiaConfirmDeleteDialog(
    title: String,
    message: String,
    confirmLabel: String = "ELIMINA",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colorScheme.surface,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = colorScheme.onSurface
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = confirmLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.error
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "ANNULLA",
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant
                )
            }
        }
    )
}

/**
 * Editorial section header inspired by luxury fashion houses (Indyx / Net-a-Porter):
 * crisp tracked eyebrow, optional Didone headline, optional trailing action, and a subtle hairline rule.
 */
@Composable
fun EditorialSectionHeader(
    eyebrow: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    showRule: Boolean = true,
    trailing: (@Composable () -> Unit)? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = eyebrow.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!title.isNullOrBlank()) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (trailing != null) {
                trailing()
            }
        }
        if (showRule) {
            HorizontalDivider(
                color = colorScheme.outline.copy(alpha = 0.8f),
                thickness = 0.75.dp
            )
        }
    }
}

/**
 * Minimalist architectural harmony score meter inspired by quiet-luxury telemetry strips.
 */
@Composable
fun HarmonyMeterBar(
    score: Int,
    modifier: Modifier = Modifier,
    height: Dp = 3.dp
) {
    val colorScheme = MaterialTheme.colorScheme
    val fraction = (score.coerceIn(0, 100)) / 100f
    val animatedFraction by animateFloatAsState(
        targetValue = fraction,
        animationSpec = tween(durationMillis = 420),
        label = "harmony_meter"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(colorScheme.outline.copy(alpha = 0.65f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animatedFraction)
                .height(height)
                .clip(CircleShape)
                .background(colorScheme.secondary)
        )
    }
}

/**
 * Sleek segmented pill track replacing bulky separate FilterChips for primary mode switching.
 */
@Composable
fun <T> VestiaSegmentedControl(
    options: List<T>,
    selectedOption: T,
    labelProvider: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String? = null
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(50),
        color = colorScheme.surfaceVariant,
        border = BorderStroke(0.6.dp, colorScheme.outline.copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            options.forEach { option ->
                val selected = option == selectedOption
                val tagModifier = if (testTagPrefix != null && option is Enum<*>) {
                    Modifier.testTag("${testTagPrefix}_${option.name.lowercase()}")
                } else {
                    Modifier
                }
                Surface(
                    onClick = { onSelect(option) },
                    shape = RoundedCornerShape(50),
                    color = if (selected) colorScheme.surface else Color.Transparent,
                    border = if (selected) BorderStroke(0.7.dp, colorScheme.outline) else null,
                    shadowElevation = if (selected) 1.5.dp else 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 38.dp)
                        .then(tagModifier)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = labelProvider(option),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) colorScheme.onSurface else colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

