package com.tapocdev.packpulse.data.medical

import com.tapocdev.packpulse.data.local.entity.MedicalLabValue
import com.tapocdev.packpulse.data.local.entity.MedicalRecord
import java.text.SimpleDateFormat
import java.util.Locale

data class ParsedLabReading(
    val metricName: String,
    val numericValue: Double,
    val unit: String = "",
    val referenceMin: Double? = null,
    val referenceMax: Double? = null,
    val referenceRangeText: String = "",
    val notes: String = ""
)

data class ParsedVetClinicDocument(
    val sourceType: String,
    val title: String,
    val visitDateEpochMs: Long,
    val summary: String,
    val diagnosesText: String,
    val vaccinesText: String,
    val medicationsText: String,
    val labValues: List<ParsedLabReading>,
    val hasRadiologyMention: Boolean
) {
    fun toMedicalLabValues(dogId: Long, medicalRecordId: Long? = null): List<MedicalLabValue> {
        return labValues.map { item ->
            MedicalLabValue(
                dogId = dogId,
                medicalRecordId = medicalRecordId,
                metricName = item.metricName,
                numericValue = item.numericValue,
                unit = item.unit,
                referenceMin = item.referenceMin,
                referenceMax = item.referenceMax,
                referenceRangeText = item.referenceRangeText,
                measuredAtEpochMs = visitDateEpochMs,
                notes = item.notes
            )
        }
    }
}

object VetClinicRecordParser {

    private val dateFormats = listOf(
        "MM/dd/yyyy",
        "M/d/yyyy",
        "yyyy-MM-dd",
        "MMM d, yyyy",
        "MMMM d, yyyy",
        "MM-dd-yyyy",
        "M/d/yy"
    )

    private val labeledDateRegex = Regex(
        """(?i)(?:visit\s*date|date\s*of\s*service|exam\s*date|collection\s*date|report\s*date|radiograph\s*date|date)\s*[:\-]?\s*(\d{1,2}[/-]\d{1,2}[/-]\d{2,4}|\d{4}-\d{2}-\d{2}|[A-Za-z]{3,9}\s+\d{1,2},\s*\d{4})"""
    )

    private val anyDateRegex = Regex(
        """\b(\d{1,2}/\d{1,2}/\d{4}|\d{4}-\d{2}-\d{2}|(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Sept|Oct|Nov|Dec)[a-z]*\s+\d{1,2},\s*\d{4})\b""",
        RegexOption.IGNORE_CASE
    )

    private val knownLabAliases: Map<String, Pair<String, String>> = linkedMapOf(
        "ALH" to ("ALH" to "U/L"),
        "ALP" to ("ALP" to "U/L"),
        "ALKP" to ("ALKP" to "U/L"),
        "ALK PHOS" to ("ALP" to "U/L"),
        "ALT" to ("ALT" to "U/L"),
        "AST" to ("AST" to "U/L"),
        "GGT" to ("GGT" to "U/L"),
        "BUN" to ("BUN" to "mg/dL"),
        "CREA" to ("Creatinine" to "mg/dL"),
        "CREATININE" to ("Creatinine" to "mg/dL"),
        "SDMA" to ("SDMA" to "ug/dL"),
        "GLU" to ("Glucose" to "mg/dL"),
        "GLUCOSE" to ("Glucose" to "mg/dL"),
        "TBIL" to ("Total Bilirubin" to "mg/dL"),
        "ALB" to ("Albumin" to "g/dL"),
        "ALBUMIN" to ("Albumin" to "g/dL"),
        "GLOB" to ("Globulin" to "g/dL"),
        "GLOBULIN" to ("Globulin" to "g/dL"),
        "TP" to ("Total Protein" to "g/dL"),
        "TOTAL PROTEIN" to ("Total Protein" to "g/dL"),
        "CHOL" to ("Cholesterol" to "mg/dL"),
        "CA" to ("Calcium" to "mg/dL"),
        "CALCIUM" to ("Calcium" to "mg/dL"),
        "PHOS" to ("Phosphorus" to "mg/dL"),
        "PHOSPHORUS" to ("Phosphorus" to "mg/dL"),
        "WBC" to ("WBC" to "K/uL"),
        "RBC" to ("RBC" to "M/uL"),
        "HCT" to ("HCT" to "%"),
        "HGB" to ("HGB" to "g/dL"),
        "PLT" to ("Platelets" to "K/uL"),
        "UPC" to ("UPC" to ""),
        "USG" to ("USG" to ""),
        "T4" to ("Total T4" to "ug/dL"),
        "TT4" to ("Total T4" to "ug/dL"),
        "VHS" to ("VHS (Vertebral Heart Score)" to "v"),
        "VERTEBRAL HEART SCORE" to ("VHS (Vertebral Heart Score)" to "v"),
        "LIPASE" to ("Lipase" to "U/L"),
        "AMYLASE" to ("Amylase" to "U/L"),
        "SPEC CPL" to ("Spec cPL" to "ug/L")
    )

