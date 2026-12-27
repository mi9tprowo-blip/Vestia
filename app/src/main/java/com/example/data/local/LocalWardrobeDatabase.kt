package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.model.Garment
import com.example.model.OutfitCalendarEntry
import com.example.model.SavedOutfit
import com.example.model.UserStyleProfile
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import java.util.Date

@Entity(
    tableName = "local_garments",
    indices = [
        Index(value = ["userId"]),
        Index(value = ["userId", "category"])
    ]
)
data class LocalGarmentEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val category: String,
    val subcategory: String,
    val fabric: String,
    val brand: String,
    val colorHex: String,
    val colorName: String,
    val season: String,
    val formality: Int,
    val thermalWeight: Int,
    val careGuide: String,
    val editorialNotes: String,
    val photoUri: String?,
    val styleTagsCsv: String,
    val archived: Boolean,
    val inLaundry: Boolean = false,
    val wearCount: Int,
    val lastWornAtMillis: Long?,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toGarment(): Garment = Garment(
        id = id,
        userId = userId,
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
        styleTags = styleTagsCsv
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() },
        archived = archived,
        inLaundry = inLaundry,
        wearCount = wearCount,
        lastWornAt = lastWornAtMillis?.let { Timestamp(Date(it)) },
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(updatedAtMillis))
    )

    companion object {
        fun fromGarment(garment: Garment): LocalGarmentEntity {
            val now = System.currentTimeMillis()
            return LocalGarmentEntity(
                id = garment.id,
                userId = garment.userId,
                name = garment.name,
                category = garment.category,
                subcategory = garment.subcategory,
                fabric = garment.fabric,
                brand = garment.brand,
                colorHex = garment.colorHex,
                colorName = garment.colorName,
                season = garment.season,
                formality = garment.formality,
                thermalWeight = garment.thermalWeight,
                careGuide = garment.careGuide,
                editorialNotes = garment.editorialNotes,
                photoUri = garment.photoUri,
                styleTagsCsv = garment.styleTags.joinToString(","),
                archived = garment.archived,
                inLaundry = garment.inLaundry,
                wearCount = garment.wearCount,
                lastWornAtMillis = garment.lastWornAt?.toDate()?.time,
                createdAtMillis = garment.createdAt?.toDate()?.time ?: now,
                updatedAtMillis = garment.updatedAt?.toDate()?.time ?: now
            )
        }
    }
}

@Entity(
    tableName = "outfit_calendar_entries",
    indices = [
        Index(value = ["userId", "dateIso"])
    ]
)
data class OutfitCalendarEntryEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val dateIso: String,
    val title: String,
    val outfitId: String?,
    val garmentIdsCsv: String,
    val isPlanned: Boolean,
    val weatherNote: String,
    val createdAtMillis: Long
) {
    fun toModel(): OutfitCalendarEntry = OutfitCalendarEntry(
        id = id,
        userId = userId,
        dateIso = dateIso,
        title = title,
        outfitId = outfitId,
        garmentIds = garmentIdsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
        isPlanned = isPlanned,
        weatherNote = weatherNote,
        createdAtMillis = createdAtMillis
    )

    companion object {
        fun fromModel(entry: OutfitCalendarEntry): OutfitCalendarEntryEntity =
            OutfitCalendarEntryEntity(
                id = entry.id,
                userId = entry.userId,
                dateIso = entry.dateIso,
                title = entry.title,
                outfitId = entry.outfitId,
                garmentIdsCsv = entry.garmentIds.joinToString(","),
                isPlanned = entry.isPlanned,
                weatherNote = entry.weatherNote,
                createdAtMillis = entry.createdAtMillis
            )
    }
}

@Dao
interface LocalGarmentDao {
    @Query("SELECT * FROM local_garments WHERE userId = :userId ORDER BY createdAtMillis DESC")
    fun observeGarmentsForUser(userId: String): Flow<List<LocalGarmentEntity>>

    @Query("SELECT * FROM local_garments WHERE userId = :userId ORDER BY createdAtMillis DESC")
    suspend fun getGarmentsForUserOnce(userId: String): List<LocalGarmentEntity>

    @Query("SELECT COUNT(*) FROM local_garments WHERE userId = :userId")
    suspend fun countForUser(userId: String): Int

