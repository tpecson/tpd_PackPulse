package com.tapocdev.packpulse.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tapocdev.packpulse.data.local.entity.ClothingAndBootMeasurements
import com.tapocdev.packpulse.data.local.entity.CustomTrackerEntry
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.HealthTracker
import com.tapocdev.packpulse.data.local.entity.MeasurementLog
import com.tapocdev.packpulse.data.local.entity.MedicationSchedule
import com.tapocdev.packpulse.data.local.entity.TrackedMeasurementCategory
import com.tapocdev.packpulse.data.local.entity.TrackedMeasurementMetric
import com.tapocdev.packpulse.data.repository.PackPulseRepository
import com.tapocdev.packpulse.data.settings.AppSettingsState
import com.tapocdev.packpulse.data.settings.AppSettingsStore
import com.tapocdev.packpulse.data.settings.MeasurementUnitConverter
import com.tapocdev.packpulse.data.settings.QuickChooseMedicationPreset
import com.tapocdev.packpulse.data.settings.UnitSystem
import com.tapocdev.packpulse.reminders.GrowthReminderScheduler
import com.tapocdev.packpulse.reminders.MedicationReminderScheduler
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SymptomTrackerTemplate(
    val name: String,
    val trackerType: String,
    val builtInKey: String? = null,
    val unit: String = "",
    val notes: String = ""
)

data class DogProfileUiState(
    val dogs: List<DogProfile> = emptyList(),
    val allDogsIncludingArchived: List<DogProfile> = emptyList(),
    val selectedDog: DogProfile? = null,
    val measurements: List<MeasurementLog> = emptyList(),
    val medications: List<MedicationSchedule> = emptyList(),
    val symptomTrackers: List<HealthTracker> = emptyList(),
    val availableSymptomTemplates: List<SymptomTrackerTemplate> = defaultSymptomTemplates(),
    val medicationQuickPresets: List<QuickChooseMedicationPreset> = AppSettingsState.defaultMedicationQuickPresets(),
    val measurementTypes: List<String> = AppSettingsState.defaultMeasurementTypes(),
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    val customTrackers: List<HealthTracker> = emptyList(),
    val customTrackerEntries: List<CustomTrackerEntry> = emptyList(),
    val activeMedicationCountByDog: Map<Long, Int> = emptyMap(),
    val activeTrackerCountByDog: Map<Long, Int> = emptyMap(),
    val firstLaunchDisclaimerAccepted: Boolean = true,
    val isLoading: Boolean = true
)

fun defaultSymptomTemplates(): List<SymptomTrackerTemplate> =
    AppSettingsState.defaultGlobalSymptomTrackers().map {
        SymptomTrackerTemplate(
            name = it.name,
            trackerType = it.trackerType,
            builtInKey = it.builtInKey,
            unit = it.unit,
            notes = it.notes
        )
    }

