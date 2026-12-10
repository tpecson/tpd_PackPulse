package com.tapocdev.packpulse

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.tapocdev.packpulse.data.local.PackPulseDatabase
import com.tapocdev.packpulse.data.local.PackPulseSeedData
import com.tapocdev.packpulse.data.local.entity.BathroomLog
import com.tapocdev.packpulse.data.local.entity.CoughLog
import com.tapocdev.packpulse.data.local.entity.CustomTrackerEntry
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.GrowthPhotoLog
import com.tapocdev.packpulse.data.local.entity.HealthTracker
import com.tapocdev.packpulse.data.local.entity.MeasurementLog
import com.tapocdev.packpulse.data.local.entity.MedicalRecord
import com.tapocdev.packpulse.data.local.entity.MedicationSchedule
import com.tapocdev.packpulse.data.repository.PackPulseRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PackPulseDatabaseTest {

    private lateinit var database: PackPulseDatabase
    private lateinit var repository: PackPulseRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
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
    fun seedIfEmpty_insertsThreeSampleDogsTrackersAndProinIdempotently() = runTest {
        val firstRun = PackPulseSeedData.seedIfEmpty(database)
        val secondRun = PackPulseSeedData.seedIfEmpty(database)

        assertTrue(firstRun)
        assertFalse(secondRun)

        val dogs = repository.observeDogs().first()
        assertEquals(3, dogs.size)
        assertTrue(dogs.any { it.notes.contains("Proin", ignoreCase = true) })
        assertTrue(dogs.any { it.notes.contains("cough", ignoreCase = true) })
        assertTrue(dogs.any { it.notes.contains("facial growth", ignoreCase = true) })

        val activeMeds = repository.observeActiveMedications().first()
        assertEquals(1, activeMeds.size)
        assertTrue(activeMeds.first().medicationName.contains("Proin", ignoreCase = true))

        val bellaTrackers = repository.observeTrackersForDog(dogs[0].id).first()
        assertTrue(
            bellaTrackers.any {
                it.builtInKey == HealthTracker.BUILTIN_URINATION &&
                    it.trackerType == HealthTracker.TYPE_COUNTER &&
                    it.active
            }
        )
        val maxTrackers = repository.observeTrackersForDog(dogs[1].id).first()
        assertTrue(
            maxTrackers.any {
                it.builtInKey == HealthTracker.BUILTIN_COUGH &&
                    it.trackerType == HealthTracker.TYPE_COUNTER &&
                    it.active
            }
        )
        val lunaTrackers = repository.observeTrackersForDog(dogs[2].id).first()
        assertTrue(
            lunaTrackers.any {
                it.builtInKey == HealthTracker.BUILTIN_FACIAL_GROWTH &&
                    it.trackerType == HealthTracker.TYPE_IMAGE_MEDIA &&
                    it.active
            }
        )

        assertEquals(HealthTracker.TYPE_COUNTER, HealthTracker.normalizeSymptomType(HealthTracker.TYPE_URINATION_TRACKER))
        assertEquals(HealthTracker.TYPE_COUNTER, HealthTracker.normalizeSymptomType(HealthTracker.TYPE_COUGH_TRACKER))
        assertEquals(HealthTracker.TYPE_COUNTER, HealthTracker.normalizeSymptomType(HealthTracker.TYPE_SYMPTOM_EVENT))
        assertEquals(HealthTracker.TYPE_NUMERICAL_INPUT, HealthTracker.normalizeSymptomType(HealthTracker.TYPE_NUMERICAL_INPUT))
        assertEquals(HealthTracker.TYPE_IMAGE_MEDIA, HealthTracker.normalizeSymptomType(HealthTracker.TYPE_IMAGE_MEDIA))
    }

    @Test
    fun updateDogProfileAndAvatar_persistsEditsAndEmitsViaFlow() = runTest {
        repository.ensureSeeded()
        val original = repository.observeDogs().first().first()

        val edited = original.copy(
            name = "Bella-Updated",
            breed = "Yellow Lab",
            heightCm = 55.5,
            weightKg = 25.0,
            notes = "Updated urinary schedule notes",
            avatarPath = "/tmp/dog_1.jpg",
            avatarPreset = DogProfile.AVATAR_SHIELD
        )
        repository.updateDog(edited)

        val reloaded = repository.observeDog(original.id).first()
        assertEquals(edited, reloaded)
    }

    @Test
    fun measurementBaselineSyncAndCustomLabTrackers_persistAndCascadeOnDelete() = runTest {
        repository.ensureSeeded()
        val dogs = repository.observeDogs().first()
        val urinaryDogId = dogs[0].id
        val coughDogId = dogs[1].id
        val growthDogId = dogs[2].id

        repository.addMeasurement(
            log = MeasurementLog(
                dogId = growthDogId,
                timestampEpochMs = 1_700_000_000_000L,
                weightKg = 27.6,
                heightCm = 56.2,
                measurementLabel = "Facial growth diameter",
                measurementValue = "8 mm",
                notes = "Baseline caliper check"
            ),
            updateDogBaseline = true
        )
        val updatedLuna = repository.observeDog(growthDogId).first()
        assertEquals(27.6, updatedLuna?.weightKg ?: 0.0, 0.001)
        assertEquals(56.2, updatedLuna?.heightCm ?: 0.0, 0.001)

        val wbcTrackerId = repository.addTracker(
            HealthTracker(
                dogId = urinaryDogId,
                name = "White Blood Cell Count",
                trackerCategory = HealthTracker.CATEGORY_CUSTOM,
                trackerType = HealthTracker.TYPE_LAB_INPUT,
                unit = "K/µL",
                referenceRange = "5.5 - 16.9 K/µL",
                active = true,
                createdAtEpochMs = 1_700_000_050_000L
            )
        )
        repository.addCustomTrackerEntry(
            CustomTrackerEntry(
                trackerId = wbcTrackerId,
                dogId = urinaryDogId,
                timestampEpochMs = 1_700_000_060_000L,
                valueText = "11.4",
                unit = "K/µL",
                notes = "Banfield CBC panel"
            )
        )

        repository.addMedication(
            MedicationSchedule(
                dogId = coughDogId,
                medicationName = "Hydrocodone-Homatropine",
                dosage = "5 mg",
                timesPerDay = 2,
                scheduleNotes = "As needed for flare-ups",
                active = true
            )
        )
        repository.addBathroomLog(
            BathroomLog(
                dogId = urinaryDogId,
                timestampEpochMs = 1_700_000_100_000L,
                bathroomType = BathroomLog.TYPE_FREQUENT_SMALL_VOLUME,
                notes = "Evening yard trip"
            )
        )
        repository.addCoughLog(
            CoughLog(
                dogId = coughDogId,
                timestampEpochMs = 1_700_000_200_000L,
                fatigueLevel = CoughLog.FATIGUE_MODERATE,
                episodeTag = "After walk",
                notes = "3 short coughs"
            )
        )
        repository.addGrowthPhoto(
            GrowthPhotoLog(
                dogId = growthDogId,
                timestampEpochMs = 1_700_000_300_000L,
                photoPath = "growth_photos/luna_001.jpg",
                notes = "Aligned with previous ghost overlay"
            )
        )
        repository.addMedicalRecord(
            MedicalRecord(
                dogId = urinaryDogId,
                sourceType = MedicalRecord.SOURCE_BANFIELD_PDF,
                visitDateEpochMs = 1_700_000_400_000L,
                title = "Banfield Wellness Exam",
                summary = "Urinalysis clear, continue Proin twice daily",
                medicationsText = "Proin 25 mg BID",
                sourceUriOrPath = "banfield_records/exam_2026.pdf"
            )
        )

        assertTrue(repository.observeMeasurements(growthDogId).first().size >= 2)
        assertEquals(1, repository.observeMedications(coughDogId).first().size)
        assertTrue(repository.observeBathroomLogs(urinaryDogId).first().size >= 2)
        assertTrue(repository.observeCoughLogs(coughDogId).first().size >= 2)
        assertEquals(1, repository.observeGrowthPhotos(growthDogId).first().size)
        assertTrue(repository.observeMedicalRecords(urinaryDogId).first().size >= 2)
        assertEquals(1, repository.observeCustomTrackerEntries(urinaryDogId).first().size)

        // Verify cascading delete removes child logs & custom tracker entries cleanly
        repository.deleteDog(dogs[0])
        assertEquals(0, repository.observeBathroomLogs(urinaryDogId).first().size)
        assertEquals(0, repository.observeMedicalRecords(urinaryDogId).first().size)
        assertEquals(0, repository.observeCustomTrackerEntries(urinaryDogId).first().size)
    }

    @Test
    fun medicationDoseLogsAndPrescriptionMetadata_persistAndUndoWithinDayWindow() = runTest {
        repository.ensureSeeded()
        val bella = repository.observeDogs().first().first()

        val rxId = repository.addMedication(
            MedicationSchedule(
                dogId = bella.id,
                medicationName = "Apoquel",
                dosage = "16 mg tablet",
                timesPerDay = 2,
                scheduleNotes = "Give with food for 14 days",
                active = true,
                prescriptionPhotoPath = "prescriptions/rx_bella_1.jpg",
                prescriptionTranscript = "APOQUEL 16MG TAB - GIVE 1 TAB TWICE DAILY"
            )
        )

        val savedMed = repository.observeMedications(bella.id).first().first { it.id == rxId }
        assertEquals("prescriptions/rx_bella_1.jpg", savedMed.prescriptionPhotoPath)
        assertTrue(savedMed.prescriptionTranscript.contains("APOQUEL"))

        val dayStart = 1_760_000_000_000L
        val dayEnd = dayStart + 86_400_000L

        repository.logMedicationDose(
            com.tapocdev.packpulse.data.local.entity.MedicationDoseLog(
                medicationId = rxId,
                dogId = bella.id,
                timestampEpochMs = dayStart + 3_600_000L,
                notes = "Morning dose"
            )
        )
        repository.logMedicationDose(
            com.tapocdev.packpulse.data.local.entity.MedicationDoseLog(
                medicationId = rxId,
                dogId = bella.id,
                timestampEpochMs = dayStart + 43_200_000L,
                notes = "Evening dose"
            )
        )

        val dosesToday = repository.observeMedicationDoseLogsInRange(bella.id, dayStart, dayEnd).first()
        assertEquals(2, dosesToday.size)

        val undone = repository.undoLatestMedicationDoseInRange(rxId, dayStart, dayEnd)
        assertTrue(undone)
        val afterUndo = repository.observeMedicationDoseLogsInRange(bella.id, dayStart, dayEnd).first()
        assertEquals(1, afterUndo.size)
        assertEquals("Morning dose", afterUndo.first().notes)
    }
}
