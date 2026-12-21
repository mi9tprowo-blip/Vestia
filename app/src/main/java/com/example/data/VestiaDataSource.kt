package com.example.data

import android.content.Context
import android.net.Uri
import com.example.data.local.LocalCalendarDao
import com.example.data.local.LocalGarmentDao
import com.example.data.local.LocalGarmentEntity
import com.example.data.local.OutfitCalendarEntryEntity
import com.example.domain.BackupSummary
import com.example.domain.GarmentCutoutEngine
import com.example.domain.WardrobeBackupManager
import com.example.model.ArmocromiaSeason
import com.example.model.AtelierNotification
import com.example.model.BodySilhouette
import com.example.model.Garment
import com.example.model.GarmentCategory
import com.example.model.GarmentSeason
import com.example.model.GarmentStyleTag
import com.example.model.MannequinModel
import com.example.model.NotificationKind
import com.example.model.OutfitCalendarEntry
import com.example.model.SavedOutfit
import com.example.model.UserStyleProfile
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.util.UUID

interface VestiaDataSource {
    fun observeProfile(userId: String): Flow<UserStyleProfile?>
    fun observeGarments(userId: String): Flow<List<Garment>>
    fun observeOutfits(userId: String): Flow<List<SavedOutfit>>
    fun observeNotifications(userId: String): Flow<List<AtelierNotification>>
    fun observeCalendarEntries(userId: String): Flow<List<OutfitCalendarEntry>>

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

    suspend fun updateGarment(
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
        styleTags: List<String>
    ): Result<Unit>

    suspend fun recordGarmentWorn(garmentId: String): Result<Unit>
    suspend fun recordOutfitWorn(garmentIds: List<String>, outfitId: String? = null): Result<Unit>
    suspend fun updateGarmentPhoto(
        garmentId: String,
        photoUri: String,
        styleTags: List<String>? = null
    ): Result<Unit>
    suspend fun updateGarmentStyleTags(garmentId: String, styleTags: List<String>): Result<Unit>
    suspend fun setGarmentArchived(garmentId: String, archived: Boolean): Result<Unit>
    suspend fun setGarmentInLaundry(garmentId: String, inLaundry: Boolean): Result<Unit>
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
    suspend fun saveCalendarEntry(
        dateIso: String,
        title: String,
        garmentIds: List<String>,
        outfitId: String? = null,
        isPlanned: Boolean = false,
        weatherNote: String = ""
    ): Result<Unit>
    suspend fun deleteCalendarEntry(entryId: String): Result<Unit>
    suspend fun exportLocalBackupZip(context: Context, destinationUri: Uri): Result<BackupSummary>
    suspend fun importLocalBackupZip(context: Context, sourceUri: Uri): Result<BackupSummary>
    suspend fun logNotification(title: String, body: String, kind: NotificationKind): Result<Unit>
    suspend fun markNotificationRead(notificationId: String): Result<Unit>
    suspend fun seedStarterCapsule(): Result<Unit>
    suspend fun deleteAllUserData(context: Context): Result<Unit>
}

/**
 * Shared starter capsule builder for local Room SQLite storage.
 */
