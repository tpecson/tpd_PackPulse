package com.tapocdev.packpulse.data.ai

import com.tapocdev.packpulse.data.local.entity.MedicationAiSummary
import com.tapocdev.packpulse.data.repository.PackPulseRepository
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

data class GeneratedMedicationSummary(
    val shortSummary: String,
    val detailedSummary: String,
    val sources: List<String> = emptyList()
)

sealed interface MedicationAiSummaryResult {
    data class Success(
        val summary: MedicationAiSummary,
        val fromCache: Boolean
    ) : MedicationAiSummaryResult

    data object MissingApiKey : MedicationAiSummaryResult

    data class Error(val message: String) : MedicationAiSummaryResult
}

interface MedicationSummaryWebGenerator {
    suspend fun generateFromWebSearch(
        medicationName: String,
        dosage: String = ""
    ): Result<GeneratedMedicationSummary>
}

interface MedicationAiSummaryProvider {
    suspend fun getOrGenerateSummary(
        medicationName: String,
        dosage: String = "",
        forceRefresh: Boolean = false,
        nowEpochMs: Long = System.currentTimeMillis()
    ): MedicationAiSummaryResult
}

@Serializable
private data class ParsedMedicationSummaryPayload(
    val shortSummary: String = "",
    val detailedSummary: String = "",
    val sources: List<String> = emptyList()
)

