package com.tapocdev.packpulse.data.medical

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.tapocdev.packpulse.data.local.entity.BathroomLog
import com.tapocdev.packpulse.data.local.entity.CoughLog
import com.tapocdev.packpulse.data.local.entity.MedicalRecord
import com.tapocdev.packpulse.data.repository.DogSummarySnapshot
import com.tapocdev.packpulse.data.settings.MeasurementUnitConverter
import com.tapocdev.packpulse.data.settings.UnitSystem
import com.tapocdev.packpulse.data.storage.DogMediaStorage
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class VetSummaryExportOptions(
    val recentDaysWindow: Int? = 30
) {
    fun windowLabel(): String = when (recentDaysWindow) {
        null -> "All Recorded History"
        else -> "Last $recentDaysWindow Days (Recent Logs)"
    }
}

data class VetSummaryGeneratedReport(
    val pdfFile: File,
    val shareUri: Uri,
    val plainTextSummary: String,
    val pageCount: Int,
    val dogName: String
)

object VetSummaryPdfGenerator {

    private const val PAGE_WIDTH = 612 // US Letter 8.5 in @ 72 dpi
    private const val PAGE_HEIGHT = 792 // US Letter 11 in @ 72 dpi
    private const val MARGIN_X = 40f
    private const val CONTENT_WIDTH = PAGE_WIDTH - MARGIN_X * 2
    private const val TOP_Y = 44f
    private const val FOOTER_Y = PAGE_HEIGHT - 28f
    private const val MAX_CONTENT_Y = PAGE_HEIGHT - 54f
    private const val ONE_DAY_MS = 86_400_000L

    private val dateTimeFormat: SimpleDateFormat
        get() = SimpleDateFormat("MMM d, yyyy h:mm a", Locale.US)

    private val dateOnlyFormat: SimpleDateFormat
        get() = SimpleDateFormat("MMM d, yyyy", Locale.US)

    suspend fun generatePdf(
        context: Context,
        snapshot: DogSummarySnapshot,
        unitSystem: UnitSystem = UnitSystem.METRIC,
        options: VetSummaryExportOptions = VetSummaryExportOptions(),
        generatedAtEpochMs: Long = System.currentTimeMillis(),
        outputFileOverride: File? = null
    ): VetSummaryGeneratedReport = withContext(Dispatchers.IO) {
        val outputFile = outputFileOverride ?: DogMediaStorage.createVetSummaryExportFile(
            context = context,
            dogName = snapshot.dog.name,
            timestampEpochMs = generatedAtEpochMs
        )
        outputFile.parentFile?.mkdirs()

        val plainText = buildPlainTextSummary(
            snapshot = snapshot,
            unitSystem = unitSystem,
            options = options,
            generatedAtEpochMs = generatedAtEpochMs
        )

        val generatedPages = try {
            renderWithAndroidPdfDocument(
                snapshot = snapshot,
                unitSystem = unitSystem,
                options = options,
                generatedAtEpochMs = generatedAtEpochMs,
                outputFile = outputFile
            )
        } catch (_: Throwable) {
            // Fallback when Android native PdfDocument is unavailable (e.g., host JVM / Robolectric)
            writeFallbackPdf14(
                plainText = plainText,
                outputFile = outputFile
            )
        }

        val shareUri = runCatching {
            DogMediaStorage.getShareableUri(context, outputFile)
        }.getOrElse {
            Uri.fromFile(outputFile)
        }

        VetSummaryGeneratedReport(
            pdfFile = outputFile,
            shareUri = shareUri,
            plainTextSummary = plainText,
            pageCount = generatedPages,
            dogName = snapshot.dog.name
        )
    }

