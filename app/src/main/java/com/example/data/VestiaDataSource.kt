package com.example.data

import com.example.model.ArmocromiaSeason
import com.example.model.AtelierNotification
import com.example.model.BodySilhouette
import com.example.model.Garment
import com.example.model.GarmentCategory
import com.example.model.GarmentSeason
import com.example.model.GarmentStyleTag
import com.example.model.MannequinModel
import com.example.model.NotificationKind
import com.example.model.SavedOutfit
import com.example.model.UserStyleProfile
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.UUID

interface VestiaDataSource {
    fun observeProfile(userId: String): Flow<UserStyleProfile?>
    fun observeGarments(userId: String): Flow<List<Garment>>
    fun observeOutfits(userId: String): Flow<List<SavedOutfit>>
    fun observeNotifications(userId: String): Flow<List<AtelierNotification>>

    suspend fun ensureUserProfile(displayName: String, email: String?): Result<Unit>

    suspend fun updateProfileSettings(
        season: ArmocromiaSeason? = null,
        silhouette: BodySilhouette? = null,
        mannequinModel: MannequinModel? = null,
        city: String? = null,
        dailyReminderEnabled: Boolean? = null,
        dailyReminderHour: Int? = null,
        dailyReminderMinute: Int? = null,
        fiberRestAlertsEnabled: Boolean? = null
    ): Result<Unit>

    suspend fun addGarment(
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
        photoUri: String? = null,
        styleTags: List<String> = emptyList()
    ): Result<String>

    suspend fun recordGarmentWorn(garmentId: String): Result<Unit>
    suspend fun recordOutfitWorn(garmentIds: List<String>, outfitId: String? = null): Result<Unit>
    suspend fun updateGarmentPhoto(
        garmentId: String,
        photoUri: String,
        styleTags: List<String>? = null
    ): Result<Unit>
    suspend fun updateGarmentStyleTags(garmentId: String, styleTags: List<String>): Result<Unit>
    suspend fun setGarmentArchived(garmentId: String, archived: Boolean): Result<Unit>
    suspend fun deleteGarment(garmentId: String): Result<Unit>

    suspend fun saveOutfit(
        title: String,
        occasion: String,
        garmentIds: List<String>,
        harmonyScore: Int,
        harmonyType: String,
        weatherSummary: String,
        stylistNote: String
    ): Result<String>

    suspend fun deleteOutfit(outfitId: String): Result<Unit>
    suspend fun logNotification(title: String, body: String, kind: NotificationKind): Result<Unit>
    suspend fun markNotificationRead(notificationId: String): Result<Unit>
    suspend fun seedStarterCapsule(): Result<Unit>
}

/**
 * Local in-memory repository used exclusively in "Modalita Provvisoria" (PIN 0000)
 * so the user can test every Vestia feature locally without touching Firestore unauthenticated.
 */
class LocalPreviewVestiaRepository : VestiaDataSource {

    private val previewUid = "preview_local_atelier"