    @Query("SELECT photoUri FROM local_garments WHERE id = :garmentId AND userId = :userId LIMIT 1")
    suspend fun getPhotoUri(garmentId: String, userId: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGarment(entity: LocalGarmentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<LocalGarmentEntity>)

    @Query(
        "UPDATE local_garments SET wearCount = wearCount + 1, lastWornAtMillis = :nowMillis, updatedAtMillis = :nowMillis " +
            "WHERE id = :garmentId AND userId = :userId"
    )
    suspend fun recordGarmentWorn(garmentId: String, userId: String, nowMillis: Long)

    @Query(
        "UPDATE local_garments SET wearCount = wearCount + 1, lastWornAtMillis = :nowMillis, updatedAtMillis = :nowMillis " +
            "WHERE id IN (:garmentIds) AND userId = :userId"
    )
    suspend fun recordGarmentsWorn(garmentIds: List<String>, userId: String, nowMillis: Long)

    @Query(
        "UPDATE local_garments SET photoUri = :photoUri, updatedAtMillis = :nowMillis " +
            "WHERE id = :garmentId AND userId = :userId"
    )
    suspend fun updateGarmentPhotoOnly(
        garmentId: String,
        userId: String,
        photoUri: String,
        nowMillis: Long
    )

    @Query(
        "UPDATE local_garments SET photoUri = :photoUri, styleTagsCsv = :styleTagsCsv, updatedAtMillis = :nowMillis " +
            "WHERE id = :garmentId AND userId = :userId"
    )
    suspend fun updateGarmentPhotoAndTags(
        garmentId: String,
        userId: String,
        photoUri: String,
        styleTagsCsv: String,
        nowMillis: Long
    )

    @Query(
        "UPDATE local_garments SET styleTagsCsv = :styleTagsCsv, updatedAtMillis = :nowMillis " +
            "WHERE id = :garmentId AND userId = :userId"
    )
    suspend fun updateGarmentStyleTags(
        garmentId: String,
        userId: String,
        styleTagsCsv: String,
        nowMillis: Long
    )

    @Query(
        "UPDATE local_garments SET name = :name, category = :category, subcategory = :subcategory, " +
            "fabric = :fabric, brand = :brand, colorHex = :colorHex, colorName = :colorName, " +
            "season = :season, formality = :formality, thermalWeight = :thermalWeight, " +
            "careGuide = :careGuide, editorialNotes = :editorialNotes, " +
            "photoUri = :photoUri, styleTagsCsv = :styleTagsCsv, updatedAtMillis = :nowMillis " +
            "WHERE id = :garmentId AND userId = :userId"
    )
    suspend fun updateGarmentMetadata(
        garmentId: String,
        userId: String,
        name: String,
        category: String,
        subcategory: String,
        fabric: String,
        brand: String,
        colorHex: String,
        colorName: String,
        season: String,
        formality: Int,
        thermalWeight: Int,
        careGuide: String,
        editorialNotes: String,
        photoUri: String?,
        styleTagsCsv: String,
        nowMillis: Long
    )

    @Query(
        "UPDATE local_garments SET archived = :archived, updatedAtMillis = :nowMillis " +
            "WHERE id = :garmentId AND userId = :userId"
    )
    suspend fun setGarmentArchived(
        garmentId: String,
        userId: String,
        archived: Boolean,
        nowMillis: Long
    )

    @Query(
        "UPDATE local_garments SET inLaundry = :inLaundry, updatedAtMillis = :nowMillis " +
            "WHERE id = :garmentId AND userId = :userId"
    )
    suspend fun setGarmentInLaundry(
        garmentId: String,
        userId: String,
        inLaundry: Boolean,
        nowMillis: Long
    )

    @Query("DELETE FROM local_garments WHERE id = :garmentId AND userId = :userId")
    suspend fun deleteGarment(garmentId: String, userId: String)

    @Query("DELETE FROM local_garments WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: String)
}

@Dao
interface LocalCalendarDao {
    @Query("SELECT * FROM outfit_calendar_entries WHERE userId = :userId ORDER BY dateIso DESC")
    fun observeEntriesForUser(userId: String): Flow<List<OutfitCalendarEntryEntity>>

    @Query("SELECT * FROM outfit_calendar_entries WHERE userId = :userId ORDER BY dateIso DESC")
    suspend fun getEntriesForUserOnce(userId: String): List<OutfitCalendarEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEntry(entry: OutfitCalendarEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<OutfitCalendarEntryEntity>)

    @Query("DELETE FROM outfit_calendar_entries WHERE id = :entryId AND userId = :userId")
    suspend fun deleteEntry(entryId: String, userId: String)

    @Query("DELETE FROM outfit_calendar_entries WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: String)
}

@Entity(tableName = "local_style_profiles")
data class LocalStyleProfileEntity(
    @PrimaryKey val userId: String,
    val displayName: String,
    val email: String?,
    val season: String,
    val silhouette: String,
    val mannequinModel: String,
    val city: String,
    val dailyReminderEnabled: Boolean,
    val dailyReminderHour: Int,
    val dailyReminderMinute: Int,
    val fiberRestAlertsEnabled: Boolean,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toModel(): UserStyleProfile = UserStyleProfile(
        id = userId,
        userId = userId,
        displayName = displayName,
        email = email,
        season = season,
        silhouette = silhouette,
        mannequinModel = mannequinModel,
        city = city,
        dailyReminderEnabled = dailyReminderEnabled,
        dailyReminderHour = dailyReminderHour,
        dailyReminderMinute = dailyReminderMinute,
        fiberRestAlertsEnabled = fiberRestAlertsEnabled,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(updatedAtMillis))
    )

    companion object {
        fun fromModel(profile: UserStyleProfile, fallbackUserId: String = profile.userId): LocalStyleProfileEntity {
            val now = System.currentTimeMillis()
            val uid = profile.userId.ifBlank { fallbackUserId }
            return LocalStyleProfileEntity(
                userId = uid,
                displayName = profile.displayName.trim().ifBlank { "Ospite Atelier" }.take(80),
                email = profile.email?.trim()?.take(120)?.takeIf { it.isNotBlank() },
                season = profile.season,
                silhouette = profile.silhouette,
                mannequinModel = profile.mannequinModel,
                city = profile.city.trim().ifBlank { "Milano" }.take(80),
                dailyReminderEnabled = profile.dailyReminderEnabled,
                dailyReminderHour = profile.dailyReminderHour.coerceIn(0, 23),
                dailyReminderMinute = profile.dailyReminderMinute.coerceIn(0, 59),
                fiberRestAlertsEnabled = profile.fiberRestAlertsEnabled,
                createdAtMillis = profile.createdAt?.toDate()?.time ?: now,
                updatedAtMillis = profile.updatedAt?.toDate()?.time ?: now
            )
        }
    }
}

@Entity(
    tableName = "local_saved_outfits",
    indices = [
        Index(value = ["userId"])
    ]
)
data class LocalSavedOutfitEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val occasion: String,
    val garmentIdsCsv: String,
    val harmonyScore: Int,
    val harmonyType: String,
    val weatherSummary: String,
    val stylistNote: String,
    val wornCount: Int,
    val createdAtMillis: Long,
    val updatedAtMillis: Long
) {
    fun toModel(): SavedOutfit = SavedOutfit(
        id = id,
        userId = userId,
        title = title,
        occasion = occasion,
        garmentIds = garmentIdsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() },
        harmonyScore = harmonyScore,
        harmonyType = harmonyType,
        weatherSummary = weatherSummary,
        stylistNote = stylistNote,
        wornCount = wornCount,
        createdAt = Timestamp(Date(createdAtMillis)),
        updatedAt = Timestamp(Date(updatedAtMillis))
    )

