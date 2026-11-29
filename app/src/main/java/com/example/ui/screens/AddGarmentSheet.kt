package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.ColorHarmonyEngine
import com.example.domain.GarmentCutoutEngine
import com.example.domain.GarmentCutoutResult
import com.example.model.GarmentCategory
import com.example.model.GarmentSeason
import com.example.model.GarmentStyleTag
import com.example.model.GarmentVisionDraft
import com.example.ui.theme.ArchitecturalInk
import com.example.ui.theme.AtelierSage
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneMist
import com.example.ui.theme.OpticalWhite
import com.example.ui.theme.PaleGoldHairline
import com.example.ui.theme.TuscanBronze
import com.example.ui.theme.WarmAlabaster
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val EditorialSwatches = listOf(
    "#111111" to "Nero Inchiostro",
    "#1C2430" to "Blu Notte",
    "#4D463F" to "Tortora Scuro",
    "#B8976C" to "Cammello",
    "#F5F2EB" to "Avorio",
    "#4B3629" to "Testa di Moro",
    "#3E5641" to "Verde Bosco",
    "#6E2B33" to "Bordeaux"
)

private val NobleFabrics = listOf(
    "Cashmere",
    "Lana Vergine",
    "Seta Naturale",
    "Lino Delave",
    "Popeline Doppio Ritorto",
    "Lana Merino",
    "Cotone Egiziano",
    "Pelle Vitello"
)

