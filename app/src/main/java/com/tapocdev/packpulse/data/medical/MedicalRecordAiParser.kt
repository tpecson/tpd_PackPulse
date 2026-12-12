package com.tapocdev.packpulse.data.medical

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.tapocdev.packpulse.data.ai.AiApiConfigStore
import com.tapocdev.packpulse.data.ai.GeminiPrescriptionTranscriber
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

data class AiParsedMedicalRecord(
    val title: String = "",
    val visitDateIso: String = "",
    val summary: String = "",
    val diagnosesText: String = "",
    val vaccinesText: String = "",
    val medicationsText: String = "",
    val isXrayOrRadiograph: Boolean = false,
    val xrayFindings: String = "",
    val labValues: List<ParsedLabReading> = emptyList()
)

sealed interface MedicalRecordAiParseResult {
    data class Success(val parsed: AiParsedMedicalRecord) : MedicalRecordAiParseResult
    data object MissingApiKey : MedicalRecordAiParseResult
    data class Error(val message: String) : MedicalRecordAiParseResult
}

interface MedicalRecordAiParser {
    suspend fun parseMedicalRecord(
        extractedText: String,
        filePath: String?,
        mimeType: String?,
        dogName: String
    ): MedicalRecordAiParseResult
}

@Serializable
private data class AiLabValueDto(
    val metricName: String = "",
    val numericValue: Double? = null,
    val unit: String = "",
    val referenceMin: Double? = null,
    val referenceMax: Double? = null,
    val referenceRangeText: String = "",
    val notes: String = ""
)

@Serializable
private data class AiMedicalRecordPayload(
    val title: String = "",
    val visitDateIso: String = "",
    val summary: String = "",
    val diagnosesText: String = "",
    val vaccinesText: String = "",
    val medicationsText: String = "",
    val isXrayOrRadiograph: Boolean = false,
    val xrayFindings: String = "",
    val labValues: List<AiLabValueDto> = emptyList()
)

