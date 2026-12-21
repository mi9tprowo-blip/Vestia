package com.example.data

import android.content.Context
import android.net.Uri
import com.example.R
import com.example.data.local.LocalCalendarDao
import com.example.data.local.LocalGarmentDao
import com.example.data.local.LocalGarmentEntity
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
 * Hybrid repository for Google-authenticated users:
 * - Garments & photos are stored 100% LOCALLY on-device in Room SQLite (+ app-private cutouts/),
 *   keeping 100+ garments instantaneous, private, and free of cloud storage limits.
 * - Account identity (Google Sign-In), style profile preferences, saved outfit combinations,
 *   and Atelier notification history sync cleanly via Firestore.
 */
class VestiaRepository(
    private val db: FirebaseFirestore,
    private val localGarmentDao: LocalGarmentDao,
    private val localCalendarDao: LocalCalendarDao,
    private val auth: FirebaseAuth = Firebase.auth
) : VestiaDataSource {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        localGarmentDao = LocalWardrobeDatabase.getInstance(context).localGarmentDao(),
        localCalendarDao = LocalWardrobeDatabase.getInstance(context).localCalendarDao()
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Accesso con Google richiesto per aprire l'atelier.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    override fun observeProfile(userId: String): Flow<UserStyleProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            userDoc(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserStyleProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    /**
     * Garments are observed strictly from local on-device Room SQLite storage.
     */
    override fun observeGarments(userId: String): Flow<List<Garment>> =
        localGarmentDao.observeGarmentsForUser(userId)
            .map { entities -> entities.map { it.toGarment() } }

    override fun observeOutfits(userId: String): Flow<List<SavedOutfit>> = flow {
        val path = "users/$userId/outfits"
        emitAll(
            userDoc(userId).collection("outfits")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SavedOutfit::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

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
            val snapshot = ref.get().await()
            if (!snapshot.exists()) {
                val safeName = displayName.trim().ifBlank { "Ospite Atelier" }.take(80)
                val safeEmail = email?.trim()?.take(120)?.takeIf { it.isNotBlank() }
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", safeName)
                    if (safeEmail != null) put("email", safeEmail)
                    put("season", ArmocromiaSeason.UNIVERSAL.name)
                    put("silhouette", BodySilhouette.TAILORED.name)
                    put("mannequinModel", MannequinModel.FEMME.name)
                    put("city", "Milano")
                    put("dailyReminderEnabled", true)
                    put("dailyReminderHour", 8)
                    put("dailyReminderMinute", 0)
                    put("fiberRestAlertsEnabled", true)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                ref.set(payload).await()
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
            ref.update(updates).await()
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
            localGarmentDao.recordGarmentsWorn(validIds, uid, System.currentTimeMillis())

            // Best-effort Firestore increment for saved outfits (offline-safe: local tracking still succeeds)
            if (!outfitId.isNullOrBlank()) {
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
            val docRef = userDoc(uid).collection("outfits").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().ifBlank { "Look Atelier" }.take(100),
                "occasion" to occasion.trim().ifBlank { "Quotidiano Sartoriale" }.take(60),
                "garmentIds" to boundedIds,
                "harmonyScore" to harmonyScore.coerceIn(0, 100),
                "harmonyType" to harmonyType.trim().ifBlank { "Neutro Architettonico" }.take(50),
                "weatherSummary" to weatherSummary.trim().take(120),
                "stylistNote" to stylistNote.trim().take(500),
                "wornCount" to 0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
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
            val ref = userDoc(uid).collection("outfits").document(outfitId)
            path = ref.path
            ref.delete().await()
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
            WardrobeBackupManager.exportBackupZip(context, destinationUri, uid, localGarmentDao, localCalendarDao)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun importLocalBackupZip(context: Context, sourceUri: Uri): Result<BackupSummary> {
        return try {
            val uid = requireUserId()
            WardrobeBackupManager.importBackupZip(context, sourceUri, uid, localGarmentDao, localCalendarDao)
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