@Composable
fun AddGarmentSheetContent(
    visionDraft: GarmentVisionDraft?,
    visionLoading: Boolean,
    visionError: String?,
    onAnalyzePhoto: (Bitmap) -> Unit,
    onSave: (
        name: String,
        category: GarmentCategory,
        subcategory: String,
        fabric: String,
        brand: String,
        colorHex: String,
        colorName: String,
        season: GarmentSeason,
        formality: Int,
        thermalWeight: Int,
        careGuide: String,
        editorialNotes: String,
        photoUri: String?,
        styleTags: List<String>
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(GarmentCategory.TOP) }
    var subcategory by remember { mutableStateOf("") }
    var fabric by remember { mutableStateOf("Cashmere") }
    var brand by remember { mutableStateOf("") }
    var colorHex by remember { mutableStateOf("#1C2430") }
    var colorName by remember { mutableStateOf("Blu Notte") }
    var season by remember { mutableStateOf(GarmentSeason.ALL_SEASON) }
    var formality by remember { mutableFloatStateOf(7f) }
    var thermalWeight by remember { mutableFloatStateOf(3f) }
    var careGuide by remember { mutableStateOf("") }
    var editorialNotes by remember { mutableStateOf("") }
    var selectedTags by remember { mutableStateOf<List<String>>(emptyList()) }
    var tagsAutoAssigned by remember { mutableStateOf(false) }

    var cutoutResult by remember { mutableStateOf<GarmentCutoutResult?>(null) }
    var useCutoutVersion by remember { mutableStateOf(true) }
    var cutoutLoading by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val selectedPhotoUri: Uri? = when {
        cutoutResult == null -> null
        useCutoutVersion -> cutoutResult!!.cutoutUri
        else -> cutoutResult!!.originalUri
    }

    // Apply Gemini Vision structured draft automatically
    LaunchedEffect(visionDraft) {
        if (visionDraft != null) {
            name = visionDraft.name
            category = visionDraft.category
            subcategory = visionDraft.subcategory
            fabric = visionDraft.fabric
            colorHex = visionDraft.colorHex
            colorName = visionDraft.colorName
            season = visionDraft.season
            formality = visionDraft.formality.toFloat()
            thermalWeight = visionDraft.thermalWeight.toFloat()
            careGuide = visionDraft.careGuide
            editorialNotes = visionDraft.editorialNotes
            selectedTags = visionDraft.styleTags
            tagsAutoAssigned = visionDraft.styleTags.isNotEmpty()
        }
    }

    val processSelectedPhoto: (Uri) -> Unit = { uri ->
        scope.launch {
            cutoutLoading = true
            val bitmap = loadBitmapFromUri(context, uri)
            if (bitmap != null) {
                onAnalyzePhoto(bitmap)
                val result = GarmentCutoutEngine.extractGarmentCutout(context, bitmap)
                cutoutResult = result
                useCutoutVersion = result.wasCutOut
            }
            cutoutLoading = false
        }
    }

    // Zero-permission Android Photo Picker -> ML Kit On-Device Cutout + Gemini Vision
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            processSelectedPhoto(uri)
        }
    }

    // Zero-permission System Camera Capture via FileProvider -> ML Kit Cutout + Gemini Vision
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val captured = pendingCameraUri
        pendingCameraUri = null
        if (success && captured != null) {
            processSelectedPhoto(captured)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "CATALOGAZIONE CAPO",
            style = MaterialTheme.typography.labelMedium,
            color = TuscanBronze
        )
        Text(
            text = "Nuovo Capo in Atelier",
            style = MaterialTheme.typography.headlineMedium,
            color = ArchitecturalInk
        )

        // Photo Picker + ML Kit On-Device Cutout + Gemini Vision Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            color = ChampagneMist,
            border = BorderStroke(1.dp, PaleGoldHairline)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (selectedPhotoUri != null || cutoutLoading) {
                        Box(
                            modifier = Modifier
                                .size(82.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(OpticalWhite)
                                .border(1.dp, ChampagneGold, RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (cutoutLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = TuscanBronze,
                                    strokeWidth = 2.dp
                                )
                            } else if (selectedPhotoUri != null) {
                                AsyncImage(
                                    model = selectedPhotoUri,
                                    contentDescription = "Anteprima capo scontornato",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(4.dp)
                                )
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "Scontorno ML Kit + Gemini Vision",
                            style = MaterialTheme.typography.titleMedium,
                            color = ArchitecturalInk
                        )
                        Text(
                            text = "Rimuove lo sfondo sul telefono con ML Kit e compila fibra, colore e cura con Gemini.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Cutout vs Original Toggle when ML Kit succeeded
                val res = cutoutResult
                if (res != null && !cutoutLoading) {
                    Text(
                        text = res.statusNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (res.wasCutOut) AtelierSage else TuscanBronze
                    )
                    if (res.wasCutOut) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = useCutoutVersion,
                                onClick = { useCutoutVersion = true },
                                label = { Text("SCONTORNATO ML KIT", style = MaterialTheme.typography.labelSmall) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.ContentCut,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ArchitecturalInk,
                                    selectedLabelColor = OpticalWhite,
                                    selectedLeadingIconColor = ChampagneGold,
                                    containerColor = OpticalWhite
                                )
                            )
                            FilterChip(
                                selected = !useCutoutVersion,
                                onClick = { useCutoutVersion = false },
                                label = { Text("ORIGINALE", style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ArchitecturalInk,
                                    selectedLabelColor = OpticalWhite,
                                    containerColor = OpticalWhite
                                )
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val uri = GarmentCutoutEngine.createCameraCaptureUri(context)
                            pendingCameraUri = uri
                            cameraLauncher.launch(uri)
                        },
                        enabled = !visionLoading && !cutoutLoading,
                        shape = RoundedCornerShape(4.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ArchitecturalInk,
                            contentColor = OpticalWhite
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("take_photo_vision_button")
                    ) {
                        if (cutoutLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = ChampagneGold,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.AddAPhoto,
                                contentDescription = null,
                                tint = ChampagneGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("SCATTA FOTO", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !visionLoading && !cutoutLoading,
                        shape = RoundedCornerShape(4.dp),
                        border = BorderStroke(1.dp, TuscanBronze),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pick_photo_vision_button")
                    ) {
                        if (visionLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = TuscanBronze,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = TuscanBronze,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("GALLERIA", style = MaterialTheme.typography.labelSmall, color = ArchitecturalInk)
                        }
                    }
                }

                if (visionError != null) {
                    Text(
                        text = visionError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(100) },
            label = { Text("Nome editoriale del capo") },
            placeholder = { Text("es. Blazer in Lana Vergine Blu Notte") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("garment_name_input")
        )

        // Category selector
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("CATEGORIA", style = MaterialTheme.typography.labelSmall, color = TuscanBronze)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GarmentCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.labelIt, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ArchitecturalInk,
                            selectedLabelColor = OpticalWhite,
                            containerColor = WarmAlabaster
                        )
                    )
                }
            }
        }

        // Fabric selector + input
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("FIBRA NOBILE (ATTIVA RIPOSO 24H/48H)", style = MaterialTheme.typography.labelSmall, color = TuscanBronze)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NobleFabrics.forEach { preset ->
                    FilterChip(
                        selected = fabric.equals(preset, ignoreCase = true),
                        onClick = { fabric = preset },
                        label = { Text(preset, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TuscanBronze,
                            selectedLabelColor = OpticalWhite,
                            containerColor = WarmAlabaster
                        )
                    )
                }
            }
            OutlinedTextField(
                value = fabric,
                onValueChange = { fabric = it.take(60) },
                label = { Text("Tessuto / Composizione") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Editorial Swatch Picker
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("COLORE DOMINANTE ($colorName — $colorHex)", style = MaterialTheme.typography.labelSmall, color = TuscanBronze)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                EditorialSwatches.forEach { (hex, label) ->
                    val isSelected = colorHex.equals(hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(ColorHarmonyEngine.parseHexColor(hex))
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) ChampagneGold else PaleGoldHairline,
                                shape = CircleShape
                            )
                            .clickable {
                                colorHex = hex
                                colorName = label
                            }
                    )
                }
            }
        }

        OutlinedTextField(
            value = brand,
            onValueChange = { brand = it.take(60) },
            label = { Text("Maison / Sartoria (opzionale)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        // Formality slider (1-10)
        Column {
            Text(
                text = "INDICE DI FORMALITA: ${formality.roundToInt()} / 10",
                style = MaterialTheme.typography.labelSmall,
                color = TuscanBronze
            )
            Slider(
                value = formality,
                onValueChange = { formality = it },
                valueRange = 1f..10f,
                steps = 8,
                colors = SliderDefaults.colors(
                    thumbColor = ArchitecturalInk,
                    activeTrackColor = TuscanBronze
                )
            )
        }

        // Thermal weight slider (1-5)
        Column {
            Text(
                text = "PESO TERMICO: ${thermalWeight.roundToInt()} / 5",
                style = MaterialTheme.typography.labelSmall,
                color = TuscanBronze
            )
            Slider(
                value = thermalWeight,
                onValueChange = { thermalWeight = it },
                valueRange = 1f..5f,
                steps = 3,
                colors = SliderDefaults.colors(
                    thumbColor = ArchitecturalInk,
                    activeTrackColor = TuscanBronze
                )
            )
        }

        // Season chips
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GarmentSeason.entries.forEach { s ->
                FilterChip(
                    selected = season == s,
                    onClick = { season = s },
                    label = { Text(s.labelIt, style = MaterialTheme.typography.labelSmall) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ArchitecturalInk,
                        selectedLabelColor = OpticalWhite,
                        containerColor = WarmAlabaster
                    )
                )
            }
        }

        // ML Auto-Assigned Style & Season Tags (Formal, Casual, Winter, Summer, etc.)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TAG CATEGORIA & STAGIONE (ML)",
                    style = MaterialTheme.typography.labelSmall,
                    color = TuscanBronze
                )
                if (tagsAutoAssigned) {
                    Text(
                        text = "AUTO-TAGGATI AI",
                        style = MaterialTheme.typography.labelSmall,
                        color = AtelierSage
                    )
                }
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GarmentStyleTag.entries.forEach { tag ->
                    val isSelected = selectedTags.contains(tag.name)
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedTags = if (isSelected) {
                                selectedTags - tag.name
                            } else {
                                (selectedTags + tag.name).distinct().take(8)
                            }
                        },
                        label = { Text(tag.labelIt, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TuscanBronze,
                            selectedLabelColor = OpticalWhite,
                            containerColor = WarmAlabaster
                        ),
                        modifier = Modifier.testTag("add_tag_${tag.name.lowercase()}")
                    )
                }
            }
        }

        OutlinedTextField(
            value = careGuide,
            onValueChange = { careGuide = it.take(300) },
            label = { Text("Guida Cura Sartoriale (opzionale)") },
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = editorialNotes,
            onValueChange = { editorialNotes = it.take(400) },
            label = { Text("Note Editoriali (opzionale)") },
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                onSave(
                    name,
                    category,
                    subcategory,
                    fabric,
                    brand,
                    colorHex,
                    colorName,
                    season,
                    formality.roundToInt(),
                    thermalWeight.roundToInt(),
                    careGuide,
                    editorialNotes,
                    selectedPhotoUri?.toString(),
                    selectedTags
                )
            },
            enabled = name.isNotBlank() && !visionLoading && !cutoutLoading,
            shape = RoundedCornerShape(4.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ArchitecturalInk,
                contentColor = OpticalWhite
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("save_garment_button")
        ) {
            Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("SALVA NELL'ARMADIO LOCALE", style = MaterialTheme.typography.labelMedium)
        }
    }
}

fun loadBitmapFromUri(context: android.content.Context, uri: Uri): Bitmap? =
    GarmentCutoutEngine.decodeSoftwareBitmap(context, uri)
