package com.tapocdev.packpulse.data.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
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

import com.tapocdev.packpulse.data.local.entity.MedicationIntervalUnit
import com.tapocdev.packpulse.data.local.entity.MedicationSchedule

data class TranscribedPrescription(
    val medicationName: String,
    val dosage: String,
    val timesPerDay: Int,
    val scheduleNotes: String,
    val rawTranscript: String = "",
    val intervalValue: Int = 1,
    val intervalUnit: String = MedicationSchedule.INTERVAL_DAY
)

sealed interface PrescriptionTranscriptionResult {
    data class Success(val prescription: TranscribedPrescription) : PrescriptionTranscriptionResult
    data object MissingApiKey : PrescriptionTranscriptionResult
    data class Error(val message: String) : PrescriptionTranscriptionResult
}

interface PrescriptionTranscriber {
    suspend fun transcribePrescriptionImage(imagePath: String): PrescriptionTranscriptionResult
}

@Serializable
private data class ParsedPrescriptionPayload(
    val medicationName: String = "",
    val dosage: String = "",
    val timesPerDay: Int = 1,
    val intervalValue: Int = 1,
    val intervalUnit: String = MedicationSchedule.INTERVAL_DAY,
    val scheduleNotes: String = "",
    val rawTranscript: String = ""
)

class GeminiPrescriptionTranscriber(
    private val configStore: AiApiConfigStore
) : PrescriptionTranscriber {

    override suspend fun transcribePrescriptionImage(
        imagePath: String
    ): PrescriptionTranscriptionResult = withContext(Dispatchers.IO) {
        val apiKey = configStore.getApiKey()
        if (apiKey.isBlank()) {
            return@withContext PrescriptionTranscriptionResult.MissingApiKey
        }

        val imageFile = File(imagePath)
        if (!imageFile.exists() || imageFile.length() <= 0L) {
            return@withContext PrescriptionTranscriptionResult.Error("Captured prescription image could not be read.")
        }

        val encodedImage = encodeImageToBase64Jpeg(imageFile)
            ?: return@withContext PrescriptionTranscriptionResult.Error("Unable to prepare prescription image for AI transcription.")

        val modelName = configStore.getModelName()
        val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent"

        val requestPayload = buildRequestJson(encodedImage)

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
                val apiMessage = extractApiErrorMessage(responseBody)
                return@withContext PrescriptionTranscriptionResult.Error(
                    apiMessage ?: "Cloud AI request failed (HTTP $statusCode)."
                )
            }

            val parsed = parsePrescriptionResponseJson(responseBody)
                ?: return@withContext PrescriptionTranscriptionResult.Error(
                    "Could not extract prescription fields from AI response. Please review or retake photo."
                )

            PrescriptionTranscriptionResult.Success(parsed)
        } catch (e: Exception) {
            PrescriptionTranscriptionResult.Error(
                e.message ?: "Network error while contacting Cloud AI API."
            )
        } finally {
            connection?.disconnect()
        }
    }

    private fun buildRequestJson(base64Jpeg: String): String {
        val promptText = """
            You are a veterinary prescription label transcription assistant.
            Inspect this photo of a veterinary prescription bottle, box, or pharmacy label and extract structured medication fields.
            Return ONLY a JSON object with these exact keys:
            - "medicationName": string (drug name and brand/generic if visible, e.g. "Proin (Phenylpropanolamine)")
            - "dosage": string (strength and unit/form per dose, e.g. "25 mg chewable" or "1 tablet")
            - "timesPerDay": integer (number of doses given per interval, minimum 1; e.g. BID / twice daily = 2, "2 every 8 hrs" = 2, monthly Simparica Trio = 1)
            - "intervalValue": integer (number of interval units between doses, minimum 1; e.g. "every 8 hrs" = 8, daily = 1, monthly = 1, every 2 weeks = 2)
            - "intervalUnit": string (one of "HOURS", "DAY", "WEEK", or "MONTH"; e.g. "HOURS" for q8h/q12h, "DAY" for SID/BID/TID, "WEEK" for weekly, "MONTH" for monthly preventatives like Simparica Trio)
            - "scheduleNotes": string (administration instructions, meal notes, clinic/vet name, refill info if visible)
            - "rawTranscript": string (complete readable text transcribed from the prescription label)
            If a field is not visible, use an empty string (or 1 for timesPerDay/intervalValue and "DAY" for intervalUnit).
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
                                    add(
                                        buildJsonObject {
                                            put(
                                                "inline_data",
                                                buildJsonObject {
                                                    put("mime_type", "image/jpeg")
                                                    put("data", base64Jpeg)
                                                }
                                            )
                                        }
                                    )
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

    companion object {
        private const val MAX_UPLOAD_DIMENSION_PX = 1600

        private val lenientJson = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
        }

        fun parsePrescriptionResponseJson(responseBody: String): TranscribedPrescription? {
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
                val payload = lenientJson.decodeFromString<ParsedPrescriptionPayload>(cleanedJson)
                val normalizedUnit = MedicationIntervalUnit.fromKey(payload.intervalUnit).storageKey
                TranscribedPrescription(
                    medicationName = payload.medicationName.trim(),
                    dosage = payload.dosage.trim(),
                    timesPerDay = payload.timesPerDay.coerceAtLeast(1),
                    scheduleNotes = payload.scheduleNotes.trim(),
                    rawTranscript = payload.rawTranscript.trim().ifBlank { cleanedJson },
                    intervalValue = payload.intervalValue.coerceAtLeast(1),
                    intervalUnit = normalizedUnit
                )
            } catch (_: Exception) {
                null
            }
        }

        fun extractApiErrorMessage(responseBody: String): String? {
            if (responseBody.isBlank()) return null
            return try {
                val root = lenientJson.parseToJsonElement(responseBody).jsonObject
                val errorObj = root["error"]?.jsonObject ?: return null
                (errorObj["message"] as? JsonPrimitive)?.content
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