    private fun renderWithAndroidPdfDocument(
        snapshot: DogSummarySnapshot,
        unitSystem: UnitSystem,
        options: VetSummaryExportOptions,
        generatedAtEpochMs: Long,
        outputFile: File
    ): Int {
        val pdfDocument = PdfDocument()
        try {
            val writer = PdfPageWriter(pdfDocument, snapshot.dog.name, generatedAtEpochMs)
            writer.drawHeaderBanner(
                dogName = snapshot.dog.name,
                breed = snapshot.dog.breed,
                windowLabel = options.windowLabel(),
                generatedAtEpochMs = generatedAtEpochMs
            )

            // 1. Dog Profile & Measurements
            writer.drawSectionHeader("1. Patient Profile & Vitals")
            val weightText = snapshot.dog.weightKg?.let {
                MeasurementUnitConverter.formatWeight(it, unitSystem)
            } ?: "Not recorded"
            val heightText = snapshot.dog.heightCm?.let {
                MeasurementUnitConverter.formatHeight(it, unitSystem)
            } ?: "Not recorded"
            writer.drawKeyValue("Patient Name", snapshot.dog.name)
            writer.drawKeyValue("Breed", snapshot.dog.breed.ifBlank { "Unspecified" })
            writer.drawKeyValue("Current Weight", weightText)
            writer.drawKeyValue("Current Height", heightText)
            if (snapshot.dog.notes.isNotBlank()) {
                writer.drawKeyValue("Care Focus / Notes", snapshot.dog.notes)
            }
            if (snapshot.measurements.isNotEmpty()) {
                writer.drawSubHeader("Recent Body & Growth Measurements")
                snapshot.measurements.take(8).forEach { m ->
                    val parts = buildList {
                        m.weightKg?.let { add("Weight: ${MeasurementUnitConverter.formatWeight(it, unitSystem)}") }
                        m.heightCm?.let { add("Height: ${MeasurementUnitConverter.formatHeight(it, unitSystem)}") }
                        if (m.measurementLabel.isNotBlank()) {
                            val formattedFit = m.canonicalLengthCm?.let {
                                MeasurementUnitConverter.formatFineLength(it, unitSystem)
                            } ?: m.measurementValue
                            if (formattedFit.isNotBlank()) {
                                add("${m.measurementLabel}: $formattedFit")
                            }
                        }
                        if (m.notes.isNotBlank()) add(m.notes)
                    }
                    writer.drawBullet("${dateOnlyFormat.format(Date(m.timestampEpochMs))} — ${parts.joinToString(" | ")}")
                }
            }

            // 2. Medications
            writer.drawSectionHeader("2. Medications & Dosing Schedule")
            if (snapshot.medications.isEmpty()) {
                writer.drawBody("No medications recorded.")
            } else {
                val recentDoseCutoff = generatedAtEpochMs - ONE_DAY_MS * 7
                snapshot.medications.forEach { med ->
                    val status = if (med.active) "Active" else "Paused"
                    val dosesLast7Days = snapshot.medicationDoseLogs.count {
                        it.medicationId == med.id && it.timestampEpochMs >= recentDoseCutoff
                    }
                    val headline = "${med.medicationName} — ${med.dosage.ifBlank { "Dosage unspecified" }} (${med.formattedScheduleSummary()}) [$status]"
                    writer.drawBullet(headline, bold = true)
                    val details = buildList {
                        if (med.scheduleNotes.isNotBlank()) add("Schedule: ${med.scheduleNotes}")
                        add("Logged doses (last 7 days): $dosesLast7Days")
                    }.joinToString(" | ")
                    writer.drawIndentedNote(details)
                }
            }

            val cutoffMs = options.recentDaysWindow?.let { days ->
                generatedAtEpochMs - ONE_DAY_MS * days
            }

            // 3. Recent Urinary / Bathroom Logs
            val recentBathroom = snapshot.bathroomLogs
                .filter { cutoffMs == null || it.timestampEpochMs >= cutoffMs }
                .sortedByDescending { it.timestampEpochMs }
            writer.drawSectionHeader("3. Recent Bathroom / Urinary Logs (${recentBathroom.size})")
            if (recentBathroom.isEmpty()) {
                writer.drawBody("No bathroom logs recorded in selected timeframe.")
            } else {
                val normalCount = recentBathroom.count { it.bathroomType == BathroomLog.TYPE_NORMAL_URINATION }
                val frequentCount = recentBathroom.count { it.bathroomType == BathroomLog.TYPE_FREQUENT_SMALL_VOLUME }
                val accidentCount = recentBathroom.count { it.bathroomType == BathroomLog.TYPE_ACCIDENT }
                val bowelCount = recentBathroom.count { it.bathroomType == BathroomLog.TYPE_BOWEL_MOVEMENT }
                writer.drawBody(
                    "Summary: Normal Urination: $normalCount  |  Frequent/Small: $frequentCount  |  Accidents: $accidentCount  |  Bowel Movements: $bowelCount",
                    bold = true
                )
                recentBathroom.take(25).forEach { log ->
                    val noteSuffix = if (log.notes.isNotBlank()) " — ${log.notes}" else ""
                    writer.drawBullet(
                        "${dateTimeFormat.format(Date(log.timestampEpochMs))}  •  ${formatBathroomLabel(log.bathroomType)}$noteSuffix"
                    )
                }
                if (recentBathroom.size > 25) {
                    writer.drawIndentedNote("... plus ${recentBathroom.size - 25} earlier bathroom entries in timeframe.")
                }
            }

            // 4. Recent Cough & Fatigue Logs
            val recentCoughs = snapshot.coughLogs
                .filter { cutoffMs == null || it.timestampEpochMs >= cutoffMs }
                .sortedByDescending { it.timestampEpochMs }
            writer.drawSectionHeader("4. Recent Cough & Fatigue Episodes (${recentCoughs.size})")
            if (recentCoughs.isEmpty()) {
                writer.drawBody("No coughing or fatigue episodes recorded in selected timeframe.")
            } else {
                val severeCount = recentCoughs.count { it.fatigueLevel == CoughLog.FATIGUE_SEVERE }
                val modCount = recentCoughs.count { it.fatigueLevel == CoughLog.FATIGUE_MODERATE }
                val mildCount = recentCoughs.count { it.fatigueLevel == CoughLog.FATIGUE_MILD }
                writer.drawBody(
                    "Fatigue breakdown: Mild: $mildCount  |  Moderate: $modCount  |  Severe: $severeCount",
                    bold = true
                )
                recentCoughs.take(25).forEach { log ->
                    val tagPart = if (log.episodeTag.isNotBlank()) " [${log.episodeTag}]" else ""
                    val notePart = if (log.notes.isNotBlank()) " — ${log.notes}" else ""
                    writer.drawBullet(
                        "${dateTimeFormat.format(Date(log.timestampEpochMs))}  •  Fatigue: ${formatFatigueLabel(log.fatigueLevel)}$tagPart$notePart"
                    )
                }
                if (recentCoughs.size > 25) {
                    writer.drawIndentedNote("... plus ${recentCoughs.size - 25} earlier cough entries in timeframe.")
                }
            }

            // 5. Growth Photo Log Dates
            val growthPhotos = snapshot.growthPhotos.sortedByDescending { it.timestampEpochMs }
            writer.drawSectionHeader("5. Facial Growth Photo Log Dates (${growthPhotos.size})")
            if (growthPhotos.isEmpty()) {
                writer.drawBody("No growth comparison photos recorded.")
            } else {
                val oldest = dateOnlyFormat.format(Date(growthPhotos.last().timestampEpochMs))
                val newest = dateOnlyFormat.format(Date(growthPhotos.first().timestampEpochMs))
                writer.drawBody("Chronological span: $oldest to $newest (${growthPhotos.size} total photos captured)", bold = true)
                growthPhotos.take(20).forEach { photo ->
                    val note = if (photo.notes.isNotBlank()) " — ${photo.notes}" else ""
                    val fileName = photo.photoPath.substringAfterLast('/').ifBlank { "stored photo" }
                    writer.drawBullet("${dateTimeFormat.format(Date(photo.timestampEpochMs))} ($fileName)$note")
                }
            }

            // 6. Medical Records (Vet Clinic & Radiology)
            val records = snapshot.medicalRecords.sortedByDescending { it.visitDateEpochMs }
            writer.drawSectionHeader("6. Medical Records & Vet Clinic Visits (${records.size})")
            if (records.isEmpty()) {
                writer.drawBody("No medical records imported or logged yet.")
            } else {
                records.forEach { rec ->
                    val dateStr = dateOnlyFormat.format(Date(rec.visitDateEpochMs))
                    val xrays = rec.xrayImagePaths().size
                    val xraySuffix = if (xrays > 0) " • $xrays X-ray(s)" else ""
                    writer.drawBullet(
                        "$dateStr — ${rec.title.ifBlank { "Medical Record" }} [${formatSourceLabel(rec.sourceType)}$xraySuffix]",
                        bold = true
                    )
                    if (rec.diagnosesText.isNotBlank()) {
                        writer.drawIndentedNote("Diagnoses: ${rec.diagnosesText.replace("\n", "; ")}")
                    }
                    if (rec.vaccinesText.isNotBlank()) {
                        writer.drawIndentedNote("Vaccines: ${rec.vaccinesText.replace("\n", "; ")}")
                    }
                    if (rec.medicationsText.isNotBlank()) {
                        writer.drawIndentedNote("Medications: ${rec.medicationsText.replace("\n", "; ")}")
                    }
                    if (rec.summary.isNotBlank()) {
                        writer.drawIndentedNote("Summary: ${rec.summary.replace("\n", " ")}")
                    }
                    if (rec.originalFileName.isNotBlank()) {
                        writer.drawIndentedNote("Retained file: ${rec.originalFileName}")
                    }
                }
            }

            // 7. Lab Value Trends
            if (snapshot.labValues.isNotEmpty()) {
                writer.drawSectionHeader("7. Parsed Lab Values Over Time (${snapshot.labValues.size} readings)")
                val grouped = snapshot.labValues
                    .groupBy { it.metricName }
                    .toSortedMap(String.CASE_INSENSITIVE_ORDER)
                grouped.forEach { (metric, readings) ->
                    val ordered = readings.sortedBy { it.measuredAtEpochMs }
                    val seriesText = ordered.joinToString(" -> ") { r ->
                        val flag = if (r.isOutOfRange()) "*" else ""
                        "${dateOnlyFormat.format(Date(r.measuredAtEpochMs))}: ${r.formattedValue()}$flag"
                    }
                    val refSuffix = ordered.lastOrNull()?.referenceRangeText
                        ?.takeIf { it.isNotBlank() }
                        ?.let { " (Ref: $it)" }
                        .orEmpty()
                    writer.drawBullet("$metric$refSuffix: $seriesText")
                }
            }

            writer.finishCurrentPage()
            FileOutputStream(outputFile).use { out ->
                pdfDocument.writeTo(out)
            }
            return writer.pageNumber
        } finally {
            pdfDocument.close()
        }
    }