    private val labUnitPattern =
        """U/L|IU/L|mg/dL|g/dL|mmol/L|mEq/L|K/uL|M/uL|ug/dL|µg/dL|ug/L|ng/mL|%|v|bpm|breaths/min|lbs|kg|mm"""

    private val knownLabRegex: Regex by lazy {
        val keys = knownLabAliases.keys
            .sortedByDescending { it.length }
            .joinToString("|") { Regex.escape(it) }
        Regex(
            """(?i)\b($keys)\b\s*(?:[:=\-]|is)?\s*(\d+(?:\.\d+)?)\s*($labUnitPattern)?(?:\s*(?:\(|\[|ref(?:erence)?[:\s]*)(\d+(?:\.\d+)?)\s*[-–to]+\s*(\d+(?:\.\d+)?)\s*(?:$labUnitPattern)?(?:\)|\])?)?"""
        )
    }

    private val vaccineKeywords = listOf(
        "rabies", "dhpp", "da2pp", "dapp", "bordetella", "leptospirosis", "lepto",
        "lyme", "influenza", "canine flu", "vaccine", "vaccination", "booster"
    )

    private val medicationKeywords = listOf(
        "mg", "ml", "tablet", "tab ", "chewable", "capsule", "bid", "sid", "tid",
        "q12h", "q24h", "twice daily", "once daily", "proin", "apoquel", "rimadyl",
        "carprofen", "gabapentin", "trazodone", "amoxicillin", "clavamox", "simparica",
        "heartgard", "nexgard", "vetmedin", "pimobendan", "furosemide", "hydrocodone",
        "temaril", "prednisone", "cerenia", "metronidazole", "dispensed"
    )

    private val diagnosisHeaders = listOf(
        "diagnoses", "diagnosis", "assessment", "clinical impression", "findings",
        "radiograph findings", "x-ray findings", "problem list", "impression"
    )

    private val vaccineHeaders = listOf(
        "vaccines", "vaccinations", "immunizations", "vaccines administered"
    )

    private val medicationHeaders = listOf(
        "medications", "prescriptions", "dispensed medications", "rx", "take home medications",
        "current medications", "medications dispensed"
    )

    private val summaryHeaders = listOf(
        "visit summary", "discharge summary", "discharge instructions", "plan",
        "recommendations", "client instructions", "notes", "radiology summary"
    )

    private val allSectionHeaders = diagnosisHeaders + vaccineHeaders + medicationHeaders + summaryHeaders + listOf(
        "labs", "lab results", "bloodwork", "chemistry", "hematology", "cbc", "urinalysis",
        "patient", "client", "vitals", "physical exam", "billing", "invoice"
    )

