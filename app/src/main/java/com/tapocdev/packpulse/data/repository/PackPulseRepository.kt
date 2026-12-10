package com.tapocdev.packpulse.data.repository

import androidx.room.withTransaction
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
import kotlinx.coroutines.flow.Flow

class PackPulseRepository(
    private val database: PackPulseDatabase
) {
    private val dogProfileDao = database.dogProfileDao()
    private val measurementLogDao = database.measurementLogDao()
    private val medicationScheduleDao = database.medicationScheduleDao()
    private val bathroomLogDao = database.bathroomLogDao()
    private val coughLogDao = database.coughLogDao()
    private val growthPhotoLogDao = database.growthPhotoLogDao()
    private val medicalRecordDao = database.medicalRecordDao()
    private val healthTrackerDao = database.healthTrackerDao()
    private val customTrackerEntryDao = database.customTrackerEntryDao()

    suspend fun ensureSeeded(): Boolean = PackPulseSeedData.seedIfEmpty(database)

    // Dogs
    fun observeDogs(): Flow<List<DogProfile>> = dogProfileDao.observeAll()

    fun observeDog(dogId: Long): Flow<DogProfile?> = dogProfileDao.observeById(dogId)

    suspend fun getDogById(dogId: Long): DogProfile? = dogProfileDao.getById(dogId)

    suspend fun insertDog(dog: DogProfile): Long = dogProfileDao.insert(dog)

    suspend fun updateDog(dog: DogProfile) = dogProfileDao.update(dog)

    suspend fun deleteDog(dog: DogProfile) = dogProfileDao.delete(dog)

    // Measurements
    fun observeMeasurements(dogId: Long): Flow<List<MeasurementLog>> =
        measurementLogDao.observeForDog(dogId)

    suspend fun addMeasurement(
        log: MeasurementLog,
        updateDogBaseline: Boolean = false
    ): Long = database.withTransaction {
        val insertedId = measurementLogDao.insert(log)
        if (updateDogBaseline && (log.weightKg != null || log.heightCm != null)) {
            val dog = dogProfileDao.getById(log.dogId)
            if (dog != null) {
                dogProfileDao.update(
                    dog.copy(
                        weightKg = log.weightKg ?: dog.weightKg,
                        heightCm = log.heightCm ?: dog.heightCm
                    )
                )
            }
        }
        insertedId
    }

    suspend fun deleteMeasurement(log: MeasurementLog) = measurementLogDao.delete(log)

    // Medications
    fun observeMedications(dogId: Long): Flow<List<MedicationSchedule>> =
        medicationScheduleDao.observeForDog(dogId)

    fun observeActiveMedications(): Flow<List<MedicationSchedule>> =
        medicationScheduleDao.observeActive()

    suspend fun addMedication(schedule: MedicationSchedule): Long =
        medicationScheduleDao.insert(schedule)

    suspend fun updateMedication(schedule: MedicationSchedule) =
        medicationScheduleDao.update(schedule)

    suspend fun deleteMedication(schedule: MedicationSchedule) =
        medicationScheduleDao.delete(schedule)

    // Health Trackers (Symptoms & Custom Future Trackers)
    fun observeTrackersForDog(dogId: Long): Flow<List<HealthTracker>> =
        healthTrackerDao.observeForDog(dogId)

    fun observeAllActiveTrackers(): Flow<List<HealthTracker>> =
        healthTrackerDao.observeAllActive()

    fun observeAllSymptomTrackers(): Flow<List<HealthTracker>> =
        healthTrackerDao.observeAllByCategory(HealthTracker.CATEGORY_SYMPTOM)

    suspend fun addTracker(tracker: HealthTracker): Long = healthTrackerDao.insert(tracker)

    suspend fun updateTracker(tracker: HealthTracker) = healthTrackerDao.update(tracker)

    suspend fun deleteTracker(tracker: HealthTracker) = healthTrackerDao.delete(tracker)

    // Custom Tracker Entries
    fun observeCustomTrackerEntries(dogId: Long): Flow<List<CustomTrackerEntry>> =
        customTrackerEntryDao.observeForDog(dogId)

    suspend fun addCustomTrackerEntry(entry: CustomTrackerEntry): Long =
        customTrackerEntryDao.insert(entry)

    suspend fun deleteCustomTrackerEntry(entry: CustomTrackerEntry) =
        customTrackerEntryDao.delete(entry)

    // Bathroom Logs
    fun observeBathroomLogs(dogId: Long): Flow<List<BathroomLog>> =
        bathroomLogDao.observeForDog(dogId)

    fun observeRecentBathroomLogs(limit: Int = 50): Flow<List<BathroomLog>> =
        bathroomLogDao.observeRecent(limit)

    suspend fun addBathroomLog(log: BathroomLog): Long = bathroomLogDao.insert(log)

    suspend fun deleteBathroomLog(log: BathroomLog) = bathroomLogDao.delete(log)

    // Cough Logs
    fun observeCoughLogs(dogId: Long): Flow<List<CoughLog>> =
        coughLogDao.observeForDog(dogId)

    fun observeRecentCoughLogs(limit: Int = 50): Flow<List<CoughLog>> =
        coughLogDao.observeRecent(limit)

    suspend fun addCoughLog(log: CoughLog): Long = coughLogDao.insert(log)

    suspend fun deleteCoughLog(log: CoughLog) = coughLogDao.delete(log)

    // Growth Photos
    fun observeGrowthPhotos(dogId: Long): Flow<List<GrowthPhotoLog>> =
        growthPhotoLogDao.observeForDog(dogId)

    suspend fun addGrowthPhoto(log: GrowthPhotoLog): Long = growthPhotoLogDao.insert(log)

    suspend fun deleteGrowthPhoto(log: GrowthPhotoLog) = growthPhotoLogDao.delete(log)

    // Medical Records (Banfield & Vet Summaries)
    fun observeMedicalRecords(dogId: Long): Flow<List<MedicalRecord>> =
        medicalRecordDao.observeForDog(dogId)

    fun observeAllMedicalRecords(): Flow<List<MedicalRecord>> =
        medicalRecordDao.observeAll()

    suspend fun addMedicalRecord(record: MedicalRecord): Long = medicalRecordDao.insert(record)

    suspend fun updateMedicalRecord(record: MedicalRecord) = medicalRecordDao.update(record)

    suspend fun deleteMedicalRecord(record: MedicalRecord) = medicalRecordDao.delete(record)
}