    private fun writeFallbackPdf14(
        plainText: String,
        outputFile: File
    ): Int {
        val wrappedLines = plainText.lines().flatMap { line ->
            if (line.length <= 86) listOf(line)
            else line.chunked(86)
        }
        val linesPerPage = 48
        val pages = wrappedLines.chunked(linesPerPage).ifEmpty { listOf(listOf("PackPulse Vet Summary")) }

        // Object numbering: 1=Catalog, 2=Pages, 3=Font, then pairs of (Page, Content) starting at 4
        val objects = mutableListOf<String>()
        val pageObjIds = pages.indices.map { 4 + it * 2 }
        objects += "<< /Type /Catalog /Pages 2 0 R >>"
        objects += "<< /Type /Pages /Kids [${pageObjIds.joinToString(" ") { "$it 0 R" }}] /Count ${pages.size} >>"
        objects += "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>"

        pages.forEachIndexed { pageIdx, pageLines ->
            val contentObjId = 5 + pageIdx * 2
            objects += "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $PAGE_WIDTH $PAGE_HEIGHT] /Resources << /Font << /F1 3 0 R >> >> /Contents $contentObjId 0 R >>"
            val streamContent = buildString {
                appendLine("BT")
                appendLine("/F1 10 Tf")
                appendLine("40 750 Td")
                appendLine("14 TL")
                pageLines.forEachIndexed { idx, line ->
                    val escaped = escapePdfText(line)
                    if (idx == 0) {
                        appendLine("($escaped) Tj")
                    } else {
                        appendLine("T* ($escaped) Tj")
                    }
                }
                appendLine("ET")
            }
            objects += "<< /Length ${streamContent.toByteArray(Charsets.ISO_8859_1).size} >>\nstream\n${streamContent}endstream"
        }

        val pdfBytes = java.io.ByteArrayOutputStream()
        fun writeAscii(s: String) = pdfBytes.write(s.toByteArray(Charsets.ISO_8859_1))

        writeAscii("%PDF-1.4\n")
        val offsets = mutableListOf<Int>()
        objects.forEachIndexed { idx, body ->
            offsets += pdfBytes.size()
            writeAscii("${idx + 1} 0 obj\n$body\nendobj\n")
        }
        val xrefPos = pdfBytes.size()
        writeAscii("xref\n0 ${objects.size + 1}\n")
        writeAscii("0000000000 65535 f \n")
        offsets.forEach { offset ->
            writeAscii(String.format(Locale.US, "%010d 00000 n \n", offset))
        }
        writeAscii("trailer\n<< /Size ${objects.size + 1} /Root 1 0 R >>\nstartxref\n$xrefPos\n%%EOF")

        FileOutputStream(outputFile).use { it.write(pdfBytes.toByteArray()) }
        return pages.size
    }

