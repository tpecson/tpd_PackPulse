package com.tapocdev.packpulse

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.tapocdev.packpulse.data.local.PackPulseDatabase
import com.tapocdev.packpulse.data.local.PackPulseSeedData
import com.tapocdev.packpulse.data.local.entity.BathroomLog
import com.tapocdev.packpulse.data.local.entity.CoughLog
import com.tapocdev.packpulse.data.local.entity.GrowthPhotoLog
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
    fun seedIfEmpty_insertsThreeSampleDogsOnceAndIsIdempotent() = runTest {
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
    }

    @Test
    fun updateDogProfile_persistsEditsAndEmitsViaFlow() = runTest {
        repository.ensureSeeded()
        val original = repository.observeDogs().first().first()

        val edited = original.copy(
            name = "Bella-Updated",
            breed = "Yellow Lab",
            heightCm = 55.5,
            weightKg = 25.0,
            notes = "Updated urinary schedule notes"
        )
        repository.updateDog(edited)

        val reloaded = repository.observeDog(original.id).first()
        assertEquals(edited, reloaded)
    }

    @Test
    fun allSixHealthLogTables_insertObserveAndCascadeOnDelete() = runTest {
        repository.ensureSeeded()
        val dogs = repository.observeDogs().first()
        val urinaryDogId = dogs[0].id
        val coughDogId = dogs[1].id
        val growthDogId = dogs[2].id

        repository.addMeasurement(
            MeasurementLog(
                dogId = growthDogId,
                timestampEpochMs = 1_700_000_000_000L,
                weightKg = 27.1,
                heightCm = 56.0,
                measurementLabel = "Facial growth diameter",
                measurementValue = "8 mm",
                notes = "Baseline caliper check"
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
                bathroomType = BathroomLog.TYPE_NORMAL_URINATION,
                notes = "Morning backyard trip"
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

        assertEquals(1, repository.observeMeasurements(growthDogId).first().size)
        assertEquals(1, repository.observeMedications(coughDogId).first().size)
        assertEquals(1, repository.observeBathroomLogs(urinaryDogId).first().size)
        assertEquals(1, repository.observeCoughLogs(coughDogId).first().size)
        assertEquals(1, repository.observeGrowthPhotos(growthDogId).first().size)
        assertEquals(1, repository.observeMedicalRecords(urinaryDogId).first().size)

        // Verify cascading delete removes child logs cleanly
        repository.deleteDog(dogs[0])
        assertEquals(0, repository.observeBathroomLogs(urinaryDogId).first().size)
        assertEquals(0, repository.observeMedicalRecords(urinaryDogId).first().size)
    }
}
