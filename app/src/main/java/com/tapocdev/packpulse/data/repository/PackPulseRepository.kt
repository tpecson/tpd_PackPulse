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
import com.tapocdev.packpulse.data.local.entity.MedicalLabValue
import com.tapocdev.packpulse.data.local.entity.MedicalRecord
import com.tapocdev.packpulse.data.local.entity.MedicationAiSummary
import com.tapocdev.packpulse.data.local.entity.MedicationDoseLog
import com.tapocdev.packpulse.data.local.entity.MedicationSchedule
import com.tapocdev.packpulse.data.local.entity.TrackedMeasurementCategory
import com.tapocdev.packpulse.data.local.entity.TrackedMeasurementMetric
import com.tapocdev.packpulse.data.settings.MeasurementUnitConverter
import com.tapocdev.packpulse.data.settings.UnitSystem
import kotlin.math.abs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class PackPulseRepository(
    private val database: PackPulseDatabase,
    private val onGrowthPhotoAdded: (dogId: Long, timestampEpochMs: Long) -> Unit = { _, _ -> },
    private val onDataChanged: () -> Unit = {}
) {
    private val dogProfileDao = database.dogProfileDao()
    private val measurementLogDao = database.measurementLogDao()
    private val medicationScheduleDao = database.medicationScheduleDao()
    private val medicationDoseLogDao = database.medicationDoseLogDao()
    private val medicationAiSummaryDao = database.medicationAiSummaryDao()
    private val bathroomLogDao = database.bathroomLogDao()
    private val coughLogDao = database.coughLogDao()
    private val growthPhotoLogDao = database.growthPhotoLogDao()
    private val medicalRecordDao = database.medicalRecordDao()
    private val medicalLabValueDao = database.medicalLabValueDao()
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

    suspend fun insertDog(
        dog: DogProfile,
        recordInitialMeasurements: Boolean = true,
        timestampEpochMs: Long = System.currentTimeMillis()
    ): Long = database.withTransaction {
        val insertedId = dogProfileDao.insert(dog)
        if (recordInitialMeasurements) {
            if (dog.weightKg != null || dog.heightCm != null) {
                measurementLogDao.insert(
                    MeasurementLog(
                        dogId = insertedId,
                        timestampEpochMs = timestampEpochMs,
                        weightKg = dog.weightKg,
                        heightCm = dog.heightCm,
                        measurementKey = when {
                            dog.weightKg != null && dog.heightCm == null -> TrackedMeasurementMetric.WEIGHT.key
                            dog.weightKg == null -> TrackedMeasurementMetric.HEIGHT.key
                            else -> null
                        },
                        measurementLabel = when {
                            dog.weightKg != null && dog.heightCm == null -> TrackedMeasurementMetric.WEIGHT.label
                            dog.weightKg == null -> TrackedMeasurementMetric.HEIGHT.label
                            else -> ""
                        },
                        notes = "Initial profile measurement"
                    )
                )
            }
            TrackedMeasurementMetric.clothingAndBootMetrics.forEach { metric ->
                val valueCm = metric.readCanonicalFrom(dog)
                if (valueCm != null) {
                    measurementLogDao.insert(
                        MeasurementLog(
                            dogId = insertedId,
                            timestampEpochMs = timestampEpochMs,
                            measurementKey = metric.key,
                            canonicalLengthCm = valueCm,
                            measurementLabel = metric.label,
                            measurementValue = MeasurementUnitConverter.formatFineLength(
                                valueCm,
                                UnitSystem.METRIC
                            ),
                            notes = "Initial fit measurement"
                        )
                    )
                }
            }
        }
        insertedId
    }.also { onDataChanged() }

    suspend fun updateDog(
        dog: DogProfile,
        recordMeasurementChanges: Boolean = true,
        timestampEpochMs: Long = System.currentTimeMillis()
    ) {
        database.withTransaction {
            val existing = dogProfileDao.getById(dog.id)
            dogProfileDao.update(dog)

            if (recordMeasurementChanges && existing != null) {
                val weightChanged = isMeasurementChanged(existing.weightKg, dog.weightKg)
                val heightChanged = isMeasurementChanged(existing.heightCm, dog.heightCm)
                val changedFitMetrics = TrackedMeasurementMetric.clothingAndBootMetrics.mapNotNull { metric ->
                    val oldVal = metric.readCanonicalFrom(existing)
                    val newVal = metric.readCanonicalFrom(dog)
                    if (newVal != null && isMeasurementChanged(oldVal, newVal)) {
                        Triple(metric, oldVal, newVal)
                    } else {
                        null
                    }
                }

                if (weightChanged || heightChanged || changedFitMetrics.isNotEmpty()) {
                    val existingLogs = measurementLogDao.getAllForDog(dog.id)

                    if (weightChanged && existing.weightKg != null && existingLogs.none { it.weightKg != null }) {
                        measurementLogDao.insert(
                            MeasurementLog(
                                dogId = dog.id,
                                timestampEpochMs = (timestampEpochMs - 1_000L).coerceAtLeast(0L),
                                weightKg = existing.weightKg,
                                measurementKey = TrackedMeasurementMetric.WEIGHT.key,
                                measurementLabel = TrackedMeasurementMetric.WEIGHT.label,
                                notes = "Previous profile measurement"
                            )
                        )
                    }
                    if (heightChanged && existing.heightCm != null && existingLogs.none { it.heightCm != null }) {
                        measurementLogDao.insert(
                            MeasurementLog(
                                dogId = dog.id,
                                timestampEpochMs = (timestampEpochMs - 1_000L).coerceAtLeast(0L),
                                heightCm = existing.heightCm,
                                measurementKey = TrackedMeasurementMetric.HEIGHT.key,
                                measurementLabel = TrackedMeasurementMetric.HEIGHT.label,
                                notes = "Previous profile measurement"
                            )
                        )
                    }
                    if (weightChanged || heightChanged) {
                        val loggedWeight = if (weightChanged) dog.weightKg else null
                        val loggedHeight = if (heightChanged) dog.heightCm else null
                        measurementLogDao.insert(
                            MeasurementLog(
                                dogId = dog.id,
                                timestampEpochMs = timestampEpochMs,
                                weightKg = loggedWeight,
                                heightCm = loggedHeight,
                                measurementKey = when {
                                    loggedWeight != null && loggedHeight == null -> TrackedMeasurementMetric.WEIGHT.key
                                    loggedHeight != null && loggedWeight == null -> TrackedMeasurementMetric.HEIGHT.key
                                    else -> null
                                },
                                measurementLabel = when {
                                    loggedWeight != null && loggedHeight == null -> TrackedMeasurementMetric.WEIGHT.label
                                    loggedHeight != null && loggedWeight == null -> TrackedMeasurementMetric.HEIGHT.label
                                    else -> ""
                                },
                                notes = "Updated profile measurement"
                            )
                        )
                    }

                    changedFitMetrics.forEach { (metric, oldVal, newVal) ->
                        if (oldVal != null && existingLogs.none { logMatchesFitMetric(it, metric) }) {
                            measurementLogDao.insert(
                                MeasurementLog(
                                    dogId = dog.id,
                                    timestampEpochMs = (timestampEpochMs - 1_000L).coerceAtLeast(0L),
                                    measurementKey = metric.key,
                                    canonicalLengthCm = oldVal,
                                    measurementLabel = metric.label,
                                    measurementValue = MeasurementUnitConverter.formatFineLength(
                                        oldVal,
                                        UnitSystem.METRIC
                                    ),
                                    notes = "Previous fit size"
                                )
                            )
                        }
                        measurementLogDao.insert(
                            MeasurementLog(
                                dogId = dog.id,
                                timestampEpochMs = timestampEpochMs,
                                measurementKey = metric.key,
                                canonicalLengthCm = newVal,
                                measurementLabel = metric.label,
                                measurementValue = MeasurementUnitConverter.formatFineLength(
                                    newVal,
                                    UnitSystem.METRIC
                                ),
                                notes = if (oldVal == null) "Initial fit measurement" else "Updated fit measurement"
                            )
                        )
                    }
                }
            }
        }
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
        val matchedFitMetric = (TrackedMeasurementMetric.fromKey(log.measurementKey)
            ?: TrackedMeasurementMetric.fromLabel(log.measurementLabel))
            ?.takeIf { it.category != TrackedMeasurementCategory.CORE_VITALS }
        val resolvedCanonicalCm = log.canonicalLengthCm
            ?: matchedFitMetric?.let { MeasurementUnitConverter.parseLengthCmFromText(log.measurementValue) }
        val normalizedLog = if (matchedFitMetric != null) {
            log.copy(
                measurementKey = matchedFitMetric.key,
                canonicalLengthCm = resolvedCanonicalCm
            )
        } else {
            log
        }
        val insertedId = measurementLogDao.insert(normalizedLog)
        if (updateDogBaseline) {
            val dog = dogProfileDao.getById(normalizedLog.dogId)
            if (dog != null) {
                var updatedDog = dog.copy(
                    weightKg = normalizedLog.weightKg ?: dog.weightKg,
                    heightCm = normalizedLog.heightCm ?: dog.heightCm
                )
                if (matchedFitMetric != null && resolvedCanonicalCm != null) {
                    updatedDog = matchedFitMetric.applyCanonicalTo(updatedDog, resolvedCanonicalCm)
                }
                if (updatedDog != dog) {
                    dogProfileDao.update(updatedDog)
                }
            }
        }
        insertedId
    }.also { onDataChanged() }

    private fun isMeasurementChanged(oldValue: Double?, newValue: Double?): Boolean {
        if (newValue == null) return false
        if (oldValue == null) return true
        return abs(newValue - oldValue) >= MEASUREMENT_CHANGE_EPSILON
    }

    private fun logMatchesFitMetric(log: MeasurementLog, metric: TrackedMeasurementMetric): Boolean {
        if (log.measurementKey.equals(metric.key, ignoreCase = true)) return true
        return TrackedMeasurementMetric.fromLabel(log.measurementLabel) == metric
    }

    suspend fun deleteMeasurement(log: MeasurementLog) {
        measurementLogDao.delete(log)
        onDataChanged()
    }

    // Medications & Daily Dose Tracking
    fun observeMedications(dogId: Long): Flow<List<MedicationSchedule>> =
        medicationScheduleDao.observeForDog(dogId)

    fun observeAllMedications(): Flow<List<MedicationSchedule>> =
        medicationScheduleDao.observeAll()

    fun observeActiveMedications(): Flow<List<MedicationSchedule>> =
        medicationScheduleDao.observeActive()

    suspend fun getMedicationById(id: Long): MedicationSchedule? =
        medicationScheduleDao.getById(id)

    suspend fun getReminderEnabledMedications(): List<MedicationSchedule> =
        medicationScheduleDao.getReminderEnabledSchedules()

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

    // Medication AI Summaries (DB cache)
    suspend fun getMedicationAiSummary(medicationName: String): MedicationAiSummary? {
        val key = MedicationAiSummary.normalizeKey(medicationName)
        if (key.isEmpty()) return null
        return medicationAiSummaryDao.getByKey(key)
    }

    fun observeMedicationAiSummary(medicationName: String): Flow<MedicationAiSummary?> {
        val key = MedicationAiSummary.normalizeKey(medicationName)
        return medicationAiSummaryDao.observeByKey(key)
    }

    suspend fun saveMedicationAiSummary(summary: MedicationAiSummary) {
        medicationAiSummaryDao.upsert(summary)
    }

    suspend fun ensureDefaultMedicationSummaries() {
        PackPulseSeedData.seedDefaultMedicationSummaries(database)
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

    // Medical Records (Vet Clinic & Vet Summaries)
    fun observeMedicalRecords(dogId: Long): Flow<List<MedicalRecord>> =
        medicalRecordDao.observeForDog(dogId)

    fun observeAllMedicalRecords(): Flow<List<MedicalRecord>> =
        medicalRecordDao.observeAll()

    suspend fun getMedicalRecordById(id: Long): MedicalRecord? =
        medicalRecordDao.getById(id)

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

    // Parsed Medical Lab Values (Graphable History Metrics)
    fun observeMedicalLabValues(dogId: Long): Flow<List<MedicalLabValue>> =
        medicalLabValueDao.observeForDog(dogId)

    fun observeMedicalLabValuesForRecord(recordId: Long): Flow<List<MedicalLabValue>> =
        medicalLabValueDao.observeForRecord(recordId)

    suspend fun getMedicalLabValuesForRecord(recordId: Long): List<MedicalLabValue> =
        medicalLabValueDao.getForRecord(recordId)

    suspend fun addMedicalLabValue(value: MedicalLabValue): Long =
        medicalLabValueDao.insert(value).also { onDataChanged() }

    suspend fun deleteMedicalLabValue(value: MedicalLabValue) {
        medicalLabValueDao.delete(value)
        onDataChanged()
    }

    suspend fun saveMedicalRecordWithLabValues(
        record: MedicalRecord,
        labValues: List<MedicalLabValue>
    ): Long = database.withTransaction {
        val recordId = if (record.id == 0L) {
            medicalRecordDao.insert(record)
        } else {
            medicalRecordDao.update(record)
            record.id
        }
        medicalLabValueDao.deleteForRecord(recordId)
        if (labValues.isNotEmpty()) {
            val normalized = labValues
                .filter { it.metricName.isNotBlank() }
                .map { item ->
                    item.copy(
                        id = 0L,
                        dogId = record.dogId,
                        medicalRecordId = recordId,
                        metricName = item.metricName.trim(),
                        unit = item.unit.trim(),
                        referenceRangeText = item.referenceRangeText.trim(),
                        measuredAtEpochMs = if (item.measuredAtEpochMs > 0L) {
                            item.measuredAtEpochMs
                        } else {
                            record.visitDateEpochMs
                        },
                        notes = item.notes.trim()
                    )
                }
            if (normalized.isNotEmpty()) {
                medicalLabValueDao.insertAll(normalized)
            }
        }
        recordId
    }.also { onDataChanged() }

    suspend fun loadDogSummarySnapshot(dogId: Long): DogSummarySnapshot? {
        val dog = dogProfileDao.getById(dogId) ?: return null
        return DogSummarySnapshot(
            dog = dog,
            measurements = measurementLogDao.observeForDog(dogId).first(),
            medications = medicationScheduleDao.observeForDog(dogId).first(),
            medicationDoseLogs = medicationDoseLogDao.observeForDog(dogId).first(),
            bathroomLogs = bathroomLogDao.observeForDog(dogId).first(),
            coughLogs = coughLogDao.observeForDog(dogId).first(),
            growthPhotos = growthPhotoLogDao.observeForDog(dogId).first(),
            medicalRecords = medicalRecordDao.observeForDog(dogId).first(),
            labValues = medicalLabValueDao.observeForDog(dogId).first(),
            trackers = healthTrackerDao.observeForDog(dogId).first(),
            customTrackerEntries = customTrackerEntryDao.observeForDog(dogId).first()
        )
    }

    companion object {
        const val MEASUREMENT_CHANGE_EPSILON = 0.02
    }
}

data class DogSummarySnapshot(
    val dog: DogProfile,
    val measurements: List<MeasurementLog>,
    val medications: List<MedicationSchedule>,
    val medicationDoseLogs: List<MedicationDoseLog>,
    val bathroomLogs: List<BathroomLog>,
    val coughLogs: List<CoughLog>,
    val growthPhotos: List<GrowthPhotoLog>,
    val medicalRecords: List<MedicalRecord>,
    val labValues: List<MedicalLabValue>,
    val trackers: List<HealthTracker>,
    val customTrackerEntries: List<CustomTrackerEntry>
)

