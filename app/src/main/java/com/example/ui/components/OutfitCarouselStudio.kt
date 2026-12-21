package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import coil.compose.AsyncImage
import com.example.domain.AtelierCareEngine
import com.example.domain.ColorHarmonyEngine
import com.example.model.Garment
import com.example.model.GarmentCategory
import com.example.ui.theme.ArchitecturalInk
import com.example.ui.theme.AtelierSage
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneMist
import com.example.ui.theme.CoutureCrimson
import com.example.ui.theme.OpticalWhite
import com.example.ui.theme.PaleGoldHairline
import com.example.ui.theme.TuscanBronze
import com.example.ui.theme.WarmAlabaster
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

/**
 * Dressing order for the swipeable category carousels:
 * Outerwear (layered OVER Top) -> Top -> Bottom -> Shoes -> Accessories.
 */
private val CarouselCategoryOrder = listOf(
    GarmentCategory.OUTERWEAR,
    GarmentCategory.TOP,
    GarmentCategory.BOTTOM,
    GarmentCategory.SHOES,
    GarmentCategory.ACCESSORIES
)

/**
 * Interactive category-divided garment carousels ("Clueless"-inspired atelier rails).
 * Users swipe left/right on each category row to try garments live onto the mannequin,
 * or capture/upload a photo right into a category's carousel.
 */