    private fun escapePdfText(input: String): String {
        val sb = StringBuilder(input.length)
        for (c in input) {
            when (c) {
                '\\' -> sb.append("\\\\")
                '(' -> sb.append("\\(")
                ')' -> sb.append("\\)")
                else -> if (c.code in 32..126) sb.append(c) else sb.append(' ')
            }
        }
        return sb.toString()
    }

    fun buildPlainTextSummary(
        snapshot: DogSummarySnapshot,
        unitSystem: UnitSystem = UnitSystem.METRIC,
        options: VetSummaryExportOptions = VetSummaryExportOptions(),
        generatedAtEpochMs: Long = System.currentTimeMillis()
    ): String {
        val cutoffMs = options.recentDaysWindow?.let { days ->
            generatedAtEpochMs - ONE_DAY_MS * days
        }
        val recentBathroom = snapshot.bathroomLogs
            .filter { cutoffMs == null || it.timestampEpochMs >= cutoffMs }
            .sortedByDescending { it.timestampEpochMs }
        val recentCoughs = snapshot.coughLogs
            .filter { cutoffMs == null || it.timestampEpochMs >= cutoffMs }
            .sortedByDescending { it.timestampEpochMs }
        val growthPhotos = snapshot.growthPhotos.sortedByDescending { it.timestampEpochMs }
        val records = snapshot.medicalRecords.sortedByDescending { it.visitDateEpochMs }

        return buildString {
            appendLine("PACKPULSE VETERINARY VISIT SUMMARY")
            appendLine("Generated: ${dateTimeFormat.format(Date(generatedAtEpochMs))}")
            appendLine("Window: ${options.windowLabel()}")
            appendLine()
            appendLine("PATIENT PROFILE")
            appendLine("Name: ${snapshot.dog.name}")
            appendLine("Breed: ${snapshot.dog.breed.ifBlank { "Unspecified" }}")
            appendLine(
                "Weight: ${
                    snapshot.dog.weightKg?.let { MeasurementUnitConverter.formatWeight(it, unitSystem) }
                        ?: "Not recorded"
                }"
            )
            appendLine(
                "Height: ${
                    snapshot.dog.heightCm?.let { MeasurementUnitConverter.formatHeight(it, unitSystem) }
                        ?: "Not recorded"
                }"
            )
            if (snapshot.dog.notes.isNotBlank()) {
                appendLine("Notes: ${snapshot.dog.notes}")
            }
            appendLine()
            appendLine("MEDICATIONS (${snapshot.medications.size})")
            if (snapshot.medications.isEmpty()) {
                appendLine("- None")
            } else {
                snapshot.medications.forEach { med ->
                    val status = if (med.active) "Active" else "Paused"
                    appendLine("- ${med.medicationName} | ${med.dosage} | ${med.formattedScheduleSummary()} [$status] ${med.scheduleNotes}".trim())
                }
            }
            appendLine()
            appendLine("RECENT BATHROOM LOGS (${recentBathroom.size})")
            recentBathroom.take(25).forEach { log ->
                appendLine("- ${dateTimeFormat.format(Date(log.timestampEpochMs))}: ${formatBathroomLabel(log.bathroomType)} ${log.notes}".trim())
            }
            appendLine()
            appendLine("RECENT COUGH & FATIGUE LOGS (${recentCoughs.size})")
            recentCoughs.take(25).forEach { log ->
                appendLine("- ${dateTimeFormat.format(Date(log.timestampEpochMs))}: Fatigue=${formatFatigueLabel(log.fatigueLevel)} ${log.episodeTag} ${log.notes}".trim())
            }
            appendLine()
            appendLine("GROWTH PHOTO DATES (${growthPhotos.size})")
            growthPhotos.forEach { photo ->
                appendLine("- ${dateTimeFormat.format(Date(photo.timestampEpochMs))}: ${photo.notes}".trim())
            }
            appendLine()
            appendLine("MEDICAL RECORDS (${records.size})")
            records.forEach { rec ->
                appendLine("- ${dateOnlyFormat.format(Date(rec.visitDateEpochMs))} | ${rec.title} (${formatSourceLabel(rec.sourceType)})")
                if (rec.diagnosesText.isNotBlank()) appendLine("  Diagnoses: ${rec.diagnosesText.replace("\n", "; ")}")
                if (rec.vaccinesText.isNotBlank()) appendLine("  Vaccines: ${rec.vaccinesText.replace("\n", "; ")}")
                if (rec.medicationsText.isNotBlank()) appendLine("  Medications: ${rec.medicationsText.replace("\n", "; ")}")
                if (rec.summary.isNotBlank()) appendLine("  Summary: ${rec.summary.replace("\n", " ")}")
            }
            if (snapshot.labValues.isNotEmpty()) {
                appendLine()
                appendLine("LAB VALUE TRENDS (${snapshot.labValues.size})")
                snapshot.labValues.groupBy { it.metricName }.forEach { (metric, readings) ->
                    val joined = readings.sortedBy { it.measuredAtEpochMs }.joinToString(", ") { r ->
                        "${dateOnlyFormat.format(Date(r.measuredAtEpochMs))}=${r.formattedValue()}"
                    }
                    appendLine("- $metric: $joined")
                }
            }
        }.trim()
    }

    fun createSharePdfIntent(
        context: Context,
        report: VetSummaryGeneratedReport
    ): Intent {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_SUBJECT, "PackPulse Vet Summary — ${report.dogName}")
            putExtra(Intent.EXTRA_TEXT, "Attached is the PackPulse veterinary visit summary PDF for ${report.dogName}.")
            putExtra(Intent.EXTRA_STREAM, report.shareUri)
            clipData = ClipData.newRawUri("Vet Summary PDF", report.shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(shareIntent, "Share Vet Summary for ${report.dogName}")
    }

    fun createViewFileIntent(
        context: Context,
        localFilePath: String,
        mimeType: String
    ): Intent? {
        val file = File(localFilePath)
        if (!file.exists() || !file.isFile) return null
        val uri = runCatching { DogMediaStorage.getShareableUri(context, file) }.getOrNull() ?: return null
        val effectiveMime = mimeType.ifBlank { DogMediaStorage.inferMimeTypeFromFileName(file.name) }
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, effectiveMime)
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun formatBathroomLabel(type: String): String = when (type) {
        BathroomLog.TYPE_NORMAL_URINATION -> "Normal Urination"
        BathroomLog.TYPE_FREQUENT_SMALL_VOLUME -> "Frequent / Small Volume"
        BathroomLog.TYPE_ACCIDENT -> "Urinary Accident"
        BathroomLog.TYPE_BOWEL_MOVEMENT -> "Bowel Movement"
        else -> type
    }

    private fun formatFatigueLabel(level: String): String = when (level) {
        CoughLog.FATIGUE_NONE -> "None"
        CoughLog.FATIGUE_MILD -> "Mild"
        CoughLog.FATIGUE_MODERATE -> "Moderate"
        CoughLog.FATIGUE_SEVERE -> "Severe"
        else -> level
    }

    private fun formatSourceLabel(sourceType: String): String = when (MedicalRecord.normalizeSourceType(sourceType)) {
        MedicalRecord.SOURCE_VET_CLINIC_PDF -> "Vet Clinic PDF"
        MedicalRecord.SOURCE_VET_CLINIC_TEXT -> "Vet Clinic Document"
        MedicalRecord.SOURCE_XRAY_IMAGE -> "X-Ray / Radiograph"
        MedicalRecord.SOURCE_VET_SUMMARY -> "Vet Summary"
        MedicalRecord.SOURCE_MANUAL -> "Manual Note"
        else -> sourceType
    }

    private class PdfPageWriter(
        private val document: PdfDocument,
        private val dogName: String,
        private val generatedAtEpochMs: Long
    ) {
        var pageNumber: Int = 0
            private set

        private var currentPage: PdfDocument.Page? = null
        private var currentY: Float = TOP_Y

        private val bannerBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(31, 95, 91) // Deep clinical teal
            style = Paint.Style.FILL
        }
        private val bannerTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val bannerSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(225, 242, 240)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        private val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(31, 95, 91)
            textSize = 12.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(55, 71, 79)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(33, 33, 33)
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        private val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(26, 26, 26)
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        private val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(97, 97, 97)
            textSize = 9.2f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        private val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(205, 222, 220)
            strokeWidth = 1f
        }

        init {
            startNewPage()
        }

        private fun startNewPage() {
            finishCurrentPage()
            pageNumber++
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            currentPage = document.startPage(pageInfo)
            currentY = TOP_Y
        }

        fun finishCurrentPage() {
            val page = currentPage ?: return
            val canvas = page.canvas
            canvas.drawLine(MARGIN_X, FOOTER_Y - 12f, PAGE_WIDTH - MARGIN_X, FOOTER_Y - 12f, dividerPaint)
            canvas.drawText(
                "PackPulse Vet Summary • $dogName • Generated ${dateOnlyFormat.format(Date(generatedAtEpochMs))}",
                MARGIN_X,
                FOOTER_Y,
                mutedPaint
            )
            val pageLabel = "Page $pageNumber"
            val labelWidth = mutedPaint.measureText(pageLabel)
            canvas.drawText(pageLabel, PAGE_WIDTH - MARGIN_X - labelWidth, FOOTER_Y, mutedPaint)
            document.finishPage(page)
            currentPage = null
        }

        private fun ensureSpace(neededHeight: Float) {
            if (currentY + neededHeight > MAX_CONTENT_Y) {
                startNewPage()
            }
        }

        fun drawHeaderBanner(
            dogName: String,
            breed: String,
            windowLabel: String,
            generatedAtEpochMs: Long
        ) {
            val canvas = currentPage?.canvas ?: return
            val bannerHeight = 70f
            canvas.drawRoundRect(
                MARGIN_X,
                currentY - 10f,
                PAGE_WIDTH - MARGIN_X,
                currentY - 10f + bannerHeight,
                8f,
                8f,
                bannerBgPaint
            )
            canvas.drawText("PackPulse — Veterinary Visit Summary", MARGIN_X + 14f, currentY + 14f, bannerTitlePaint)
            val sub1 = "$dogName${if (breed.isNotBlank()) " ($breed)" else ""}  •  $windowLabel"
            val sub2 = "Generated ${dateTimeFormat.format(Date(generatedAtEpochMs))}"
            canvas.drawText(sub1, MARGIN_X + 14f, currentY + 34f, bannerSubPaint)
            canvas.drawText(sub2, MARGIN_X + 14f, currentY + 50f, bannerSubPaint)
            currentY += bannerHeight + 10f
        }

        fun drawSectionHeader(title: String) {
            ensureSpace(32f)
            currentY += 10f
            val canvas = currentPage?.canvas ?: return
            canvas.drawText(title, MARGIN_X, currentY, sectionPaint)
            currentY += 5f
            canvas.drawLine(MARGIN_X, currentY, PAGE_WIDTH - MARGIN_X, currentY, dividerPaint)
            currentY += 14f
        }

        fun drawSubHeader(title: String) {
            ensureSpace(20f)
            currentY += 4f
            currentPage?.canvas?.drawText(title, MARGIN_X, currentY, subHeaderPaint)
            currentY += 13f
        }

        fun drawKeyValue(key: String, value: String) {
            drawWrappedText("$key: $value", MARGIN_X, CONTENT_WIDTH, bodyPaint, lineHeight = 13.5f)
        }

        fun drawBody(text: String, bold: Boolean = false) {
            drawWrappedText(
                text = text,
                startX = MARGIN_X,
                maxWidth = CONTENT_WIDTH,
                paint = if (bold) bodyBoldPaint else bodyPaint,
                lineHeight = 13.5f
            )
            currentY += 2f
        }

        fun drawBullet(text: String, bold: Boolean = false) {
            drawWrappedText(
                text = "• $text",
                startX = MARGIN_X + 6f,
                maxWidth = CONTENT_WIDTH - 6f,
                paint = if (bold) bodyBoldPaint else bodyPaint,
                lineHeight = 13.5f
            )
            currentY += 2f
        }

        fun drawIndentedNote(text: String) {
            drawWrappedText(
                text = text,
                startX = MARGIN_X + 18f,
                maxWidth = CONTENT_WIDTH - 18f,
                paint = mutedPaint,
                lineHeight = 12.5f
            )
            currentY += 2f
        }

        private fun drawWrappedText(
            text: String,
            startX: Float,
            maxWidth: Float,
            paint: Paint,
            lineHeight: Float
        ) {
            val lines = wrapText(text, maxWidth, paint)
            for (line in lines) {
                ensureSpace(lineHeight + 2f)
                currentPage?.canvas?.drawText(line, startX, currentY, paint)
                currentY += lineHeight
            }
        }

        private fun wrapText(text: String, maxWidth: Float, paint: Paint): List<String> {
            val result = mutableListOf<String>()
            val paragraphs = text.split("\n")
            for (paragraph in paragraphs) {
                val words = paragraph.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
                if (words.isEmpty()) continue
                var currentLine = StringBuilder()
                for (word in words) {
                    val candidate = if (currentLine.isEmpty()) word else "$currentLine $word"
                    if (paint.measureText(candidate) <= maxWidth) {
                        currentLine = StringBuilder(candidate)
                    } else {
                        if (currentLine.isNotEmpty()) {
                            result += currentLine.toString()
                            currentLine = StringBuilder(word)
                        } else {
                            // Hard-break very long single token
                            var remaining = word
                            while (remaining.isNotEmpty()) {
                                val count = paint.breakText(remaining, true, maxWidth, null).coerceAtLeast(1)
                                result += remaining.substring(0, count)
                                remaining = remaining.substring(count)
                            }
                            currentLine = StringBuilder()
                        }
                    }
                }
                if (currentLine.isNotEmpty()) {
                    result += currentLine.toString()
                }
            }
            return result
        }
    }
}