class GeminiMedicationSummaryWebGenerator(
    private val configStore: AiApiConfigStore
) : MedicationSummaryWebGenerator {

    override suspend fun generateFromWebSearch(
        medicationName: String,
        dosage: String
    ): Result<GeneratedMedicationSummary> = withContext(Dispatchers.IO) {
        val apiKey = configStore.getApiKey()
        if (apiKey.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Gemini API key is missing."))
        }

        val modelName = configStore.getModelName()
        val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent"
        val requestPayload = buildRequestJson(medicationName = medicationName, dosage = dosage)

        var connection: HttpURLConnection? = null
        try {
            connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = 45_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("x-goog-api-key", apiKey)
            }

            connection.outputStream.use { out ->
                out.write(requestPayload.toByteArray(Charsets.UTF_8))
            }

            val statusCode = connection.responseCode
            val responseStream = if (statusCode in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }
            val responseBody = responseStream?.bufferedReader()?.use { it.readText() }.orEmpty()

            if (statusCode !in 200..299) {
                val apiMessage = GeminiPrescriptionTranscriber.extractApiErrorMessage(responseBody)
                return@withContext Result.failure(
                    IllegalStateException(apiMessage ?: "Cloud AI web search failed (HTTP $statusCode).")
                )
            }

            val parsed = parseSummaryResponseJson(responseBody)
                ?: return@withContext Result.failure(
                    IllegalStateException("Could not read medication summary from AI web search response.")
                )

            Result.success(parsed)
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(e.message ?: "Network error while searching for medication summary.")
            )
        } finally {
            connection?.disconnect()
        }
    }

    internal fun buildRequestJson(medicationName: String, dosage: String): String {
        val dosageContext = dosage.trim().takeIf { it.isNotEmpty() }?.let { " (dosage context: $it)" }.orEmpty()
        val promptText = """
            Use Google Search to research the canine/veterinary medication "$medicationName"$dosageContext using authoritative veterinary references (such as FDA Center for Veterinary Medicine, VCA Animal Hospitals, PetMD, Cornell/NIH veterinary resources, or manufacturer prescribing information).

            Write your answer at a clear, easy-to-understand high school reading level for a dog owner.
            Split the findings into two fields and return ONLY a valid JSON object (no markdown commentary outside the JSON) with these exact keys:
            - "shortSummary": A single concise paragraph strictly UNDER 100 words (aim for 65-85 words) explaining what this medication is used for in dogs, how it helps, and the most important basic tip.
            - "detailedSummary": A complete, easy-to-read multi-section explanation covering:
              1) Active Ingredients & How It Works
              2) Uses in Dogs
              3) Typical Administration
              4) Common & Serious Side Effects
              5) Important Precautions & Vet Follow-Up
            Do not invent facts. Remind the owner to follow their veterinarian's dosing instructions.
        """.trimIndent()

        val body = buildJsonObject {
            put(
                "contents",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put(
                                "parts",
                                buildJsonArray {
                                    add(buildJsonObject { put("text", promptText) })
                                }
                            )
                        }
                    )
                }
            )
            put(
                "tools",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("google_search", buildJsonObject {})
                        }
                    )
                }
            )
            put(
                "generationConfig",
                buildJsonObject {
                    put("temperature", 0.2)
                }
            )
        }
        return body.toString()
    }

    companion object {
        private val lenientJson = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
        }

        private val shortHeaderRegex = Regex(
            """(?is)(?:^|\n)\s*(?:\*\*|#+\s*)?short\s+summary(?:\*\*)?\s*:?\s*(.+?)(?=\n\s*(?:\*\*|#+\s*)?detailed\s+summary|$)"""
        )
        private val detailedHeaderRegex = Regex(
            """(?is)(?:^|\n)\s*(?:\*\*|#+\s*)?detailed\s+summary(?:\*\*)?\s*:?\s*(.+)$"""
        )

        fun parseSummaryResponseJson(responseBody: String): GeneratedMedicationSummary? {
            if (responseBody.isBlank()) return null
            return try {
                val root = lenientJson.parseToJsonElement(responseBody).jsonObject
                val candidates: JsonArray = root["candidates"]?.jsonArray ?: return null
                val firstCandidate: JsonObject = candidates.firstOrNull()?.jsonObject ?: return null
                val content = firstCandidate["content"]?.jsonObject ?: return null
                val parts = content["parts"]?.jsonArray ?: return null
                val rawText = parts
                    .mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.content }
                    .joinToString("\n")
                    .trim()
                if (rawText.isBlank()) return null

                val groundedSources = extractGroundingSources(firstCandidate)
                val parsed = parseJsonPayload(rawText) ?: parseSectionFallback(rawText) ?: return null

                val normalizedShort = MedicationAiSummary.enforceShortSummaryWordLimit(
                    parsed.shortSummary.trim(),
                    MedicationAiSummary.MAX_SHORT_SUMMARY_WORDS
                )
                val normalizedDetailed = parsed.detailedSummary.trim().ifBlank { normalizedShort }
                if (normalizedShort.isBlank()) return null

                val mergedSources = (groundedSources + parsed.sources)
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()

                GeneratedMedicationSummary(
                    shortSummary = normalizedShort,
                    detailedSummary = normalizedDetailed,
                    sources = mergedSources
                )
            } catch (_: Exception) {
                null
            }
        }

        private fun parseJsonPayload(rawText: String): ParsedMedicationSummaryPayload? {
            val cleaned = stripMarkdownCodeFences(rawText)
            val candidateJson = extractFirstJsonObject(cleaned) ?: cleaned
            return try {
                val payload = lenientJson.decodeFromString<ParsedMedicationSummaryPayload>(candidateJson)
                if (payload.shortSummary.isBlank() && payload.detailedSummary.isBlank()) {
                    null
                } else {
                    payload
                }
            } catch (_: Exception) {
                null
            }
        }

        private fun parseSectionFallback(rawText: String): ParsedMedicationSummaryPayload? {
            val shortMatch = shortHeaderRegex.find(rawText)?.groupValues?.getOrNull(1)?.trim()
            val detailedMatch = detailedHeaderRegex.find(rawText)?.groupValues?.getOrNull(1)?.trim()
            if (!shortMatch.isNullOrBlank() || !detailedMatch.isNullOrBlank()) {
                val resolvedShort = shortMatch.orEmpty().ifBlank {
                    MedicationAiSummary.enforceShortSummaryWordLimit(detailedMatch.orEmpty())
                }
                val resolvedDetailed = detailedMatch.orEmpty().ifBlank { rawText.trim() }
                return ParsedMedicationSummaryPayload(
                    shortSummary = resolvedShort,
                    detailedSummary = resolvedDetailed
                )
            }
            val cleaned = rawText.trim()
            if (cleaned.isBlank()) return null
            return ParsedMedicationSummaryPayload(
                shortSummary = MedicationAiSummary.enforceShortSummaryWordLimit(cleaned),
                detailedSummary = cleaned
            )
        }

        private fun extractGroundingSources(candidate: JsonObject): List<String> {
            val metadata = candidate["groundingMetadata"] as? JsonObject ?: return emptyList()
            val chunks = metadata["groundingChunks"] as? JsonArray ?: return emptyList()
            return chunks.mapNotNull { chunkElement ->
                val web = (chunkElement as? JsonObject)?.get("web") as? JsonObject ?: return@mapNotNull null
                val title = (web["title"] as? JsonPrimitive)?.content?.trim().orEmpty()
                val uri = (web["uri"] as? JsonPrimitive)?.content?.trim().orEmpty()
                when {
                    title.isNotEmpty() && uri.isNotEmpty() -> "$title ($uri)"
                    title.isNotEmpty() -> title
                    uri.isNotEmpty() -> uri
                    else -> null
                }
            }.distinct()
        }

        private fun stripMarkdownCodeFences(text: String): String {
            val trimmed = text.trim()
            if (!trimmed.startsWith("```")) return trimmed
            val withoutOpening = trimmed.removePrefix("```json").removePrefix("```").trimStart()
            return withoutOpening.removeSuffix("```").trim()
        }

        private fun extractFirstJsonObject(text: String): String? {
            val start = text.indexOf('{')
            val end = text.lastIndexOf('}')
            if (start < 0 || end <= start) return null
            return text.substring(start, end + 1)
        }
    }
}