@Composable
fun CategoryCarouselDeck(
    garments: List<Garment>,
    selectedLayers: Map<GarmentCategory, Garment>,
    onSelectCategoryGarment: (GarmentCategory, Garment?) -> Unit,
    onTakePhotoForCategory: (GarmentCategory) -> Unit,
    onPickGalleryPhotoForCategory: (GarmentCategory) -> Unit,
    onAttachCutoutForGarment: (Garment) -> Unit
) {
    val activeGarments = remember(garments) { garments.filter { !it.archived && !it.inLaundry } }
    val laundryCount = remember(garments) { garments.count { !it.archived && it.inLaundry } }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("category_carousel_deck"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "CAROSELLI PER CATEGORIA",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = if (laundryCount > 0) {
                        "Scorra per abbinare sul manichino ($laundryCount capi in lavanderia esclusi)"
                    } else {
                        "Scorra da destra a sinistra per abbinare i capi sul manichino"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        CarouselCategoryOrder.forEach { category ->
            val categoryItems = remember(activeGarments, category) {
                activeGarments.filter { GarmentCategory.fromRaw(it.category) == category }
            }
            CategorySwipeCarouselRow(
                category = category,
                garments = categoryItems,
                selectedGarment = selectedLayers[category],
                onGarmentSelected = { garment -> onSelectCategoryGarment(category, garment) },
                onTakePhoto = { onTakePhotoForCategory(category) },
                onPickGalleryPhoto = { onPickGalleryPhotoForCategory(category) },
                onAttachCutoutForGarment = onAttachCutoutForGarment
            )
        }
    }
}

@Composable
private fun CategorySwipeCarouselRow(
    category: GarmentCategory,
    garments: List<Garment>,
    selectedGarment: Garment?,
    onGarmentSelected: (Garment?) -> Unit,
    onTakePhoto: () -> Unit,
    onPickGalleryPhoto: () -> Unit,
    onAttachCutoutForGarment: (Garment) -> Unit
) {
    val scope = rememberCoroutineScope()
    val currentSelectedId by androidx.compose.runtime.rememberUpdatedState(selectedGarment?.id)
    val currentOnSelected by androidx.compose.runtime.rememberUpdatedState(onGarmentSelected)

    val totalPages = garments.size + 1
    val targetPageForSelection = remember(selectedGarment?.id, garments) {
        if (selectedGarment == null) {
            0
        } else {
            val idx = garments.indexOfFirst { it.id == selectedGarment.id }
            if (idx >= 0) idx + 1 else 0
        }
    }

    val pagerState = rememberPagerState(
        initialPage = targetPageForSelection.coerceIn(0, (totalPages - 1).coerceAtLeast(0)),
        pageCount = { totalPages }
    )

    LaunchedEffect(targetPageForSelection, totalPages) {
        val clamped = targetPageForSelection.coerceIn(0, (totalPages - 1).coerceAtLeast(0))
        if (pagerState.currentPage != clamped) {
            pagerState.animateScrollToPage(clamped)
        }
    }

    LaunchedEffect(pagerState, garments) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { settled ->
                val chosen = if (settled <= 0) null else garments.getOrNull(settled - 1)
                if (chosen?.id != currentSelectedId) {
                    currentOnSelected(chosen)
                }
            }
    }

    val layerHint = when (category) {
        GarmentCategory.OUTERWEAR -> "Sopra il Top"
        GarmentCategory.TOP -> "Sotto il Capospalla"
        GarmentCategory.BOTTOM -> "Pantaloni / Gonne"
        GarmentCategory.SHOES -> "Base Outfit"
        GarmentCategory.ACCESSORIES -> "Dettaglio Finale"
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("carousel_row_${category.name.lowercase()}"),
        shape = RoundedCornerShape(8.dp),
        color = OpticalWhite,
        border = BorderStroke(
            width = if (selectedGarment != null) 1.1.dp else 0.9.dp,
            color = if (selectedGarment != null) ChampagneGold else PaleGoldHairline
        )
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Row Header: Category title, live counter, and quick Camera / Gallery add buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = category.labelIt.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = TuscanBronze
                        )
                        Text(
                            text = "• $layerHint",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = selectedGarment?.name ?: "Nessun capo selezionato",
                        style = MaterialTheme.typography.titleSmall,
                        color = ArchitecturalInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (garments.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = WarmAlabaster,
                            border = BorderStroke(0.8.dp, PaleGoldHairline)
                        ) {
                            Text(
                                text = "${pagerState.currentPage}/${garments.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Quick Camera Capture directly into this category's carousel
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = ArchitecturalInk,
                        modifier = Modifier
                            .clickable(onClick = onTakePhoto)
                            .testTag("carousel_camera_${category.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AddAPhoto,
                                contentDescription = "Scatta foto ${category.labelIt}",
                                tint = ChampagneGold,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "FOTO",
                                style = MaterialTheme.typography.labelSmall,
                                color = OpticalWhite
                            )
                        }
                    }

                    // Quick Gallery Picker directly into this category's carousel
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = WarmAlabaster,
                        border = BorderStroke(0.9.dp, PaleGoldHairline),
                        modifier = Modifier
                            .clickable(onClick = onPickGalleryPhoto)
                            .testTag("carousel_gallery_${category.name.lowercase()}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoLibrary,
                            contentDescription = "Aggiungi da galleria ${category.labelIt}",
                            tint = ArchitecturalInk,
                            modifier = Modifier
                                .padding(6.dp)
                                .size(14.dp)
                        )
                    }
                }
            }

            if (garments.isEmpty()) {
                // Friendly empty state with direct CTA to photograph or pick a garment
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .clickable(onClick = onTakePhoto),
                    shape = RoundedCornerShape(6.dp),
                    color = WarmAlabaster,
                    border = BorderStroke(1.dp, PaleGoldHairline)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AddAPhoto,
                            contentDescription = null,
                            tint = TuscanBronze,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Nessun capo in ${category.labelIt}. Scatti o carichi una foto per inserirlo nel carosello.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                // Swipeable Horizontal Carousel with Left/Right Arrows & Peeking Adjacent Items
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            val prev = if (pagerState.currentPage > 0) pagerState.currentPage - 1 else totalPages - 1
                            scope.launch { pagerState.animateScrollToPage(prev) }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("carousel_prev_${category.name.lowercase()}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                            contentDescription = "Capo precedente in ${category.labelIt}",
                            tint = ArchitecturalInk
                        )
                    }

                    HorizontalPager(
                        state = pagerState,
                        contentPadding = PaddingValues(horizontal = 36.dp),
                        pageSpacing = 10.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(118.dp)
                            .testTag("carousel_pager_${category.name.lowercase()}")
                    ) { page ->
                        val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                            .absoluteValue
                            .coerceIn(0f, 1f)
                        val scale = lerp(0.88f, 1f, 1f - pageOffset)
                        val alpha = lerp(0.55f, 1f, 1f - pageOffset)

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    this.alpha = alpha
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (page == 0) {
                                CarouselEmptySlotCard(
                                    category = category,
                                    isSelected = pagerState.currentPage == 0,
                                    onClick = { scope.launch { pagerState.animateScrollToPage(0) } }
                                )
                            } else {
                                val garment = garments.getOrNull(page - 1)
                                if (garment != null) {
                                    CarouselGarmentCard(
                                        garment = garment,
                                        isSelected = pagerState.currentPage == page,
                                        onClick = {
                                            if (pagerState.currentPage != page) {
                                                scope.launch { pagerState.animateScrollToPage(page) }
                                            }
                                        },
                                        onReplacePhoto = { onAttachCutoutForGarment(garment) }
                                    )
                                }
                            }
                        }
                    }

                    IconButton(
                        onClick = {
                            val next = (pagerState.currentPage + 1) % totalPages
                            scope.launch { pagerState.animateScrollToPage(next) }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("carousel_next_${category.name.lowercase()}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                            contentDescription = "Capo successivo in ${category.labelIt}",
                            tint = ArchitecturalInk
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CarouselEmptySlotCard(
    category: GarmentCategory,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(6.dp),
        color = if (isSelected) WarmAlabaster else OpticalWhite,
        border = BorderStroke(
            width = if (isSelected) 1.3.dp else 0.9.dp,
            color = if (isSelected) TuscanBronze else PaleGoldHairline
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Block,
                contentDescription = null,
                tint = TuscanBronze,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Senza ${category.labelIt}",
                style = MaterialTheme.typography.labelMedium,
                color = ArchitecturalInk,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Scorri per scegliere",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun CarouselGarmentCard(
    garment: Garment,
    isSelected: Boolean,
    onClick: () -> Unit,
    onReplacePhoto: () -> Unit
) {
    val hasPhoto = !garment.photoUri.isNullOrBlank()
    val resting = remember(garment.lastWornAt, garment.fabric) { AtelierCareEngine.isResting(garment) }
    val colorScheme = MaterialTheme.colorScheme

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onClick)
            .testTag("carousel_card_${garment.id}"),
        shape = RoundedCornerShape(6.dp),
        color = if (isSelected) colorScheme.primaryContainer else colorScheme.surfaceVariant,
        border = BorderStroke(
            width = if (isSelected) 1.6.dp else 0.9.dp,
            color = if (isSelected) colorScheme.secondary else colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(colorScheme.surface)
                    .border(0.8.dp, colorScheme.outline, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (hasPhoto) {
                    AsyncImage(
                        model = garment.photoUri,
                        contentDescription = garment.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp)
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(ColorHarmonyEngine.parseHexColor(garment.colorHex))
                                .border(1.2.dp, colorScheme.tertiary, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Checkroom,
                                contentDescription = null,
                                tint = contrastColorForHex(garment.colorHex).copy(alpha = 0.85f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = garment.colorName,
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = garment.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = garment.fabric,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (resting) "IN RIPOSO" else if (hasPhoto) "FOTO REALE" else "FORM. ${garment.formality}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (resting) colorScheme.error else if (hasPhoto) AtelierSage else colorScheme.secondary
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = colorScheme.surface,
                        border = BorderStroke(0.8.dp, colorScheme.outline),
                        modifier = Modifier
                            .size(34.dp)
                            .clickable(onClick = onReplacePhoto)
                            .testTag("carousel_cutout_${garment.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCut,
                                contentDescription = "Aggiorna foto scontornata",
                                tint = colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