class GeminiMedicalRecordAiParser(
    private val configStore: AiApiConfigStore
) : MedicalRecordAiParser {

    override suspend fun parseMedicalRecord(
        extractedText: String,
        filePath: String?,
        mimeType: String?,
        dogName: String
    ): MedicalRecordAiParseResult = withContext(Dispatchers.IO) {
        val apiKey = configStore.getApiKey()
        if (apiKey.isBlank()) {
            return@withContext MedicalRecordAiParseResult.MissingApiKey
        }

        currentCoroutineContext().ensureActive()

        val inlineAttachment = prepareInlineAttachment(filePath, mimeType)
        if (extractedText.isBlank() && inlineAttachment == null) {
            return@withContext MedicalRecordAiParseResult.Error(
                "No readable document text or supported PDF/image attachment found to parse."
            )
        }

        currentCoroutineContext().ensureActive()

        val modelName = configStore.getModelName()
        val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent"
        val requestPayload = buildRequestJson(
            dogName = dogName,
            extractedText = extractedText,
            inlineAttachment = inlineAttachment
        )

        var connection: HttpURLConnection? = null
        val cancellationHandle = currentCoroutineContext()[Job]?.invokeOnCompletion { cause ->
            if (cause != null) {
                runCatching { connection?.disconnect() }
            }
        }
        try {
            currentCoroutineContext().ensureActive()

            connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20_000
                readTimeout = 60_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("x-goog-api-key", apiKey)
            }

            if (!currentCoroutineContext().isActive) {
                connection.disconnect()
                throw CancellationException("AI medical record parsing cancelled")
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

            currentCoroutineContext().ensureActive()

            if (statusCode !in 200..299) {
                val apiMessage = GeminiPrescriptionTranscriber.extractApiErrorMessage(responseBody)
                return@withContext MedicalRecordAiParseResult.Error(
                    apiMessage ?: "Cloud AI medical record request failed (HTTP $statusCode)."
                )
            }

            val parsed = parseAiResponseJson(responseBody)
                ?: return@withContext MedicalRecordAiParseResult.Error(
                    "Could not extract structured fields from AI response."
                )

            MedicalRecordAiParseResult.Success(parsed)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            if (!currentCoroutineContext().isActive) {
                throw CancellationException("AI medical record parsing cancelled", e)
            }
            MedicalRecordAiParseResult.Error(
                e.message ?: "Network error while contacting Cloud AI API."
            )
        } finally {
            cancellationHandle?.dispose()
            connection?.disconnect()
        }
    }

    private data class InlineAttachment(
        val mimeType: String,
        val base64Data: String
    )

    private fun prepareInlineAttachment(
        filePath: String?,
        mimeType: String?
    ): InlineAttachment? {
        if (filePath.isNullOrBlank()) return null
        val file = File(filePath)
        if (!file.exists() || !file.isFile || file.length() <= 0L) return null

        val lowerMime = mimeType.orEmpty().lowercase()
        val lowerName = file.name.lowercase()
        return when {
            lowerMime == "application/pdf" || lowerName.endsWith(".pdf") -> {
                if (file.length() > MAX_INLINE_PDF_BYTES) return null
                val bytes = runCatching { file.readBytes() }.getOrNull() ?: return null
                InlineAttachment(
                    mimeType = "application/pdf",
                    base64Data = Base64.encodeToString(bytes, Base64.NO_WRAP)
                )
            }

            lowerMime.startsWith("image/") ||
                lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg") ||
                lowerName.endsWith(".png") || lowerName.endsWith(".webp") -> {
                val encoded = encodeImageToBase64Jpeg(file) ?: return null
                InlineAttachment(mimeType = "image/jpeg", base64Data = encoded)
            }

            else -> null
        }
    }

    private fun encodeImageToBase64Jpeg(file: File): String? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val width = bounds.outWidth
        val height = bounds.outHeight
        if (width <= 0 || height <= 0) return null

        var sampleSize = 1
        while (width / sampleSize > MAX_UPLOAD_DIMENSION_PX * 2 || height / sampleSize > MAX_UPLOAD_DIMENSION_PX * 2) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bitmap = BitmapFactory.decodeFile(file.absolutePath, decodeOptions) ?: return null
        return try {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        } finally {
            bitmap.recycle()
        }
    }

    private fun buildRequestJson(
        dogName: String,
        extractedText: String,
        inlineAttachment: InlineAttachment?
    ): String {
        val promptText = buildString {
            appendLine("You are a veterinary medical record parser for a dog named $dogName (commonly Vet Clinic visit summaries, diagnostic lab panels, and X-ray/radiology reports).")
            appendLine("Extract structured visit details AND every numeric lab/biomarker/measurement value suitable for longitudinal graphing (for example: ALH, ALP, ALT, AST, BUN, Creatinine, SDMA, Glucose, WBC, RBC, HCT, Platelets, T4, USG, UPC, VHS / Vertebral Heart Score, Weight, etc.).")
            appendLine("Return ONLY a JSON object with these exact keys:")
            appendLine("""- "title": string (concise visit title, e.g. "Vet Clinic Comprehensive Exam & Lab Panel")""")
            appendLine("""- "visitDateIso": string (visit date in YYYY-MM-DD format if visible, else empty string)""")
            appendLine("""- "summary": string (concise clinical summary and follow-up plan)""")
            appendLine("""- "diagnosesText": string (newline-separated diagnoses or clinical findings)""")
            appendLine("""- "vaccinesText": string (newline-separated vaccines administered or due)""")
            appendLine("""- "medicationsText": string (newline-separated prescribed or dispensed medications with dosage)""")
            appendLine("""- "isXrayOrRadiograph": boolean (true if the document or image is an X-ray/radiograph or radiology report)""")
            appendLine("""- "xrayFindings": string (radiology findings if applicable, else empty string)""")
            appendLine("""- "labValues": array of objects, each with:""")
            appendLine("""    - "metricName": string (standardized short name e.g. "ALH", "ALP", "ALT", "BUN", "Creatinine", "SDMA", "VHS")""")
            appendLine("""    - "numericValue": number""")
            appendLine("""    - "unit": string (e.g. "U/L", "mg/dL", "%", "v")""")
            appendLine("""    - "referenceMin": number or null""")
            appendLine("""    - "referenceMax": number or null""")
            appendLine("""    - "referenceRangeText": string (e.g. "23-212 U/L")""")
            appendLine("""    - "notes": string (e.g. "Elevated" or "Normal" if noted)""")
            if (extractedText.isNotBlank()) {
                appendLine()
                appendLine("Extracted document text:")
                appendLine(extractedText.take(16_000))
            }
        }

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
                                    if (inlineAttachment != null) {
                                        add(
                                            buildJsonObject {
                                                put(
                                                    "inline_data",
                                                    buildJsonObject {
                                                        put("mime_type", inlineAttachment.mimeType)
                                                        put("data", inlineAttachment.base64Data)
                                                    }
                                                )
                                            }
                                        )
                                    }
                                }
                            )
                        }
                    )
                }
            )
            put(
                "generationConfig",
                buildJsonObject {
                    put("temperature", 0.1)
                    put("responseMimeType", "application/json")
                }
            )
        }
        return body.toString()
    }

    companion object {
        private const val MAX_UPLOAD_DIMENSION_PX = 1600
        private const val MAX_INLINE_PDF_BYTES = 10 * 1024 * 1024L

        private val lenientJson = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
        }

        fun parseAiResponseJson(responseBody: String): AiParsedMedicalRecord? {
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

                val cleanedJson = stripMarkdownCodeFences(rawText)
                val payload = lenientJson.decodeFromString<AiMedicalRecordPayload>(cleanedJson)
                val labs = payload.labValues
                    .mapNotNull { dto ->
                        val name = dto.metricName.trim()
                        val value = dto.numericValue
                        if (name.isBlank() || value == null || value.isNaN() || value.isInfinite()) {
                            null
                        } else {
                            ParsedLabReading(
                                metricName = name,
                                numericValue = value,
                                unit = dto.unit.trim(),
                                referenceMin = dto.referenceMin,
                                referenceMax = dto.referenceMax,
                                referenceRangeText = dto.referenceRangeText.trim(),
                                notes = dto.notes.trim()
                            )
                        }
                    }

                AiParsedMedicalRecord(
                    title = payload.title.trim(),
                    visitDateIso = payload.visitDateIso.trim(),
                    summary = payload.summary.trim(),
                    diagnosesText = payload.diagnosesText.trim(),
                    vaccinesText = payload.vaccinesText.trim(),
                    medicationsText = payload.medicationsText.trim(),
                    isXrayOrRadiograph = payload.isXrayOrRadiograph,
                    xrayFindings = payload.xrayFindings.trim(),
                    labValues = labs
                )
            } catch (_: Exception) {
                null
            }
        }

        private fun stripMarkdownCodeFences(text: String): String {
            val trimmed = text.trim()
            if (!trimmed.startsWith("```")) return trimmed
            val withoutOpening = trimmed.removePrefix("```json").removePrefix("```").trimStart()
            return withoutOpening.removeSuffix("```").trim()
        }
    }
}
