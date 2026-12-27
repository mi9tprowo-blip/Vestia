package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GeminiStylistRepository
import com.example.data.VestiaDataSource
import com.example.data.WeatherService
import com.example.domain.AtelierCareEngine
import com.example.domain.ColorHarmonyEngine
import com.example.domain.GarmentCutoutEngine
import com.example.domain.HarmonyEvaluation
import com.example.domain.OutfitShareCardGenerator
import com.example.model.ArmocromiaSeason
import com.example.model.AtelierNotification
import com.example.model.BatchImportProgress
import com.example.model.BodySilhouette
import com.example.model.DailyLookRecommendation
import com.example.model.Garment
import com.example.model.GarmentCaptureMode
import com.example.model.GarmentCategory
import com.example.model.GarmentSeason
import com.example.model.GarmentStyleTag
import com.example.model.GarmentVisionAnalysisResult
import com.example.model.GarmentVisionDraft
import com.example.model.MannequinModel
import com.example.model.NotificationKind
import com.example.model.OutfitCalendarEntry
import com.example.model.PackingCapsuleResult
import com.example.model.SavedOutfit
import com.example.model.StylistMessage
import com.example.model.UiState
import com.example.model.UserStyleProfile
import com.example.model.WardrobeInsights
import com.example.model.WeatherSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val VM_TAG = "VestiaViewModel"
private const val STOP_TIMEOUT_MS = 5_000L

enum class FittingMode(val labelIt: String) {
    MANNEQUIN("Manichino"),
    FLAT_LAY("Flat-Lay"),
    COMBINATIONS("Crea Outfit")
}

data class LayerTransform(
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val scale: Float = 1f,
    val rotation: Float = 0f
)

data class FittingRoomState(
    val mode: FittingMode = FittingMode.MANNEQUIN,
    val selectedLayers: Map<GarmentCategory, Garment> = emptyMap(),
    val mannequinTransforms: Map<GarmentCategory, LayerTransform> = emptyMap(),
    val flatLayTransforms: Map<GarmentCategory, LayerTransform> = emptyMap(),
    val activeStageCategory: GarmentCategory? = null,
    val userBodyPhotoUri: String? = null,
    val rotationDegrees: Float = 0f,
    val openCoatFront: Boolean = true,
    val generatorMoodTag: String? = null,
    val harmony: HarmonyEvaluation = HarmonyEvaluation(0, "Nessun Capo", 0.0),
    val formalityCompatible: Boolean = true
)

