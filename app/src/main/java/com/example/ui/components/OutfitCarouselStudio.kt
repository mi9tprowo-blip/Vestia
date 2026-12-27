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

    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("category_carousel_deck"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        EditorialSectionHeader(
            eyebrow = "Abbina capi",
            title = "Caroselli",
            showRule = true
        )
        if (laundryCount > 0) {
            Text(
                text = "$laundryCount capi in lavanderia esclusi",
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant
            )
        }

        CarouselCategoryOrder.forEachIndexed { index, category ->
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
            if (index < CarouselCategoryOrder.lastIndex) {
                androidx.compose.material3.HorizontalDivider(
                    color = colorScheme.outline.copy(alpha = 0.6f),
                    thickness = 0.6.dp
                )
            }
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
    val colorScheme = MaterialTheme.colorScheme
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

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .testTag("carousel_row_${category.name.lowercase()}"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Minimal Row Header: Category title + counter + Camera/Gallery controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = category.labelIt,
                    style = MaterialTheme.typography.titleMedium,
                    color = colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (garments.isNotEmpty()) {
                    Text(
                        text = "${pagerState.currentPage}/${garments.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = colorScheme.primary,
                    modifier = Modifier
                        .clickable(onClick = onTakePhoto)
                        .testTag("carousel_camera_${category.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AddAPhoto,
                            contentDescription = "Scatta foto ${category.labelIt}",
                            tint = colorScheme.tertiary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Foto",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onPrimary
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = colorScheme.surfaceVariant,
                    modifier = Modifier
                        .size(34.dp)
                        .clickable(onClick = onPickGalleryPhoto)
                        .testTag("carousel_gallery_${category.name.lowercase()}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoLibrary,
                            contentDescription = "Aggiungi da galleria ${category.labelIt}",
                            tint = colorScheme.onSurface,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        if (garments.isEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onTakePhoto),
                shape = RoundedCornerShape(10.dp),
                color = colorScheme.surfaceVariant
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AddAPhoto,
                        contentDescription = null,
                        tint = colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Aggiungi una foto",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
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
                        .size(44.dp)
                        .testTag("carousel_prev_${category.name.lowercase()}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                        contentDescription = "Capo precedente in ${category.labelIt}",
                        tint = colorScheme.onBackground
                    )
                }

                HorizontalPager(
                    state = pagerState,
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    pageSpacing = 12.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(132.dp)
                        .testTag("carousel_pager_${category.name.lowercase()}")
                ) { page ->
                    val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                        .absoluteValue
                        .coerceIn(0f, 1f)
                    val scale = lerp(0.86f, 1f, 1f - pageOffset)
                    val alpha = lerp(0.52f, 1f, 1f - pageOffset)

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
                        .size(44.dp)
                        .testTag("carousel_next_${category.name.lowercase()}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = "Capo successivo in ${category.labelIt}",
                        tint = colorScheme.onBackground
                    )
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
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxSize()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (isSelected) colorScheme.surfaceVariant else colorScheme.surface,
        border = BorderStroke(
            width = if (isSelected) 1.dp else 0.7.dp,
            color = if (isSelected) colorScheme.secondary else colorScheme.outline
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
                tint = colorScheme.secondary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Nessuno",
                style = MaterialTheme.typography.titleSmall,
                color = colorScheme.onSurface,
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
