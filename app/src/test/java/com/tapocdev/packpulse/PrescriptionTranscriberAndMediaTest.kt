package com.tapocdev.packpulse

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.tapocdev.packpulse.data.ai.GeminiPrescriptionTranscriber
import com.tapocdev.packpulse.data.local.entity.MedicationSchedule
import com.tapocdev.packpulse.data.storage.DogMediaStorage
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PrescriptionTranscriberAndMediaTest {

    @Test
    fun parsePrescriptionResponseJson_parsesStructuredGeminiPayload() {
        val sampleResponse = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "text": "{\"medicationName\":\"Proin (Phenylpropanolamine)\",\"dosage\":\"25 mg chewable\",\"timesPerDay\":2,\"scheduleNotes\":\"Give 1 tablet every 12 hours with food. Vet Clinic.\",\"rawTranscript\":\"PROIN 25MG CHEW TAB - GIVE 1 TAB PO Q12H WITH FOOD\"}"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val parsed = GeminiPrescriptionTranscriber.parsePrescriptionResponseJson(sampleResponse)
        assertNotNull(parsed)
        assertEquals("Proin (Phenylpropanolamine)", parsed!!.medicationName)
        assertEquals("25 mg chewable", parsed.dosage)
        assertEquals(2, parsed.timesPerDay)
        assertTrue(parsed.scheduleNotes.contains("every 12 hours"))
        assertTrue(parsed.rawTranscript.contains("PROIN 25MG"))
    }

    @Test
    fun parsePrescriptionResponseJson_handlesMarkdownCodeFencesAndClampsTimesPerDay() {
        val fencedResponse = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "text": "```json\n{\"medicationName\":\"Carprofen\",\"dosage\":\"75 mg\",\"timesPerDay\":0,\"scheduleNotes\":\"With meal\",\"rawTranscript\":\"CARPROFEN 75MG\"}\n```"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val parsed = GeminiPrescriptionTranscriber.parsePrescriptionResponseJson(fencedResponse)
        assertNotNull(parsed)
        assertEquals("Carprofen", parsed!!.medicationName)
        assertEquals(1, parsed.timesPerDay)
    }

    @Test
    fun extractApiErrorMessage_readsGeminiErrorPayload() {
        val errorJson = """
            {
              "error": {
                "code": 400,
                "message": "API key not valid. Please pass a valid API key."
              }
            }
        """.trimIndent()

        assertEquals(
            "API key not valid. Please pass a valid API key.",
            GeminiPrescriptionTranscriber.extractApiErrorMessage(errorJson)
        )
    }

    @Test
    fun dogMediaStorage_savesCameraCapturedFilesIntoAppScopedDirectories() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val tempGrowth = File(context.cacheDir, "temp_growth_capture.jpg").apply {
            writeBytes(byteArrayOf(1, 2, 3, 4))
        }
        val savedGrowthPath = DogMediaStorage.saveGrowthPhotoFromFile(context, dogId = 3L, sourceFile = tempGrowth)
        assertNotNull(savedGrowthPath)
        assertTrue(File(savedGrowthPath!!).exists())
        assertTrue(savedGrowthPath.contains("growth_photos"))

        val tempRx = File(context.cacheDir, "temp_rx_capture.jpg").apply {
            writeBytes(byteArrayOf(5, 6, 7, 8))
        }
        val savedRxPath = DogMediaStorage.savePrescriptionPhotoFromFile(context, dogId = 1L, sourceFile = tempRx)
        assertNotNull(savedRxPath)
        assertTrue(File(savedRxPath!!).exists())
        assertTrue(savedRxPath.contains("prescriptions"))

        val tempVideo = File(context.cacheDir, "temp_cough_clip.mp4").apply {
            writeBytes(byteArrayOf(9, 10, 11, 12))
        }
        val savedVideoPath = DogMediaStorage.saveSymptomMediaFromFile(
            context = context,
            dogId = 2L,
            sourceFile = tempVideo,
            isVideo = true
        )
        assertNotNull(savedVideoPath)
        assertTrue(File(savedVideoPath!!).exists())
        assertTrue(DogMediaStorage.isVideoPath(savedVideoPath))
    }

    @Test
    fun prescriptionPhotoStorageFromGalleryAndCamera_linksToDogAndScheduleHelper() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val gallerySource = File(context.cacheDir, "gallery_rx_label.jpg").apply {
            writeBytes(byteArrayOf(10, 20, 30, 40, 50))
        }
        val gallerySavedPath = DogMediaStorage.savePrescriptionPhotoFromUri(
            context = context,
            dogId = 42L,
            sourceUri = Uri.fromFile(gallerySource)
        )
        assertNotNull(gallerySavedPath)
        assertTrue(File(gallerySavedPath!!).exists())
        assertTrue(gallerySavedPath.contains("prescriptions"))
        assertTrue(File(gallerySavedPath).name.startsWith("rx_42_"))

        val scheduleWithoutPhoto = MedicationSchedule(
            dogId = 42L,
            medicationName = "Proin",
            dosage = "25 mg",
            timesPerDay = 2
        )
        assertFalse(scheduleWithoutPhoto.hasPrescriptionPhoto())

        val scheduleWithPhoto = scheduleWithoutPhoto.copy(prescriptionPhotoPath = gallerySavedPath)
        assertTrue(scheduleWithPhoto.hasPrescriptionPhoto())
    }
}