class VestiaViewModel(
    private val repository: VestiaDataSource,
    private val stylistRepository: GeminiStylistRepository,
    private val weatherService: WeatherService,
    val currentUserId: String,
    initialDisplayName: String,
    initialEmail: String?,
    val isPreviewMode: Boolean = false
) : ViewModel() {

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _weather = MutableStateFlow(
        WeatherSnapshot(
            city = "Milano",
            temperatureC = 14.0,
            conditionDescription = "Aggiornamento meteo...",
            isCold = false,
            isHot = false,
            isRainy = false,
            thermalAdvice = "Caricamento condizioni climatiche in corso."
        )
    )
    val weather: StateFlow<WeatherSnapshot> = _weather.asStateFlow()

    val profileState: StateFlow<UiState<UserStyleProfile?>> = repository.observeProfile(currentUserId)
        .map<UserStyleProfile?, UiState<UserStyleProfile?>> { UiState.Success(it) }
        .catch { error -> emit(handleFlowError("profile", error)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val garmentsState: StateFlow<UiState<List<Garment>>> = repository.observeGarments(currentUserId)
        .map<List<Garment>, UiState<List<Garment>>> { UiState.Success(it) }
        .catch { error -> emit(handleFlowError("garments", error)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val outfitsState: StateFlow<UiState<List<SavedOutfit>>> = repository.observeOutfits(currentUserId)
        .map<List<SavedOutfit>, UiState<List<SavedOutfit>>> { UiState.Success(it) }
        .catch { error -> emit(handleFlowError("outfits", error)) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val notificationsState: StateFlow<UiState<List<AtelierNotification>>> =
        repository.observeNotifications(currentUserId)
            .map<List<AtelierNotification>, UiState<List<AtelierNotification>>> { UiState.Success(it) }
            .catch { error -> emit(handleFlowError("notifications", error)) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val dailyLook: StateFlow<DailyLookRecommendation?> = combine(garmentsState, weather) { gState, w ->
        val garments = (gState as? UiState.Success)?.data ?: return@combine null
        AtelierCareEngine.curateDailyLook(garments, w)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val calendarEntries: StateFlow<List<OutfitCalendarEntry>> =
        repository.observeCalendarEntries(currentUserId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val wardrobeInsights: StateFlow<WardrobeInsights> = garmentsState
        .map { state ->
            val list = (state as? UiState.Success)?.data ?: emptyList()
            AtelierCareEngine.analyzeWardrobeInsights(list)
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            AtelierCareEngine.analyzeWardrobeInsights(emptyList())
        )

    private val _batchImportProgress = MutableStateFlow<BatchImportProgress?>(null)
    val batchImportProgress: StateFlow<BatchImportProgress?> = _batchImportProgress.asStateFlow()

    private val _packingCapsule = MutableStateFlow<PackingCapsuleResult?>(null)
    val packingCapsule: StateFlow<PackingCapsuleResult?> = _packingCapsule.asStateFlow()

    private val _packingLoading = MutableStateFlow(false)
    val packingLoading: StateFlow<Boolean> = _packingLoading.asStateFlow()

    private val _backupInProgress = MutableStateFlow(false)
    val backupInProgress: StateFlow<Boolean> = _backupInProgress.asStateFlow()

    // Fitting Room state
    private val _fittingState = MutableStateFlow(FittingRoomState())
    val fittingState: StateFlow<FittingRoomState> = _fittingState.asStateFlow()

    private val _outfitSaving = MutableStateFlow(false)
    val outfitSaving: StateFlow<Boolean> = _outfitSaving.asStateFlow()

    // Stylist Chat state
    private val _stylistMessages = MutableStateFlow(
        listOf(
            StylistMessage(
                id = "welcome_atelier",
                fromUser = false,
                text = "Benvenuto nel suo Atelier Privato Vestia. Posso consigliare abbinamenti sui suoi capi disponibili, valutare un acquisto in negozio da una fotografia o analizzare le proporzioni della sua stagione armocromatica."
            )
        )
    )
    val stylistMessages: StateFlow<List<StylistMessage>> = _stylistMessages.asStateFlow()

    private val _stylistLoading = MutableStateFlow(false)
    val stylistLoading: StateFlow<Boolean> = _stylistLoading.asStateFlow()

    private val _stylistError = MutableStateFlow<String?>(null)
    val stylistError: StateFlow<String?> = _stylistError.asStateFlow()

    // Garment Vision Auto-Cataloging state (single, partial, closeup, and multi-item worn photos)
    private val _visionAnalysis = MutableStateFlow<GarmentVisionAnalysisResult?>(null)
    val visionAnalysis: StateFlow<GarmentVisionAnalysisResult?> = _visionAnalysis.asStateFlow()

    private val _selectedVisionIndex = MutableStateFlow(0)
    val selectedVisionIndex: StateFlow<Int> = _selectedVisionIndex.asStateFlow()

    private val _visionDraft = MutableStateFlow<GarmentVisionDraft?>(null)
    val visionDraft: StateFlow<GarmentVisionDraft?> = _visionDraft.asStateFlow()

    private val _visionLoading = MutableStateFlow(false)
    val visionLoading: StateFlow<Boolean> = _visionLoading.asStateFlow()

    private val _visionError = MutableStateFlow<String?>(null)
    val visionError: StateFlow<String?> = _visionError.asStateFlow()

    private val _accountDeleting = MutableStateFlow(false)
    val accountDeleting: StateFlow<Boolean> = _accountDeleting.asStateFlow()

    private var lastLoadedCity: String? = null
    private var initialMannequinDressed: Boolean = false
    private val generatedOutfitHistory = mutableSetOf<String>()
    private var pendingAutoEquipGarmentId: String? = null

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(initialDisplayName, initialEmail)
                .onFailure { err ->
                    _statusMessage.value = "Sincronizzazione profilo: ${err.localizedMessage ?: "errore di rete"}"
                }
        }
        viewModelScope.launch {
            profileState.collect { state ->
                val city = (state as? UiState.Success)?.data?.city ?: "Milano"
                if (city != lastLoadedCity) {
                    lastLoadedCity = city
                    refreshWeather(city)
                }
            }
        }
        viewModelScope.launch {
            garmentsState.collect { state ->
                val latestList = (state as? UiState.Success)?.data ?: return@collect
                val byId = latestList.associateBy { it.id }

                // If a newly photographed garment was just saved, auto-equip it into its category carousel
                val pendingId = pendingAutoEquipGarmentId
                if (pendingId != null) {
                    val created = byId[pendingId]
                    if (created != null && !created.archived) {
                        pendingAutoEquipGarmentId = null
                        setFittingLayer(GarmentCategory.fromRaw(created.category), created)
                        return@collect
                    }
                }

                val currentLayers = _fittingState.value.selectedLayers
                if (currentLayers.isEmpty() && !initialMannequinDressed && latestList.any { !it.archived }) {
                    initialMannequinDressed = true
                    val initialOutfit = AtelierCareEngine.generateOutfitCombination(
                        garments = latestList,
                        weather = _weather.value
                    )
                    if (initialOutfit.isNotEmpty()) {
                        val list = initialOutfit.values.toList()
                        _fittingState.value = _fittingState.value.copy(
                            selectedLayers = initialOutfit,
                            harmony = ColorHarmonyEngine.evaluateOutfitHarmony(list.map { it.colorHex }),
                            formalityCompatible = AtelierCareEngine.isFormalityCompatible(list)
                        )
                    }
                } else if (currentLayers.isNotEmpty()) {
                    val refreshed = linkedMapOf<GarmentCategory, Garment>()
                    currentLayers.forEach { (cat, oldGarment) ->
                        val updated = byId[oldGarment.id]
                        if (updated != null && !updated.archived) {
                            refreshed[cat] = updated
                        }
                    }
                    if (refreshed != currentLayers) {
                        val list = refreshed.values.toList()
                        _fittingState.value = _fittingState.value.copy(
                            selectedLayers = refreshed,
                            harmony = ColorHarmonyEngine.evaluateOutfitHarmony(list.map { it.colorHex }),
                            formalityCompatible = AtelierCareEngine.isFormalityCompatible(list)
                        )
                    }
                }
            }
        }
    }

    private fun handleFlowError(streamName: String, error: Throwable): UiState.Error {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(VM_TAG, "Error observing $streamName", rootError)
        return UiState.Error(rootError.message ?: "Errore di sincronizzazione cloud.")
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun refreshWeather(city: String) {
        viewModelScope.launch {
            _weather.value = weatherService.fetchWeatherForCity(city)
        }
    }

    // --- Wardrobe Mutations ---

    fun addGarment(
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
        styleTags: List<String>,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            val resolvedTags = GarmentStyleTag.normalize(styleTags).ifEmpty {
                GarmentStyleTag.deriveBaselineTags(formality, season, thermalWeight)
            }
            val result = repository.addGarment(
                name = name,
                category = category,
                subcategory = subcategory,
                fabric = fabric,
                brand = brand,
                colorHex = colorHex,
                colorName = colorName,
                season = season,
                formality = formality,
                thermalWeight = thermalWeight,
                careGuide = careGuide,
                editorialNotes = editorialNotes,
                photoUri = photoUri,
                styleTags = resolvedTags
            )
            result.onSuccess { newId ->
                _visionDraft.value = null
                pendingAutoEquipGarmentId = newId
                _statusMessage.value = "Capo salvato localmente sul dispositivo e aggiunto al carosello ${category.labelIt}."
                onSuccess()
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Impossibile salvare il capo."
            }
        }
    }

    fun updateGarment(
        garmentId: String,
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
        styleTags: List<String>,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            val resolvedTags = GarmentStyleTag.normalize(styleTags).ifEmpty {
                GarmentStyleTag.deriveBaselineTags(formality, season, thermalWeight)
            }
            repository.updateGarment(
                garmentId = garmentId,
                name = name,
                category = category,
                subcategory = subcategory,
                fabric = fabric,
                brand = brand,
                colorHex = colorHex,
                colorName = colorName,
                season = season,
                formality = formality,
                thermalWeight = thermalWeight,
                careGuide = careGuide,
                editorialNotes = editorialNotes,
                photoUri = photoUri,
                styleTags = resolvedTags
            ).onSuccess {
                _visionDraft.value = null
                _statusMessage.value = "Modifiche al capo salvate sul dispositivo."
                onSuccess()
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Impossibile aggiornare il capo."
            }
        }
    }

    /**
     * Quick photo capture directly from a category carousel in the Fitting Room:
     * Saves the photographed & ML-Kit-cut-out garment locally in Room, runs Gemini Vision
     * auto-cataloging/tagging when available, and equips it immediately in its carousel.
     */
    fun quickAddPhotoGarmentToCarousel(
        category: GarmentCategory,
        photoUri: String,
        bitmap: Bitmap?,
        statusNote: String
    ) {
        viewModelScope.launch {
            var draftName = when (category) {
                GarmentCategory.OUTERWEAR -> "Capospalla Atelier"
                GarmentCategory.TOP -> "Maglia Atelier"
                GarmentCategory.BOTTOM -> "Pantalone Atelier"
                GarmentCategory.SHOES -> "Calzatura Atelier"
                GarmentCategory.ACCESSORIES -> "Accessorio Atelier"
            }
            var draftSubcategory = category.labelIt
            var draftFabric = "Cotone Egiziano"
            var draftHex = "#2C353D"
            var draftColorName = "Neutro"
            var draftSeason = GarmentSeason.ALL_SEASON
            var draftFormality = 6
            var draftThermal = 3
            var draftCare = "Conservare su gruccia sagomata e seguire etichetta fibra."
            var draftNotes = statusNote
            var draftTags = emptyList<String>()

            if (bitmap != null) {
                try {
                    val draft = stylistRepository.analyzeGarmentPhoto(bitmap)
                    if (draft.name.isNotBlank()) draftName = draft.name
                    if (draft.subcategory.isNotBlank()) draftSubcategory = draft.subcategory
                    if (draft.fabric.isNotBlank()) draftFabric = draft.fabric
                    draftHex = draft.colorHex
                    if (draft.colorName.isNotBlank()) draftColorName = draft.colorName
                    draftSeason = draft.season
                    draftFormality = draft.formality
                    draftThermal = draft.thermalWeight
                    if (draft.careGuide.isNotBlank()) draftCare = draft.careGuide
                    if (draft.editorialNotes.isNotBlank()) draftNotes = draft.editorialNotes
                    draftTags = draft.styleTags
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(VM_TAG, "Quick carousel Gemini analysis fallback to baseline", e)
                }
            }

            val finalTags = GarmentStyleTag.normalize(draftTags).ifEmpty {
                GarmentStyleTag.deriveBaselineTags(draftFormality, draftSeason, draftThermal)
            }

            repository.addGarment(
                name = draftName,
                category = category,
                subcategory = draftSubcategory,
                fabric = draftFabric,
                brand = "",
                colorHex = draftHex,
                colorName = draftColorName,
                season = draftSeason,
                formality = draftFormality,
                thermalWeight = draftThermal,
                careGuide = draftCare,
                editorialNotes = draftNotes,
                photoUri = photoUri,
                styleTags = finalTags
            ).onSuccess { newId ->
                pendingAutoEquipGarmentId = newId
                _statusMessage.value = "\"$draftName\" salvato sul dispositivo e inserito nel carosello ${category.labelIt}."
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Impossibile aggiungere il capo al carosello."
            }
        }
    }

    fun recordGarmentWorn(garment: Garment, onFiberRestScheduled: (Garment, Int) -> Unit) {
        viewModelScope.launch {
            repository.recordGarmentWorn(garment.id)
                .onSuccess {
                    val restHours = AtelierCareEngine.requiredRestHours(garment.fabric)
                    if (restHours > 0) {
                        onFiberRestScheduled(garment, restHours)
                        repository.logNotification(
                            title = "Atelier Care — Riposo Fibre (${restHours}h)",
                            body = "${garment.name} in ${garment.fabric} e stato indossato. Riposo consigliato: ${restHours} ore.",
                            kind = NotificationKind.FIBER_REST
                        )
                        _statusMessage.value = "${garment.name} registrato. Riposo fibre attivo per ${restHours}h."
                    } else {
                        _statusMessage.value = "${garment.name} registrato come indossato oggi."
                    }
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Errore durante l'aggiornamento."
                }
        }
    }

    fun recordDailyLookWorn(
        look: DailyLookRecommendation,
        onFiberRestScheduled: (Garment, Int) -> Unit
    ) {
        viewModelScope.launch {
            val ids = look.garments.map { it.id }
            repository.recordOutfitWorn(ids)
                .onSuccess {
                    var restingTriggered = 0
                    look.garments.forEach { garment ->
                        val hours = AtelierCareEngine.requiredRestHours(garment.fabric)
                        if (hours > 0) {
                            onFiberRestScheduled(garment, hours)
                            restingTriggered++
                        }
                    }
                    repository.saveCalendarEntry(
                        dateIso = todayIsoDate(),
                        title = look.title,
                        garmentIds = ids,
                        outfitId = null,
                        isPlanned = false,
                        weatherNote = "${_weather.value.city} ${_weather.value.temperatureC.toInt()}°C"
                    )
                    repository.logNotification(
                        title = "Look del Giorno Indossato",
                        body = "${look.title}: ${look.garments.size} capi registrati nel diario dell'atelier.",
                        kind = NotificationKind.DAILY_LOOK
                    )
                    _statusMessage.value = if (restingTriggered > 0) {
                        "Look registrato nel calendario. Avvisi riposo fibre attivi per $restingTriggered capi nobili."
                    } else {
                        "Look del Giorno registrato nel calendario di oggi."
                    }
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Impossibile registrare il look."
                }
        }
    }

    fun toggleGarmentInLaundry(garment: Garment, onCancelFiberRest: (String) -> Unit = {}) {
        viewModelScope.launch {
            val next = !garment.inLaundry
            repository.setGarmentInLaundry(garment.id, next)
                .onSuccess {
                    if (next) {
                        onCancelFiberRest(garment.id)
                        val cat = GarmentCategory.fromRaw(garment.category)
                        if (_fittingState.value.selectedLayers[cat]?.id == garment.id) {
                            setFittingLayer(cat, null)
                        }
                    }
                    _statusMessage.value = if (next) {
                        "${garment.name} segnato in lavanderia (escluso dai suggerimenti)."
                    } else {
                        "${garment.name} tornato disponibile nell'armadio."
                    }
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Errore aggiornamento lavanderia."
                }
        }
    }

    fun batchImportGarmentPhotos(context: Context, uris: List<Uri>) {
        if (uris.isEmpty() || _batchImportProgress.value != null) return
        val appContext = context.applicationContext
        val limitedUris = uris.take(12)
        viewModelScope.launch {
            var importedCount = 0
            try {
                limitedUris.forEachIndexed { index, uri ->
                    _batchImportProgress.value = BatchImportProgress(
                        currentIndex = index + 1,
                        totalCount = limitedUris.size,
                        currentLabel = "Scontorno e analisi capo ${index + 1} di ${limitedUris.size}..."
                    )
                    val bitmap = GarmentCutoutEngine.decodeSoftwareBitmapAsync(appContext, uri)
                        ?: return@forEachIndexed
                    try {
                        var name = "Capo Importato ${index + 1}"
                        var category = GarmentCategory.TOP
                        var subcategory = "Capo Atelier"
                        var fabric = "Cotone Egiziano"
                        var hex = "#2C353D"
                        var colorName = "Neutro"
                        var season = GarmentSeason.ALL_SEASON
                        var formality = 6
                        var thermal = 3
                        var care = "Seguire etichetta fibra e riporre su gruccia sagomata."
                        var notes = ""
                        var tags = emptyList<String>()
                        var detectedDraft: GarmentVisionDraft? = null

                        try {
                            val analysis = stylistRepository.analyzeGarmentPhotoDetailed(
                                bitmap = bitmap,
                                captureMode = GarmentCaptureMode.SINGLE
                            )
                            val draft = analysis.primaryItem
                            if (draft != null) {
                                detectedDraft = draft
                                if (draft.name.isNotBlank()) name = draft.name
                                category = draft.category
                                if (draft.subcategory.isNotBlank()) subcategory = draft.subcategory
                                if (draft.fabric.isNotBlank()) fabric = draft.fabric
                                hex = draft.colorHex
                                if (draft.colorName.isNotBlank()) colorName = draft.colorName
                                season = draft.season
                                formality = draft.formality
                                thermal = draft.thermalWeight
                                if (draft.careGuide.isNotBlank()) care = draft.careGuide
                                if (draft.editorialNotes.isNotBlank()) notes = draft.editorialNotes
                                tags = draft.styleTags
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Log.w(VM_TAG, "Batch import AI analysis fallback for item ${index + 1}", e)
                        }

                        val cutout = if (detectedDraft != null && detectedDraft.visibility.prefersCroppedCard()) {
                            GarmentCutoutEngine.cropAndExtractGarment(
                                context = appContext,
                                sourceBitmap = bitmap,
                                cropBox = detectedDraft.cropBox,
                                runCutoutOnCrop = false
                            )
                        } else {
                            GarmentCutoutEngine.extractGarmentCutout(appContext, bitmap)
                        }
                        if (notes.isBlank()) notes = cutout.statusNote

                        val finalTags = GarmentStyleTag.normalize(tags).ifEmpty {
                            GarmentStyleTag.deriveBaselineTags(formality, season, thermal)
                        }
                        repository.addGarment(
                            name = name,
                            category = category,
                            subcategory = subcategory,
                            fabric = fabric,
                            brand = "",
                            colorHex = hex,
                            colorName = colorName,
                            season = season,
                            formality = formality,
                            thermalWeight = thermal,
                            careGuide = care,
                            editorialNotes = notes,
                            photoUri = cutout.cutoutUri.toString(),
                            styleTags = finalTags
                        ).onSuccess { importedCount++ }
                    } finally {
                        if (!bitmap.isRecycled) bitmap.recycle()
                    }
                }
                _statusMessage.value = "Importazione completata: $importedCount capi scontornati e salvati localmente."
            } finally {
                _batchImportProgress.value = null
            }
        }
    }

    fun saveEditedGarmentCutout(context: Context, garmentId: String, editedBitmap: Bitmap) {
        val appContext = context.applicationContext
        viewModelScope.launch {
            try {
                val uri = GarmentCutoutEngine.saveEditedCutoutBitmap(appContext, editedBitmap)
                repository.updateGarmentPhoto(garmentId, uri.toString(), null)
                    .onSuccess {
                        val updatedLayers = _fittingState.value.selectedLayers.mapValues { (_, g) ->
                            if (g.id == garmentId) g.copy(photoUri = uri.toString()) else g
                        }
                        _fittingState.value = _fittingState.value.copy(selectedLayers = updatedLayers)
                        _statusMessage.value = "Ritaglio manuale salvato e aggiornato sul manichino 3D."
                    }
                    .onFailure { err ->
                        _statusMessage.value = err.localizedMessage ?: "Impossibile salvare il ritaglio."
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _statusMessage.value = e.localizedMessage ?: "Errore salvataggio ritaglio."
            }
        }
    }

    fun toggleGarmentArchived(garment: Garment, onCancelFiberRest: (String) -> Unit = {}) {
        viewModelScope.launch {
            val next = !garment.archived
            repository.setGarmentArchived(garment.id, next)
                .onSuccess {
                    if (next) {
                        onCancelFiberRest(garment.id)
                    }
                    _statusMessage.value = if (next) {
                        "${garment.name} spostato in archivio stagionale."
                    } else {
                        "${garment.name} riportato nell'armadio attivo."
                    }
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Errore archiviazione."
                }
        }
    }

    fun deleteGarment(garment: Garment, onCancelFiberRest: (String) -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteGarment(garment.id)
                .onSuccess {
                    onCancelFiberRest(garment.id)
                    val category = GarmentCategory.fromRaw(garment.category)
                    if (_fittingState.value.selectedLayers[category]?.id == garment.id) {
                        setFittingLayer(category, null)
                    }
                    _statusMessage.value = "Capo rimosso dalla memoria locale."
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Impossibile eliminare il capo."
                }
        }
    }

    fun seedStarterCapsule() {
        viewModelScope.launch {
            repository.seedStarterCapsule()
                .onSuccess {
                    _statusMessage.value = "Capsula sartoriale salvata localmente sul dispositivo."
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Errore caricamento capsula."
                }
        }
    }

    fun updateGarmentPhotoWithAutoTag(
        garmentId: String,
        photoUri: String,
        bitmap: Bitmap?,
        statusNote: String
    ) {
        viewModelScope.launch {
            val autoTags: List<String>? = if (bitmap != null) {
                try {
                    stylistRepository.autoTagGarmentPhoto(bitmap).takeIf { it.isNotEmpty() }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(VM_TAG, "ML auto-tagging on photo upload skipped due to error", e)
                    null
                }
            } else {
                null
            }

            repository.updateGarmentPhoto(garmentId, photoUri, autoTags)
                .onSuccess {
                    _statusMessage.value = if (!autoTags.isNullOrEmpty()) {
                        val labels = autoTags.joinToString(", ") { GarmentStyleTag.displayLabel(it) }
                        "Foto aggiornata e tag ML assegnati: $labels"
                    } else {
                        statusNote
                    }
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Impossibile aggiornare la foto del capo."
                }
        }
    }

    fun updateGarmentStyleTags(garmentId: String, styleTags: List<String>) {
        viewModelScope.launch {
            repository.updateGarmentStyleTags(garmentId, styleTags)
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Impossibile aggiornare i tag."
                }
        }
    }

    // --- Fitting Room ---

    fun setFittingMode(mode: FittingMode) {
        _fittingState.value = _fittingState.value.copy(mode = mode, activeStageCategory = null)
    }

    fun setUserBodyPhotoUri(uri: String?) {
        _fittingState.value = _fittingState.value.copy(userBodyPhotoUri = uri)
    }

    fun selectStageLayer(category: GarmentCategory?) {
        _fittingState.value = _fittingState.value.copy(activeStageCategory = category)
    }

    fun updateLayerTransform(
        category: GarmentCategory,
        isFlatLay: Boolean,
        deltaX: Float = 0f,
        deltaY: Float = 0f,
        scaleFactor: Float = 1f,
        rotationDelta: Float = 0f
    ) {
        val currentState = _fittingState.value
        val sourceMap = if (isFlatLay) currentState.flatLayTransforms else currentState.mannequinTransforms
        val existing = sourceMap[category] ?: LayerTransform()
        val updated = existing.copy(
            offsetX = (existing.offsetX + deltaX).coerceIn(-220f, 220f),
            offsetY = (existing.offsetY + deltaY).coerceIn(-240f, 240f),
            scale = (existing.scale * scaleFactor).coerceIn(0.45f, 2.2f),
            rotation = (existing.rotation + rotationDelta).coerceIn(-45f, 45f)
        )
        val nextMap = sourceMap.toMutableMap().apply { put(category, updated) }
        _fittingState.value = if (isFlatLay) {
            currentState.copy(flatLayTransforms = nextMap, activeStageCategory = category)
        } else {
            currentState.copy(mannequinTransforms = nextMap, activeStageCategory = category)
        }
    }

    fun resetStageTransforms(isFlatLay: Boolean) {
        _fittingState.value = if (isFlatLay) {
            _fittingState.value.copy(flatLayTransforms = emptyMap(), activeStageCategory = null)
        } else {
            _fittingState.value.copy(mannequinTransforms = emptyMap(), rotationDegrees = 0f, activeStageCategory = null)
        }
    }

    fun rotateMannequin(deltaDegrees: Float) {
        val next = (_fittingState.value.rotationDegrees + deltaDegrees) % 360f
        val normalized = if (next < 0f) next + 360f else next
        _fittingState.value = _fittingState.value.copy(rotationDegrees = normalized)
    }

    fun toggleOpenCoatFront() {
        _fittingState.value = _fittingState.value.copy(
            openCoatFront = !_fittingState.value.openCoatFront
        )
    }

    fun setGeneratorMoodTag(tag: String?) {
        _fittingState.value = _fittingState.value.copy(generatorMoodTag = tag)
        generateSmartOutfit(preferredTag = tag)
    }

    fun setFittingLayer(category: GarmentCategory, garment: Garment?) {
        val current = _fittingState.value.selectedLayers
        if (current[category]?.id == garment?.id) return
        val updated = current.toMutableMap()
        if (garment == null) {
            updated.remove(category)
        } else {
            updated[category] = garment
        }
        val list = updated.values.toList()
        _fittingState.value = _fittingState.value.copy(
            selectedLayers = updated,
            harmony = ColorHarmonyEngine.evaluateOutfitHarmony(list.map { it.colorHex }),
            formalityCompatible = AtelierCareEngine.isFormalityCompatible(list)
        )
    }

    fun toggleFittingLayer(garment: Garment) {
        val category = GarmentCategory.fromRaw(garment.category)
        val updated = _fittingState.value.selectedLayers.toMutableMap()
        val wasRemoved = updated[category]?.id == garment.id
        if (wasRemoved) {
            updated.remove(category)
        } else {
            updated[category] = garment
        }
        val list = updated.values.toList()
        _fittingState.value = _fittingState.value.copy(
            selectedLayers = updated,
            activeStageCategory = if (wasRemoved) null else if (!garment.photoUri.isNullOrBlank()) category else _fittingState.value.activeStageCategory,
            harmony = ColorHarmonyEngine.evaluateOutfitHarmony(list.map { it.colorHex }),
            formalityCompatible = AtelierCareEngine.isFormalityCompatible(list)
        )
    }

    fun generateSmartOutfit(preferredTag: String? = _fittingState.value.generatorMoodTag) {
        val garments = (garmentsState.value as? UiState.Success)?.data ?: return
        val active = garments.filter { !it.archived }
        if (active.isEmpty()) {
            _statusMessage.value = "Aggiunga almeno un capo per generare un outfit."
            return
        }
        val currentSig = _fittingState.value.selectedLayers.values
            .map { it.id }
            .sorted()
            .joinToString("|")
        if (currentSig.isNotBlank()) {
            generatedOutfitHistory.add(currentSig)
        }
        var nextMap = AtelierCareEngine.generateOutfitCombination(
            garments = active,
            weather = _weather.value,
            preferredTag = preferredTag,
            previousSignatures = generatedOutfitHistory
        )
        val nextSig = nextMap.values.map { it.id }.sorted().joinToString("|")
        if (nextSig == currentSig && generatedOutfitHistory.size > 1) {
            // Reset cycle cleanly so user can keep rotating through looks
            generatedOutfitHistory.clear()
            if (currentSig.isNotBlank()) generatedOutfitHistory.add(currentSig)
            nextMap = AtelierCareEngine.generateOutfitCombination(
                garments = active,
                weather = _weather.value,
                preferredTag = preferredTag,
                previousSignatures = generatedOutfitHistory
            )
        }
        if (nextMap.isNotEmpty()) {
            generatedOutfitHistory.add(nextMap.values.map { it.id }.sorted().joinToString("|"))
            val list = nextMap.values.toList()
            val harmony = ColorHarmonyEngine.evaluateOutfitHarmony(list.map { it.colorHex })
            _fittingState.value = _fittingState.value.copy(
                selectedLayers = nextMap,
                activeStageCategory = null,
                harmony = harmony,
                formalityCompatible = AtelierCareEngine.isFormalityCompatible(list)
            )
            _statusMessage.value = "Nuovo outfit generato — Armonia ${harmony.score}% (${harmony.harmonyType})."
        }
    }

    fun applyDailyLookToFittingRoom() {
        val look = dailyLook.value
        if (look == null) {
            generateSmartOutfit()
            return
        }
        val map = linkedMapOf<GarmentCategory, Garment>()
        look.garments.forEach { garment ->
            map[GarmentCategory.fromRaw(garment.category)] = garment
        }
        val list = map.values.toList()
        _fittingState.value = _fittingState.value.copy(
            selectedLayers = map,
            activeStageCategory = null,
            harmony = ColorHarmonyEngine.evaluateOutfitHarmony(list.map { it.colorHex }),
            formalityCompatible = AtelierCareEngine.isFormalityCompatible(list)
        )
    }

    fun saveCurrentFittingOutfit(title: String, occasion: String) {
        val state = _fittingState.value
        val selected = state.selectedLayers.values.toList()
        if (selected.isEmpty()) {
            _statusMessage.value = "Selezioni almeno un capo nel camerino."
            return
        }
        val w = _weather.value
        viewModelScope.launch {
            repository.saveOutfit(
                title = title.ifBlank { "Composizione Atelier" },
                occasion = occasion.ifBlank { "Sartoriale" },
                garmentIds = selected.map { it.id },
                harmonyScore = state.harmony.score,
                harmonyType = state.harmony.harmonyType,
                weatherSummary = "${w.city} ${w.temperatureC.toInt()}°C, ${w.conditionDescription}",
                stylistNote = selected.joinToString(" + ") { "${it.name} (${it.fabric})" }
            ).onSuccess {
                _statusMessage.value = "Outfit salvato e sincronizzato nel cloud."
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Impossibile salvare l'outfit."
            }
        }
    }

    fun saveOutfitCombination(
        title: String,
        occasion: String,
        selectedGarments: List<Garment>,
        onSaved: () -> Unit
    ) {
        val bounded = selectedGarments.distinctBy { it.id }.take(10)
        if (bounded.isEmpty()) {
            _statusMessage.value = "Selezioni almeno un capo per creare la combinazione."
            return
        }
        val harmony = ColorHarmonyEngine.evaluateOutfitHarmony(bounded.map { it.colorHex })
        val w = _weather.value
        viewModelScope.launch {
            _outfitSaving.value = true
            try {
                repository.saveOutfit(
                    title = title.trim().ifBlank { "Combinazione Atelier" },
                    occasion = occasion.trim().ifBlank { "Sartoriale" },
                    garmentIds = bounded.map { it.id },
                    harmonyScore = harmony.score,
                    harmonyType = harmony.harmonyType,
                    weatherSummary = "${w.city} ${w.temperatureC.toInt()}°C, ${w.conditionDescription}",
                    stylistNote = bounded.joinToString(" + ") { "${it.name} (${it.fabric})" }
                ).onSuccess {
                    _statusMessage.value = if (isPreviewMode) {
                        "Combinazione outfit salvata nella sessione locale."
                    } else {
                        "Combinazione outfit salvata e sincronizzata su Firestore."
                    }
                    onSaved()
                }.onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Impossibile salvare la combinazione."
                }
            } finally {
                _outfitSaving.value = false
            }
        }
    }

    fun loadSavedOutfitIntoFittingRoom(outfit: SavedOutfit) {
        val garments = (garmentsState.value as? UiState.Success)?.data ?: return
        val byId = garments.associateBy { it.id }
        val resolved = outfit.garmentIds.mapNotNull { byId[it] }.filter { !it.archived }
        if (resolved.isEmpty()) {
            _statusMessage.value = "I capi di questa combinazione non sono piu nell'armadio attivo."
            return
        }
        val map = linkedMapOf<GarmentCategory, Garment>()
        resolved.forEach { g ->
            map[GarmentCategory.fromRaw(g.category)] = g
        }
        val list = map.values.toList()
        _fittingState.value = _fittingState.value.copy(
            mode = FittingMode.MANNEQUIN,
            selectedLayers = map,
            activeStageCategory = null,
            harmony = ColorHarmonyEngine.evaluateOutfitHarmony(list.map { it.colorHex }),
            formalityCompatible = AtelierCareEngine.isFormalityCompatible(list)
        )
        _statusMessage.value = "Combinazione \"${outfit.title}\" caricata nel camerino."
    }

    fun recordSavedOutfitWorn(
        outfit: SavedOutfit,
        onFiberRestScheduled: (Garment, Int) -> Unit
    ) {
        val garments = (garmentsState.value as? UiState.Success)?.data ?: emptyList()
        val byId = garments.associateBy { it.id }
        val resolved = outfit.garmentIds.mapNotNull { byId[it] }
        if (resolved.isEmpty()) {
            _statusMessage.value = "Nessun capo attivo associato a questo outfit."
            return
        }
        viewModelScope.launch {
            repository.recordOutfitWorn(resolved.map { it.id }, outfit.id)
                .onSuccess {
                    var restCount = 0
                    resolved.forEach { g ->
                        val hours = AtelierCareEngine.requiredRestHours(g.fabric)
                        if (hours > 0) {
                            onFiberRestScheduled(g, hours)
                            restCount++
                        }
                    }
                    repository.saveCalendarEntry(
                        dateIso = todayIsoDate(),
                        title = outfit.title,
                        garmentIds = resolved.map { it.id },
                        outfitId = outfit.id,
                        isPlanned = false,
                        weatherNote = "${_weather.value.city} ${_weather.value.temperatureC.toInt()}°C"
                    )
                    _statusMessage.value = if (restCount > 0) {
                        "\"${outfit.title}\" indossato e salvato nel calendario. Riposo fibre per $restCount capi."
                    } else {
                        "\"${outfit.title}\" registrato nel calendario di oggi."
                    }
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Impossibile registrare l'outfit."
                }
        }
    }

    fun deleteOutfit(outfitId: String) {
        viewModelScope.launch {
            repository.deleteOutfit(outfitId)
                .onSuccess { _statusMessage.value = "Outfit rimosso dall'archivio." }
                .onFailure { err -> _statusMessage.value = err.localizedMessage ?: "Errore eliminazione." }
        }
    }

    // --- Calendar, Forgotten Garments, Packing Capsule, Backup & Look Sharing ---

    fun saveOutfitToCalendar(
        dateIso: String,
        title: String,
        garmentIds: List<String>,
        outfitId: String? = null,
        isPlanned: Boolean = true
    ) {
        if (garmentIds.isEmpty()) {
            _statusMessage.value = "Nessun capo selezionato da assegnare alla data."
            return
        }
        viewModelScope.launch {
            val w = _weather.value
            repository.saveCalendarEntry(
                dateIso = dateIso,
                title = title,
                garmentIds = garmentIds,
                outfitId = outfitId,
                isPlanned = isPlanned,
                weatherNote = "${w.city} ${w.temperatureC.toInt()}°C"
            ).onSuccess {
                _statusMessage.value = if (isPlanned) {
                    "Look \"$title\" pianificato per il $dateIso."
                } else {
                    "Look \"$title\" registrato nel diario del $dateIso."
                }
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Impossibile salvare nel calendario."
            }
        }
    }

    fun deleteCalendarEntry(entryId: String) {
        viewModelScope.launch {
            repository.deleteCalendarEntry(entryId)
                .onSuccess { _statusMessage.value = "Voce calendario rimossa." }
        }
    }

    fun loadGarmentIdsIntoFittingRoom(title: String, garmentIds: List<String>) {
        val garments = (garmentsState.value as? UiState.Success)?.data ?: return
        val byId = garments.associateBy { it.id }
        val resolved = garmentIds.mapNotNull { byId[it] }.filter { !it.archived }
        if (resolved.isEmpty()) {
            _statusMessage.value = "I capi di questo look non sono piu disponibili."
            return
        }
        val map = linkedMapOf<GarmentCategory, Garment>()
        resolved.forEach { g -> map[GarmentCategory.fromRaw(g.category)] = g }
        val list = map.values.toList()
        _fittingState.value = _fittingState.value.copy(
            mode = FittingMode.MANNEQUIN,
            selectedLayers = map,
            activeStageCategory = null,
            harmony = ColorHarmonyEngine.evaluateOutfitHarmony(list.map { it.colorHex }),
            formalityCompatible = AtelierCareEngine.isFormalityCompatible(list)
        )
        _statusMessage.value = "\"$title\" caricato nel camerino 3D."
    }

    fun createOutfitForForgottenGarment(garment: Garment) {
        val garments = (garmentsState.value as? UiState.Success)?.data ?: return
        val combo = AtelierCareEngine.generateOutfitAnchoredOn(
            anchor = garment,
            garments = garments,
            weather = _weather.value
        )
        if (combo.isEmpty()) return
        val list = combo.values.toList()
        val harmony = ColorHarmonyEngine.evaluateOutfitHarmony(list.map { it.colorHex })
        _fittingState.value = _fittingState.value.copy(
            mode = FittingMode.MANNEQUIN,
            selectedLayers = combo,
            activeStageCategory = null,
            harmony = harmony,
            formalityCompatible = AtelierCareEngine.isFormalityCompatible(list)
        )
        _statusMessage.value = "Look 3D creato intorno a \"${garment.name}\" — Armonia ${harmony.score}%."
    }

    fun generatePackingCapsule(destination: String, days: Int, styleTag: String?) {
        val garments = (garmentsState.value as? UiState.Success)?.data ?: return
        if (garments.none { !it.archived && !it.inLaundry }) {
            _statusMessage.value = "Nessun capo disponibile per preparare la valigia."
            return
        }
        viewModelScope.launch {
            _packingLoading.value = true
            try {
                val destWeather = weatherService.fetchWeatherForCity(destination)
                _packingCapsule.value = AtelierCareEngine.generatePackingCapsule(
                    garments = garments,
                    days = days,
                    destination = destination,
                    weather = destWeather,
                    styleTag = styleTag
                )
            } finally {
                _packingLoading.value = false
            }
        }
    }

    fun exportWardrobeBackup(context: Context, destinationUri: Uri) {
        if (_backupInProgress.value) return
        val appContext = context.applicationContext
        viewModelScope.launch {
            _backupInProgress.value = true
            try {
                repository.exportLocalBackupZip(appContext, destinationUri)
                    .onSuccess { summary ->
                        val profileNote = if (summary.profileRestored) " e profilo" else ""
                        _statusMessage.value =
                            "Backup esportato: ${summary.garmentCount} capi, ${summary.photoCount} foto, " +
                                "${summary.outfitCount} outfit, ${summary.calendarCount} giorni$profileNote."
                    }
                    .onFailure { err ->
                        _statusMessage.value = err.localizedMessage ?: "Esportazione backup non riuscita."
                    }
            } finally {
                _backupInProgress.value = false
            }
        }
    }

    fun importWardrobeBackup(context: Context, sourceUri: Uri) {
        if (_backupInProgress.value) return
        val appContext = context.applicationContext
        viewModelScope.launch {
            _backupInProgress.value = true
            try {
                repository.importLocalBackupZip(appContext, sourceUri)
                    .onSuccess { summary ->
                        val profileNote = if (summary.profileRestored) " e profilo" else ""
                        _statusMessage.value =
                            "Ripristino completato: ${summary.garmentCount} capi, ${summary.photoCount} foto, " +
                                "${summary.outfitCount} outfit$profileNote."
                    }
                    .onFailure { err ->
                        _statusMessage.value = err.localizedMessage ?: "Ripristino backup non riuscito."
                    }
            } finally {
                _backupInProgress.value = false
            }
        }
    }

    fun deleteAccountAndAllData(
        context: Context,
        onDataCleared: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (_accountDeleting.value) return
        val appContext = context.applicationContext
        viewModelScope.launch {
            _accountDeleting.value = true
            try {
                repository.deleteAllUserData(appContext)
                    .onSuccess {
                        onDataCleared()
                    }
                    .onFailure { err ->
                        val msg = err.localizedMessage ?: "Impossibile eliminare i dati dell'account."
                        _statusMessage.value = msg
                        onError(msg)
                    }
            } finally {
                _accountDeleting.value = false
            }
        }
    }

    fun shareCurrentFittingOutfit(context: Context) {
        val state = _fittingState.value
        val garments = state.selectedLayers.values.toList()
        if (garments.isEmpty()) {
            _statusMessage.value = "Selezioni almeno un capo prima di condividere il look."
            return
        }
        val appContext = context.applicationContext
        viewModelScope.launch {
            OutfitShareCardGenerator.shareOutfitLookCard(
                context = appContext,
                title = "Composizione Camerino 3D",
                occasion = state.generatorMoodTag?.let { GarmentStyleTag.displayLabel(it) } ?: "Quotidiano Sartoriale",
                harmonyScore = state.harmony.score,
                harmonyType = state.harmony.harmonyType,
                garments = garments
            ).onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Impossibile condividere il look."
            }
        }
    }

    fun shareSavedOutfit(context: Context, outfit: SavedOutfit) {
        val allGarments = (garmentsState.value as? UiState.Success)?.data ?: emptyList()
        val byId = allGarments.associateBy { it.id }
        val resolved = outfit.garmentIds.mapNotNull { byId[it] }
        if (resolved.isEmpty()) {
            _statusMessage.value = "Nessun capo attivo associato a questo look."
            return
        }
        val appContext = context.applicationContext
        viewModelScope.launch {
            OutfitShareCardGenerator.shareOutfitLookCard(
                context = appContext,
                title = outfit.title,
                occasion = outfit.occasion,
                harmonyScore = outfit.harmonyScore,
                harmonyType = outfit.harmonyType,
                garments = resolved
            ).onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Impossibile condividere il look."
            }
        }
    }

    private fun todayIsoDate(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    // --- Profile & Notifications ---

    fun updateProfileSettings(
        season: ArmocromiaSeason? = null,
        silhouette: BodySilhouette? = null,
        mannequinModel: MannequinModel? = null,
        city: String? = null,
        dailyReminderEnabled: Boolean? = null,
        dailyReminderHour: Int? = null,
        dailyReminderMinute: Int? = null,
        fiberRestAlertsEnabled: Boolean? = null
    ) {
        viewModelScope.launch {
            repository.updateProfileSettings(
                season = season,
                silhouette = silhouette,
                mannequinModel = mannequinModel,
                city = city,
                dailyReminderEnabled = dailyReminderEnabled,
                dailyReminderHour = dailyReminderHour,
                dailyReminderMinute = dailyReminderMinute,
                fiberRestAlertsEnabled = fiberRestAlertsEnabled
            ).onSuccess {
                _statusMessage.value = "Preferenze sincronizzate sul cloud."
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Errore salvataggio preferenze."
            }
        }
    }

    fun logAtelierNotification(title: String, body: String, kind: NotificationKind) {
        viewModelScope.launch {
            repository.logNotification(title, body, kind)
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
        }
    }

    // --- Gemini AI Logic: Stylist, Auto-Cataloging, Shopping Verdict ---

    fun sendStylistMessage(prompt: String) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank() || _stylistLoading.value) return

        val currentProfile = (profileState.value as? UiState.Success)?.data
        val currentGarments = (garmentsState.value as? UiState.Success)?.data ?: emptyList()
        val historySnapshot = _stylistMessages.value

        val userMsg = StylistMessage(
            id = UUID.randomUUID().toString(),
            fromUser = true,
            text = cleanPrompt
        )
        val assistantMsgId = UUID.randomUUID().toString()
        _stylistMessages.value = historySnapshot + userMsg + StylistMessage(
            id = assistantMsgId,
            fromUser = false,
            text = "",
            isStreaming = true
        )
        _stylistLoading.value = true
        _stylistError.value = null

        viewModelScope.launch {
            try {
                stylistRepository.streamStylistReply(
                    userPrompt = cleanPrompt,
                    history = historySnapshot,
                    profile = currentProfile,
                    garments = currentGarments,
                    weather = _weather.value
                ).collect { partialText ->
                    _stylistMessages.value = _stylistMessages.value.map { msg ->
                        if (msg.id == assistantMsgId) {
                            msg.copy(text = partialText, isStreaming = true)
                        } else {
                            msg
                        }
                    }
                }
                _stylistMessages.value = _stylistMessages.value.map { msg ->
                    if (msg.id == assistantMsgId) msg.copy(isStreaming = false) else msg
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "Stylist streaming timed out", e)
                removeEmptyStreamingPlaceholder(assistantMsgId)
                _stylistError.value = "La consulenza AI ha superato i 60 secondi. Riprovi tra un istante."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Stylist streaming failed", e)
                removeEmptyStreamingPlaceholder(assistantMsgId)
                _stylistError.value = e.localizedMessage ?: "Impossibile contattare lo Stylist AI."
            } finally {
                _stylistLoading.value = false
            }
        }
    }

    fun evaluateInStoreGarment(bitmap: Bitmap) {
        if (_stylistLoading.value) return
        val currentProfile = (profileState.value as? UiState.Success)?.data
        val currentGarments = (garmentsState.value as? UiState.Success)?.data ?: emptyList()

        val userMsg = StylistMessage(
            id = UUID.randomUUID().toString(),
            fromUser = true,
            text = "Richiesta verdetto sartoriale su capo fotografato in negozio."
        )
        _stylistMessages.value = _stylistMessages.value + userMsg
        _stylistLoading.value = true
        _stylistError.value = null

        viewModelScope.launch {
            try {
                val verdict = stylistRepository.evaluateInStorePhoto(
                    bitmap = bitmap,
                    profile = currentProfile,
                    garments = currentGarments
                )
                val verdictMsg = StylistMessage(
                    id = UUID.randomUUID().toString(),
                    fromUser = false,
                    text = verdict.summary,
                    verdict = verdict
                )
                _stylistMessages.value = _stylistMessages.value + verdictMsg
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "Shopping verdict timed out", e)
                _stylistError.value = "Analisi fotografica scaduta dopo 60 secondi. Riprovi."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Shopping verdict failed", e)
                _stylistError.value = e.localizedMessage ?: "Analisi del capo in negozio non riuscita."
            } finally {
                _stylistLoading.value = false
            }
        }
    }

    fun autoCatalogGarmentFromPhoto(
        bitmap: Bitmap,
        captureMode: GarmentCaptureMode = GarmentCaptureMode.SINGLE
    ) {
        if (_visionLoading.value) return
        _visionLoading.value = true
        _visionError.value = null

        viewModelScope.launch {
            try {
                val analysis = stylistRepository.analyzeGarmentPhotoDetailed(
                    bitmap = bitmap,
                    captureMode = captureMode
                )
                _visionAnalysis.value = analysis
                _selectedVisionIndex.value = 0
                _visionDraft.value = analysis.primaryItem
                if (analysis.primaryItem == null) {
                    _visionError.value = "Nessun capo riconosciuto nella foto. Prova con un'altra inquadratura."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(VM_TAG, "Garment vision cataloging timed out", e)
                _visionError.value = "Analisi Gemini Vision scaduta dopo 60 secondi."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(VM_TAG, "Garment vision cataloging failed", e)
                _visionError.value = e.localizedMessage ?: "Auto-catalogazione AI non riuscita."
            } finally {
                _visionLoading.value = false
            }
        }
    }

    fun selectVisionDraftIndex(index: Int) {
        val items = _visionAnalysis.value?.items ?: return
        if (index !in items.indices) return
        _selectedVisionIndex.value = index
        _visionDraft.value = items[index]
    }

    fun clearVisionDraft() {
        _visionAnalysis.value = null
        _selectedVisionIndex.value = 0
        _visionDraft.value = null
        _visionError.value = null
    }

    private fun removeEmptyStreamingPlaceholder(id: String) {
        _stylistMessages.value = _stylistMessages.value.filterNot { it.id == id && it.text.isBlank() }
    }
}