    companion object {
        fun fromModel(outfit: SavedOutfit, fallbackUserId: String = outfit.userId): LocalSavedOutfitEntity {
            val now = System.currentTimeMillis()
            val uid = outfit.userId.ifBlank { fallbackUserId }
            return LocalSavedOutfitEntity(
                id = outfit.id,
                userId = uid,
                title = outfit.title.trim().ifBlank { "Look Atelier" }.take(100),
                occasion = outfit.occasion.trim().ifBlank { "Quotidiano Sartoriale" }.take(60),
                garmentIdsCsv = outfit.garmentIds.filter { it.isNotBlank() }.distinct().take(10).joinToString(","),
                harmonyScore = outfit.harmonyScore.coerceIn(0, 100),
                harmonyType = outfit.harmonyType.trim().ifBlank { "Neutro Architettonico" }.take(50),
                weatherSummary = outfit.weatherSummary.trim().take(120),
                stylistNote = outfit.stylistNote.trim().take(500),
                wornCount = outfit.wornCount.coerceIn(0, 10_000),
                createdAtMillis = outfit.createdAt?.toDate()?.time ?: now,
                updatedAtMillis = outfit.updatedAt?.toDate()?.time ?: now
            )
        }
    }
}

@Dao
interface LocalProfileDao {
    @Query("SELECT * FROM local_style_profiles WHERE userId = :userId LIMIT 1")
    fun observeProfile(userId: String): Flow<LocalStyleProfileEntity?>

    @Query("SELECT * FROM local_style_profiles WHERE userId = :userId LIMIT 1")
    suspend fun getProfileOnce(userId: String): LocalStyleProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(entity: LocalStyleProfileEntity)

