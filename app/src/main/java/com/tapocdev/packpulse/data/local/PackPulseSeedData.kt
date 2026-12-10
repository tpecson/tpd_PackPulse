package com.tapocdev.packpulse.data.local

import androidx.room.withTransaction
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.MedicationSchedule

object PackPulseSeedData {
    val initialDogs: List<DogProfile> = listOf(
        DogProfile(
            name = "Bella",
            breed = "Labrador Mix",
            heightCm = 54.0,
            weightKg = 24.5,
            notes = "Focus: Urinary & Proin tracking. Log urination volume, frequency, and any accidents."
        ),
        DogProfile(
            name = "Max",
            breed = "Beagle Mix",
            heightCm = 38.0,
            weightKg = 13.2,
            notes = "Focus: Intermittent coughing & fatigue tracking. Record episode tags and post-activity fatigue."
        ),
        DogProfile(
            name = "Luna",
            breed = "Golden Retriever Mix",
            heightCm = 56.0,
            weightKg = 27.0,
            notes = "Focus: Facial growth scheduled photo log & measurement tracking."
        )
    )

    suspend fun seedIfEmpty(database: PackPulseDatabase): Boolean {
        return database.withTransaction {
            val dogDao = database.dogProfileDao()
            if (dogDao.count() > 0) {
                return@withTransaction false
            }

            val insertedIds = dogDao.insertAll(initialDogs)
            val proinDogId = insertedIds.firstOrNull()
            if (proinDogId != null) {
                database.medicationScheduleDao().insert(
                    MedicationSchedule(
                        dogId = proinDogId,
                        medicationName = "Proin (Phenylpropanolamine)",
                        dosage = "25 mg chewable",
                        timesPerDay = 2,
                        scheduleNotes = "Give with morning and evening meals for urinary support.",
                        active = true
                    )
                )
            }
            true
        }
    }
}