    fun parse(
        rawText: String,
        fileName: String,
        mimeType: String,
        fallbackEpochMs: Long = System.currentTimeMillis()
    ): ParsedVetClinicDocument {
        val cleanText = rawText.replace("\r\n", "\n").replace("\r", "\n").trim()
        val lines = cleanText.lines().map { it.trim() }.filter { it.isNotEmpty() }

        val sourceType = when {
            mimeType.startsWith("image/", ignoreCase = true) -> MedicalRecord.SOURCE_XRAY_IMAGE
            mimeType.equals("application/pdf", ignoreCase = true) || fileName.endsWith(".pdf", ignoreCase = true) ->
                MedicalRecord.SOURCE_VET_CLINIC_PDF
            else -> MedicalRecord.SOURCE_VET_CLINIC_TEXT
        }

        val hasRadiologyMention = sourceType == MedicalRecord.SOURCE_XRAY_IMAGE ||
            cleanText.contains(Regex("""(?i)\b(x-?ray|radiograph|thoracic|lateral\s+view|vd\s+view|ventrodorsal|vertebral\s+heart\s+score|\bvhs\b)\b"""))

        val visitDate = extractVisitDateEpochMs(cleanText) ?: fallbackEpochMs
        val title = extractTitle(lines, fileName, sourceType, hasRadiologyMention)
        val diagnoses = extractSection(lines, diagnosisHeaders)
            .ifBlank { extractMatchingLines(lines, listOf("diagnosis:", "diagnosed with", "murmur", "bronchitis", "tracheal", "mass", "growth", "incontinence", "uti", "cystitis")) }
        val vaccines = extractSection(lines, vaccineHeaders)
            .ifBlank { extractMatchingLines(lines, vaccineKeywords) }
        val medications = extractSection(lines, medicationHeaders)
            .ifBlank { extractMatchingLines(lines, medicationKeywords) }
        val summary = extractSection(lines, summaryHeaders)
            .ifBlank { buildFallbackSummary(lines, title, diagnoses, medications, hasRadiologyMention) }

        val labValues = extractLabValues(cleanText)

        return ParsedVetClinicDocument(
            sourceType = sourceType,
            title = title,
            visitDateEpochMs = visitDate,
            summary = summary,
            diagnosesText = diagnoses,
            vaccinesText = vaccines,
            medicationsText = medications,
            labValues = labValues,
            hasRadiologyMention = hasRadiologyMention
        )
    }

    fun extractVisitDateEpochMs(text: String): Long? {
        if (text.isBlank()) return null
        val labeled = labeledDateRegex.find(text)?.groupValues?.getOrNull(1)
        if (labeled != null) {
            parseDateString(labeled)?.let { return it }
        }
        val any = anyDateRegex.find(text)?.groupValues?.getOrNull(1)
        if (any != null) {
            parseDateString(any)?.let { return it }
        }
        return null
    }

    fun parseDateString(raw: String): Long? {
        val cleaned = raw.trim().replace("Sept ", "Sep ", ignoreCase = true)
        for (pattern in dateFormats) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    isLenient = false
                }.parse(cleaned)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    fun extractLabValues(text: String): List<ParsedLabReading> {
        if (text.isBlank()) return emptyList()
        val found = linkedMapOf<String, ParsedLabReading>()

        for (match in knownLabRegex.findAll(text)) {
            val rawName = match.groupValues[1].trim().uppercase(Locale.US)
            val numeric = match.groupValues[2].toDoubleOrNull() ?: continue
            val (canonicalName, defaultUnit) = knownLabAliases[rawName] ?: (rawName to "")
            val parsedUnit = match.groupValues.getOrNull(3)?.trim().orEmpty().ifBlank { defaultUnit }
            val refMin = match.groupValues.getOrNull(4)?.toDoubleOrNull()
            val refMax = match.groupValues.getOrNull(5)?.toDoubleOrNull()
            val refText = if (refMin != null && refMax != null) {
                "${formatCompactNumber(refMin)}-${formatCompactNumber(refMax)}" +
                    if (parsedUnit.isNotBlank()) " $parsedUnit" else ""
            } else {
                ""
            }

            found.putIfAbsent(
                canonicalName.lowercase(Locale.US),
                ParsedLabReading(
                    metricName = canonicalName,
                    numericValue = numeric,
                    unit = parsedUnit,
                    referenceMin = refMin,
                    referenceMax = refMax,
                    referenceRangeText = refText
                )
            )
        }

        return found.values.toList()
    }

