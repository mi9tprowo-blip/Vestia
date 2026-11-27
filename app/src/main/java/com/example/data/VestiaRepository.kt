package com.example.data

import android.content.Context
import com.example.R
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class VestiaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : VestiaDataSource {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Accesso con Google richiesto per sincronizzare l'atelier.")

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

    override fun observeGarments(userId: String): Flow<List<Garment>> = flow {
        val path = "users/$userId/garments"
        emitAll(
            userDoc(userId).collection("garments")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Garment::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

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
        var path = "users/unauthenticated/garments"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(100)
            require(cleanName.isNotEmpty()) { "Inserire il nome del capo." }
            val cleanFabric = fabric.trim().ifBlank { "Cotone Egiziano" }.take(60)
            val cleanColorName = colorName.trim().ifBlank { "Nero Inchiostro" }.take(40)
            val normalizedHex = normalizeHex(colorHex)
            val normalizedTags = GarmentStyleTag.normalize(styleTags)

            val docRef = userDoc(uid).collection("garments").document()
            path = docRef.path

            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("name", cleanName)
                put("category", category.name)
                put("subcategory", subcategory.trim().take(60))
                put("fabric", cleanFabric)
                put("brand", brand.trim().take(60))
                put("colorHex", normalizedHex)
                put("colorName", cleanColorName)
                put("season", season.name)
                put("formality", formality.coerceIn(1, 10))
                put("thermalWeight", thermalWeight.coerceIn(1, 5))
                put("careGuide", careGuide.trim().take(300))
                put("editorialNotes", editorialNotes.trim().take(400))
                val safePhoto = photoUri?.trim()?.take(500)?.takeIf { it.isNotBlank() }
                if (safePhoto != null) put("photoUri", safePhoto)
                if (normalizedTags.isNotEmpty()) put("styleTags", normalizedTags)
                put("archived", false)
                put("wearCount", 0)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun recordGarmentWorn(garmentId: String): Result<Unit> {
        var path = "users/unauthenticated/garments/$garmentId"
        return try {
            val uid = requireUserId()
            require(garmentId.isNotBlank()) { "ID capo non valido." }
            val ref = userDoc(uid).collection("garments").document(garmentId)
            path = ref.path
            ref.update(
                mapOf(
                    "wearCount" to FieldValue.increment(1),
                    "lastWornAt" to FieldValue.serverTimestamp(),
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

    override suspend fun recordOutfitWorn(garmentIds: List<String>, outfitId: String?): Result<Unit> {
        var path = "users/unauthenticated/garments"
        return try {
            val uid = requireUserId()
            val validIds = garmentIds.filter { it.isNotBlank() }.distinct()
            require(validIds.isNotEmpty()) { "Nessun capo selezionato." }
            path = "users/$uid/garments"
            val batch = db.batch()
            validIds.forEach { gid ->
                val ref = userDoc(uid).collection("garments").document(gid)
                batch.update(
                    ref,
                    mapOf(
                        "wearCount" to FieldValue.increment(1),
                        "lastWornAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            if (!outfitId.isNullOrBlank()) {
                val outfitRef = userDoc(uid).collection("outfits").document(outfitId)
                batch.update(
                    outfitRef,
                    mapOf(
                        "wornCount" to FieldValue.increment(1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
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
        var path = "users/unauthenticated/garments/$garmentId"
        return try {
            val uid = requireUserId()
            require(garmentId.isNotBlank())
            val safePhoto = photoUri.trim().take(500)
            require(safePhoto.isNotBlank()) { "URI foto non valido." }
            val ref = userDoc(uid).collection("garments").document(garmentId)
            path = ref.path
            val updates = buildMap<String, Any> {
                put("photoUri", safePhoto)
                if (styleTags != null) {
                    put("styleTags", GarmentStyleTag.normalize(styleTags))
                }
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

    override suspend fun updateGarmentStyleTags(
        garmentId: String,
        styleTags: List<String>
    ): Result<Unit> {
        var path = "users/unauthenticated/garments/$garmentId"
        return try {
            val uid = requireUserId()
            require(garmentId.isNotBlank())
            val ref = userDoc(uid).collection("garments").document(garmentId)
            path = ref.path
            ref.update(
                mapOf(
                    "styleTags" to GarmentStyleTag.normalize(styleTags),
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

    override suspend fun setGarmentArchived(garmentId: String, archived: Boolean): Result<Unit> {
        var path = "users/unauthenticated/garments/$garmentId"
        return try {
            val uid = requireUserId()
            require(garmentId.isNotBlank())
            val ref = userDoc(uid).collection("garments").document(garmentId)
            path = ref.path
            ref.update(
                mapOf(
                    "archived" to archived,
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

    override suspend fun deleteGarment(garmentId: String): Result<Unit> {
        var path = "users/unauthenticated/garments/$garmentId"
        return try {
            val uid = requireUserId()
            require(garmentId.isNotBlank())
            val ref = userDoc(uid).collection("garments").document(garmentId)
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
     * Explicit opt-in starter capsule for users who want to explore Vestia immediately.
     */
    override suspend fun seedStarterCapsule(): Result<Unit> {
        var path = "users/unauthenticated/garments"
        return try {
            val uid = requireUserId()
            path = "users/$uid/garments"
            val batch = db.batch()
            val starterItems = listOf(
                mapOf(
                    "name" to "Cappotto Doppiopetto in Cashmere",
                    "category" to GarmentCategory.OUTERWEAR.name,
                    "subcategory" to "Cappotto",
                    "fabric" to "Cashmere",
                    "brand" to "Atelier Milano",
                    "colorHex" to "#1C2430",
                    "colorName" to "Blu Notte",
                    "season" to GarmentSeason.AUTUMN_WINTER.name,
                    "formality" to 8,
                    "thermalWeight" to 5,
                    "careGuide" to "Riposo 48h su gruccia sagomata in cedro; spazzolare delicatamente.",
                    "editorialNotes" to "Spalla costruita morbida, ideale sopra maglieria fine o camicia."
                ),
                mapOf(
                    "name" to "Blazer Sfoderato in Lana Vergine",
                    "category" to GarmentCategory.OUTERWEAR.name,
                    "subcategory" to "Blazer",
                    "fabric" to "Lana Vergine Super 120s",
                    "brand" to "Sartoria Biella",
                    "colorHex" to "#4D463F",
                    "colorName" to "Tortora Scuro",
                    "season" to GarmentSeason.ALL_SEASON.name,
                    "formality" to 8,
                    "thermalWeight" to 3,
                    "careGuide" to "Riposo 48h e vapore verticale leggero.",
                    "editorialNotes" to "Revers classico, versatile dal business al serale discreto."
                ),
                mapOf(
                    "name" to "Camicia in Popeline Doppio Ritorto",
                    "category" to GarmentCategory.TOP.name,
                    "subcategory" to "Camicia",
                    "fabric" to "Popeline Doppio Ritorto",
                    "brand" to "Camiceria Como",
                    "colorHex" to "#F5F2EB",
                    "colorName" to "Avorio Ottico",
                    "season" to GarmentSeason.ALL_SEASON.name,
                    "formality" to 7,
                    "thermalWeight" to 2,
                    "careGuide" to "Lavaggio delicato a 30 gradi, stiratura a vapore su tessuto umido.",
                    "editorialNotes" to "Collo italiano morbido con bottoni in madreperla."
                ),
                mapOf(
                    "name" to "Dolcevita in Seta e Merino",
                    "category" to GarmentCategory.TOP.name,
                    "subcategory" to "Maglieria Fine",
                    "fabric" to "Seta e Lana Merino",
                    "brand" to "Maglificio Umbro",
                    "colorHex" to "#B8976C",
                    "colorName" to "Cammello Champagne",
                    "season" to GarmentSeason.AUTUMN_WINTER.name,
                    "formality" to 6,
                    "thermalWeight" to 4,
                    "careGuide" to "Riposo 24h piegato in piano; non appendere.",
                    "editorialNotes" to "Finezza rasata, perfetto sotto capospalla scuri."
                ),
                mapOf(
                    "name" to "Pantalone con Pince in Lana Fredda",
                    "category" to GarmentCategory.BOTTOM.name,
                    "subcategory" to "Pantalone Sartoriale",
                    "fabric" to "Lana Vergine",
                    "brand" to "Atelier Napoli",
                    "colorHex" to "#2A2B2E",
                    "colorName" to "Antracite",
                    "season" to GarmentSeason.ALL_SEASON.name,
                    "formality" to 8,
                    "thermalWeight" to 3,
                    "careGuide" to "Riposo 48h appeso per la piega con pinze foderate.",
                    "editorialNotes" to "Vita regolare con caduta dritta e risvolto 4cm."
                ),
                mapOf(
                    "name" to "Mocassino in Vitello Scamosciato",
                    "category" to GarmentCategory.SHOES.name,
                    "subcategory" to "Mocassino",
                    "fabric" to "Pelle Vitello Scamosciato",
                    "brand" to "Calzoleria Marche",
                    "colorHex" to "#4B3629",
                    "colorName" to "Testa di Moro",
                    "season" to GarmentSeason.ALL_SEASON.name,
                    "formality" to 7,
                    "thermalWeight" to 2,
                    "careGuide" to "Tendiscarpe in legno di cedro dopo ogni utilizzo; spazzola in para.",
                    "editorialNotes" to "Suola in cuoio cucita Blake, linea affusolata."
                )
            )
            starterItems.forEach { base ->
                val ref = userDoc(uid).collection("garments").document()
                val fullPayload = base.toMutableMap<String, Any>().apply {
                    put("userId", uid)
                    put("archived", false)
                    put("wearCount", 0)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                batch.set(ref, fullPayload)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private fun normalizeHex(raw: String): String {
        val cleaned = raw.trim().removePrefix("#").uppercase()
        val isValid = cleaned.length == 6 && cleaned.all { it in '0'..'9' || it in 'A'..'F' }
        return if (isValid) "#$cleaned" else "#111111"
    }
}
