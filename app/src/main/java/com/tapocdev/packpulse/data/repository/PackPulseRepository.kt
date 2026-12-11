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
import com.tapocdev.packpulse.data.local.entity.MedicationDoseLog
import com.tapocdev.packpulse.data.local.entity.MedicationSchedule
import kotlinx.coroutines.flow.Flow

class PackPulseRepository(
    private val database: PackPulseDatabase,
    private val onGrowthPhotoAdded: (dogId: Long, timestampEpochMs: Long) -> Unit = { _, _ -> },
    private val onDataChanged: () -> Unit = {}
) {
    private val dogProfileDao = database.dogProfileDao()
    private val measurementLogDao = database.measurementLogDao()
    private val medicationScheduleDao = database.medicationScheduleDao()
    private val medicationDoseLogDao = database.medicationDoseLogDao()
    private val bathroomLogDao = database.bathroomLogDao()
    private val coughLogDao = database.coughLogDao()
    private val growthPhotoLogDao = database.growthPhotoLogDao()
    private val medicalRecordDao = database.medicalRecordDao()
    private val healthTrackerDao = database.healthTrackerDao()
    private val customTrackerEntryDao = database.customTrackerEntryDao()

    suspend fun ensureSeeded(): Boolean = PackPulseSeedData.seedIfEmpty(database).also { seeded ->
        if (seeded) onDataChanged()
    }

    // Dogs
    fun observeDogs(): Flow<List<DogProfile>> = dogProfileDao.observeAll()

    fun observeAllDogsIncludingArchived(): Flow<List<DogProfile>> =
        dogProfileDao.observeAllIncludingArchived()

    fun observeDog(dogId: Long): Flow<DogProfile?> = dogProfileDao.observeById(dogId)

    suspend fun getDogById(dogId: Long): DogProfile? = dogProfileDao.getById(dogId)

    suspend fun insertDog(dog: DogProfile): Long = dogProfileDao.insert(dog).also { onDataChanged() }

    suspend fun updateDog(dog: DogProfile) {
        dogProfileDao.update(dog)
        onDataChanged()
    }

    suspend fun setDogArchived(dogId: Long, archived: Boolean) {
        dogProfileDao.setArchived(dogId, archived)
        onDataChanged()
    }

    suspend fun deleteDog(dog: DogProfile) {
        dogProfileDao.delete(dog)
        onDataChanged()
    }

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
    }.also { onDataChanged() }

    suspend fun deleteMeasurement(log: MeasurementLog) {
        measurementLogDao.delete(log)
        onDataChanged()
    }

    // Medications & Daily Dose Tracking
    fun observeMedications(dogId: Long): Flow<List<MedicationSchedule>> =
        medicationScheduleDao.observeForDog(dogId)

    fun observeActiveMedications(): Flow<List<MedicationSchedule>> =
        medicationScheduleDao.observeActive()

    suspend fun addMedication(schedule: MedicationSchedule): Long =
        medicationScheduleDao.insert(schedule).also { onDataChanged() }

    suspend fun updateMedication(schedule: MedicationSchedule) {
        medicationScheduleDao.update(schedule)
        onDataChanged()
    }

    suspend fun deleteMedication(schedule: MedicationSchedule) {
        medicationScheduleDao.delete(schedule)
        onDataChanged()
    }

    fun observeMedicationDoseLogs(dogId: Long): Flow<List<MedicationDoseLog>> =
        medicationDoseLogDao.observeForDog(dogId)

    fun observeMedicationDoseLogsInRange(
        dogId: Long,
        startEpochMs: Long,
        endEpochMs: Long
    ): Flow<List<MedicationDoseLog>> =
        medicationDoseLogDao.observeForDogInRange(dogId, startEpochMs, endEpochMs)

    suspend fun logMedicationDose(log: MedicationDoseLog): Long =
        medicationDoseLogDao.insert(log).also { onDataChanged() }

    suspend fun deleteMedicationDose(log: MedicationDoseLog) {
        medicationDoseLogDao.delete(log)
        onDataChanged()
    }

    suspend fun undoLatestMedicationDoseInRange(
        medicationId: Long,
        startEpochMs: Long,
        endEpochMs: Long
    ): Boolean {
        val latest = medicationDoseLogDao.getLatestForMedicationInRange(
            medicationId = medicationId,
            startEpochMs = startEpochMs,
            endEpochMs = endEpochMs
        ) ?: return false
        medicationDoseLogDao.delete(latest)
        onDataChanged()
        return true
    }

    // Health Trackers (Symptoms & Custom Future Trackers)
    fun observeTrackersForDog(dogId: Long): Flow<List<HealthTracker>> =
        healthTrackerDao.observeForDog(dogId)

    fun observeAllActiveTrackers(): Flow<List<HealthTracker>> =
        healthTrackerDao.observeAllActive()

    fun observeAllSymptomTrackers(): Flow<List<HealthTracker>> =
        healthTrackerDao.observeAllByCategory(HealthTracker.CATEGORY_SYMPTOM)

    suspend fun getTrackerById(id: Long): HealthTracker? = healthTrackerDao.getById(id)

    suspend fun addTracker(tracker: HealthTracker): Long =
        healthTrackerDao.insert(tracker).also { onDataChanged() }

    suspend fun updateTracker(tracker: HealthTracker) {
        healthTrackerDao.update(tracker)
        onDataChanged()
    }

    suspend fun deleteTracker(tracker: HealthTracker) {
        healthTrackerDao.delete(tracker)
        onDataChanged()
    }

    // Custom Tracker Entries
    fun observeCustomTrackerEntries(dogId: Long): Flow<List<CustomTrackerEntry>> =
        customTrackerEntryDao.observeForDog(dogId)

    fun observeCustomTrackerEntriesForTracker(trackerId: Long): Flow<List<CustomTrackerEntry>> =
        customTrackerEntryDao.observeForTracker(trackerId)

    fun observeRecentCustomTrackerEntries(limit: Int = 100): Flow<List<CustomTrackerEntry>> =
        customTrackerEntryDao.observeRecent(limit)

    suspend fun addCustomTrackerEntry(entry: CustomTrackerEntry): Long =
        customTrackerEntryDao.insert(entry).also { onDataChanged() }

    suspend fun updateCustomTrackerEntry(entry: CustomTrackerEntry) {
        customTrackerEntryDao.update(entry)
        onDataChanged()
    }

    suspend fun deleteCustomTrackerEntry(entry: CustomTrackerEntry) {
        customTrackerEntryDao.delete(entry)
        onDataChanged()
    }

    // Bathroom Logs
    fun observeBathroomLogs(dogId: Long): Flow<List<BathroomLog>> =
        bathroomLogDao.observeForDog(dogId)

    fun observeRecentBathroomLogs(limit: Int = 50): Flow<List<BathroomLog>> =
        bathroomLogDao.observeRecent(limit)

    suspend fun addBathroomLog(log: BathroomLog): Long =
        bathroomLogDao.insert(log).also { onDataChanged() }

    suspend fun deleteBathroomLog(log: BathroomLog) {
        bathroomLogDao.delete(log)
        onDataChanged()
    }

    // Cough Logs
    fun observeCoughLogs(dogId: Long): Flow<List<CoughLog>> =
        coughLogDao.observeForDog(dogId)

    fun observeRecentCoughLogs(limit: Int = 50): Flow<List<CoughLog>> =
        coughLogDao.observeRecent(limit)

    suspend fun addCoughLog(log: CoughLog): Long =
        coughLogDao.insert(log).also { onDataChanged() }

    suspend fun deleteCoughLog(log: CoughLog) {
        coughLogDao.delete(log)
        onDataChanged()
    }

    // Growth Photos
    fun observeGrowthPhotos(dogId: Long): Flow<List<GrowthPhotoLog>> =
        growthPhotoLogDao.observeForDog(dogId)

    fun observeLatestGrowthPhoto(dogId: Long): Flow<GrowthPhotoLog?> =
        growthPhotoLogDao.observeLatestForDog(dogId)

    suspend fun getLatestGrowthPhoto(dogId: Long): GrowthPhotoLog? =
        growthPhotoLogDao.getLatestForDog(dogId)

    fun observeRecentGrowthPhotos(limit: Int = 50): Flow<List<GrowthPhotoLog>> =
        growthPhotoLogDao.observeRecent(limit)

    suspend fun addGrowthPhoto(log: GrowthPhotoLog): Long =
        growthPhotoLogDao.insert(log).also {
            onGrowthPhotoAdded(log.dogId, log.timestampEpochMs)
            onDataChanged()
        }

    suspend fun updateGrowthPhoto(log: GrowthPhotoLog) {
        growthPhotoLogDao.update(log)
        onDataChanged()
    }

    suspend fun deleteGrowthPhoto(log: GrowthPhotoLog) {
        growthPhotoLogDao.delete(log)
        onDataChanged()
    }

    // Medical Records (Banfield & Vet Summaries)
    fun observeMedicalRecords(dogId: Long): Flow<List<MedicalRecord>> =
        medicalRecordDao.observeForDog(dogId)

    fun observeAllMedicalRecords(): Flow<List<MedicalRecord>> =
        medicalRecordDao.observeAll()

    suspend fun addMedicalRecord(record: MedicalRecord): Long =
        medicalRecordDao.insert(record).also { onDataChanged() }

    suspend fun updateMedicalRecord(record: MedicalRecord) {
        medicalRecordDao.update(record)
        onDataChanged()
    }

    suspend fun deleteMedicalRecord(record: MedicalRecord) {
        medicalRecordDao.delete(record)
        onDataChanged()
    }
}
