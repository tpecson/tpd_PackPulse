package com.tapocdev.packpulse

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.tapocdev.packpulse.data.local.PackPulseDatabase
import com.tapocdev.packpulse.data.local.entity.BathroomLog
import com.tapocdev.packpulse.data.local.entity.CoughLog
import com.tapocdev.packpulse.data.local.entity.GrowthPhotoLog
import com.tapocdev.packpulse.data.local.entity.MedicalLabValue
import com.tapocdev.packpulse.data.local.entity.MedicalRecord
import com.tapocdev.packpulse.data.medical.MedicalRecordAiParseResult
import com.tapocdev.packpulse.data.medical.MedicalRecordAiParser
import com.tapocdev.packpulse.data.medical.VetClinicDocumentImporter
import com.tapocdev.packpulse.data.medical.VetClinicRecordParser
import com.tapocdev.packpulse.data.medical.VetClinicTextExtractor
import com.tapocdev.packpulse.data.medical.GeminiMedicalRecordAiParser
import com.tapocdev.packpulse.data.medical.VetSummaryExportOptions
import com.tapocdev.packpulse.data.medical.VetSummaryPdfGenerator
import com.tapocdev.packpulse.data.repository.PackPulseRepository
import com.tapocdev.packpulse.data.settings.UnitSystem
import com.tapocdev.packpulse.ui.components.buildLabMetricSeries
import com.tapocdev.packpulse.ui.components.buildXrayTimelineItems
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.zip.Deflater
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class VetClinicMedicalAndExportTest {

    private lateinit var context: Context
    private lateinit var database: PackPulseDatabase
    private lateinit var repository: PackPulseRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, PackPulseDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = PackPulseRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun vetClinicTextExtractor_extractsUncompressedAndFlateCompressedPdfTextAndEmbeddedJpeg() {
        val rawStream = """
            BT
            /F1 12 Tf
            (Vet Clinic Visit Summary) Tj
            T*
            (Visit Date: 03/15/2026) Tj
            T*
            [(ALH: ) -150 (54 U/L (10-90))] TJ
            ET
        """.trimIndent().toByteArray(StandardCharsets.ISO_8859_1)

        // Compress with zlib/FlateDecode
        val deflater = Deflater()
        deflater.setInput(rawStream)
        deflater.finish()
        val compressedOut = ByteArrayOutputStream()
        val buf = ByteArray(1024)
        while (!deflater.finished()) {
            val count = deflater.deflate(buf)
            compressedOut.write(buf, 0, count)
        }
        deflater.end()
        val compressedBytes = compressedOut.toByteArray()

        // Fake 12KB JPEG payload starting with FFD8 and ending with FFD9
        val fakeJpeg = ByteArray(12_000) { 0x42 }
        fakeJpeg[0] = 0xFF.toByte()
        fakeJpeg[1] = 0xD8.toByte()
        fakeJpeg[fakeJpeg.lastIndex - 1] = 0xFF.toByte()
        fakeJpeg[fakeJpeg.lastIndex] = 0xD9.toByte()

        val pdfOut = ByteArrayOutputStream()
        pdfOut.write("%PDF-1.4\n".toByteArray(StandardCharsets.ISO_8859_1))
        pdfOut.write("1 0 obj\n<< /Filter /FlateDecode >>\nstream\n".toByteArray(StandardCharsets.ISO_8859_1))
        pdfOut.write(compressedBytes)
        pdfOut.write("\nendstream\nendobj\n".toByteArray(StandardCharsets.ISO_8859_1))
        pdfOut.write("2 0 obj\n<< /Subtype /Image /Filter /DCTDecode >>\nstream\n".toByteArray(StandardCharsets.ISO_8859_1))
        pdfOut.write(fakeJpeg)
        pdfOut.write("\nendstream\nendobj\n%%EOF".toByteArray(StandardCharsets.ISO_8859_1))

        val pdfBytes = pdfOut.toByteArray()
        val extracted = VetClinicTextExtractor.extractTextFromPdfBytes(pdfBytes)
        assertTrue(extracted.contains("Vet Clinic Visit Summary"))
        assertTrue(extracted.contains("03/15/2026"))
        assertTrue(extracted.contains("54 U/L"))

        val extractedImages = VetClinicTextExtractor.extractPdfEmbeddedJpegs(pdfBytes)
        assertEquals(1, extractedImages.size)
        assertEquals(fakeJpeg.size, extractedImages.first().size)
    }

    @Test
    fun vetClinicRecordParser_extractsVisitDateDiagnosesVaccinesMedicationsAndLabs() {
        val sampleText = """
            Vet Clinic - Comprehensive Exam & Lab Panel
            Visit Date: 04/12/2026
            Patient: Bella

            Diagnoses:
            Mild urinary sphincter incontinence
            Thoracic radiograph shows normal lung fields

            Vaccines:
            Rabies 3-Year Booster
            Bordetella Intranasal

            Medications:
            Proin 25 mg chewable tablet BID with meals

            Lab Results:
            ALH: 48 U/L (10-90 U/L)
            ALP: 245 U/L (23-212 U/L)
            BUN: 19 mg/dL (7-27 mg/dL)
            Creatinine: 1.1 mg/dL (0.5-1.8 mg/dL)
            VHS: 10.2 v (8.7-10.7 v)

            Discharge Summary:
            Continue Proin twice daily and recheck liver enzymes in 6 months.
        """.trimIndent()

        val parsed = VetClinicRecordParser.parse(
            rawText = sampleText,
            fileName = "VetClinic_Bella_Apr2026.pdf",
            mimeType = "application/pdf",
            fallbackEpochMs = 1_700_000_000_000L
        )

        assertEquals(MedicalRecord.SOURCE_VET_CLINIC_PDF, parsed.sourceType)
        assertTrue(parsed.title.contains("Vet Clinic", ignoreCase = true))
        assertTrue(parsed.visitDateEpochMs != 1_700_000_000_000L)
        assertTrue(parsed.diagnosesText.contains("incontinence", ignoreCase = true))
        assertTrue(parsed.vaccinesText.contains("Rabies", ignoreCase = true))
        assertTrue(parsed.medicationsText.contains("Proin", ignoreCase = true))
        assertTrue(parsed.hasRadiologyMention)
        assertTrue(parsed.labValues.size >= 5)

        val alh = parsed.labValues.find { it.metricName == "ALH" }
        assertNotNull(alh)
        assertEquals(48.0, alh!!.numericValue, 0.01)
        assertEquals("U/L", alh.unit)
        assertEquals(10.0, alh.referenceMin!!, 0.01)
        assertEquals(90.0, alh.referenceMax!!, 0.01)

        val alp = parsed.labValues.find { it.metricName == "ALP" }
        assertNotNull(alp)
        assertEquals(245.0, alp!!.numericValue, 0.01)
        val alpEntity = parsed.toMedicalLabValues(dogId = 1L).first { it.metricName == "ALP" }
        assertTrue(alpEntity.isOutOfRange())
    }

    @Test
    fun geminiMedicalRecordAiParser_parsesStructuredJsonAndMergesWithLocalDraft() {
        val mockResponse = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "text": "```json\n{\n  \"title\": \"Vet Clinic Thoracic X-Ray & Chemistry\",\n  \"visitDateIso\": \"2026-05-20\",\n  \"summary\": \"Stable cardiac silhouette with mildly elevated ALH.\",\n  \"diagnosesText\": \"Chronic mild bronchitis\",\n  \"vaccinesText\": \"DHPP Booster\",\n  \"medicationsText\": \"Hydrocodone 5 mg PRN\",\n  \"isXrayOrRadiograph\": true,\n  \"xrayFindings\": \"Normal lung fields, VHS 10.4v\",\n  \"labValues\": [\n    {\n      \"metricName\": \"ALH\",\n      \"numericValue\": 62.5,\n      \"unit\": \"U/L\",\n      \"referenceMin\": 10.0,\n      \"referenceMax\": 90.0,\n      \"referenceRangeText\": \"10-90 U/L\",\n      \"notes\": \"Trending up\"\n    },\n    {\n      \"metricName\": \"VHS\",\n      \"numericValue\": 10.4,\n      \"unit\": \"v\",\n      \"referenceMin\": 8.7,\n      \"referenceMax\": 10.7,\n      \"referenceRangeText\": \"8.7-10.7 v\",\n      \"notes\": \"Normal\"\n    }\n  ]\n}\n```"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val aiParsed = GeminiMedicalRecordAiParser.parseAiResponseJson(mockResponse)
        assertNotNull(aiParsed)
        assertEquals("Vet Clinic Thoracic X-Ray & Chemistry", aiParsed!!.title)
        assertTrue(aiParsed.isXrayOrRadiograph)
        assertEquals(2, aiParsed.labValues.size)

        val localDraft = MedicalRecord(
            dogId = 2L,
            sourceType = MedicalRecord.SOURCE_VET_CLINIC_PDF,
            visitDateEpochMs = 1_700_000_000_000L,
            title = "Uploaded PDF",
            sourceUriOrPath = "/app/files/medical_records/orig.pdf",
            originalFileName = "orig.pdf",
            originalSourceUri = "content://docs/123"
        )
        val (mergedRecord, mergedLabs) = VetClinicDocumentImporter.mergeAiIntoDraft(
            record = localDraft,
            existingLabs = emptyList(),
            ai = aiParsed
        )

        assertEquals("/app/files/medical_records/orig.pdf", mergedRecord.sourceUriOrPath)
        assertEquals("content://docs/123", mergedRecord.originalSourceUri)
        assertEquals("Vet Clinic Thoracic X-Ray & Chemistry", mergedRecord.title)
        assertTrue(mergedRecord.summary.contains("VHS 10.4v"))
        assertEquals(2, mergedLabs.size)
        assertEquals("ALH", mergedLabs[0].metricName)
        assertEquals(62.5, mergedLabs[0].numericValue, 0.01)
    }

    @Test
    fun repositoryAndTimelineHelpers_persistRecordsLabTrendsAndXraysOverTime() = runTest {
        repository.ensureSeeded()
        val dog = repository.observeDogs().first().first()

        val t1 = 1_750_000_000_000L
        val t2 = t1 + 30 * 86_400_000L

        val rec1Id = repository.saveMedicalRecordWithLabValues(
            record = MedicalRecord(
                dogId = dog.id,
                sourceType = MedicalRecord.SOURCE_VET_CLINIC_PDF,
                visitDateEpochMs = t1,
                title = "Vet Clinic Spring Panel & X-Ray",
                diagnosesText = "Baseline chest radiograph",
                sourceUriOrPath = "/files/medical_records/spring.pdf",
                originalFileName = "spring.pdf",
                xrayImagePathsJson = MedicalRecord.encodeXrayImagePaths(listOf("/files/medical_records/xray_1.jpg"))
            ),
            labValues = listOf(
                MedicalLabValue(
                    dogId = dog.id,
                    metricName = "ALH",
                    numericValue = 42.0,
                    unit = "U/L",
                    referenceMin = 10.0,
                    referenceMax = 90.0,
                    referenceRangeText = "10-90 U/L",
                    measuredAtEpochMs = t1
                )
            )
        )

        repository.saveMedicalRecordWithLabValues(
            record = MedicalRecord(
                dogId = dog.id,
                sourceType = MedicalRecord.SOURCE_XRAY_IMAGE,
                visitDateEpochMs = t2,
                title = "Follow-Up Radiograph & ALH",
                diagnosesText = "Follow-up chest radiograph",
                sourceUriOrPath = "/files/medical_records/xray_2.jpg",
                originalFileName = "xray_2.jpg",
                xrayImagePathsJson = MedicalRecord.encodeXrayImagePaths(listOf("/files/medical_records/xray_2.jpg"))
            ),
            labValues = listOf(
                MedicalLabValue(
                    dogId = dog.id,
                    metricName = "ALH",
                    numericValue = 58.0,
                    unit = "U/L",
                    referenceMin = 10.0,
                    referenceMax = 90.0,
                    referenceRangeText = "10-90 U/L",
                    measuredAtEpochMs = t2
                )
            )
        )

        val labs = repository.observeMedicalLabValues(dog.id).first()
        val series = buildLabMetricSeries(labs)
        val alhSeries = series.find { it.metricName == "ALH" }
        assertNotNull(alhSeries)
        assertEquals(2, alhSeries!!.points.size)
        assertEquals(42.0, alhSeries.points[0].numericValue, 0.01)
        assertEquals(58.0, alhSeries.points[1].numericValue, 0.01)

        val records = repository.observeMedicalRecords(dog.id).first()
        val xrays = buildXrayTimelineItems(records)
        assertEquals(2, xrays.size)
        assertEquals("/files/medical_records/xray_1.jpg", xrays[0].imagePath)
        assertEquals("/files/medical_records/xray_2.jpg", xrays[1].imagePath)

        // Deleting a medical record cascades to its lab values
        val rec1 = repository.getMedicalRecordById(rec1Id)!!
        repository.deleteMedicalRecord(rec1)
        val remainingLabs = repository.observeMedicalLabValues(dog.id).first()
        assertEquals(1, remainingLabs.size)
        assertEquals(58.0, remainingLabs.first().numericValue, 0.01)
    }

    @Test
    fun vetSummaryPdfGenerator_generatesReadablePdfWithAllRequiredSectionsAndShareIntent() = runTest {
        repository.ensureSeeded()
        val dog = repository.observeDogs().first().first()
        val now = 1_765_000_000_000L

        repository.addBathroomLog(
            BathroomLog(
                dogId = dog.id,
                timestampEpochMs = now - 3_600_000L,
                bathroomType = BathroomLog.TYPE_FREQUENT_SMALL_VOLUME,
                notes = "Needed quick yard trip after afternoon nap"
            )
        )
        repository.addCoughLog(
            CoughLog(
                dogId = dog.id,
                timestampEpochMs = now - 7_200_000L,
                fatigueLevel = CoughLog.FATIGUE_MODERATE,
                episodeTag = "After stairs",
                notes = "3 brief dry coughs"
            )
        )
        repository.addGrowthPhoto(
            GrowthPhotoLog(
                dogId = dog.id,
                timestampEpochMs = now - 86_400_000L,
                photoPath = "/files/growth_photos/growth_bella_1.jpg",
                notes = "Baseline muzzle check"
            )
        )
        repository.saveMedicalRecordWithLabValues(
            record = MedicalRecord(
                dogId = dog.id,
                sourceType = MedicalRecord.SOURCE_VET_CLINIC_PDF,
                visitDateEpochMs = now - 5 * 86_400_000L,
                title = "Vet Clinic Wellness & Bloodwork",
                diagnosesText = "Controlled urinary incontinence",
                vaccinesText = "Rabies 3-Year",
                medicationsText = "Proin 25 mg BID",
                summary = "All organ values within normal limits.",
                originalFileName = "vet_clinic_wellness.pdf"
            ),
            labValues = listOf(
                MedicalLabValue(
                    dogId = dog.id,
                    metricName = "ALH",
                    numericValue = 51.0,
                    unit = "U/L",
                    referenceMin = 10.0,
                    referenceMax = 90.0,
                    referenceRangeText = "10-90 U/L",
                    measuredAtEpochMs = now - 5 * 86_400_000L
                )
            )
        )

        val snapshot = repository.loadDogSummarySnapshot(dog.id)
        assertNotNull(snapshot)

        val tempOut = File(context.cacheDir, "test_vet_summary.pdf").apply { delete() }
        val report = VetSummaryPdfGenerator.generatePdf(
            context = context,
            snapshot = snapshot!!,
            unitSystem = UnitSystem.IMPERIAL,
            options = VetSummaryExportOptions(recentDaysWindow = 30),
            generatedAtEpochMs = now,
            outputFileOverride = tempOut
        )

        assertTrue(report.pdfFile.exists())
        assertTrue(report.pdfFile.length() > 100L)
        val pdfBytes = report.pdfFile.readBytes()
        val header = String(pdfBytes.copyOfRange(0, 5), StandardCharsets.ISO_8859_1)
        assertEquals("%PDF-", header)
        assertTrue(report.pageCount >= 1)

        // Verify generated PDF bytes contain readable text round-tripped by VetClinicTextExtractor
        val pdfExtractedText = VetClinicTextExtractor.extractTextFromPdfBytes(pdfBytes)
        assertTrue(pdfExtractedText.contains(dog.name))
        assertTrue(pdfExtractedText.contains("Proin"))
        assertTrue(pdfExtractedText.contains("Vet Clinic Wellness"))

        // Verify summary contains profile details, medications, bathroom, cough, growth photo dates, medical records, labs
        val text = report.plainTextSummary
        assertTrue(text.contains(dog.name))
        assertTrue(text.contains("Proin"))
        assertTrue(text.contains("Frequent / Small Volume"))
        assertTrue(text.contains("After stairs"))
        assertTrue(text.contains("Baseline muzzle check"))
        assertTrue(text.contains("Vet Clinic Wellness & Bloodwork"))
        assertTrue(text.contains("ALH"))

        // Verify share intent setup
        val chooser = VetSummaryPdfGenerator.createSharePdfIntent(context, report)
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        @Suppress("DEPRECATION")
        val targetIntent = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
        assertNotNull(targetIntent)
        assertEquals(Intent.ACTION_SEND, targetIntent!!.action)
        assertEquals("application/pdf", targetIntent.type)
        assertTrue((targetIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)

        // Verify VetClinicDocumentImporter local text import end-to-end via file Uri
        val txtFile = File(context.cacheDir, "vet_clinic_export.txt").apply {
            writeText(
                """
                Vet Clinic Visit Summary
                Date: 06/01/2026
                Diagnoses: Mild seasonal allergy
                Medications: Apoquel 16 mg SID
                ALH: 45 U/L (10-90)
                """.trimIndent()
            )
        }
        val imported = VetClinicDocumentImporter.importFromUri(
            context = context,
            dogId = dog.id,
            dogName = dog.name,
            sourceUri = Uri.fromFile(txtFile),
            aiParser = null,
            runAiParsing = false
        )
        assertNotNull(imported)
        assertTrue(File(imported!!.record.sourceUriOrPath).exists())
        assertTrue(imported.record.diagnosesText.contains("allergy", ignoreCase = true))
        assertTrue(imported.record.medicationsText.contains("Apoquel", ignoreCase = true))
        assertEquals(1, imported.labValues.size)
        assertEquals("ALH", imported.labValues.first().metricName)
        assertFalse(imported.aiEnhanced)
    }

    @Test
    fun vetClinicDocumentImporter_cancellationDuringAiParse_cancelsAndDeletesCopiedFiles() = runTest {
        val txtFile = File(context.cacheDir, "cancellable_vet_export.txt").apply {
            writeText(
                """
                Vet Clinic Visit Summary
                Date: 06/05/2026
                Diagnoses: Routine wellness check
                """.trimIndent()
            )
        }

        val parserStarted = CompletableDeferred<String>()
        val neverFinishes = CompletableDeferred<MedicalRecordAiParseResult>()
        val stallingParser = object : MedicalRecordAiParser {
            override suspend fun parseMedicalRecord(
                extractedText: String,
                filePath: String?,
                mimeType: String?,
                dogName: String
            ): MedicalRecordAiParseResult {
                parserStarted.complete(filePath.orEmpty())
                return neverFinishes.await()
            }
        }

        val job = launch {
            VetClinicDocumentImporter.importFromUri(
                context = context,
                dogId = 99L,
                dogName = "Bella",
                sourceUri = Uri.fromFile(txtFile),
                aiParser = stallingParser,
                runAiParsing = true
            )
        }

        val copiedFilePath = parserStarted.await()
        assertTrue(copiedFilePath.isNotBlank())
        assertTrue("Copied file should exist before cancellation", File(copiedFilePath).exists())

        job.cancelAndJoin()

        assertTrue(job.isCancelled)
        assertFalse(
            "Copied file should be deleted when import is cancelled",
            File(copiedFilePath).exists()
        )
    }
}