    private val profileFlow = MutableStateFlow<UserStyleProfile?>(
        UserStyleProfile(
            id = previewUid,
            userId = previewUid,
            displayName = "Ospite Provvisorio",
            email = null,
            season = ArmocromiaSeason.WINTER.name,
            silhouette = BodySilhouette.TAILORED.name,
            mannequinModel = MannequinModel.FEMME.name,
            city = "Milano",
            dailyReminderEnabled = true,
            dailyReminderHour = 8,
            dailyReminderMinute = 0,
            fiberRestAlertsEnabled = true,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
    )

    private val garmentsFlow = MutableStateFlow(buildStarterGarments())

    private val outfitsFlow = MutableStateFlow(
        listOf(
            SavedOutfit(
                id = "preview_outfit_1",
                userId = previewUid,
                title = "Mattina in Brera",
                occasion = "Business Sartoriale",
                garmentIds = listOf("prev_1", "prev_3", "prev_5", "prev_6"),
                harmonyScore = 94,
                harmonyType = "Neutro Architettonico",
                weatherSummary = "Milano 14 C, Parzialmente nuvoloso",
                stylistNote = "Cappotto Doppiopetto in Cashmere + Camicia in Popeline + Pantalone Antracite.",
                wornCount = 1,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
        )
    )

    private val notificationsFlow = MutableStateFlow(
        listOf(
            AtelierNotification(
                id = "preview_notif_1",
                userId = previewUid,
                title = "Modalita Provvisoria Attiva",
                body = "Puoi testare Armadio, Camerino, Stylist Gemini e Notifiche locali. Accedi con Google per attivare la sincronizzazione cloud.",
                kind = NotificationKind.ATELIER_NOTE.name,
                read = false,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
        )
    )

    override fun observeProfile(userId: String): Flow<UserStyleProfile?> = profileFlow
    override fun observeGarments(userId: String): Flow<List<Garment>> = garmentsFlow
    override fun observeOutfits(userId: String): Flow<List<SavedOutfit>> = outfitsFlow
    override fun observeNotifications(userId: String): Flow<List<AtelierNotification>> = notificationsFlow

    override suspend fun ensureUserProfile(displayName: String, email: String?): Result<Unit> =
        Result.success(Unit)

    override suspend fun updateProfileSettings(
        season: ArmocromiaSeason?,
        silhouette: BodySilhouette?,
        mannequinModel: MannequinModel?,
        city: String?,
        dailyReminderEnabled: Boolean?,
        dailyReminderHour: Int?,
        dailyReminderMinute: Int?,
        fiberRestAlertsEnabled: Boolean?
    ): Result<Unit> {
        val current = profileFlow.value ?: UserStyleProfile(id = previewUid, userId = previewUid)
        profileFlow.value = current.copy(
            season = season?.name ?: current.season,
            silhouette = silhouette?.name ?: current.silhouette,
            mannequinModel = mannequinModel?.name ?: current.mannequinModel,
            city = city?.trim()?.takeIf { it.isNotBlank() } ?: current.city,
            dailyReminderEnabled = dailyReminderEnabled ?: current.dailyReminderEnabled,
            dailyReminderHour = dailyReminderHour?.coerceIn(0, 23) ?: current.dailyReminderHour,
            dailyReminderMinute = dailyReminderMinute?.coerceIn(0, 59) ?: current.dailyReminderMinute,
            fiberRestAlertsEnabled = fiberRestAlertsEnabled ?: current.fiberRestAlertsEnabled,
            updatedAt = Timestamp.now()
        )
        return Result.success(Unit)
    }

    override suspend fun addGarment(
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
    ): Result<String> {
        val id = "prev_${UUID.randomUUID().toString().take(8)}"
        val now = Timestamp.now()
        val normalizedTags = GarmentStyleTag.normalize(styleTags)
        val garment = Garment(
            id = id,
            userId = previewUid,
            name = name.trim().take(100),
            category = category.name,
            subcategory = subcategory.trim().take(60),
            fabric = fabric.trim().ifBlank { "Cotone Egiziano" }.take(60),
            brand = brand.trim().take(60),
            colorHex = colorHex.trim().uppercase().take(7),
            colorName = colorName.trim().ifBlank { "Neutro" }.take(40),
            season = season.name,
            formality = formality.coerceIn(1, 10),
            thermalWeight = thermalWeight.coerceIn(1, 5),
            careGuide = careGuide.trim().take(300),
            editorialNotes = editorialNotes.trim().take(400),
            photoUri = photoUri,
            styleTags = normalizedTags,
            archived = false,
            wearCount = 0,
            lastWornAt = null,
            createdAt = now,
            updatedAt = now
        )
        garmentsFlow.value = listOf(garment) + garmentsFlow.value
        return Result.success(id)
    }

    override suspend fun recordGarmentWorn(garmentId: String): Result<Unit> {
        val now = Timestamp.now()
        garmentsFlow.value = garmentsFlow.value.map { g ->
            if (g.id == garmentId) {
                g.copy(wearCount = g.wearCount + 1, lastWornAt = now, updatedAt = now)
            } else g
        }
        return Result.success(Unit)
    }

    override suspend fun recordOutfitWorn(garmentIds: List<String>, outfitId: String?): Result<Unit> {
        val now = Timestamp.now()
        val idSet = garmentIds.toSet()
        garmentsFlow.value = garmentsFlow.value.map { g ->
            if (g.id in idSet) {
                g.copy(wearCount = g.wearCount + 1, lastWornAt = now, updatedAt = now)
            } else g
        }
        if (!outfitId.isNullOrBlank()) {
            outfitsFlow.value = outfitsFlow.value.map { o ->
                if (o.id == outfitId) o.copy(wornCount = o.wornCount + 1, updatedAt = now) else o
            }
        }
        return Result.success(Unit)
    }

    override suspend fun updateGarmentPhoto(
        garmentId: String,
        photoUri: String,
        styleTags: List<String>?
    ): Result<Unit> {
        val now = Timestamp.now()
        val safeUri = photoUri.trim().take(500)
        val normalizedTags = styleTags?.let { GarmentStyleTag.normalize(it) }
        garmentsFlow.value = garmentsFlow.value.map { g ->
            if (g.id == garmentId) {
                g.copy(
                    photoUri = safeUri,
                    styleTags = normalizedTags ?: g.styleTags,
                    updatedAt = now
                )
            } else g
        }
        return Result.success(Unit)
    }

    override suspend fun updateGarmentStyleTags(
        garmentId: String,
        styleTags: List<String>
    ): Result<Unit> {
        val now = Timestamp.now()
        val normalized = GarmentStyleTag.normalize(styleTags)
        garmentsFlow.value = garmentsFlow.value.map { g ->
            if (g.id == garmentId) g.copy(styleTags = normalized, updatedAt = now) else g
        }
        return Result.success(Unit)
    }

    override suspend fun setGarmentArchived(garmentId: String, archived: Boolean): Result<Unit> {
        val now = Timestamp.now()
        garmentsFlow.value = garmentsFlow.value.map { g ->
            if (g.id == garmentId) g.copy(archived = archived, updatedAt = now) else g
        }
        return Result.success(Unit)
    }

    override suspend fun deleteGarment(garmentId: String): Result<Unit> {
        garmentsFlow.value = garmentsFlow.value.filterNot { it.id == garmentId }
        return Result.success(Unit)
    }

    override suspend fun saveOutfit(
        title: String,
        occasion: String,
        garmentIds: List<String>,
        harmonyScore: Int,
        harmonyType: String,
        weatherSummary: String,
        stylistNote: String
    ): Result<String> {
        val id = "prev_out_${UUID.randomUUID().toString().take(8)}"
        val now = Timestamp.now()
        val outfit = SavedOutfit(
            id = id,
            userId = previewUid,
            title = title.trim().ifBlank { "Look Atelier" }.take(100),
            occasion = occasion.trim().ifBlank { "Sartoriale" }.take(60),
            garmentIds = garmentIds.distinct().take(10),
            harmonyScore = harmonyScore.coerceIn(0, 100),
            harmonyType = harmonyType.trim().take(50),
            weatherSummary = weatherSummary.trim().take(120),
            stylistNote = stylistNote.trim().take(500),
            wornCount = 0,
            createdAt = now,
            updatedAt = now
        )
        outfitsFlow.value = listOf(outfit) + outfitsFlow.value
        return Result.success(id)
    }

    override suspend fun deleteOutfit(outfitId: String): Result<Unit> {
        outfitsFlow.value = outfitsFlow.value.filterNot { it.id == outfitId }
        return Result.success(Unit)
    }

    override suspend fun logNotification(
        title: String,
        body: String,
        kind: NotificationKind
    ): Result<Unit> {
        val now = Timestamp.now()
        val notif = AtelierNotification(
            id = "prev_not_${UUID.randomUUID().toString().take(8)}",
            userId = previewUid,
            title = title.trim().take(100),
            body = body.trim().take(300),
            kind = kind.name,
            read = false,
            createdAt = now,
            updatedAt = now
        )
        notificationsFlow.value = listOf(notif) + notificationsFlow.value
        return Result.success(Unit)
    }

    override suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val now = Timestamp.now()
        notificationsFlow.value = notificationsFlow.value.map { n ->
            if (n.id == notificationId) n.copy(read = true, updatedAt = now) else n
        }
        return Result.success(Unit)
    }

    override suspend fun seedStarterCapsule(): Result<Unit> {
        garmentsFlow.value = buildStarterGarments()
        return Result.success(Unit)
    }

    private fun buildStarterGarments(): List<Garment> {
        val now = Timestamp.now()
        return listOf(
            Garment(
                id = "prev_1",
                userId = previewUid,
                name = "Cappotto Doppiopetto in Cashmere",
                category = GarmentCategory.OUTERWEAR.name,
                subcategory = "Cappotto",
                fabric = "Cashmere",
                brand = "Atelier Milano",
                colorHex = "#1C2430",
                colorName = "Blu Notte",
                season = GarmentSeason.AUTUMN_WINTER.name,
                formality = 8,
                thermalWeight = 5,
                careGuide = "Riposo 48h su gruccia sagomata in cedro; spazzolare delicatamente.",
                editorialNotes = "Spalla costruita morbida, ideale sopra maglieria fine o camicia.",
                styleTags = listOf(GarmentStyleTag.FORMAL.name, GarmentStyleTag.WINTER.name, GarmentStyleTag.BUSINESS.name),
                createdAt = now,
                updatedAt = now
            ),
            Garment(
                id = "prev_2",
                userId = previewUid,
                name = "Blazer Sfoderato in Lana Vergine",
                category = GarmentCategory.OUTERWEAR.name,
                subcategory = "Blazer",
                fabric = "Lana Vergine Super 120s",
                brand = "Sartoria Biella",
                colorHex = "#4D463F",
                colorName = "Tortora Scuro",
                season = GarmentSeason.ALL_SEASON.name,
                formality = 8,
                thermalWeight = 3,
                careGuide = "Riposo 48h e vapore verticale leggero.",
                editorialNotes = "Revers classico, versatile dal business al serale discreto.",
                styleTags = listOf(GarmentStyleTag.FORMAL.name, GarmentStyleTag.BUSINESS.name, GarmentStyleTag.SPRING_AUTUMN.name),
                createdAt = now,
                updatedAt = now
            ),
            Garment(
                id = "prev_3",
                userId = previewUid,
                name = "Camicia in Popeline Doppio Ritorto",
                category = GarmentCategory.TOP.name,
                subcategory = "Camicia",
                fabric = "Popeline Doppio Ritorto",
                brand = "Camiceria Como",
                colorHex = "#F5F2EB",
                colorName = "Avorio Ottico",
                season = GarmentSeason.ALL_SEASON.name,
                formality = 7,
                thermalWeight = 2,
                careGuide = "Lavaggio delicato a 30 gradi, stiratura a vapore su tessuto umido.",
                editorialNotes = "Collo italiano morbido con bottoni in madreperla.",
                styleTags = listOf(GarmentStyleTag.FORMAL.name, GarmentStyleTag.SUMMER.name, GarmentStyleTag.MINIMAL.name),
                createdAt = now,
                updatedAt = now
            ),
            Garment(
                id = "prev_4",
                userId = previewUid,
                name = "Dolcevita in Seta e Merino",
                category = GarmentCategory.TOP.name,
                subcategory = "Maglieria Fine",
                fabric = "Seta e Lana Merino",
                brand = "Maglificio Umbro",
                colorHex = "#B8976C",
                colorName = "Cammello Champagne",
                season = GarmentSeason.AUTUMN_WINTER.name,
                formality = 6,
                thermalWeight = 4,
                careGuide = "Riposo 24h piegato in piano; non appendere.",
                editorialNotes = "Finezza rasata, perfetto sotto capospalla scuri.",
                styleTags = listOf(GarmentStyleTag.SMART_CASUAL.name, GarmentStyleTag.WINTER.name, GarmentStyleTag.CASUAL.name),
                createdAt = now,
                updatedAt = now
            ),
            Garment(
                id = "prev_5",
                userId = previewUid,
                name = "Pantalone con Pince in Lana Fredda",
                category = GarmentCategory.BOTTOM.name,
                subcategory = "Pantalone Sartoriale",
                fabric = "Lana Vergine",
                brand = "Atelier Napoli",
                colorHex = "#2A2B2E",
                colorName = "Antracite",
                season = GarmentSeason.ALL_SEASON.name,
                formality = 8,
                thermalWeight = 3,
                careGuide = "Riposo 48h appeso per la piega con pinze foderate.",
                editorialNotes = "Vita regolare con caduta dritta e risvolto 4cm.",
                styleTags = listOf(GarmentStyleTag.FORMAL.name, GarmentStyleTag.BUSINESS.name, GarmentStyleTag.MINIMAL.name),
                createdAt = now,
                updatedAt = now
            ),
            Garment(
                id = "prev_6",
                userId = previewUid,
                name = "Mocassino in Vitello Scamosciato",
                category = GarmentCategory.SHOES.name,
                subcategory = "Mocassino",
                fabric = "Pelle Vitello Scamosciato",
                brand = "Calzoleria Marche",
                colorHex = "#4B3629",
                colorName = "Testa di Moro",
                season = GarmentSeason.ALL_SEASON.name,
                formality = 7,
                thermalWeight = 2,
                careGuide = "Tendiscarpe in legno di cedro dopo ogni utilizzo.",
                editorialNotes = "Suola in cuoio cucita Blake, linea affusolata.",
                styleTags = listOf(GarmentStyleTag.SMART_CASUAL.name, GarmentStyleTag.CASUAL.name, GarmentStyleTag.SPRING_AUTUMN.name),
                createdAt = now,
                updatedAt = now
            )
        )
    }
}
