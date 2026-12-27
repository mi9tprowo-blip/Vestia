package com.example.data

import android.content.Context
import android.net.Uri
import com.example.R
import com.example.data.local.LocalCalendarDao
import com.example.data.local.LocalGarmentDao
import com.example.data.local.LocalGarmentEntity
import com.example.data.local.LocalOutfitDao
import com.example.data.local.LocalProfileDao
import com.example.data.local.LocalSavedOutfitEntity
import com.example.data.local.LocalStyleProfileEntity
import com.example.data.local.LocalWardrobeDatabase
import com.example.data.local.OutfitCalendarEntryEntity
import com.example.domain.BackupSummary
import com.example.domain.GarmentCutoutEngine
import com.example.domain.WardrobeBackupManager
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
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
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Local-first repository for Google-authenticated users:
 * - Garments, cutout/crop photos, calendar, style profile, and saved outfits are ALL stored
 *   LOCALLY on-device in Room SQLite (+ app-private cutouts/), keeping Vestia fast, private,
 *   and resilient offline.
 * - Style profile, saved outfits metadata, and Atelier notification history sync with Firestore
 *   on a best-effort basis when online.
 */
class VestiaRepository(
    private val db: FirebaseFirestore,
    private val localGarmentDao: LocalGarmentDao,
    private val localCalendarDao: LocalCalendarDao,
    private val localProfileDao: LocalProfileDao,
    private val localOutfitDao: LocalOutfitDao,
    private val auth: FirebaseAuth = Firebase.auth
) : VestiaDataSource {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        localGarmentDao = LocalWardrobeDatabase.getInstance(context).localGarmentDao(),
        localCalendarDao = LocalWardrobeDatabase.getInstance(context).localCalendarDao(),
        localProfileDao = LocalWardrobeDatabase.getInstance(context).localProfileDao(),
        localOutfitDao = LocalWardrobeDatabase.getInstance(context).localOutfitDao()
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Accesso con Google richiesto per aprire l'atelier.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    /**
     * Style profile is observed strictly from local Room SQLite for instant offline-first UX.
     * Cloud sync is performed best-effort inside ensureUserProfile / updateProfileSettings.
     */
    override fun observeProfile(userId: String): Flow<UserStyleProfile?> =
        localProfileDao.observeProfile(userId)
            .map { entity -> entity?.toModel() }

    /**
     * Garments are observed strictly from local on-device Room SQLite storage.
     */
    override fun observeGarments(userId: String): Flow<List<Garment>> =
        localGarmentDao.observeGarmentsForUser(userId)
            .map { entities -> entities.map { it.toGarment() } }

    /**
     * Saved outfits are observed strictly from local on-device Room SQLite storage.
     */
    override fun observeOutfits(userId: String): Flow<List<SavedOutfit>> =
        localOutfitDao.observeOutfitsForUser(userId)
            .map { entities -> entities.map { it.toModel() } }

    override fun observeNotifications(userId: String): Flow<List<AtelierNotification>> = flow {
        val path = "users/$userId/notifications"
        emitAll(
            userDoc(userId).collection("notifications")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AtelierNotification::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    override fun observeCalendarEntries(userId: String): Flow<List<OutfitCalendarEntry>> =
        localCalendarDao.observeEntriesForUser(userId)
            .map { entities -> entities.map { it.toModel() } }

    private fun logStreamErrorIfActive(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    override suspend fun ensureUserProfile(displayName: String, email: String?): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val safeName = displayName.trim().ifBlank { "Ospite Atelier" }.take(80)
            val safeEmail = email?.trim()?.take(120)?.takeIf { it.isNotBlank() }
            val now = System.currentTimeMillis()

            // 1. Ensure a local profile row exists immediately for instant offline-first UX
            var localProfile = localProfileDao.getProfileOnce(uid)
            if (localProfile == null) {
                localProfile = LocalStyleProfileEntity(
                    userId = uid,
                    displayName = safeName,
                    email = safeEmail,
                    season = ArmocromiaSeason.UNIVERSAL.name,
                    silhouette = BodySilhouette.TAILORED.name,
                    mannequinModel = MannequinModel.FEMME.name,
                    city = "Milano",
                    dailyReminderEnabled = true,
                    dailyReminderHour = 8,
                    dailyReminderMinute = 0,
                    fiberRestAlertsEnabled = true,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
                localProfileDao.upsertProfile(localProfile)
            }

            // 2. Best-effort Firestore pull/push sync (offline-safe: never fails local startup)
            try {
                val snapshot = ref.get().await()
                if (snapshot.exists()) {
                    val remote = snapshot.toObject(
                        UserStyleProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    if (remote != null) {
                        val remoteUpdated = remote.updatedAt?.toDate()?.time ?: 0L
                        if (remoteUpdated > localProfile.updatedAtMillis) {
                            localProfileDao.upsertProfile(LocalStyleProfileEntity.fromModel(remote, fallbackUserId = uid))
                        }
                    }
                } else {
                    val payload = buildMap<String, Any> {
                        put("userId", uid)
                        put("displayName", localProfile.displayName)
                        if (localProfile.email != null) put("email", localProfile.email)
                        put("season", localProfile.season)
                        put("silhouette", localProfile.silhouette)
                        put("mannequinModel", localProfile.mannequinModel)
                        put("city", localProfile.city)
                        put("dailyReminderEnabled", localProfile.dailyReminderEnabled)
                        put("dailyReminderHour", localProfile.dailyReminderHour)
                        put("dailyReminderMinute", localProfile.dailyReminderMinute)
                        put("fiberRestAlertsEnabled", localProfile.fiberRestAlertsEnabled)
                        put("createdAt", FieldValue.serverTimestamp())
                        put("updatedAt", FieldValue.serverTimestamp())
                    }
                    ref.set(payload, SetOptions.merge()).await()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("VestiaRepository", "Remote profile sync deferred; using local Room profile.", e)
                handleFirestoreError(e, OperationType.GET, path)
            }

            // 3. Best-effort merge of remote saved outfits into local Room storage
            try {
                val outfitsSnap = ref.collection("outfits").get().await()
                val remoteOutfits = outfitsSnap.toObjects(
                    SavedOutfit::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                val existingLocal = localOutfitDao.getOutfitsForUserOnce(uid).associateBy { it.id }
                val toUpsert = remoteOutfits.mapNotNull { remote ->
                    if (remote.id.isBlank() || remote.garmentIds.isEmpty()) return@mapNotNull null
                    val local = existingLocal[remote.id]
                    val remoteUpdated = remote.updatedAt?.toDate()?.time ?: 0L
                    if (local == null || remoteUpdated > local.updatedAtMillis) {
                        LocalSavedOutfitEntity.fromModel(remote, fallbackUserId = uid)
                    } else {
                        null
                    }
                }
                if (toUpsert.isNotEmpty()) {
                    localOutfitDao.insertAll(toUpsert)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("VestiaRepository", "Remote outfits sync deferred; using local Room outfits.", e)
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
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
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val now = System.currentTimeMillis()
            val existing = localProfileDao.getProfileOnce(uid) ?: LocalStyleProfileEntity(
                userId = uid,
                displayName = auth.currentUser?.displayName?.trim()?.takeIf { it.isNotBlank() } ?: "Ospite Atelier",
                email = auth.currentUser?.email?.trim()?.takeIf { it.isNotBlank() },
                season = ArmocromiaSeason.UNIVERSAL.name,
                silhouette = BodySilhouette.TAILORED.name,
                mannequinModel = MannequinModel.FEMME.name,
                city = "Milano",
                dailyReminderEnabled = true,
                dailyReminderHour = 8,
                dailyReminderMinute = 0,
                fiberRestAlertsEnabled = true,
                createdAtMillis = now,
                updatedAtMillis = now
            )

            // 1. Always commit locally first so settings persist instantly offline
            val updated = existing.copy(
                season = season?.name ?: existing.season,
                silhouette = silhouette?.name ?: existing.silhouette,
                mannequinModel = mannequinModel?.name ?: existing.mannequinModel,
                city = city?.trim()?.takeIf { it.isNotBlank() }?.take(80) ?: existing.city,
                dailyReminderEnabled = dailyReminderEnabled ?: existing.dailyReminderEnabled,
                dailyReminderHour = dailyReminderHour?.coerceIn(0, 23) ?: existing.dailyReminderHour,
                dailyReminderMinute = dailyReminderMinute?.coerceIn(0, 59) ?: existing.dailyReminderMinute,
                fiberRestAlertsEnabled = fiberRestAlertsEnabled ?: existing.fiberRestAlertsEnabled,
                updatedAtMillis = now
            )
            localProfileDao.upsertProfile(updated)

            // 2. Best-effort Firestore merge sync
            try {
                val ref = userDoc(uid)
                path = ref.path
                val updates = buildMap<String, Any> {
                    if (season != null) put("season", season.name)
                    if (silhouette != null) put("silhouette", silhouette.name)
                    if (mannequinModel != null) put("mannequinModel", mannequinModel.name)
                    if (city != null && city.isNotBlank()) put("city", city.trim().take(80))
                    if (dailyReminderEnabled != null) put("dailyReminderEnabled", dailyReminderEnabled)
                    if (dailyReminderHour != null) put("dailyReminderHour", dailyReminderHour.coerceIn(0, 23))
                    if (dailyReminderMinute != null) put("dailyReminderMinute", dailyReminderMinute.coerceIn(0, 59))
                    if (fiberRestAlertsEnabled != null) put("fiberRestAlertsEnabled", fiberRestAlertsEnabled)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                ref.set(updates, SetOptions.merge()).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("VestiaRepository", "Local profile updated; remote sync deferred.", e)
                handleFirestoreError(e, OperationType.UPDATE, path)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- 100% Local On-Device Garment Persistence (Room SQLite) ---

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
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(100)
            require(cleanName.isNotEmpty()) { "Inserire il nome del capo." }
            val cleanFabric = fabric.trim().ifBlank { "Cotone Egiziano" }.take(60)
            val cleanColorName = colorName.trim().ifBlank { "Nero Inchiostro" }.take(40)
            val normalizedHex = normalizeHex(colorHex)
            val normalizedTags = GarmentStyleTag.normalize(styleTags)
            val safePhoto = photoUri?.trim()?.take(500)?.takeIf { it.isNotBlank() }
            val id = "loc_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val now = System.currentTimeMillis()

            val entity = LocalGarmentEntity(
                id = id,
                userId = uid,
                name = cleanName,
                category = category.name,
                subcategory = subcategory.trim().take(60),
                fabric = cleanFabric,
                brand = brand.trim().take(60),
                colorHex = normalizedHex,
                colorName = cleanColorName,
                season = season.name,
                formality = formality.coerceIn(1, 10),
                thermalWeight = thermalWeight.coerceIn(1, 5),
                careGuide = careGuide.trim().take(300),
                editorialNotes = editorialNotes.trim().take(400),
                photoUri = safePhoto,
                styleTagsCsv = normalizedTags.joinToString(","),
                archived = false,
                wearCount = 0,
                lastWornAtMillis = null,
                createdAtMillis = now,
                updatedAtMillis = now
            )
            localGarmentDao.insertGarment(entity)
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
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
        return try {
            val uid = requireUserId()
            require(garmentId.isNotBlank()) { "ID capo non valido." }
            val cleanName = name.trim().take(100)
            require(cleanName.isNotEmpty()) { "Inserire il nome del capo." }
            val cleanFabric = fabric.trim().ifBlank { "Cotone Egiziano" }.take(60)
            val cleanColorName = colorName.trim().ifBlank { "Nero Inchiostro" }.take(40)
            val normalizedHex = normalizeHex(colorHex)
            val normalizedTags = GarmentStyleTag.normalize(styleTags)
            val safePhoto = photoUri?.trim()?.take(500)?.takeIf { it.isNotBlank() }

            localGarmentDao.updateGarmentMetadata(
                garmentId = garmentId,
                userId = uid,
                name = cleanName,
                category = category.name,
                subcategory = subcategory.trim().take(60),
                fabric = cleanFabric,
                brand = brand.trim().take(60),
                colorHex = normalizedHex,
                colorName = cleanColorName,
                season = season.name,
                formality = formality.coerceIn(1, 10),
                thermalWeight = thermalWeight.coerceIn(1, 5),
                careGuide = careGuide.trim().take(300),
                editorialNotes = editorialNotes.trim().take(400),
                photoUri = safePhoto,
                styleTagsCsv = normalizedTags.joinToString(","),
                nowMillis = System.currentTimeMillis()
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun recordGarmentWorn(garmentId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(garmentId.isNotBlank()) { "ID capo non valido." }
            localGarmentDao.recordGarmentWorn(garmentId, uid, System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun recordOutfitWorn(garmentIds: List<String>, outfitId: String?): Result<Unit> {
        var path = "users/unauthenticated/outfits"
        return try {
            val uid = requireUserId()
            val validIds = garmentIds.filter { it.isNotBlank() }.distinct()
            require(validIds.isNotEmpty()) { "Nessun capo selezionato." }

            // Local Room wear count & fiber rest timestamps always succeed immediately
            val nowMillis = System.currentTimeMillis()
            localGarmentDao.recordGarmentsWorn(validIds, uid, nowMillis)

            if (!outfitId.isNullOrBlank()) {
                localOutfitDao.incrementWornCount(outfitId, uid, nowMillis)
                // Best-effort Firestore increment for saved outfits (offline-safe: local tracking still succeeds)
                try {
                    val outfitRef = userDoc(uid).collection("outfits").document(outfitId)
                    path = outfitRef.path
                    outfitRef.update(
                        mapOf(
                            "wornCount" to FieldValue.increment(1),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("VestiaRepository", "Local wear count updated; remote outfit wornCount sync deferred.", e)
                    handleFirestoreError(e, OperationType.UPDATE, path)
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateGarmentPhoto(
        garmentId: String,
        photoUri: String,
        styleTags: List<String>?
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(garmentId.isNotBlank())
            val safePhoto = photoUri.trim().take(500)
            require(safePhoto.isNotBlank()) { "URI foto non valido." }
            val now = System.currentTimeMillis()
            if (styleTags != null) {
                val csv = GarmentStyleTag.normalize(styleTags).joinToString(",")
                localGarmentDao.updateGarmentPhotoAndTags(garmentId, uid, safePhoto, csv, now)
            } else {
                localGarmentDao.updateGarmentPhotoOnly(garmentId, uid, safePhoto, now)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateGarmentStyleTags(
        garmentId: String,
        styleTags: List<String>
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(garmentId.isNotBlank())
            val csv = GarmentStyleTag.normalize(styleTags).joinToString(",")
            localGarmentDao.updateGarmentStyleTags(garmentId, uid, csv, System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun setGarmentArchived(garmentId: String, archived: Boolean): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(garmentId.isNotBlank())
            localGarmentDao.setGarmentArchived(garmentId, uid, archived, System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun setGarmentInLaundry(garmentId: String, inLaundry: Boolean): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(garmentId.isNotBlank())
            localGarmentDao.setGarmentInLaundry(garmentId, uid, inLaundry, System.currentTimeMillis())
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteGarment(garmentId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(garmentId.isNotBlank())
            val photoUri = localGarmentDao.getPhotoUri(garmentId, uid)
            localGarmentDao.deleteGarment(garmentId, uid)
            withContext(Dispatchers.IO) {
                GarmentCutoutEngine.deleteCutoutFiles(photoUri)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Saved Outfits & Notifications ---

    override suspend fun saveOutfit(
        title: String,
        occasion: String,
        garmentIds: List<String>,
        harmonyScore: Int,
        harmonyType: String,
        weatherSummary: String,
        stylistNote: String
    ): Result<String> {
        var path = "users/unauthenticated/outfits"
        return try {
            val uid = requireUserId()
            val boundedIds = garmentIds.filter { it.isNotBlank() }.distinct().take(10)
            require(boundedIds.isNotEmpty()) { "Selezionare almeno un capo." }
            val outfitId = "loc_out_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val now = System.currentTimeMillis()
            val cleanTitle = title.trim().ifBlank { "Look Atelier" }.take(100)
            val cleanOccasion = occasion.trim().ifBlank { "Quotidiano Sartoriale" }.take(60)
            val cleanScore = harmonyScore.coerceIn(0, 100)
            val cleanType = harmonyType.trim().ifBlank { "Neutro Architettonico" }.take(50)
            val cleanWeather = weatherSummary.trim().take(120)
            val cleanNote = stylistNote.trim().take(500)

            // 1. Persist immediately in local Room SQLite (offline-first)
            localOutfitDao.upsertOutfit(
                LocalSavedOutfitEntity(
                    id = outfitId,
                    userId = uid,
                    title = cleanTitle,
                    occasion = cleanOccasion,
                    garmentIdsCsv = boundedIds.joinToString(","),
                    harmonyScore = cleanScore,
                    harmonyType = cleanType,
                    weatherSummary = cleanWeather,
                    stylistNote = cleanNote,
                    wornCount = 0,
                    createdAtMillis = now,
                    updatedAtMillis = now
                )
            )

            // 2. Best-effort Firestore mirror sync
            try {
                val docRef = userDoc(uid).collection("outfits").document(outfitId)
                path = docRef.path
                val payload = mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "occasion" to cleanOccasion,
                    "garmentIds" to boundedIds,
                    "harmonyScore" to cleanScore,
                    "harmonyType" to cleanType,
                    "weatherSummary" to cleanWeather,
                    "stylistNote" to cleanNote,
                    "wornCount" to 0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("VestiaRepository", "Outfit saved locally; remote sync deferred.", e)
                handleFirestoreError(e, OperationType.CREATE, path)
            }
            Result.success(outfitId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteOutfit(outfitId: String): Result<Unit> {
        var path = "users/unauthenticated/outfits/$outfitId"
        return try {
            val uid = requireUserId()
            require(outfitId.isNotBlank())
            localOutfitDao.deleteOutfit(outfitId, uid)
            try {
                val ref = userDoc(uid).collection("outfits").document(outfitId)
                path = ref.path
                ref.delete().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("VestiaRepository", "Outfit deleted locally; remote delete deferred.", e)
                handleFirestoreError(e, OperationType.DELETE, path)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun saveCalendarEntry(
        dateIso: String,
        title: String,
        garmentIds: List<String>,
        outfitId: String?,
        isPlanned: Boolean,
        weatherNote: String
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val cleanDate = dateIso.trim().take(16)
            require(cleanDate.isNotEmpty()) { "Data non valida." }
            localCalendarDao.upsertEntry(
                OutfitCalendarEntryEntity(
                    id = "${uid}_$cleanDate",
                    userId = uid,
                    dateIso = cleanDate,
                    title = title.trim().ifBlank { "Look Atelier" }.take(100),
                    outfitId = outfitId,
                    garmentIdsCsv = garmentIds.distinct().take(10).joinToString(","),
                    isPlanned = isPlanned,
                    weatherNote = weatherNote.trim().take(120),
                    createdAtMillis = System.currentTimeMillis()
                )
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteCalendarEntry(entryId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            localCalendarDao.deleteEntry(entryId, uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun exportLocalBackupZip(context: Context, destinationUri: Uri): Result<BackupSummary> {
        return try {
            val uid = requireUserId()
            WardrobeBackupManager.exportBackupZip(
                context = context,
                destinationUri = destinationUri,
                userId = uid,
                garmentDao = localGarmentDao,
                calendarDao = localCalendarDao,
                profileDao = localProfileDao,
                outfitDao = localOutfitDao
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun importLocalBackupZip(context: Context, sourceUri: Uri): Result<BackupSummary> {
        return try {
            val uid = requireUserId()
            WardrobeBackupManager.importBackupZip(
                context = context,
                sourceUri = sourceUri,
                userId = uid,
                garmentDao = localGarmentDao,
                calendarDao = localCalendarDao,
                profileDao = localProfileDao,
                outfitDao = localOutfitDao
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun logNotification(
        title: String,
        body: String,
        kind: NotificationKind
    ): Result<Unit> {
        var path = "users/unauthenticated/notifications"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("notifications").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().ifBlank { "Vestia Atelier" }.take(100),
                "body" to body.trim().ifBlank { "Aggiornamento guardaroba." }.take(300),
                "kind" to kind.name,
                "read" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        var path = "users/unauthenticated/notifications/$notificationId"
        return try {
            val uid = requireUserId()
            require(notificationId.isNotBlank())
            val ref = userDoc(uid).collection("notifications").document(notificationId)
            path = ref.path
            ref.update(
                mapOf(
                    "read" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Explicit opt-in starter capsule saved strictly locally in Room SQLite.
     */
    override suspend fun seedStarterCapsule(): Result<Unit> {
        return try {
            val uid = requireUserId()
            localGarmentDao.insertAll(buildStarterLocalEntities(uid))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteAllUserData(context: Context): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            path = "users/$uid"

            // 1. Delete all local garment cutout files + user body photo + Room SQLite rows
            val localGarments = localGarmentDao.getGarmentsForUserOnce(uid)
            withContext(Dispatchers.IO) {
                localGarments.forEach { entity ->
                    GarmentCutoutEngine.deleteCutoutFiles(entity.photoUri)
                }
                GarmentCutoutEngine.clearUserBodyPhoto(context)
            }
            localGarmentDao.deleteAllForUser(uid)
            localCalendarDao.deleteAllForUser(uid)
            localOutfitDao.deleteAllForUser(uid)
            localProfileDao.deleteProfileForUser(uid)

            // 2. Delete all Firestore subcollections owned by the user (outfits, notifications, legacy garments)
            val subcollections = listOf("outfits", "notifications", "garments")
            for (sub in subcollections) {
                val snap = userDoc(uid).collection(sub).get().await()
                if (!snap.isEmpty) {
                    val chunks = snap.documents.chunked(400)
                    for (chunk in chunks) {
                        val batch = db.batch()
                        chunk.forEach { doc -> batch.delete(doc.reference) }
                        batch.commit().await()
                    }
                }
            }

            // 3. Delete root user style profile document
            userDoc(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun normalizeHex(raw: String): String {
        val cleaned = raw.trim().removePrefix("#").uppercase()
        val isValid = cleaned.length == 6 && cleaned.all { it in '0'..'9' || it in 'A'..'F' }
        return if (isValid) "#$cleaned" else "#111111"
    }
}
