package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ArmocromiaSeason(
    val labelIt: String,
    val subtitleIt: String,
    val paletteHexes: List<String>
) {
    WINTER(
        "Inverno",
        "Contrasto alto, sottotono freddo",
        listOf("#111111", "#1B263B", "#7A1C2B", "#D8DEE9", "#2E4057")
    ),
    AUTUMN(
        "Autunno",
        "Toni caldi, profondi e terrosi",
        listOf("#4A3728", "#8A6B3D", "#556B2F", "#C17C54", "#F2E9DC")
    ),
    SPRING(
        "Primavera",
        "Luminosita calda e brillante",
        listOf("#C9A26B", "#3B5998", "#E6D5B8", "#B35D43", "#4F775A")
    ),
    SUMMER(
        "Estate",
        "Sottotono freddo e polveroso",
        listOf("#5C6B73", "#8E9AAF", "#CBC0D3", "#3D5A80", "#EDEAE2")
    ),
    UNIVERSAL(
        "Universale",
        "Base architettonica neutra",
        listOf("#111111", "#2C353D", "#8A6B3D", "#C8BEB0", "#F7F6F3")
    );

    companion object {
        fun fromRaw(raw: String?): ArmocromiaSeason =
            entries.firstOrNull { it.name == raw } ?: UNIVERSAL
    }
}

enum class BodySilhouette(val labelIt: String) {
    TAILORED("Sartoriale"),
    RELAXED("Rilassata"),
    ARCHITECTURAL("Architettonica");

    companion object {
        fun fromRaw(raw: String?): BodySilhouette =
            entries.firstOrNull { it.name == raw } ?: TAILORED
    }
}

enum class MannequinModel(val labelIt: String) {
    FEMME("Femme"),
    HOMME("Homme");

    companion object {
        fun fromRaw(raw: String?): MannequinModel =
            entries.firstOrNull { it.name == raw } ?: FEMME
    }
}

enum class GarmentCategory(val labelIt: String) {
    TOP("Top"),
    BOTTOM("Bottom"),
    OUTERWEAR("Capospalla"),
    SHOES("Calzature"),
    ACCESSORIES("Accessori");

    companion object {
        fun fromRaw(raw: String?): GarmentCategory =
            entries.firstOrNull { it.name == raw } ?: TOP
    }
}

enum class GarmentSeason(val labelIt: String) {
    ALL_SEASON("Quattro Stagioni"),
    SPRING_SUMMER("Primavera / Estate"),
    AUTUMN_WINTER("Autunno / Inverno");

    companion object {
        fun fromRaw(raw: String?): GarmentSeason =
            entries.firstOrNull { it.name == raw } ?: ALL_SEASON
    }
}

enum class GarmentStyleTag(val labelIt: String) {
    FORMAL("Formale"),
    CASUAL("Casual"),
    BUSINESS("Business"),
    EVENING("Sera"),
    SMART_CASUAL("Smart Casual"),
    WINTER("Inverno"),
    SUMMER("Estate"),
    SPRING_AUTUMN("Mezza Stagione"),
    OUTDOOR("Esterni"),
    MINIMAL("Essenziale");

    companion object {
        fun fromRaw(raw: String?): GarmentStyleTag? {
            val key = raw?.trim()?.uppercase()?.replace('-', '_')?.replace(' ', '_') ?: return null
            return entries.firstOrNull { it.name == key } ?: when (key) {
                "FORMALE", "ELEGANT", "ELEGANTE", "SARTORIALE", "TAILORED" -> FORMAL
                "QUOTIDIANO", "RELAXED", "LEISURE" -> CASUAL
                "UFFICIO", "OFFICE", "WORKWEAR" -> BUSINESS
                "SERA", "GALA", "COCKTAIL", "CERIMONIA" -> EVENING
                "SMART", "CHIC" -> SMART_CASUAL
                "INVERNO", "INVERNALE", "AUTUMN_WINTER", "COLD" -> WINTER
                "ESTATE", "ESTIVO", "SPRING_SUMMER", "WARM" -> SUMMER
                "MEZZA_STAGIONE", "PRIMAVERA", "AUTUNNO", "SPRING", "AUTUMN", "TRANSITIONAL" -> SPRING_AUTUMN
                "ESTERNI", "OUTERWEAR", "RAIN", "TRAVEL" -> OUTDOOR
                "ESSENZIALE", "CAPSULE", "BASIC", "CLASSIC" -> MINIMAL
                else -> null
            }
        }

        fun normalize(rawTags: List<String>): List<String> =
            rawTags.mapNotNull { fromRaw(it)?.name }.distinct().take(8)

        fun displayLabel(rawTag: String): String =
            fromRaw(rawTag)?.labelIt ?: rawTag.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }

