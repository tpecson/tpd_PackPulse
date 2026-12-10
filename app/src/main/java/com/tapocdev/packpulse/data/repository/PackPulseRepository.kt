package com.tapocdev.packpulse.data.repository

import com.tapocdev.packpulse.data.local.PackPulseDatabase
import com.tapocdev.packpulse.data.local.PackPulseSeedData
import com.tapocdev.packpulse.data.local.entity.BathroomLog
import com.tapocdev.packpulse.data.local.entity.CoughLog
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.GrowthPhotoLog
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

    suspend fun ensureSeeded(): Boolean = PackPulseSeedData.seedIfEmpty(database)

    fun observeDogs(): Flow<List<DogProfile>> = dogProfileDao.observeAll()

    fun observeDog(dogId: Long): Flow<DogProfile?> = dogProfileDao.observeById(dogId)

    suspend fun insertDog(dog: DogProfile): Long = dogProfileDao.insert(dog)

    suspend fun updateDog(dog: DogProfile) = dogProfileDao.update(dog)

    suspend fun deleteDog(dog: DogProfile) = dogProfileDao.delete(dog)

    fun observeMeasurements(dogId: Long): Flow<List<MeasurementLog>> =
        measurementLogDao.observeForDog(dogId)

    suspend fun addMeasurement(log: MeasurementLog): Long = measurementLogDao.insert(log)

    fun observeMedications(dogId: Long): Flow<List<MedicationSchedule>> =
        medicationScheduleDao.observeForDog(dogId)

    fun observeActiveMedications(): Flow<List<MedicationSchedule>> =
        medicationScheduleDao.observeActive()

    suspend fun addMedication(schedule: MedicationSchedule): Long =
        medicationScheduleDao.insert(schedule)

    suspend fun updateMedication(schedule: MedicationSchedule) =
        medicationScheduleDao.update(schedule)

    fun observeBathroomLogs(dogId: Long): Flow<List<BathroomLog>> =
        bathroomLogDao.observeForDog(dogId)

    fun observeRecentBathroomLogs(limit: Int = 50): Flow<List<BathroomLog>> =
        bathroomLogDao.observeRecent(limit)

    suspend fun addBathroomLog(log: BathroomLog): Long = bathroomLogDao.insert(log)

    fun observeCoughLogs(dogId: Long): Flow<List<CoughLog>> =
        coughLogDao.observeForDog(dogId)

    fun observeRecentCoughLogs(limit: Int = 50): Flow<List<CoughLog>> =
        coughLogDao.observeRecent(limit)

    suspend fun addCoughLog(log: CoughLog): Long = coughLogDao.insert(log)

    fun observeGrowthPhotos(dogId: Long): Flow<List<GrowthPhotoLog>> =
        growthPhotoLogDao.observeForDog(dogId)

    suspend fun addGrowthPhoto(log: GrowthPhotoLog): Long = growthPhotoLogDao.insert(log)

    fun observeMedicalRecords(dogId: Long): Flow<List<MedicalRecord>> =
        medicalRecordDao.observeForDog(dogId)

    fun observeAllMedicalRecords(): Flow<List<MedicalRecord>> =
        medicalRecordDao.observeAll()

    suspend fun addMedicalRecord(record: MedicalRecord): Long = medicalRecordDao.insert(record)

    suspend fun updateMedicalRecord(record: MedicalRecord) = medicalRecordDao.update(record)
}
