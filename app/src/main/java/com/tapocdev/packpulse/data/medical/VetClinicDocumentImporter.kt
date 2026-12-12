package com.tapocdev.packpulse.data.medical

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.tapocdev.packpulse.data.local.entity.MedicalLabValue
import com.tapocdev.packpulse.data.local.entity.MedicalRecord
import com.tapocdev.packpulse.data.storage.DogMediaStorage
import java.io.File
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

data class ImportedMedicalDraft(
    val record: MedicalRecord,
    val labValues: List<MedicalLabValue>,
    val aiEnhanced: Boolean = false,
    val statusMessage: String = ""
)

object VetClinicDocumentImporter {

    val supportedOpenDocumentMimeTypes: Array<String> = arrayOf(
        "application/pdf",
        "text/plain",
        "text/csv",
        "text/html",
        "text/*",
        "application/rtf",
        "image/*"
    )

    suspend fun importFromUri(
        context: Context,
        dogId: Long,
        dogName: String,
        sourceUri: Uri,
        aiParser: MedicalRecordAiParser? = null,
        runAiParsing: Boolean = false
    ): ImportedMedicalDraft? = withContext(Dispatchers.IO) {
        val createdFiles = mutableListOf<String>()
        try {
            currentCoroutineContext().ensureActive()

            // Attempt to keep read link permission for the original SAF document when supported
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    sourceUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }

            val savedFile = DogMediaStorage.saveMedicalDocumentFromUri(
                context = context,
                dogId = dogId,
                sourceUri = sourceUri
            ) ?: return@withContext null
            createdFiles += savedFile.localPath

            currentCoroutineContext().ensureActive()

            val localFile = File(savedFile.localPath)
            val extractedText = VetClinicTextExtractor.extractReadableText(
                file = localFile,
                mimeType = savedFile.mimeType
            )

            currentCoroutineContext().ensureActive()

            val parsedLocal = VetClinicRecordParser.parse(
                rawText = extractedText,
                fileName = savedFile.displayName,
                mimeType = savedFile.mimeType
            )

            currentCoroutineContext().ensureActive()

            // Collect X-ray images: direct image import OR embedded radiographs inside a Vet Clinic PDF
            val xrayPaths = mutableListOf<String>()
            if (DogMediaStorage.isImagePathOrMime(savedFile.localPath, savedFile.mimeType)) {
                xrayPaths += savedFile.localPath
            } else if (DogMediaStorage.isPdfPathOrMime(savedFile.localPath, savedFile.mimeType)) {
                val pdfBytes = runCatching { localFile.readBytes() }.getOrNull()
                if (pdfBytes != null) {
                    currentCoroutineContext().ensureActive()
                    val embeddedJpegs = VetClinicTextExtractor.extractPdfEmbeddedJpegs(pdfBytes)
                    embeddedJpegs.forEachIndexed { idx, bytes ->
                        currentCoroutineContext().ensureActive()
                        val savedImg = DogMediaStorage.saveXrayBytes(
                            context = context,
                            dogId = dogId,
                            bytes = bytes,
                            extension = "jpg",
                            suffix = "pdf_img_${idx + 1}"
                        )
                        if (savedImg != null) {
                            createdFiles += savedImg
                            xrayPaths += savedImg
                        }
                    }
                }
            }

            var draftRecord = MedicalRecord(
                dogId = dogId,
                sourceType = parsedLocal.sourceType,
                visitDateEpochMs = parsedLocal.visitDateEpochMs,
                title = parsedLocal.title,
                summary = parsedLocal.summary,
                medicationsText = parsedLocal.medicationsText,
                sourceUriOrPath = savedFile.localPath,
                diagnosesText = parsedLocal.diagnosesText,
                vaccinesText = parsedLocal.vaccinesText,
                extractedRawText = extractedText,
                originalFileName = savedFile.displayName,
                originalMimeType = savedFile.mimeType,
                originalSourceUri = savedFile.originalUriString,
                xrayImagePathsJson = MedicalRecord.encodeXrayImagePaths(xrayPaths)
            )

            var draftLabs = parsedLocal.toMedicalLabValues(dogId = dogId)
            var aiEnhanced = false
            var status = buildLocalImportMessage(savedFile.displayName, draftLabs.size, xrayPaths.size)

            if (runAiParsing && aiParser != null) {
                currentCoroutineContext().ensureActive()
                when (
                    val aiResult = aiParser.parseMedicalRecord(
                        extractedText = extractedText,
                        filePath = savedFile.localPath,
                        mimeType = savedFile.mimeType,
                        dogName = dogName
                    )
                ) {
                    is MedicalRecordAiParseResult.Success -> {
                        val merged = mergeAiIntoDraft(draftRecord, draftLabs, aiResult.parsed)
                        draftRecord = merged.first
                        draftLabs = merged.second
                        aiEnhanced = true
                        status = "Imported ${savedFile.displayName} & AI-extracted ${draftLabs.size} lab metric(s)."
                    }

                    MedicalRecordAiParseResult.MissingApiKey -> {
                        // Local parsing already succeeded
                    }

                    is MedicalRecordAiParseResult.Error -> {
                        status = "$status (AI skipped: ${aiResult.message})"
                    }
                }
            }

            currentCoroutineContext().ensureActive()

            ImportedMedicalDraft(
                record = draftRecord,
                labValues = draftLabs,
                aiEnhanced = aiEnhanced,
                statusMessage = status
            )
        } catch (cancelled: CancellationException) {
            createdFiles.forEach { path ->
                runCatching { File(path).delete() }
            }
            throw cancelled
        }
    }

    fun mergeAiIntoDraft(
        record: MedicalRecord,
        existingLabs: List<MedicalLabValue>,
        ai: AiParsedMedicalRecord
    ): Pair<MedicalRecord, List<MedicalLabValue>> {
        val parsedVisitDate = ai.visitDateIso
            .takeIf { it.isNotBlank() }
            ?.let { VetClinicRecordParser.parseDateString(it) }
            ?: record.visitDateEpochMs

        val mergedSummary = buildString {
            val base = ai.summary.ifBlank { record.summary }
            if (base.isNotBlank()) append(base)
            if (ai.xrayFindings.isNotBlank() && !base.contains(ai.xrayFindings, ignoreCase = true)) {
                if (isNotEmpty()) append("\n\n")
                append("Radiology Findings: ")
                append(ai.xrayFindings)
            }
        }.trim()

        val updatedRecord = record.copy(
            sourceType = if (ai.isXrayOrRadiograph && record.sourceType == MedicalRecord.SOURCE_MANUAL) {
                MedicalRecord.SOURCE_XRAY_IMAGE
            } else {
                record.sourceType
            },
            visitDateEpochMs = parsedVisitDate,
            title = ai.title.ifBlank { record.title },
            summary = mergedSummary,
            diagnosesText = ai.diagnosesText.ifBlank { record.diagnosesText },
            vaccinesText = ai.vaccinesText.ifBlank { record.vaccinesText },
            medicationsText = ai.medicationsText.ifBlank { record.medicationsText }
        )

        // Merge labs, letting AI entries override matching metric names while retaining any unique local ones
        val mergedLabsByKey = linkedMapOf<String, MedicalLabValue>()
        existingLabs.forEach { lab ->
            mergedLabsByKey[lab.metricName.trim().lowercase(Locale.US)] = lab.copy(
                measuredAtEpochMs = parsedVisitDate
            )
        }
        ai.labValues.forEach { parsed ->
            mergedLabsByKey[parsed.metricName.trim().lowercase(Locale.US)] = MedicalLabValue(
                dogId = record.dogId,
                medicalRecordId = record.id.takeIf { it != 0L },
                metricName = parsed.metricName,
                numericValue = parsed.numericValue,
                unit = parsed.unit,
                referenceMin = parsed.referenceMin,
                referenceMax = parsed.referenceMax,
                referenceRangeText = parsed.referenceRangeText,
                measuredAtEpochMs = parsedVisitDate,
                notes = parsed.notes
            )
        }

        return updatedRecord to mergedLabsByKey.values.toList()
    }

    private fun buildLocalImportMessage(
        fileName: String,
        labCount: Int,
        xrayCount: Int
    ): String {
        val extras = buildList {
            if (labCount > 0) add("$labCount lab value${if (labCount == 1) "" else "s"}")
            if (xrayCount > 0) add("$xrayCount X-ray image${if (xrayCount == 1) "" else "s"}")
        }
        return if (extras.isEmpty()) {
            "Imported $fileName into app storage."
        } else {
            "Imported $fileName (${extras.joinToString(", ")} extracted)."
        }
    }
}