        fun deriveBaselineTags(
            formality: Int,
            season: GarmentSeason,
            thermalWeight: Int
        ): List<String> = buildList {
            when {
                formality >= 8 -> {
                    add(FORMAL.name)
                    add(BUSINESS.name)
                }
                formality in 5..7 -> add(SMART_CASUAL.name)
                else -> add(CASUAL.name)
            }
            when (season) {
                GarmentSeason.AUTUMN_WINTER -> add(WINTER.name)
                GarmentSeason.SPRING_SUMMER -> add(SUMMER.name)
                GarmentSeason.ALL_SEASON -> {
                    if (thermalWeight >= 4) add(WINTER.name)
                    else if (thermalWeight <= 2) add(SUMMER.name)
                    else add(SPRING_AUTUMN.name)
                }
            }
        }.distinct().take(8)
    }
}

enum class NotificationKind(val labelIt: String) {
    DAILY_LOOK("Look del Giorno"),
    FIBER_REST("Atelier Care"),
    ATELIER_NOTE("Atelier");

    companion object {
        fun fromRaw(raw: String?): NotificationKind =
            entries.firstOrNull { it.name == raw } ?: ATELIER_NOTE
    }
}

@Keep
@IgnoreExtraProperties
data class UserStyleProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Ospite Atelier",
    val email: String? = null,
    val season: String = ArmocromiaSeason.UNIVERSAL.name,
    val silhouette: String = BodySilhouette.TAILORED.name,
    val mannequinModel: String = MannequinModel.FEMME.name,
    val city: String = "Milano",
    val dailyReminderEnabled: Boolean = true,
    val dailyReminderHour: Int = 8,
    val dailyReminderMinute: Int = 0,
    val fiberRestAlertsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Garment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = GarmentCategory.TOP.name,
    val subcategory: String = "",
    val fabric: String = "Cotone Egiziano",
    val brand: String = "",
    val colorHex: String = "#111111",
    val colorName: String = "Nero Inchiostro",
    val season: String = GarmentSeason.ALL_SEASON.name,
    val formality: Int = 6,
    val thermalWeight: Int = 3,
    val careGuide: String = "",
    val editorialNotes: String = "",
    val photoUri: String? = null,
    val styleTags: List<String> = emptyList(),
    val archived: Boolean = false,
    val inLaundry: Boolean = false,
    val wearCount: Int = 0,
    val lastWornAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedOutfit(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val occasion: String = "Quotidiano Sartoriale",
    val garmentIds: List<String> = emptyList(),
    val harmonyScore: Int = 88,
    val harmonyType: String = "Neutro Architettonico",
    val weatherSummary: String = "",
    val stylistNote: String = "",
    val wornCount: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AtelierNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val kind: String = NotificationKind.ATELIER_NOTE.name,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class WeatherSnapshot(
    val city: String,
    val temperatureC: Double,
    val conditionDescription: String,
    val isCold: Boolean,
    val isHot: Boolean,
    val isRainy: Boolean,
    val thermalAdvice: String,
    val isFallback: Boolean = false
)

data class DailyLookRecommendation(
    val title: String,
    val garments: List<Garment>,
    val harmonyScore: Int,
    val harmonyType: String,
    val formalityAverage: Int,
    val thermalAdvice: String,
    val editorialRationale: String
)

enum class GarmentCaptureMode(
    val labelIt: String,
    val hintIt: String
) {
    SINGLE("Singolo", "Capo intero su gruccia o piano"),
    WORN("Indossato", "Foto indossata: rileva più capi"),
    CLOSEUP("Dettaglio", "Tessuto o inquadratura parziale");

    companion object {
        fun fromRaw(raw: String?): GarmentCaptureMode =
            entries.firstOrNull { it.name == raw?.trim()?.uppercase() } ?: SINGLE
    }
}

enum class GarmentVisibility(val labelIt: String) {
    FULL("Intero"),
    PARTIAL("Parziale"),
    CLOSEUP_FABRIC("Dettaglio tessuto"),
    WORN_ON_PERSON("Indossato");

    fun prefersCroppedCard(): Boolean = this != FULL

    companion object {
        fun fromRaw(raw: String?): GarmentVisibility {
            val key = raw?.trim()?.uppercase()?.replace('-', '_')?.replace(' ', '_') ?: return FULL
            return entries.firstOrNull { it.name == key } ?: when (key) {
                "HALF", "CROPPED", "CUT", "PARZIALE", "META", "A_META" -> PARTIAL
                "CLOSEUP", "FABRIC", "DETAIL", "MACRO", "DETTAGLIO", "TESSUTO" -> CLOSEUP_FABRIC
                "WORN", "ON_PERSON", "SELFIE", "INDOSSATO" -> WORN_ON_PERSON
                else -> FULL
            }
        }
    }
}

data class CropPixelBounds(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int
)

/**
 * Normalized bounding box inside an image with coordinates in [0f, 1f].
 */
data class NormalizedCropBox(
    val ymin: Float,
    val xmin: Float,
    val ymax: Float,
    val xmax: Float
) {
    fun normalizedOrNull(minSideFraction: Float = 0.08f): NormalizedCropBox? {
        if (!ymin.isFinite() || !xmin.isFinite() || !ymax.isFinite() || !xmax.isFinite()) return null
        val y1 = minOf(ymin, ymax).coerceIn(0f, 1f)
        val y2 = maxOf(ymin, ymax).coerceIn(0f, 1f)
        val x1 = minOf(xmin, xmax).coerceIn(0f, 1f)
        val x2 = maxOf(xmin, xmax).coerceIn(0f, 1f)
        if ((y2 - y1) < minSideFraction || (x2 - x1) < minSideFraction) return null
        return NormalizedCropBox(ymin = y1, xmin = x1, ymax = y2, xmax = x2)
    }

    fun isNearlyFullFrame(tolerance: Float = 0.04f): Boolean =
        ymin <= tolerance && xmin <= tolerance && ymax >= (1f - tolerance) && xmax >= (1f - tolerance)

    fun toPixelBounds(
        imageWidth: Int,
        imageHeight: Int,
        paddingFraction: Float = 0.04f
    ): CropPixelBounds? {
        if (imageWidth <= 0 || imageHeight <= 0) return null
        val clean = normalizedOrNull() ?: return null
        val padY = (clean.ymax - clean.ymin) * paddingFraction
        val padX = (clean.xmax - clean.xmin) * paddingFraction
        val left = ((clean.xmin - padX).coerceIn(0f, 1f) * imageWidth).toInt().coerceIn(0, imageWidth - 1)
        val top = ((clean.ymin - padY).coerceIn(0f, 1f) * imageHeight).toInt().coerceIn(0, imageHeight - 1)
        val right = ((clean.xmax + padX).coerceIn(0f, 1f) * imageWidth).toInt().coerceIn(left + 1, imageWidth)
        val bottom = ((clean.ymax + padY).coerceIn(0f, 1f) * imageHeight).toInt().coerceIn(top + 1, imageHeight)
        val w = right - left
        val h = bottom - top
        if (w < 24 || h < 24) return null
        return CropPixelBounds(left = left, top = top, width = w, height = h)
    }
}

data class GarmentVisionDraft(
    val name: String,
    val category: GarmentCategory,
    val subcategory: String,
    val fabric: String,
    val colorHex: String,
    val colorName: String,
    val season: GarmentSeason,
    val formality: Int,
    val thermalWeight: Int,
    val careGuide: String,
    val editorialNotes: String,
    val styleTags: List<String> = emptyList(),
    val visibility: GarmentVisibility = GarmentVisibility.FULL,
    val confidence: Int = 85,
    val cropBox: NormalizedCropBox? = null,
    val uncertainFields: List<String> = emptyList(),
    val visibilityNote: String = ""
)

data class GarmentVisionAnalysisResult(
    val items: List<GarmentVisionDraft>,
    val captureMode: GarmentCaptureMode = GarmentCaptureMode.SINGLE,
    val sceneNote: String = ""
) {
    val primaryItem: GarmentVisionDraft?
        get() = items.firstOrNull()
}

enum class ShoppingVerdictLevel(val labelIt: String) {
    CONSIGLIATO("CONSIGLIATO"),
    DA_VALUTARE("DA VALUTARE"),
    NON_NECESSARIO("NON NECESSARIO");

    companion object {
        fun fromRaw(raw: String?): ShoppingVerdictLevel =
            entries.firstOrNull { it.name == raw?.uppercase()?.replace(" ", "_") } ?: DA_VALUTARE
    }
}

data class ShoppingVerdict(
    val level: ShoppingVerdictLevel,
    val title: String,
    val harmonyScore: Int,
    val summary: String,
    val pairings: List<String>
)

data class StylistMessage(
    val id: String,
    val fromUser: Boolean,
    val text: String,
    val verdict: ShoppingVerdict? = null,
    val isStreaming: Boolean = false
)

data class OutfitCalendarEntry(
    val id: String,
    val userId: String,
    val dateIso: String,
    val title: String,
    val outfitId: String? = null,
    val garmentIds: List<String> = emptyList(),
    val isPlanned: Boolean = false,
    val weatherNote: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class BatchImportProgress(
    val currentIndex: Int,
    val totalCount: Int,
    val currentLabel: String
)

data class ColorBucketStat(
    val colorName: String,
    val colorHex: String,
    val count: Int,
    val fraction: Float
)

data class WardrobeInsights(
    val totalActive: Int,
    val inLaundryCount: Int,
    val restingCount: Int,
    val photoCoveragePercent: Int,
    val rotationPercent: Int,
    val mostWorn: List<Garment>,
    val forgottenGarments: List<Garment>,
    val colorPalette: List<ColorBucketStat>,
    val categoryCounts: Map<GarmentCategory, Int>
)

data class PackingCapsuleResult(
    val destination: String,
    val days: Int,
    val weather: WeatherSnapshot,
    val garments: List<Garment>,
    val estimatedOutfitsCount: Int,
    val harmonyScore: Int,
    val harmonyType: String,
    val advice: String
)