    @Query("DELETE FROM local_style_profiles WHERE userId = :userId")
    suspend fun deleteProfileForUser(userId: String)
}

@Dao
interface LocalOutfitDao {
    @Query("SELECT * FROM local_saved_outfits WHERE userId = :userId ORDER BY createdAtMillis DESC")
    fun observeOutfitsForUser(userId: String): Flow<List<LocalSavedOutfitEntity>>

    @Query("SELECT * FROM local_saved_outfits WHERE userId = :userId ORDER BY createdAtMillis DESC")
    suspend fun getOutfitsForUserOnce(userId: String): List<LocalSavedOutfitEntity>

    @Query("SELECT * FROM local_saved_outfits WHERE id = :outfitId AND userId = :userId LIMIT 1")
    suspend fun getOutfitById(outfitId: String, userId: String): LocalSavedOutfitEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOutfit(entity: LocalSavedOutfitEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<LocalSavedOutfitEntity>)

    @Query(
        "UPDATE local_saved_outfits SET wornCount = wornCount + 1, updatedAtMillis = :nowMillis " +
            "WHERE id = :outfitId AND userId = :userId"
    )
    suspend fun incrementWornCount(outfitId: String, userId: String, nowMillis: Long)

    @Query("DELETE FROM local_saved_outfits WHERE id = :outfitId AND userId = :userId")
    suspend fun deleteOutfit(outfitId: String, userId: String)

    @Query("DELETE FROM local_saved_outfits WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: String)
}

@Database(
    entities = [
        LocalGarmentEntity::class,
        OutfitCalendarEntryEntity::class,
        LocalStyleProfileEntity::class,
        LocalSavedOutfitEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class LocalWardrobeDatabase : RoomDatabase() {
    abstract fun localGarmentDao(): LocalGarmentDao
    abstract fun localCalendarDao(): LocalCalendarDao
    abstract fun localProfileDao(): LocalProfileDao
    abstract fun localOutfitDao(): LocalOutfitDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE local_garments ADD COLUMN inLaundry INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `outfit_calendar_entries` (" +
                        "`id` TEXT NOT NULL, " +
                        "`userId` TEXT NOT NULL, " +
                        "`dateIso` TEXT NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`outfitId` TEXT, " +
                        "`garmentIdsCsv` TEXT NOT NULL, " +
                        "`isPlanned` INTEGER NOT NULL, " +
                        "`weatherNote` TEXT NOT NULL, " +
                        "`createdAtMillis` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_outfit_calendar_entries_userId_dateIso` " +
                        "ON `outfit_calendar_entries` (`userId`, `dateIso`)"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `local_style_profiles` (" +
                        "`userId` TEXT NOT NULL, " +
                        "`displayName` TEXT NOT NULL, " +
                        "`email` TEXT, " +
                        "`season` TEXT NOT NULL, " +
                        "`silhouette` TEXT NOT NULL, " +
                        "`mannequinModel` TEXT NOT NULL, " +
                        "`city` TEXT NOT NULL, " +
                        "`dailyReminderEnabled` INTEGER NOT NULL, " +
                        "`dailyReminderHour` INTEGER NOT NULL, " +
                        "`dailyReminderMinute` INTEGER NOT NULL, " +
                        "`fiberRestAlertsEnabled` INTEGER NOT NULL, " +
                        "`createdAtMillis` INTEGER NOT NULL, " +
                        "`updatedAtMillis` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`userId`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `local_saved_outfits` (" +
                        "`id` TEXT NOT NULL, " +
                        "`userId` TEXT NOT NULL, " +
                        "`title` TEXT NOT NULL, " +
                        "`occasion` TEXT NOT NULL, " +
                        "`garmentIdsCsv` TEXT NOT NULL, " +
                        "`harmonyScore` INTEGER NOT NULL, " +
                        "`harmonyType` TEXT NOT NULL, " +
                        "`weatherSummary` TEXT NOT NULL, " +
                        "`stylistNote` TEXT NOT NULL, " +
                        "`wornCount` INTEGER NOT NULL, " +
                        "`createdAtMillis` INTEGER NOT NULL, " +
                        "`updatedAtMillis` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_local_saved_outfits_userId` " +
                        "ON `local_saved_outfits` (`userId`)"
                )
            }
        }

        @Volatile
        private var INSTANCE: LocalWardrobeDatabase? = null

        fun getInstance(context: Context): LocalWardrobeDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    LocalWardrobeDatabase::class.java,
                    "vestia_local_wardrobe.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