fun buildStarterLocalEntities(userId: String): List<LocalGarmentEntity> {
    val now = System.currentTimeMillis()
    val prefix = if (userId == "preview_local_atelier") "prev" else "cap_${UUID.randomUUID().toString().take(4)}"
    return listOf(
        LocalGarmentEntity(
            id = "${prefix}_1",
            userId = userId,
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
            editorialNotes = "Spalla costruita morbida, ideale sopra maglietta o maglieria fine.",
            photoUri = null,
            styleTagsCsv = listOf(GarmentStyleTag.FORMAL.name, GarmentStyleTag.WINTER.name, GarmentStyleTag.BUSINESS.name).joinToString(","),
            archived = false,
            wearCount = 0,
            lastWornAtMillis = null,
            createdAtMillis = now - 6_000L,
            updatedAtMillis = now - 6_000L
        ),
        LocalGarmentEntity(
            id = "${prefix}_2",
            userId = userId,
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
            photoUri = null,
            styleTagsCsv = listOf(GarmentStyleTag.FORMAL.name, GarmentStyleTag.BUSINESS.name, GarmentStyleTag.SPRING_AUTUMN.name).joinToString(","),
            archived = false,
            wearCount = 0,
            lastWornAtMillis = null,
            createdAtMillis = now - 5_000L,
            updatedAtMillis = now - 5_000L
        ),
        LocalGarmentEntity(
            id = "${prefix}_3",
            userId = userId,
            name = "T-Shirt Essenziale in Cotone Filo di Scozia",
            category = GarmentCategory.TOP.name,
            subcategory = "Maglietta",
            fabric = "Cotone Egiziano",
            brand = "Maglificio Como",
            colorHex = "#F5F2EB",
            colorName = "Avorio Ottico",
            season = GarmentSeason.ALL_SEASON.name,
            formality = 5,
            thermalWeight = 2,
            careGuide = "Lavaggio delicato a 30 gradi, asciugatura in piano.",
            editorialNotes = "Girocollo pulito, perfetta da indossare sotto cappotto o blazer.",
            photoUri = null,
            styleTagsCsv = listOf(GarmentStyleTag.CASUAL.name, GarmentStyleTag.SUMMER.name, GarmentStyleTag.MINIMAL.name).joinToString(","),
            archived = false,
            wearCount = 0,
            lastWornAtMillis = null,
            createdAtMillis = now - 4_000L,
            updatedAtMillis = now - 4_000L
        ),
        LocalGarmentEntity(
            id = "${prefix}_4",
            userId = userId,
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
            photoUri = null,
            styleTagsCsv = listOf(GarmentStyleTag.SMART_CASUAL.name, GarmentStyleTag.WINTER.name, GarmentStyleTag.CASUAL.name).joinToString(","),
            archived = false,
            wearCount = 0,
            lastWornAtMillis = null,
            createdAtMillis = now - 3_000L,
            updatedAtMillis = now - 3_000L
        ),
        LocalGarmentEntity(
            id = "${prefix}_5",
            userId = userId,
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
            photoUri = null,
            styleTagsCsv = listOf(GarmentStyleTag.FORMAL.name, GarmentStyleTag.BUSINESS.name, GarmentStyleTag.MINIMAL.name).joinToString(","),
            archived = false,
            wearCount = 0,
            lastWornAtMillis = null,
            createdAtMillis = now - 2_000L,
            updatedAtMillis = now - 2_000L
        ),
        LocalGarmentEntity(
            id = "${prefix}_6",
            userId = userId,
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
            photoUri = null,
            styleTagsCsv = listOf(GarmentStyleTag.SMART_CASUAL.name, GarmentStyleTag.CASUAL.name, GarmentStyleTag.SPRING_AUTUMN.name).joinToString(","),
            archived = false,
            wearCount = 0,
            lastWornAtMillis = null,
            createdAtMillis = now - 1_000L,
            updatedAtMillis = now - 1_000L
        )
    )
}

/**
 * Local Room-backed repository used in "Modalita Provvisoria" (PIN 0000)
 * so the user can test every Vestia feature locally with persistent on-device Room storage
 * without touching Firestore unauthenticated.
 */
