package com.tapocdev.packpulse.data.local

import androidx.room.withTransaction
import com.tapocdev.packpulse.data.local.entity.BathroomLog
import com.tapocdev.packpulse.data.local.entity.CoughLog
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.HealthTracker
import com.tapocdev.packpulse.data.local.entity.MeasurementLog
import com.tapocdev.packpulse.data.local.entity.MedicalRecord
import com.tapocdev.packpulse.data.local.entity.MedicationSchedule

object PackPulseSeedData {
    val initialDogs: List<DogProfile> = listOf(
        DogProfile(
            name = "Bella",
            breed = "Labrador Mix",
            heightCm = 54.0,
            weightKg = 24.5,
            notes = "Focus: Urinary & Proin tracking. Log urination volume, frequency, and any accidents.",
            avatarPreset = DogProfile.AVATAR_PAW
        ),
        DogProfile(
            name = "Max",
            breed = "Beagle Mix",
            heightCm = 38.0,
            weightKg = 13.2,
            notes = "Focus: Intermittent coughing & fatigue tracking. Record episode tags and post-activity fatigue.",
            avatarPreset = DogProfile.AVATAR_HEART
        ),
        DogProfile(
            name = "Luna",
            breed = "Golden Retriever Mix",
            heightCm = 56.0,
            weightKg = 27.0,
            notes = "Focus: Facial growth scheduled photo log & measurement tracking.",
            avatarPreset = DogProfile.AVATAR_STAR
        )
    )