    private fun extractTitle(
        lines: List<String>,
        fileName: String,
        sourceType: String,
        hasRadiologyMention: Boolean
    ): String {
        val headerLine = lines.firstOrNull { line ->
            line.length in 5..80 &&
                (line.contains("Vet Clinic", ignoreCase = true) ||
                    line.contains("Pet Hospital", ignoreCase = true) ||
                    line.contains("Animal Hospital", ignoreCase = true) ||
                    line.contains("Visit Summary", ignoreCase = true) ||
                    line.contains("Comprehensive Exam", ignoreCase = true) ||
                    line.contains("Wellness", ignoreCase = true) ||
                    line.contains("Radiology", ignoreCase = true) ||
                    line.contains("Diagnostic", ignoreCase = true) ||
                    line.contains("Lab Results", ignoreCase = true))
        }
        if (headerLine != null) return headerLine

        val cleanedFile = fileName
            .substringBeforeLast('.')
            .replace(Regex("[_-]+"), " ")
            .trim()
        if (cleanedFile.isNotBlank() && !cleanedFile.equals("medical record", ignoreCase = true)) {
            return cleanedFile
        }

        return when {
            sourceType == MedicalRecord.SOURCE_XRAY_IMAGE || hasRadiologyMention -> "Veterinary X-Ray / Radiology Record"
            sourceType == MedicalRecord.SOURCE_VET_CLINIC_PDF -> "Vet Clinic Visit Summary"
            else -> "Imported Veterinary Record"
        }
    }

    private fun extractSection(lines: List<String>, targetHeaders: List<String>): String {
        val collected = mutableListOf<String>()
        var capturing = false

        for (line in lines) {
            val lower = line.lowercase(Locale.US)
            val matchedTarget = targetHeaders.firstOrNull { header ->
                lower == header || lower.startsWith("$header:") || lower.startsWith("$header -")
            }

            if (matchedTarget != null) {
                capturing = true
                val inlineValue = line.substringAfter(':', "").trim()
                    .ifBlank { line.substringAfter('-', "").trim().takeIf { lower.startsWith("$matchedTarget -") }.orEmpty() }
                if (inlineValue.isNotBlank()) {
                    collected += inlineValue
                }
                continue
            }

            if (capturing) {
                val isNewSection = allSectionHeaders.any { header ->
                    lower == header || lower.startsWith("$header:") || lower.startsWith("$header -")
                }
                if (isNewSection) {
                    capturing = false
                } else {
                    collected += line
                    if (collected.size >= 8) {
                        capturing = false
                    }
                }
            }
        }

        return collected.distinct().joinToString("\n").trim()
    }

    private fun extractMatchingLines(lines: List<String>, keywords: List<String>): String {
        return lines
            .filter { line ->
                val lower = line.lowercase(Locale.US)
                keywords.any { kw -> lower.contains(kw) }
            }
            .distinct()
            .take(6)
            .joinToString("\n")
            .trim()
    }

    private fun buildFallbackSummary(
        lines: List<String>,
        title: String,
        diagnoses: String,
        medications: String,
        hasRadiologyMention: Boolean
    ): String {
        if (lines.isEmpty()) {
            return if (hasRadiologyMention) {
                "Imported radiograph/image attached. Tap 'Parse with AI' or add clinical findings."
            } else {
                ""
            }
        }
        val filtered = lines
            .filter { it != title && it !in diagnoses.lines() && it !in medications.lines() }
            .take(5)
        return filtered.joinToString("\n").take(600).trim()
    }

    private fun formatCompactNumber(value: Double): String {
        return if (value == value.toLong().toDouble()) {
            value.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
        }
    }
}