class MedicationAiSummaryRepositoryService(
    private val repository: PackPulseRepository,
    private val configStore: AiApiConfigStore,
    private val webGenerator: MedicationSummaryWebGenerator = GeminiMedicationSummaryWebGenerator(configStore)
) : MedicationAiSummaryProvider {

    override suspend fun getOrGenerateSummary(
        medicationName: String,
        dosage: String,
        forceRefresh: Boolean,
        nowEpochMs: Long
    ): MedicationAiSummaryResult {
        repository.ensureDefaultMedicationSummaries()

        if (!configStore.hasApiKey()) {
            return MedicationAiSummaryResult.MissingApiKey
        }

        val cleanedName = medicationName.trim()
        val key = MedicationAiSummary.normalizeKey(cleanedName)
        if (key.isBlank()) {
            return MedicationAiSummaryResult.Error("Enter a medication name first.")
        }

        if (!forceRefresh) {
            val cached = repository.getMedicationAiSummary(cleanedName)
            if (cached != null) {
                return MedicationAiSummaryResult.Success(summary = cached, fromCache = true)
            }
        }

        val generated = webGenerator.generateFromWebSearch(
            medicationName = cleanedName,
            dosage = dosage.trim()
        )
        return generated.fold(
            onSuccess = { result ->
                val entry = MedicationAiSummary(
                    medicationKey = key,
                    displayName = cleanedName,
                    shortSummary = MedicationAiSummary.enforceShortSummaryWordLimit(
                        result.shortSummary,
                        MedicationAiSummary.MAX_SHORT_SUMMARY_WORDS
                    ),
                    detailedSummary = result.detailedSummary.trim(),
                    sourcesJson = MedicationAiSummary.encodeSources(result.sources),
                    updatedAtEpochMs = nowEpochMs
                )
                repository.saveMedicationAiSummary(entry)
                MedicationAiSummaryResult.Success(summary = entry, fromCache = false)
            },
            onFailure = { error ->
                MedicationAiSummaryResult.Error(
                    error.message ?: "Unable to fetch medication summary from web search."
                )
            }
        )
    }
}