@OptIn(ExperimentalCoroutinesApi::class)
class DogProfileViewModel(
    private val repository: PackPulseRepository,
    private val selectedDogStore: SelectedDogStore,
    private val appSettingsStore: AppSettingsStore? = null,
    private val reminderScheduler: GrowthReminderScheduler? = null,
    private val medicationReminderScheduler: MedicationReminderScheduler? = null
) : ViewModel() {

    private val dogsFlow: Flow<List<DogProfile>> = repository.observeDogs()
    private val allDogsFlow: Flow<List<DogProfile>> = repository.observeAllDogsIncludingArchived()
    private val settingsFlow: Flow<AppSettingsState> =
        appSettingsStore?.settings ?: flowOf(AppSettingsState())

    private val effectiveDogIdFlow: Flow<Long?> = combine(
        dogsFlow,
        selectedDogStore.selectedDogId
    ) { dogs, selectedId ->
        when {
            dogs.isEmpty() -> null
            selectedId != null && dogs.any { it.id == selectedId } -> selectedId
            else -> dogs.first().id
        }
    }

    private data class DogDetailsBundle(
        val dog: DogProfile?,
        val measurements: List<MeasurementLog>,
        val medications: List<MedicationSchedule>,
        val trackers: List<HealthTracker>,
        val customEntries: List<CustomTrackerEntry>
    )

    private val selectedDogDetailsFlow: Flow<DogDetailsBundle> = effectiveDogIdFlow
        .flatMapLatest { dogId ->
            if (dogId == null) {
                flowOf(
                    DogDetailsBundle(
                        dog = null,
                        measurements = emptyList(),
                        medications = emptyList(),
                        trackers = emptyList(),
                        customEntries = emptyList()
                    )
                )
            } else {
                combine(
                    repository.observeDog(dogId),
                    repository.observeMeasurements(dogId),
                    repository.observeMedications(dogId),
                    repository.observeTrackersForDog(dogId),
                    repository.observeCustomTrackerEntries(dogId)
                ) { dog, measurements, medications, trackers, customEntries ->
                    DogDetailsBundle(
                        dog = dog,
                        measurements = measurements,
                        medications = medications,
                        trackers = trackers,
                        customEntries = customEntries
                    )
                }
            }
        }

    val uiState: StateFlow<DogProfileUiState> = combine(
        dogsFlow,
        allDogsFlow,
        selectedDogDetailsFlow,
        repository.observeAllMedications(),
        repository.observeAllActiveTrackers(),
        repository.observeAllSymptomTrackers(),
        settingsFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val dogs = values[0] as List<DogProfile>
        @Suppress("UNCHECKED_CAST")
        val allDogs = values[1] as List<DogProfile>
        val details = values[2] as DogDetailsBundle
        @Suppress("UNCHECKED_CAST")
        val allMeds = values[3] as List<MedicationSchedule>
        @Suppress("UNCHECKED_CAST")
        val activeTrackers = values[4] as List<HealthTracker>
        @Suppress("UNCHECKED_CAST")
        val allSymptomTrackers = values[5] as List<HealthTracker>
        val appSettings = values[6] as AppSettingsState

        val activeMeds = allMeds.filter { it.active }
        val symptomTrackers = details.trackers.filter {
            it.trackerCategory == HealthTracker.CATEGORY_SYMPTOM
        }
        val customTrackers = details.trackers.filter {
            it.trackerCategory != HealthTracker.CATEGORY_SYMPTOM
        }
        DogProfileUiState(
            dogs = dogs,
            allDogsIncludingArchived = allDogs,
            selectedDog = details.dog,
            measurements = details.measurements,
            medications = details.medications,
            symptomTrackers = symptomTrackers,
            availableSymptomTemplates = buildSymptomTemplates(allSymptomTrackers, appSettings),
            medicationQuickPresets = buildMedicationQuickPresets(allMeds, appSettings),
            measurementTypes = appSettings.measurementTypes,
            unitSystem = appSettings.unitSystem,
            customTrackers = customTrackers,
            customTrackerEntries = details.customEntries,
            activeMedicationCountByDog = activeMeds.groupingBy { it.dogId }.eachCount(),
            activeTrackerCountByDog = activeTrackers.groupingBy { it.dogId }.eachCount(),
            firstLaunchDisclaimerAccepted = if (appSettingsStore != null) {
                appSettings.firstLaunchDisclaimerAccepted
            } else {
                true
            },
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DogProfileUiState(
            firstLaunchDisclaimerAccepted = appSettingsStore?.current?.firstLaunchDisclaimerAccepted ?: true
        )
    )

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    private fun buildSymptomTemplates(
        savedSymptomTrackers: List<HealthTracker>,
        appSettings: AppSettingsState
    ): List<SymptomTrackerTemplate> {
        val removedKeys = appSettings.removedGlobalTrackerNames
        val byNormalizedName = LinkedHashMap<String, SymptomTrackerTemplate>()

        appSettings.globalSymptomTrackers.forEach { def ->
            val trimmed = def.name.trim()
            if (trimmed.isNotEmpty()) {
                val key = trimmed.lowercase()
                if (key !in removedKeys) {
                    byNormalizedName[key] = SymptomTrackerTemplate(
                        name = trimmed,
                        trackerType = HealthTracker.normalizeSymptomType(def.trackerType),
                        builtInKey = def.builtInKey,
                        unit = def.unit,
                        notes = def.notes
                    )
                }
            }
        }

        savedSymptomTrackers.forEach { tracker ->
            val trimmedName = tracker.name.trim()
            if (trimmedName.isNotEmpty()) {
                val key = trimmedName.lowercase()
                if (key !in removedKeys) {
                    byNormalizedName[key] = SymptomTrackerTemplate(
                        name = trimmedName,
                        trackerType = HealthTracker.normalizeSymptomType(tracker.trackerType),
                        builtInKey = tracker.builtInKey,
                        unit = tracker.unit,
                        notes = tracker.notes
                    )
                }
            }
        }
        return byNormalizedName.values.toList()
    }

    private fun buildMedicationQuickPresets(
        allMedications: List<MedicationSchedule>,
        appSettings: AppSettingsState
    ): List<QuickChooseMedicationPreset> {
        val byNormalizedName = LinkedHashMap<String, QuickChooseMedicationPreset>()

        appSettings.medicationQuickPresets.forEach { preset ->
            val trimmed = preset.medicationName.trim()
            if (trimmed.isNotEmpty()) {
                byNormalizedName[trimmed.lowercase()] = preset.copy(medicationName = trimmed)
            }
        }

        // Include existing medications created in the database (oldest first so newer updates win)
        allMedications.asReversed().forEach { med ->
            val trimmed = med.medicationName.trim()
            if (trimmed.isNotEmpty()) {
                byNormalizedName[trimmed.lowercase()] = QuickChooseMedicationPreset(
                    medicationName = trimmed,
                    dosage = med.dosage.trim(),
                    timesPerDay = med.doseCount,
                    intervalValue = med.normalizedIntervalValue(),
                    intervalUnit = med.resolvedIntervalUnit().storageKey,
                    scheduleNotes = med.scheduleNotes.trim()
                )
            }
        }

        return byNormalizedName.values.toList()
    }

    fun selectDog(dogId: Long) {
        selectedDogStore.selectDog(dogId)
    }

    fun saveDogProfile(dog: DogProfile) {
        viewModelScope.launch {
            if (dog.id == 0L) {
                val insertedId = repository.insertDog(dog)
                selectedDogStore.selectDog(insertedId)
            } else {
                repository.updateDog(dog)
            }
        }
    }

    fun saveClothingAndBootSizes(dog: DogProfile, sizes: ClothingAndBootMeasurements) {
        viewModelScope.launch {
            repository.updateDog(dog.withClothingAndBootMeasurements(sizes))
        }
    }

    fun setDogArchived(dog: DogProfile, archived: Boolean) {
        viewModelScope.launch {
            repository.setDogArchived(dog.id, archived)
            if (archived) {
                reminderScheduler?.cancelReminder(dog.id)
            } else {
                selectedDogStore.selectDog(dog.id)
            }
        }
    }

    fun setUnitSystem(unitSystem: UnitSystem) {
        appSettingsStore?.setUnitSystem(unitSystem)
    }

    fun acceptFirstLaunchDisclaimer() {
        appSettingsStore?.acceptFirstLaunchDisclaimer()
    }

    fun addGlobalSymptomTracker(
        name: String,
        trackerType: String,
        unit: String = "",
        notes: String = "",
        addToDogId: Long? = null
    ) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val normalizedType = HealthTracker.normalizeSymptomType(trackerType)
        appSettingsStore?.addGlobalSymptomTracker(
            name = trimmed,
            trackerType = normalizedType,
            unit = unit,
            notes = notes
        )
        if (addToDogId != null) {
            saveTracker(
                HealthTracker(
                    dogId = addToDogId,
                    name = trimmed,
                    trackerCategory = HealthTracker.CATEGORY_SYMPTOM,
                    trackerType = normalizedType,
                    builtInKey = null,
                    unit = if (normalizedType == HealthTracker.TYPE_NUMERICAL_INPUT) unit.trim() else "",
                    notes = notes.trim(),
                    active = true
                )
            )
        }
    }

    fun removeGlobalSymptomTracker(name: String) {
        appSettingsStore?.removeGlobalSymptomTracker(name)
    }

    fun addMeasurementType(
        label: String,
        logForDogId: Long? = null,
        initialValue: String = "",
        notes: String = ""
    ) {
        val trimmedLabel = label.trim()
        if (trimmedLabel.isEmpty()) return
        appSettingsStore?.addMeasurementType(trimmedLabel)
        val trimmedValue = initialValue.trim()
        if (logForDogId != null && trimmedValue.isNotEmpty()) {
            logMeasurement(
                dogId = logForDogId,
                weightKg = null,
                heightCm = null,
                measurementLabel = trimmedLabel,
                measurementValue = trimmedValue,
                notes = notes,
                updateBaseline = false
            )
        }
    }

    fun removeMeasurementType(label: String) {
        appSettingsStore?.removeMeasurementType(label)
    }

    fun updateDogAvatar(dog: DogProfile, avatarPath: String?, avatarPreset: String = dog.avatarPreset) {
        viewModelScope.launch {
            repository.updateDog(
                dog.copy(
                    avatarPath = avatarPath,
                    avatarPreset = avatarPreset
                )
            )
        }
    }

    fun logMeasurement(
        dogId: Long,
        weightKg: Double?,
        heightCm: Double?,
        measurementLabel: String,
        measurementValue: String,
        notes: String,
        updateBaseline: Boolean
    ) {
        viewModelScope.launch {
            val trimmedLabel = measurementLabel.trim()
            val trimmedValue = measurementValue.trim()
            val matchedFitMetric = TrackedMeasurementMetric.fromLabel(trimmedLabel)
                ?.takeIf { it.category != TrackedMeasurementCategory.CORE_VITALS }
            val activeUnit = appSettingsStore?.current?.unitSystem ?: UnitSystem.METRIC
            val canonicalCm = matchedFitMetric?.let {
                MeasurementUnitConverter.parseLengthCmFromText(trimmedValue, fallbackUnitSystem = activeUnit)
            }
            repository.addMeasurement(
                log = MeasurementLog(
                    dogId = dogId,
                    timestampEpochMs = System.currentTimeMillis(),
                    weightKg = weightKg,
                    heightCm = heightCm,
                    measurementLabel = trimmedLabel,
                    measurementValue = trimmedValue,
                    notes = notes.trim(),
                    measurementKey = matchedFitMetric?.key,
                    canonicalLengthCm = canonicalCm
                ),
                updateDogBaseline = updateBaseline
            )
        }
    }

    fun deleteMeasurement(log: MeasurementLog) {
        viewModelScope.launch {
            repository.deleteMeasurement(log)
        }
    }

    fun saveMedication(schedule: MedicationSchedule) {
        viewModelScope.launch {
            val savedSchedule = if (schedule.id == 0L) {
                val insertedId = repository.addMedication(schedule)
                appSettingsStore?.addMedicationQuickPreset(
                    QuickChooseMedicationPreset(
                        medicationName = schedule.medicationName,
                        dosage = schedule.dosage,
                        timesPerDay = schedule.doseCount,
                        intervalValue = schedule.normalizedIntervalValue(),
                        intervalUnit = schedule.resolvedIntervalUnit().storageKey,
                        scheduleNotes = schedule.scheduleNotes
                    )
                )
                schedule.copy(id = insertedId)
            } else {
                repository.updateMedication(schedule)
                schedule
            }
            medicationReminderScheduler?.scheduleOrCancelForMedication(savedSchedule)
        }
    }

    fun toggleMedication(schedule: MedicationSchedule) {
        viewModelScope.launch {
            val updated = schedule.copy(active = !schedule.active)
            repository.updateMedication(updated)
            medicationReminderScheduler?.scheduleOrCancelForMedication(updated)
        }
    }

    fun deleteMedication(schedule: MedicationSchedule) {
        viewModelScope.launch {
            repository.deleteMedication(schedule)
            medicationReminderScheduler?.cancelForMedication(schedule.id)
        }
    }

    fun saveTracker(tracker: HealthTracker) {
        viewModelScope.launch {
            val normalizedType = if (tracker.trackerCategory == HealthTracker.CATEGORY_SYMPTOM) {
                HealthTracker.normalizeSymptomType(tracker.trackerType)
            } else {
                tracker.trackerType
            }
            val stamped = tracker.copy(
                trackerType = normalizedType,
                createdAtEpochMs = if (tracker.createdAtEpochMs == 0L) {
                    System.currentTimeMillis()
                } else {
                    tracker.createdAtEpochMs
                }
            )
            if (stamped.trackerCategory == HealthTracker.CATEGORY_SYMPTOM && stamped.name.isNotBlank()) {
                appSettingsStore?.addGlobalSymptomTracker(
                    name = stamped.name,
                    trackerType = normalizedType,
                    unit = stamped.unit,
                    notes = stamped.notes,
                    builtInKey = stamped.builtInKey
                )
            }
            if (stamped.id == 0L) {
                repository.addTracker(stamped)
            } else {
                repository.updateTracker(stamped)
            }
        }
    }

    fun toggleTracker(tracker: HealthTracker) {
        viewModelScope.launch {
            repository.updateTracker(tracker.copy(active = !tracker.active))
        }
    }

    fun deleteTracker(tracker: HealthTracker) {
        viewModelScope.launch {
            repository.deleteTracker(tracker)
        }
    }

    fun logCustomTrackerEntry(
        tracker: HealthTracker,
        valueText: String,
        notes: String
    ) {
        viewModelScope.launch {
            repository.addCustomTrackerEntry(
                CustomTrackerEntry(
                    trackerId = tracker.id,
                    dogId = tracker.dogId,
                    timestampEpochMs = System.currentTimeMillis(),
                    valueText = valueText.trim(),
                    unit = tracker.unit,
                    notes = notes.trim()
                )
            )
        }
    }

    class Factory(
        private val repository: PackPulseRepository,
        private val selectedDogStore: SelectedDogStore,
        private val appSettingsStore: AppSettingsStore? = null,
        private val reminderScheduler: GrowthReminderScheduler? = null,
        private val medicationReminderScheduler: MedicationReminderScheduler? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(DogProfileViewModel::class.java)) {
                return DogProfileViewModel(
                    repository = repository,
                    selectedDogStore = selectedDogStore,
                    appSettingsStore = appSettingsStore,
                    reminderScheduler = reminderScheduler,
                    medicationReminderScheduler = medicationReminderScheduler
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