class LocalPreviewVestiaRepository(
    private val localGarmentDao: LocalGarmentDao,
    private val localCalendarDao: LocalCalendarDao
) : VestiaDataSource {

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
                stylistNote = "Cappotto Doppiopetto in Cashmere + T-Shirt Avorio + Pantalone Antracite.",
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
                title = "Armadio Locale Attivo",
                body = "I capi sono salvati localmente sul dispositivo. Acceda con Google per salvare il profilo e gli outfit preferiti.",
                kind = NotificationKind.ATELIER_NOTE.name,
                read = false,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
        )
    )

    override fun observeProfile(userId: String): Flow<UserStyleProfile?> = profileFlow

    override fun observeGarments(userId: String): Flow<List<Garment>> =
        localGarmentDao.observeGarmentsForUser(previewUid)
            .map { entities -> entities.map { it.toGarment() } }

    override fun observeOutfits(userId: String): Flow<List<SavedOutfit>> = outfitsFlow
    override fun observeNotifications(userId: String): Flow<List<AtelierNotification>> = notificationsFlow
    override fun observeCalendarEntries(userId: String): Flow<List<OutfitCalendarEntry>> =
        localCalendarDao.observeEntriesForUser(previewUid).map { list -> list.map { it.toModel() } }

    override suspend fun ensureUserProfile(displayName: String, email: String?): Result<Unit> {
        if (localGarmentDao.countForUser(previewUid) == 0) {
            localGarmentDao.insertAll(buildStarterLocalEntities(previewUid))
        }
        return Result.success(Unit)
    }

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
        val id = "prev_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        val now = System.currentTimeMillis()
        val normalizedTags = GarmentStyleTag.normalize(styleTags)
        val entity = LocalGarmentEntity(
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
            styleTagsCsv = normalizedTags.joinToString(","),
            archived = false,
            wearCount = 0,
            lastWornAtMillis = null,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        localGarmentDao.insertGarment(entity)
        return Result.success(id)
    }

    override suspend fun updateGarment(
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
        styleTags: List<String>
    ): Result<Unit> {
        val cleanName = name.trim().take(100)
        require(cleanName.isNotEmpty()) { "Inserire il nome del capo." }
        localGarmentDao.updateGarmentMetadata(
            garmentId = garmentId,
            userId = previewUid,
            name = cleanName,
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
            photoUri = photoUri?.trim()?.take(500)?.takeIf { it.isNotBlank() },
            styleTagsCsv = GarmentStyleTag.normalize(styleTags).joinToString(","),
            nowMillis = System.currentTimeMillis()
        )
        return Result.success(Unit)
    }

    override suspend fun recordGarmentWorn(garmentId: String): Result<Unit> {
        localGarmentDao.recordGarmentWorn(garmentId, previewUid, System.currentTimeMillis())
        return Result.success(Unit)
    }

    override suspend fun recordOutfitWorn(garmentIds: List<String>, outfitId: String?): Result<Unit> {
        val nowMillis = System.currentTimeMillis()
        val now = Timestamp.now()
        if (garmentIds.isNotEmpty()) {
            localGarmentDao.recordGarmentsWorn(garmentIds, previewUid, nowMillis)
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
        val safeUri = photoUri.trim().take(500)
        val now = System.currentTimeMillis()
        if (styleTags != null) {
            val csv = GarmentStyleTag.normalize(styleTags).joinToString(",")
            localGarmentDao.updateGarmentPhotoAndTags(garmentId, previewUid, safeUri, csv, now)
        } else {
            localGarmentDao.updateGarmentPhotoOnly(garmentId, previewUid, safeUri, now)
        }
        return Result.success(Unit)
    }

    override suspend fun updateGarmentStyleTags(
        garmentId: String,
        styleTags: List<String>
    ): Result<Unit> {
        val csv = GarmentStyleTag.normalize(styleTags).joinToString(",")
        localGarmentDao.updateGarmentStyleTags(garmentId, previewUid, csv, System.currentTimeMillis())
        return Result.success(Unit)
    }

    override suspend fun setGarmentArchived(garmentId: String, archived: Boolean): Result<Unit> {
        localGarmentDao.setGarmentArchived(garmentId, previewUid, archived, System.currentTimeMillis())
        return Result.success(Unit)
    }

    override suspend fun setGarmentInLaundry(garmentId: String, inLaundry: Boolean): Result<Unit> {
        localGarmentDao.setGarmentInLaundry(garmentId, previewUid, inLaundry, System.currentTimeMillis())
        return Result.success(Unit)
    }

    override suspend fun deleteGarment(garmentId: String): Result<Unit> {
        val photoUri = localGarmentDao.getPhotoUri(garmentId, previewUid)
        localGarmentDao.deleteGarment(garmentId, previewUid)
        GarmentCutoutEngine.deleteCutoutFiles(photoUri)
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

    override suspend fun saveCalendarEntry(
        dateIso: String,
        title: String,
        garmentIds: List<String>,
        outfitId: String?,
        isPlanned: Boolean,
        weatherNote: String
    ): Result<Unit> {
        val cleanDate = dateIso.trim().take(16)
        localCalendarDao.upsertEntry(
            OutfitCalendarEntryEntity(
                id = "${previewUid}_$cleanDate",
                userId = previewUid,
                dateIso = cleanDate,
                title = title.trim().ifBlank { "Look Atelier" }.take(100),
                outfitId = outfitId,
                garmentIdsCsv = garmentIds.distinct().take(10).joinToString(","),
                isPlanned = isPlanned,
                weatherNote = weatherNote.trim().take(120),
                createdAtMillis = System.currentTimeMillis()
            )
        )
        return Result.success(Unit)
    }

    override suspend fun deleteCalendarEntry(entryId: String): Result<Unit> {
        localCalendarDao.deleteEntry(entryId, previewUid)
        return Result.success(Unit)
    }

    override suspend fun exportLocalBackupZip(context: Context, destinationUri: Uri): Result<BackupSummary> =
        WardrobeBackupManager.exportBackupZip(context, destinationUri, previewUid, localGarmentDao, localCalendarDao)

    override suspend fun importLocalBackupZip(context: Context, sourceUri: Uri): Result<BackupSummary> =
        WardrobeBackupManager.importBackupZip(context, sourceUri, previewUid, localGarmentDao, localCalendarDao)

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
        localGarmentDao.insertAll(buildStarterLocalEntities(previewUid))
        return Result.success(Unit)
    }

    override suspend fun deleteAllUserData(context: Context): Result<Unit> {
        val existing = localGarmentDao.getGarmentsForUserOnce(previewUid)
        existing.forEach { GarmentCutoutEngine.deleteCutoutFiles(it.photoUri) }
        GarmentCutoutEngine.clearUserBodyPhoto(context)
        localGarmentDao.deleteAllForUser(previewUid)
        localCalendarDao.deleteAllForUser(previewUid)
        outfitsFlow.value = emptyList()
        notificationsFlow.value = emptyList()
        return Result.success(Unit)
    }
}