    suspend fun seedIfEmpty(database: PackPulseDatabase): Boolean {
        return database.withTransaction {
            val dogDao = database.dogProfileDao()
            if (dogDao.count() > 0) {
                return@withTransaction false
            }

            val now = System.currentTimeMillis()
            val oneDayMs = 86_400_000L
            val insertedIds = dogDao.insertAll(initialDogs)
            val bellaId = insertedIds.getOrNull(0)
            val maxId = insertedIds.getOrNull(1)
            val lunaId = insertedIds.getOrNull(2)

            val trackers = mutableListOf<HealthTracker>()
            if (bellaId != null) {
                database.medicationScheduleDao().insert(
                    MedicationSchedule(
                        dogId = bellaId,
                        medicationName = "Proin (Phenylpropanolamine)",
                        dosage = "25 mg chewable",
                        timesPerDay = 2,
                        scheduleNotes = "Give with morning and evening meals for urinary support.",
                        active = true
                    )
                )
                database.measurementLogDao().insert(
                    MeasurementLog(
                        dogId = bellaId,
                        timestampEpochMs = now - oneDayMs * 3,
                        weightKg = 24.5,
                        heightCm = 54.0,
                        measurementLabel = "Waist circumference",
                        measurementValue = "58 cm",
                        notes = "Baseline check at Banfield wellness visit."
                    )
                )
                database.bathroomLogDao().insert(
                    BathroomLog(
                        dogId = bellaId,
                        timestampEpochMs = now - 3_600_000L * 4,
                        bathroomType = BathroomLog.TYPE_NORMAL_URINATION,
                        notes = "Good volume after morning Proin dose."
                    )
                )
                database.medicalRecordDao().insert(
                    MedicalRecord(
                        dogId = bellaId,
                        sourceType = MedicalRecord.SOURCE_BANFIELD_PDF,
                        visitDateEpochMs = now - oneDayMs * 14,
                        title = "Banfield Urinary Follow-Up",
                        summary = "Urinalysis clear. Continue Proin 25 mg twice daily and track bathroom intervals.",
                        medicationsText = "Proin 25 mg chewable BID",
                        sourceUriOrPath = ""
                    )
                )
                trackers += HealthTracker(
                    dogId = bellaId,
                    name = "Urination Tracker",
                    trackerCategory = HealthTracker.CATEGORY_SYMPTOM,
                    trackerType = HealthTracker.TYPE_COUNTER,
                    builtInKey = HealthTracker.BUILTIN_URINATION,
                    notes = "Track Proin efficacy, frequency, and accidents.",
                    active = true,
                    createdAtEpochMs = now
                )
                trackers += HealthTracker(
                    dogId = bellaId,
                    name = "Cough Tracker",
                    trackerCategory = HealthTracker.CATEGORY_SYMPTOM,
                    trackerType = HealthTracker.TYPE_COUNTER,
                    builtInKey = HealthTracker.BUILTIN_COUGH,
                    notes = "Optional respiratory symptom tracking.",
                    active = false,
                    createdAtEpochMs = now + 1
                )
            }

            if (maxId != null) {
                database.measurementLogDao().insert(
                    MeasurementLog(
                        dogId = maxId,
                        timestampEpochMs = now - oneDayMs * 2,
                        weightKg = 13.2,
                        heightCm = 38.0,
                        measurementLabel = "Resting respiratory rate",
                        measurementValue = "22 breaths/min",
                        notes = "Measured while sleeping calmly."
                    )
                )
                database.coughLogDao().insert(
                    CoughLog(
                        dogId = maxId,
                        timestampEpochMs = now - 3_600_000L * 6,
                        fatigueLevel = CoughLog.FATIGUE_MILD,
                        episodeTag = "After walk",
                        notes = "Brief dry cough after brisk yard play; settled in 2 minutes."
                    )
                )
                trackers += HealthTracker(
                    dogId = maxId,
                    name = "Cough Tracker",
                    trackerCategory = HealthTracker.CATEGORY_SYMPTOM,
                    trackerType = HealthTracker.TYPE_COUNTER,
                    builtInKey = HealthTracker.BUILTIN_COUGH,
                    notes = "Log intermittent cough episodes and post-episode fatigue.",
                    active = true,
                    createdAtEpochMs = now + 2
                )
                trackers += HealthTracker(
                    dogId = maxId,
                    name = "Urination Tracker",
                    trackerCategory = HealthTracker.CATEGORY_SYMPTOM,
                    trackerType = HealthTracker.TYPE_COUNTER,
                    builtInKey = HealthTracker.BUILTIN_URINATION,
                    notes = "Optional bathroom tracking.",
                    active = false,
                    createdAtEpochMs = now + 3
                )
            }

            if (lunaId != null) {
                database.measurementLogDao().insert(
                    MeasurementLog(
                        dogId = lunaId,
                        timestampEpochMs = now - oneDayMs * 5,
                        weightKg = 27.0,
                        heightCm = 56.0,
                        measurementLabel = "Facial growth diameter",
                        measurementValue = "7.5 mm",
                        notes = "Baseline measurement beside right muzzle; no redness."
                    )
                )
                trackers += HealthTracker(
                    dogId = lunaId,
                    name = "Facial Growth Tracker",
                    trackerCategory = HealthTracker.CATEGORY_SYMPTOM,
                    trackerType = HealthTracker.TYPE_IMAGE_MEDIA,
                    builtInKey = HealthTracker.BUILTIN_FACIAL_GROWTH,
                    notes = "Scheduled photo/video log to compare facial growth over time.",
                    active = true,
                    createdAtEpochMs = now + 4
                )
                trackers += HealthTracker(
                    dogId = lunaId,
                    name = "Urination Tracker",
                    trackerCategory = HealthTracker.CATEGORY_SYMPTOM,
                    trackerType = HealthTracker.TYPE_COUNTER,
                    builtInKey = HealthTracker.BUILTIN_URINATION,
                    notes = "Optional bathroom tracking.",
                    active = false,
                    createdAtEpochMs = now + 5
                )
                trackers += HealthTracker(
                    dogId = lunaId,
                    name = "Cough Tracker",
                    trackerCategory = HealthTracker.CATEGORY_SYMPTOM,
                    trackerType = HealthTracker.TYPE_COUNTER,
                    builtInKey = HealthTracker.BUILTIN_COUGH,
                    notes = "Optional respiratory symptom tracking.",
                    active = false,
                    createdAtEpochMs = now + 6
                )
            }

            if (trackers.isNotEmpty()) {
                database.healthTrackerDao().insertAll(trackers)
            }
            true
        }
    }
}
