package com.example.data

import android.graphics.Bitmap
import android.util.Log
import com.example.domain.AtelierCareEngine
import com.example.model.ArmocromiaSeason
import com.example.model.BodySilhouette
import com.example.model.Garment
import com.example.model.GarmentCategory
import com.example.model.GarmentSeason
import com.example.model.GarmentStyleTag
import com.example.model.GarmentVisionDraft
import com.example.model.ShoppingVerdict
import com.example.model.ShoppingVerdictLevel
import com.example.model.StylistMessage
import com.example.model.UserStyleProfile
import com.example.model.WeatherSnapshot
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val STYLIST_TAG = "VestiaGeminiStylist"
private const val MODEL_NAME = "gemini-3.8-flash"

class GeminiStylistRepository {

    private val stylistModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            systemInstruction = content {
                text(
                    """
                    Sei il Personal Stylist dell'atelier digitale privato VESTIA (estetica Quiet Luxury italiana).
                    REGOLE INDEROGABILI:
                    1. Rispondi sempre in italiano elegante, sobrio, sartoriale e conciso.
                    2. ZERO emoji o simboli decorativi.
                    3. ZERO markdown: non usare mai asterischi (*, **, ***), cancelletti (###) o backtick. Per gli elenchi usa solo righe che iniziano con "- ".
                    4. ZERO metriche consumistiche: non citare mai prezzi, sconti, euro, budget o cost-per-wear. Valorizza fibre nobili, tagli, proporzioni e armonia cromatica CIELAB.
                    5. Basi sempre i consigli sui capi realmente disponibili nel guardaroba dell'utente (escludendo i capi in riposo fibre o archiviati), sulla stagione armocromatica e sul meteo attuale.
                    """.trimIndent()
                )
            }
        )
    }

    private val garmentCatalogSchema = Schema.obj(
        properties = mapOf(
            "name" to Schema.string(description = "Nome editoriale elegante del capo in italiano"),
            "category" to Schema.enumeration(
                values = listOf("TOP", "BOTTOM", "OUTERWEAR", "SHOES", "ACCESSORIES"),
                description = "Categoria principale del capo"
            ),
            "subcategory" to Schema.string(description = "Sottocategoria sartoriale es. Blazer, Camicia, Cappotto"),
            "fabric" to Schema.string(description = "Fibra principale stimata es. Cashmere, Lana Vergine, Seta, Lino, Popeline, Pelle"),
            "colorHex" to Schema.string(description = "Codice esadecimale del colore dominante nel formato #RRGGBB"),
            "colorName" to Schema.string(description = "Nome editoriale del colore in italiano es. Blu Notte, Avorio, Tortora"),
            "season" to Schema.enumeration(
                values = listOf("ALL_SEASON", "SPRING_SUMMER", "AUTUMN_WINTER"),
                description = "Stagionalita prevalente"
            ),
            "formality" to Schema.integer(description = "Indice di formalita da 1 a 10"),
            "thermalWeight" to Schema.integer(description = "Peso termico da 1 (leggero) a 5 (molto caldo)"),
            "careGuide" to Schema.string(description = "Consiglio breve di cura sartoriale senza asterischi"),
            "editorialNotes" to Schema.string(description = "Nota editoriale su taglio e abbinamenti senza prezzi ne emoji"),
            "styleTags" to Schema.array(
                items = Schema.enumeration(
                    values = GarmentStyleTag.entries.map { it.name },
                    description = "Tag di categoria stile/stagione (FORMAL, CASUAL, BUSINESS, EVENING, SMART_CASUAL, WINTER, SUMMER, SPRING_AUTUMN, OUTDOOR, MINIMAL)"
                ),
                description = "Da 2 a 5 tag automatici di stile e stagione per il capo fotografato"
            )
        )
    )

    private val garmentVisionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = garmentCatalogSchema
            }
        )
    }

    private val garmentTagsOnlySchema = Schema.obj(
        properties = mapOf(
            "styleTags" to Schema.array(
                items = Schema.enumeration(
                    values = GarmentStyleTag.entries.map { it.name },
                    description = "Tag di categoria stile/stagione"
                ),
                description = "Da 2 a 5 tag automatici di stile, occasione e stagione (es. FORMAL, CASUAL, WINTER, SUMMER)"
            )
        )
    )

    private val garmentTaggingModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = garmentTagsOnlySchema
            }
        )
    }

    private val shoppingVerdictSchema = Schema.obj(
        properties = mapOf(
            "level" to Schema.enumeration(
                values = listOf("CONSIGLIATO", "DA_VALUTARE", "NON_NECESSARIO"),
                description = "Verdetto sartoriale sull'acquisto in negozio"
            ),
            "title" to Schema.string(description = "Titolo editoriale breve del verdetto in italiano"),
            "harmonyScore" to Schema.integer(description = "Punteggio di armonia cromatica e stilistica con il guardaroba da 0 a 100"),
            "summary" to Schema.string(description = "Analisi concisa di fibra, taglio e coerenza armocromatica senza prezzi, emoji o asterischi"),
            "pairings" to Schema.array(
                items = Schema.string(),
                description = "Fino a 3 abbinamenti concreti con i capi gia presenti nell'armadio dell'utente"
            )
        )
    )

    private val shoppingVerdictModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = shoppingVerdictSchema
            }
        )
    }

    fun streamStylistReply(
        userPrompt: String,
        history: List<StylistMessage>,
        profile: UserStyleProfile?,
        garments: List<Garment>,
        weather: WeatherSnapshot?
    ): Flow<String> = flow {
        val availableGarments = AtelierCareEngine.filterAvailableForStylist(garments).take(25)
        val restingCount = garments.count { !it.archived && !it.inLaundry && AtelierCareEngine.isResting(it) }
        val season = ArmocromiaSeason.fromRaw(profile?.season)
        val silhouette = BodySilhouette.fromRaw(profile?.silhouette)

        val wardrobeContext = if (availableGarments.isEmpty()) {
            "Guardaroba ancora vuoto."
        } else {
            availableGarments.joinToString("\n") { g ->
                val tagsPart = if (g.styleTags.isNotEmpty()) {
                    ", tag: ${g.styleTags.joinToString("/") { GarmentStyleTag.displayLabel(it) }}"
                } else ""
                "- ${g.name} [${GarmentCategory.fromRaw(g.category).labelIt}, ${g.fabric}, ${g.colorName} (${g.colorHex}), formalità ${g.formality}/10, peso termico ${g.thermalWeight}/5$tagsPart]"
            }
        }

        val weatherContext = weather?.let {
            "${it.city}: ${kotlin.math.round(it.temperatureC).toInt()}°C, ${it.conditionDescription}. ${it.thermalAdvice}"
        } ?: "Meteo non disponibile."

        val contextBlock = """
            CONTESTO ATELIER:
            Armocromia: ${season.labelIt} (${season.subtitleIt})
            Silhouette preferita: ${silhouette.labelIt}
            Meteo: $weatherContext
            Capi attualmente in riposo fibre (non proporre): $restingCount
            Capi disponibili nell'armadio:
            $wardrobeContext

            RICHIESTA CLIENTE:
            $userPrompt
        """.trimIndent()

        // Build clean alternating multi-turn history (up to last 6 messages)
        val recent = history
            .filter { it.text.isNotBlank() && !it.isStreaming }
            .takeLast(6)
        val chatHistory = buildList {
            var expectUser = true
            for (msg in recent) {
                if (msg.fromUser == expectUser) {
                    add(content(if (msg.fromUser) "user" else "model") { text(msg.text) })
                    expectUser = !expectUser
                }
            }
            if (isNotEmpty() && !expectUser) {
                removeAt(lastIndex)
            }
        }

        val chat = stylistModel.startChat(history = chatHistory)
        val accumulated = StringBuilder()

        withTimeout(60_000L) {
            chat.sendMessageStream(contextBlock).collect { chunk ->
                val text = chunk.text.orEmpty()
                if (text.isNotEmpty()) {
                    accumulated.append(sanitizeChunkText(text))
                    emit(accumulated.toString().trim())
                }
            }
        }

        if (accumulated.isBlank()) {
            throw IllegalStateException("Lo Stylist AI ha restituito una risposta vuota.")
        }
        emit(sanitizeStylistText(accumulated.toString()))
    }

    suspend fun analyzeGarmentPhoto(bitmap: Bitmap): GarmentVisionDraft {
        val scaled = scaleBitmapForVision(bitmap, maxSide = 1024)
        val ownsScaled = scaled !== bitmap
        val response = try {
            withTimeout(60_000L) {
                garmentVisionModel.generateContent(
                    content {
                        image(scaled)
                        text(
                            "Analizza questo capo d'abbigliamento per l'atelier Quiet Luxury VESTIA. " +
                                "Restituisci il JSON richiesto con categoria, tessuto probabile, codice colore #RRGGBB compensando luci calde, " +
                                "formalità 1-10, peso termico 1-5, guida cura, nota editoriale senza prezzi né emoji, " +
                                "e styleTags (da 2 a 5 etichette di stile e stagione scegliendo tra FORMAL, CASUAL, BUSINESS, EVENING, SMART_CASUAL, WINTER, SUMMER, SPRING_AUTUMN, OUTDOOR, MINIMAL)."
                        )
                    }
                )
            }
        } finally {
            if (ownsScaled && !scaled.isRecycled) scaled.recycle()
        }
        val jsonText = response.text
            ?: throw IllegalStateException("Nessuna analisi ricevuta da Gemini Vision.")
        Log.d(STYLIST_TAG, "Garment vision JSON received (${jsonText.length} chars)")
        val json = parseJsonSafely(jsonText, "Formato analisi capo non valido.")
        val rawHex = json.optString("colorHex", "#111111").trim()
        val validHex = if (rawHex.matches(Regex("^#[0-9A-Fa-f]{6}$"))) rawHex.uppercase() else "#111111"
        val parsedSeason = GarmentSeason.fromRaw(json.optString("season", "ALL_SEASON"))
        val parsedFormality = json.optInt("formality", 6).coerceIn(1, 10)
        val parsedThermal = json.optInt("thermalWeight", 3).coerceIn(1, 5)
        val rawTagsJson = json.optJSONArray("styleTags")
        val parsedTags = buildList {
            if (rawTagsJson != null) {
                for (i in 0 until rawTagsJson.length()) {
                    val value = rawTagsJson.optString(i, "")
                    if (value.isNotBlank()) add(value)
                }
            }
        }
        val normalizedTags = GarmentStyleTag.normalize(parsedTags).ifEmpty {
            GarmentStyleTag.deriveBaselineTags(parsedFormality, parsedSeason, parsedThermal)
        }

        return GarmentVisionDraft(
            name = sanitizeStylistText(json.optString("name", "Capo Sartoriale")).take(100),
            category = GarmentCategory.fromRaw(json.optString("category", "TOP")),
            subcategory = sanitizeStylistText(json.optString("subcategory", "")).take(60),
            fabric = sanitizeStylistText(json.optString("fabric", "Cotone Egiziano")).take(60),
            colorHex = validHex,
            colorName = sanitizeStylistText(json.optString("colorName", "Neutro")).take(40),
            season = parsedSeason,
            formality = parsedFormality,
            thermalWeight = parsedThermal,
            careGuide = sanitizeStylistText(json.optString("careGuide", "")).take(300),
            editorialNotes = sanitizeStylistText(json.optString("editorialNotes", "")).take(400),
            styleTags = normalizedTags
        )
    }

    /**
     * Automatically classifies a garment image into style/occasion/season tags
     * (e.g., FORMAL, CASUAL, WINTER, SUMMER) upon image upload.
     */
    suspend fun autoTagGarmentPhoto(bitmap: Bitmap): List<String> {
        val scaled = scaleBitmapForVision(bitmap, maxSide = 768)
        val ownsScaled = scaled !== bitmap
        val response = try {
            withTimeout(45_000L) {
                garmentTaggingModel.generateContent(
                    content {
                        image(scaled)
                        text(
                            "Classifica questo capo d'abbigliamento restituendo da 2 a 5 styleTags appropriati " +
                                "(es. FORMAL o CASUAL o SMART_CASUAL o BUSINESS o EVENING, più la stagione WINTER, SUMMER o SPRING_AUTUMN)."
                        )
                    }
                )
            }
        } finally {
            if (ownsScaled && !scaled.isRecycled) scaled.recycle()
        }
        val jsonText = response.text
            ?: throw IllegalStateException("Nessun tag ricevuto dal modello AI.")
        val json = parseJsonSafely(jsonText, "Formato tag AI non valido.")
        val arr = json.optJSONArray("styleTags")
        val raw = buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val value = arr.optString(i, "")
                    if (value.isNotBlank()) add(value)
                }
            }
        }
        return GarmentStyleTag.normalize(raw)
    }

    suspend fun evaluateInStorePhoto(
        bitmap: Bitmap,
        profile: UserStyleProfile?,
        garments: List<Garment>
    ): ShoppingVerdict {
        val scaled = scaleBitmapForVision(bitmap, maxSide = 1024)
        val ownsScaled = scaled !== bitmap
        val season = ArmocromiaSeason.fromRaw(profile?.season)
        val available = AtelierCareEngine.filterAvailableForStylist(garments)
            .ifEmpty { garments.filter { !it.archived && !it.inLaundry } }
        val wardrobeSummary = available.take(20).joinToString(", ") {
            "${it.name} (${it.colorName}, ${it.fabric})"
        }.ifBlank { "Nessun capo ancora catalogato" }

        val response = try {
            withTimeout(60_000L) {
                shoppingVerdictModel.generateContent(
                    content {
                        image(scaled)
                        text(
                            "Valuta questo capo fotografato in negozio per un cliente VESTIA. " +
                                "Armocromia cliente: ${season.labelIt} (${season.subtitleIt}). " +
                                "Guardaroba attuale disponibile: $wardrobeSummary. " +
                                "Fornisci un verdetto editoriale (CONSIGLIATO, DA_VALUTARE o NON_NECESSARIO), " +
                                "punteggio armonia 0-100, sintesi sartoriale senza prezzi né emoji e fino a 3 abbinamenti."
                        )
                    }
                )
            }
        } finally {
            if (ownsScaled && !scaled.isRecycled) scaled.recycle()
        }
        val jsonText = response.text
            ?: throw IllegalStateException("Nessun verdetto ricevuto da Gemini Vision.")
        val json = parseJsonSafely(jsonText, "Formato verdetto AI non valido.")
        val pairingsArray = json.optJSONArray("pairings")
        val pairings = buildList {
            if (pairingsArray != null) {
                for (i in 0 until pairingsArray.length()) {
                    val item = sanitizeStylistText(pairingsArray.optString(i, ""))
                    if (item.isNotBlank()) add(item)
                }
            }
        }
        return ShoppingVerdict(
            level = ShoppingVerdictLevel.fromRaw(json.optString("level", "DA_VALUTARE")),
            title = sanitizeStylistText(json.optString("title", "Valutazione Atelier")),
            harmonyScore = json.optInt("harmonyScore", 82).coerceIn(0, 100),
            summary = sanitizeStylistText(json.optString("summary", "")),
            pairings = pairings.take(3)
        )
    }

    private fun parseJsonSafely(raw: String, errorMessage: String): JSONObject {
        return try {
            JSONObject(raw)
        } catch (e: org.json.JSONException) {
            Log.w(STYLIST_TAG, "Malformed JSON from Gemini model", e)
            throw IllegalStateException(errorMessage, e)
        }
    }

    companion object {
        private fun sanitizeChunkText(chunk: String): String =
            chunk.replace("*", "").replace("`", "")

        fun sanitizeStylistText(raw: String): String {
            return raw
                .replace("***", "")
                .replace("**", "")
                .replace("### ", "")
                .replace("## ", "")
                .replace("# ", "")
                .replace("`", "")
                .lines()
                .joinToString("\n") { line ->
                    val trimmed = line.trimStart()
                    when {
                        trimmed.startsWith("* ") -> "- " + trimmed.removePrefix("* ")
                        else -> line.replace("*", "")
                    }
                }
                .trim()
        }

        private fun scaleBitmapForVision(source: Bitmap, maxSide: Int): Bitmap {
            val width = source.width
            val height = source.height
            if (width <= maxSide && height <= maxSide) return source
            val ratio = maxSide.toFloat() / maxOf(width, height).toFloat()
            val targetW = (width * ratio).toInt().coerceAtLeast(1)
            val targetH = (height * ratio).toInt().coerceAtLeast(1)
            return Bitmap.createScaledBitmap(source, targetW, targetH, true)
        }
    }
}
