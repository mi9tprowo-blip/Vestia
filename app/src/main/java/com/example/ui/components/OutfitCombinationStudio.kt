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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.domain.AtelierCareEngine
import com.example.domain.ColorHarmonyEngine
import com.example.model.Garment
import com.example.model.GarmentCategory
import com.example.model.GarmentStyleTag
import com.example.model.SavedOutfit
import com.example.ui.theme.ArchitecturalInk
import com.example.ui.theme.AtelierSage
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneMist
import com.example.ui.theme.CoutureCrimson
import com.example.ui.theme.EditorialItalicStyle
import com.example.ui.theme.OpticalWhite
import com.example.ui.theme.PaleGoldHairline
import com.example.ui.theme.TuscanBronze
import com.example.ui.theme.WarmAlabaster

private val OccasionPresets = listOf(
    "Business Sartoriale",
    "Casual Chic",
    "Sera Elegante",
    "Viaggio",
    "Quotidiano"
)

private const val MAX_COMBINATION_GARMENTS = 10

/**
 * Interactive Outfit Combination Composer displaying the user's uploaded clothing items
 * and persisting multi-garment outfit combinations directly into Cloud Firestore.
 */
@Composable
fun OutfitCombinationComposer(
    garments: List<Garment>,
    isSaving: Boolean,
    isPreviewMode: Boolean,
    onSaveCombination: (
        title: String,
        occasion: String,
        selectedGarments: List<Garment>,
        onSaved: () -> Unit
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeGarments = remember(garments) { garments.filter { !it.archived && !it.inLaundry } }
    val uploadedCount = remember(activeGarments) {
        activeGarments.count { !it.photoUri.isNullOrBlank() }
    }

    var onlyUploadedPhotos by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var selectedCategory by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<GarmentCategory?>(null) }
    var selectedIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var title by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var occasion by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(OccasionPresets.first()) }
    var limitReachedHint by remember { mutableStateOf(false) }

    val garmentsById = remember(activeGarments) { activeGarments.associateBy { it.id } }
    val selectedGarments = remember(selectedIds, garmentsById) {
        selectedIds.mapNotNull { garmentsById[it] }
    }

    val displayedGarments = remember(activeGarments, onlyUploadedPhotos, selectedCategory) {
        activeGarments.filter { g ->
            val photoOk = !onlyUploadedPhotos || !g.photoUri.isNullOrBlank()
            val catOk = selectedCategory == null || GarmentCategory.fromRaw(g.category) == selectedCategory
            photoOk && catOk
        }
    }

    val harmony = remember(selectedGarments) {
        ColorHarmonyEngine.evaluateOutfitHarmony(selectedGarments.map { it.colorHex })
    }
    val formalityOk = remember(selectedGarments) {
        AtelierCareEngine.isFormalityCompatible(selectedGarments)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("outfit_combination_composer"),
        shape = RoundedCornerShape(8.dp),
        color = WarmAlabaster,
        border = BorderStroke(1.dp, PaleGoldHairline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Editorial Header
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "ATELIER COMBINAZIONI — FIRESTORE CLOUD",
                    style = MaterialTheme.typography.labelSmall,
                    color = TuscanBronze
                )
                Text(
                    text = "Componi e Salva Outfit",
                    style = MaterialTheme.typography.headlineSmall,
                    color = ArchitecturalInk
                )
                Text(
                    text = "Seleziona fino a $MAX_COMBINATION_GARMENTS capi dal tuo guardaroba per salvare una combinazione completa.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Source toggle: All garments vs Uploaded photos only
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !onlyUploadedPhotos,
                    onClick = { onlyUploadedPhotos = false },
                    label = {
                        Text(
                            text = "TUTTI (${activeGarments.size})",
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ArchitecturalInk,
                        selectedLabelColor = OpticalWhite,
                        containerColor = OpticalWhite
                    ),
                    modifier = Modifier.testTag("combo_filter_all")
                )
                FilterChip(
                    selected = onlyUploadedPhotos,
                    onClick = { onlyUploadedPhotos = true },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    label = {
                        Text(
                            text = "CON FOTO ($uploadedCount)",
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = TuscanBronze,
                        selectedLabelColor = OpticalWhite,
                        selectedLeadingIconColor = OpticalWhite,
                        containerColor = OpticalWhite
                    ),
                    modifier = Modifier.testTag("combo_filter_uploaded")
                )
            }

            // Category filter strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("TUTTE", style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ArchitecturalInk,
                        selectedLabelColor = OpticalWhite,
                        containerColor = OpticalWhite
                    )
                )
                GarmentCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                        label = { Text(cat.labelIt.uppercase(), style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ArchitecturalInk,
                            selectedLabelColor = OpticalWhite,
                            containerColor = OpticalWhite
                        )
                    )
                }
            }

            // 2-Column Visual Gallery of Uploaded Clothing Items (non-nested scroll)
            if (displayedGarments.isEmpty()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(6.dp),
                    color = OpticalWhite,
                    border = BorderStroke(1.dp, PaleGoldHairline)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Checkroom,
                            contentDescription = null,
                            tint = TuscanBronze,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = if (onlyUploadedPhotos) {
                                "Nessun capo con foto caricata in questa categoria."
                            } else {
                                "Nessun capo disponibile in questa categoria."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                val rows = remember(displayedGarments) { displayedGarments.chunked(2) }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            pair.forEach { garment ->
                                val isSelected = selectedIds.contains(garment.id)
                                SelectableGarmentTile(
                                    garment = garment,
                                    isSelected = isSelected,
                                    onToggle = {
                                        if (isSelected) {
                                            selectedIds = selectedIds - garment.id
                                            limitReachedHint = false
                                        } else if (selectedIds.size < MAX_COMBINATION_GARMENTS) {
                                            selectedIds = selectedIds + garment.id
                                            limitReachedHint = false
                                        } else {
                                            limitReachedHint = true
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                    if (limitReachedHint) {
                        Text(
                            text = "Massimo $MAX_COMBINATION_GARMENTS capi per ogni combinazione.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            HorizontalDivider(color = PaleGoldHairline)

            // Selected Combination Tray + Metadata Form
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "COMBINAZIONE SELEZIONATA (${selectedGarments.size}/$MAX_COMBINATION_GARMENTS)",
                            style = MaterialTheme.typography.labelSmall,
                            color = TuscanBronze
                        )
                        if (selectedGarments.isNotEmpty()) {
                            Text(
                                text = "Armonia ${harmony.score}% — ${harmony.harmonyType}",
                                style = MaterialTheme.typography.titleSmall,
                                color = ArchitecturalInk
                            )
                        }
                    }
                    if (selectedGarments.isNotEmpty()) {
                        TextButton(onClick = { selectedIds = emptyList() }) {
                            Text("SVUOTA", style = MaterialTheme.typography.labelSmall, color = TuscanBronze)
                        }
                    }
                }

                if (selectedGarments.isNotEmpty()) {
                    // Selected garment pills
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        selectedGarments.forEach { garment ->
                            Surface(
                                shape = RoundedCornerShape(4.dp),
                                color = OpticalWhite,
                                border = BorderStroke(1.dp, ChampagneGold),
                                modifier = Modifier.clickable { selectedIds = selectedIds - garment.id }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(ColorHarmonyEngine.parseHexColor(garment.colorHex))
                                            .border(0.6.dp, PaleGoldHairline, CircleShape)
                                    )
                                    Text(
                                        text = garment.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ArchitecturalInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Rimuovi capo",
                                        tint = TuscanBronze,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Dress code status pill
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (formalityOk) AtelierSage.copy(alpha = 0.12f) else CoutureCrimson.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = if (formalityOk) {
                                "COERENZA SARTORIALE CONFERMATA"
                            } else {
                                "ATTENZIONE: SCARTO DI FORMALITA TRA I CAPI"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (formalityOk) AtelierSage else CoutureCrimson,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(100) },
                    label = { Text("Titolo combinazione") },
                    placeholder = { Text("es. Elegante Invernale Milano") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("combo_title_input")
                )

                // Occasion presets
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OccasionPresets.forEach { preset ->
                        FilterChip(
                            selected = occasion == preset,
                            onClick = { occasion = preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = TuscanBronze,
                                selectedLabelColor = OpticalWhite,
                                containerColor = OpticalWhite
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = occasion,
                    onValueChange = { occasion = it.take(60) },
                    label = { Text("Occasione / Dress Code") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("combo_occasion_input")
                )

                Button(
                    onClick = {
                        onSaveCombination(
                            title,
                            occasion,
                            selectedGarments
                        ) {
                            selectedIds = emptyList()
                            title = ""
                        }
                    },
                    enabled = selectedGarments.isNotEmpty() && !isSaving,
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArchitecturalInk,
                        contentColor = OpticalWhite
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_combination_firestore_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = ChampagneGold,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("SALVATAGGIO IN CORSO...", style = MaterialTheme.typography.labelMedium)
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.BookmarkAdded,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isPreviewMode) {
                                "SALVA COMBINAZIONE (LOCALE)"
                            } else {
                                "SALVA COMBINAZIONE SU FIRESTORE"
                            },
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectableGarmentTile(
    garment: Garment,
    isSelected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clickable(onClick = onToggle)
            .testTag("combo_garment_${garment.id}"),
        shape = RoundedCornerShape(6.dp),
        color = if (isSelected) ChampagneMist else OpticalWhite,
        border = BorderStroke(
            width = if (isSelected) 1.8.dp else 1.dp,
            color = if (isSelected) TuscanBronze else PaleGoldHairline
        )
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.2f)
                    .background(if (isSelected) ChampagneMist else WarmAlabaster),
                contentAlignment = Alignment.Center
            ) {
                if (!garment.photoUri.isNullOrBlank()) {
                    AsyncImage(
                        model = garment.photoUri,
                        contentDescription = garment.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(ColorHarmonyEngine.parseHexColor(garment.colorHex))
                                .border(1.2.dp, ChampagneGold, CircleShape)
                        )
                        Text(
                            text = garment.colorName.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }

                // Category badge top-left
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp),
                    shape = RoundedCornerShape(3.dp),
                    color = OpticalWhite.copy(alpha = 0.92f),
                    border = BorderStroke(0.6.dp, PaleGoldHairline)
                ) {
                    Text(
                        text = GarmentCategory.fromRaw(garment.category).labelIt.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = ArchitecturalInk,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }

                // Selection checkmark top-right
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(ArchitecturalInk),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = "Selezionato",
                            tint = ChampagneGold,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = garment.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = ArchitecturalInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = garment.fabric,
                    style = EditorialItalicStyle,
                    color = TuscanBronze,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (garment.styleTags.isNotEmpty()) {
                    Text(
                        text = garment.styleTags.take(2).joinToString(" · ") {
                            GarmentStyleTag.displayLabel(it).uppercase()
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Displays a saved outfit combination from Firestore with visual thumbnails of its constituent garments,
 * harmony telemetry, wear action, and one-tap loading into the Fitting Room.
 */
@Composable
fun SavedOutfitCombinationCard(
    outfit: SavedOutfit,
    garmentsById: Map<String, Garment>,
    onTryInFitting: () -> Unit,
    onWearOutfit: () -> Unit,
    onDelete: () -> Unit,
    onShareOutfit: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val resolvedGarments = remember(outfit.garmentIds, garmentsById) {
        outfit.garmentIds.mapNotNull { garmentsById[it] }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("saved_outfit_card_${outfit.id}"),
        shape = RoundedCornerShape(6.dp),
        color = OpticalWhite,
        border = BorderStroke(1.dp, PaleGoldHairline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            var showDeleteConfirm by remember { mutableStateOf(false) }
            if (showDeleteConfirm) {
                VestiaConfirmDeleteDialog(
                    title = "Eliminare questo outfit?",
                    message = "La combinazione \"${outfit.title}\" verrà rimossa dall'archivio.",
                    onConfirm = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                    onDismiss = { showDeleteConfirm = false }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = outfit.occasion.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = "· INDOSSATO ${outfit.wornCount}X",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    Text(
                        text = outfit.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Armonia ${outfit.harmonyScore}% (${outfit.harmonyType}) · ${outfit.garmentIds.size} capi",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (onShareOutfit != null) {
                    IconButton(
                        onClick = onShareOutfit,
                        modifier = Modifier.testTag("share_saved_outfit_${outfit.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = "Condividi look editoriale",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                IconButton(onClick = { showDeleteConfirm = true }) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = "Elimina outfit",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Visual thumbnail strip of the garments in this combination
            if (resolvedGarments.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    resolvedGarments.forEach { garment ->
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = WarmAlabaster,
                            border = BorderStroke(0.8.dp, PaleGoldHairline)
                        ) {
                            Row(
                                modifier = Modifier.padding(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (!garment.photoUri.isNullOrBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(OpticalWhite),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        AsyncImage(
                                            model = garment.photoUri,
                                            contentDescription = garment.name,
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(2.dp)
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(ColorHarmonyEngine.parseHexColor(garment.colorHex))
                                            .border(0.8.dp, ChampagneGold, CircleShape)
                                    )
                                }
                                Text(
                                    text = garment.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ArchitecturalInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (outfit.stylistNote.isNotBlank()) {
                Text(
                    text = outfit.stylistNote,
                    style = EditorialItalicStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onTryInFitting,
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, TuscanBronze),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Style,
                        contentDescription = null,
                        tint = TuscanBronze,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("PROVA", style = MaterialTheme.typography.labelSmall, color = ArchitecturalInk)
                }
                Button(
                    onClick = onWearOutfit,
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ArchitecturalInk,
                        contentColor = OpticalWhite
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                ) {
                    Text("INDOSSA OGGI", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
