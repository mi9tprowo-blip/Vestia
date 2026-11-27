package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GeminiStylistRepository
import com.example.data.VestiaDataSource
import com.example.data.WeatherService
import com.example.domain.AtelierCareEngine
import com.example.domain.ColorHarmonyEngine
import com.example.domain.HarmonyEvaluation
import com.example.model.ArmocromiaSeason
import com.example.model.AtelierNotification
import com.example.model.BodySilhouette
import com.example.model.DailyLookRecommendation
import com.example.model.Garment
import com.example.model.GarmentCategory
import com.example.model.GarmentSeason
import com.example.model.GarmentStyleTag
import com.example.model.GarmentVisionDraft
import com.example.model.MannequinModel
import com.example.model.NotificationKind
import com.example.model.SavedOutfit
import com.example.model.StylistMessage
import com.example.model.UiState
import com.example.model.UserStyleProfile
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
import java.util.UUID

private const val VM_TAG = "VestiaViewModel"
private const val STOP_TIMEOUT_MS = 5_000L

enum class FittingMode(val labelIt: String) {
    MANNEQUIN("Manichino / Mia Foto"),
    FLAT_LAY("Tavolo Flat-Lay")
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

    // Fitting Room state
    private val _fittingState = MutableStateFlow(FittingRoomState())
    val fittingState: StateFlow<FittingRoomState> = _fittingState.asStateFlow()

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

    // Garment Vision Auto-Cataloging state
    private val _visionDraft = MutableStateFlow<GarmentVisionDraft?>(null)
    val visionDraft: StateFlow<GarmentVisionDraft?> = _visionDraft.asStateFlow()

    private val _visionLoading = MutableStateFlow(false)
    val visionLoading: StateFlow<Boolean> = _visionLoading.asStateFlow()

    private val _visionError = MutableStateFlow<String?>(null)
    val visionError: StateFlow<String?> = _visionError.asStateFlow()

    private var lastLoadedCity: String? = null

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
                val currentLayers = _fittingState.value.selectedLayers
                if (currentLayers.isNotEmpty()) {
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
            result.onSuccess {
                _visionDraft.value = null
                _statusMessage.value = "Capo salvato con ${resolvedTags.size} tag stile."
                onSuccess()
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Impossibile salvare il capo."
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
                    repository.logNotification(
                        title = "Look del Giorno Indossato",
                        body = "${look.title}: ${look.garments.size} capi registrati nel diario dell'atelier.",
                        kind = NotificationKind.DAILY_LOOK
                    )
                    _statusMessage.value = if (restingTriggered > 0) {
                        "Look registrato. Avvisi riposo fibre pianificati per $restingTriggered capi nobili."
                    } else {
                        "Look del Giorno registrato e sincronizzato."
                    }
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Impossibile registrare il look."
                }
        }
    }

    fun toggleGarmentArchived(garment: Garment) {
        viewModelScope.launch {
            val next = !garment.archived
            repository.setGarmentArchived(garment.id, next)
                .onSuccess {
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

    fun deleteGarment(garment: Garment) {
        viewModelScope.launch {
            repository.deleteGarment(garment.id)
                .onSuccess {
                    // Remove from fitting room if selected
                    val category = GarmentCategory.fromRaw(garment.category)
                    val currentSelected = _fittingState.value.selectedLayers[category]
                    if (currentSelected?.id == garment.id) {
                        toggleFittingLayer(garment)
                    }
                    _statusMessage.value = "Capo rimosso dall'atelier cloud."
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
                    _statusMessage.value = "Capsula sartoriale caricata e sincronizzata su Firestore."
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

    fun applyDailyLookToFittingRoom() {
        val look = dailyLook.value ?: return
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
                weatherSummary = "${w.city} ${w.temperatureC.toInt()} C, ${w.conditionDescription}",
                stylistNote = selected.joinToString(" + ") { "${it.name} (${it.fabric})" }
            ).onSuccess {
                _statusMessage.value = "Outfit salvato e sincronizzato nel cloud."
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage ?: "Impossibile salvare l'outfit."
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

    fun autoCatalogGarmentFromPhoto(bitmap: Bitmap) {
        if (_visionLoading.value) return
        _visionLoading.value = true
        _visionError.value = null

        viewModelScope.launch {
            try {
                val draft = stylistRepository.analyzeGarmentPhoto(bitmap)
                _visionDraft.value = draft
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

    fun clearVisionDraft() {
        _visionDraft.value = null
        _visionError.value = null
    }

    private fun removeEmptyStreamingPlaceholder(id: String) {
        _stylistMessages.value = _stylistMessages.value.filterNot { it.id == id && it.text.isBlank() }
    }
}
