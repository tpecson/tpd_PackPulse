package com.tapocdev.packpulse.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tapocdev.packpulse.data.local.entity.CustomTrackerEntry
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.HealthTracker
import com.tapocdev.packpulse.data.local.entity.MeasurementLog
import com.tapocdev.packpulse.data.local.entity.MedicationSchedule
import com.tapocdev.packpulse.data.repository.PackPulseRepository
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
    val selectedDog: DogProfile? = null,
    val measurements: List<MeasurementLog> = emptyList(),
    val medications: List<MedicationSchedule> = emptyList(),
    val symptomTrackers: List<HealthTracker> = emptyList(),
    val availableSymptomTemplates: List<SymptomTrackerTemplate> = defaultSymptomTemplates(),
    val customTrackers: List<HealthTracker> = emptyList(),
    val customTrackerEntries: List<CustomTrackerEntry> = emptyList(),
    val activeMedicationCountByDog: Map<Long, Int> = emptyMap(),
    val activeTrackerCountByDog: Map<Long, Int> = emptyMap(),
    val isLoading: Boolean = true
)

fun defaultSymptomTemplates(): List<SymptomTrackerTemplate> = listOf(
    SymptomTrackerTemplate(
        name = "Urination Tracker",
        trackerType = HealthTracker.TYPE_COUNTER,
        builtInKey = HealthTracker.BUILTIN_URINATION,
        notes = "Track Proin efficacy, frequency, and accidents."
    ),
    SymptomTrackerTemplate(
        name = "Cough Tracker",
        trackerType = HealthTracker.TYPE_COUNTER,
        builtInKey = HealthTracker.BUILTIN_COUGH,
        notes = "Log intermittent cough episodes and post-episode fatigue."
    ),
    SymptomTrackerTemplate(
        name = "Facial Growth Tracker",
        trackerType = HealthTracker.TYPE_IMAGE_MEDIA,
        builtInKey = HealthTracker.BUILTIN_FACIAL_GROWTH,
        notes = "Scheduled photo/video log to compare facial growth over time."
    )
)

@OptIn(ExperimentalCoroutinesApi::class)
class DogProfileViewModel(
    private val repository: PackPulseRepository,
    private val selectedDogStore: SelectedDogStore
) : ViewModel() {

    private val dogsFlow: Flow<List<DogProfile>> = repository.observeDogs()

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
        selectedDogDetailsFlow,
        repository.observeActiveMedications(),
        repository.observeAllActiveTrackers(),
        repository.observeAllSymptomTrackers()
    ) { dogs, details, activeMeds, activeTrackers, allSymptomTrackers ->
        val symptomTrackers = details.trackers.filter {
            it.trackerCategory == HealthTracker.CATEGORY_SYMPTOM
        }
        val customTrackers = details.trackers.filter {
            it.trackerCategory != HealthTracker.CATEGORY_SYMPTOM
        }
        DogProfileUiState(
            dogs = dogs,
            selectedDog = details.dog,
            measurements = details.measurements,
            medications = details.medications,
            symptomTrackers = symptomTrackers,
            availableSymptomTemplates = buildSymptomTemplates(allSymptomTrackers),
            customTrackers = customTrackers,
            customTrackerEntries = details.customEntries,
            activeMedicationCountByDog = activeMeds.groupingBy { it.dogId }.eachCount(),
            activeTrackerCountByDog = activeTrackers.groupingBy { it.dogId }.eachCount(),
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DogProfileUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    private fun buildSymptomTemplates(
        savedSymptomTrackers: List<HealthTracker>
    ): List<SymptomTrackerTemplate> {
        val byNormalizedName = LinkedHashMap<String, SymptomTrackerTemplate>()
        defaultSymptomTemplates().forEach { template ->
            byNormalizedName[template.name.trim().lowercase()] = template
        }
        savedSymptomTrackers.forEach { tracker ->
            val trimmedName = tracker.name.trim()
            if (trimmedName.isNotEmpty()) {
                val key = trimmedName.lowercase()
                byNormalizedName[key] = SymptomTrackerTemplate(
                    name = trimmedName,
                    trackerType = HealthTracker.normalizeSymptomType(tracker.trackerType),
                    builtInKey = tracker.builtInKey,
                    unit = tracker.unit,
                    notes = tracker.notes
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
            repository.addMeasurement(
                log = MeasurementLog(
                    dogId = dogId,
                    timestampEpochMs = System.currentTimeMillis(),
                    weightKg = weightKg,
                    heightCm = heightCm,
                    measurementLabel = measurementLabel.trim(),
                    measurementValue = measurementValue.trim(),
                    notes = notes.trim()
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
            if (schedule.id == 0L) {
                repository.addMedication(schedule)
            } else {
                repository.updateMedication(schedule)
            }
        }
    }

    fun toggleMedication(schedule: MedicationSchedule) {
        viewModelScope.launch {
            repository.updateMedication(schedule.copy(active = !schedule.active))
        }
    }

    fun deleteMedication(schedule: MedicationSchedule) {
        viewModelScope.launch {
            repository.deleteMedication(schedule)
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
        private val selectedDogStore: SelectedDogStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(DogProfileViewModel::class.java)) {
                return DogProfileViewModel(repository, selectedDogStore) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
