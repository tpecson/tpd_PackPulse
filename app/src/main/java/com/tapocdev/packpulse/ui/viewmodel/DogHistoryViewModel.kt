package com.tapocdev.packpulse.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tapocdev.packpulse.data.local.entity.BathroomLog
import com.tapocdev.packpulse.data.local.entity.CoughLog
import com.tapocdev.packpulse.data.local.entity.CustomTrackerEntry
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.GrowthPhotoLog
import com.tapocdev.packpulse.data.local.entity.HealthTracker
import com.tapocdev.packpulse.data.local.entity.MedicalRecord
import com.tapocdev.packpulse.data.repository.PackPulseRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HistoryCategory(val label: String) {
    ALL("All"),
    BATHROOM("Bathroom"),
    COUGH("Cough & Fatigue"),
    GROWTH_PHOTOS("Growth Photos"),
    MEDICAL_RECORDS("Banfield Records"),
    CUSTOM_TRACKERS("Custom & Labs")
}

sealed interface TimelineEvent {
    val timestampEpochMs: Long
    val uniqueKey: String

    data class Bathroom(val log: BathroomLog) : TimelineEvent {
        override val timestampEpochMs: Long get() = log.timestampEpochMs
        override val uniqueKey: String get() = "bathroom_${log.id}"
    }

    data class Cough(val log: CoughLog) : TimelineEvent {
        override val timestampEpochMs: Long get() = log.timestampEpochMs
        override val uniqueKey: String get() = "cough_${log.id}"
    }

    data class GrowthPhoto(val log: GrowthPhotoLog) : TimelineEvent {
        override val timestampEpochMs: Long get() = log.timestampEpochMs
        override val uniqueKey: String get() = "growth_${log.id}"
    }

    data class Medical(val record: MedicalRecord) : TimelineEvent {
        override val timestampEpochMs: Long get() = record.visitDateEpochMs
        override val uniqueKey: String get() = "medical_${record.id}"
    }

    data class CustomReading(
        val entry: CustomTrackerEntry,
        val trackerName: String,
        val trackerType: String
    ) : TimelineEvent {
        override val timestampEpochMs: Long get() = entry.timestampEpochMs
        override val uniqueKey: String get() = "custom_${entry.id}"
    }
}

data class DogHistoryUiState(
    val dogs: List<DogProfile> = emptyList(),
    val selectedDog: DogProfile? = null,
    val selectedCategory: HistoryCategory = HistoryCategory.ALL,
    val bathroomLogs: List<BathroomLog> = emptyList(),
    val coughLogs: List<CoughLog> = emptyList(),
    val growthPhotos: List<GrowthPhotoLog> = emptyList(),
    val medicalRecords: List<MedicalRecord> = emptyList(),
    val symptomTrackers: List<HealthTracker> = emptyList(),
    val customTrackers: List<HealthTracker> = emptyList(),
    val customTrackerEntries: List<CustomTrackerEntry> = emptyList(),
    val allChronologicalEvents: List<TimelineEvent> = emptyList(),
    val isLoading: Boolean = true
) {
    fun countFor(category: HistoryCategory): Int = when (category) {
        HistoryCategory.ALL -> allChronologicalEvents.size
        HistoryCategory.BATHROOM -> bathroomLogs.size
        HistoryCategory.COUGH -> coughLogs.size
        HistoryCategory.GROWTH_PHOTOS -> growthPhotos.size
        HistoryCategory.MEDICAL_RECORDS -> medicalRecords.size
        HistoryCategory.CUSTOM_TRACKERS -> customTrackerEntries.size
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class DogHistoryViewModel(
    private val repository: PackPulseRepository,
    private val selectedDogStore: SelectedDogStore
) : ViewModel() {

    private val _selectedCategory = MutableStateFlow(HistoryCategory.ALL)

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

    private data class HistoryBundle(
        val dog: DogProfile?,
        val bathroomLogs: List<BathroomLog>,
        val coughLogs: List<CoughLog>,
        val growthPhotos: List<GrowthPhotoLog>,
        val medicalRecords: List<MedicalRecord>,
        val trackers: List<HealthTracker>,
        val customEntries: List<CustomTrackerEntry>
    )

    private val historyBundleFlow: Flow<HistoryBundle> = effectiveDogIdFlow
        .flatMapLatest { dogId ->
            if (dogId == null) {
                flowOf(
                    HistoryBundle(
                        dog = null,
                        bathroomLogs = emptyList(),
                        coughLogs = emptyList(),
                        growthPhotos = emptyList(),
                        medicalRecords = emptyList(),
                        trackers = emptyList(),
                        customEntries = emptyList()
                    )
                )
            } else {
                combine(
                    repository.observeDog(dogId),
                    repository.observeBathroomLogs(dogId),
                    repository.observeCoughLogs(dogId),
                    repository.observeGrowthPhotos(dogId),
                    repository.observeMedicalRecords(dogId),
                    repository.observeTrackersForDog(dogId),
                    repository.observeCustomTrackerEntries(dogId)
                ) { values ->
                    @Suppress("UNCHECKED_CAST")
                    HistoryBundle(
                        dog = values[0] as DogProfile?,
                        bathroomLogs = values[1] as List<BathroomLog>,
                        coughLogs = values[2] as List<CoughLog>,
                        growthPhotos = values[3] as List<GrowthPhotoLog>,
                        medicalRecords = values[4] as List<MedicalRecord>,
                        trackers = values[5] as List<HealthTracker>,
                        customEntries = values[6] as List<CustomTrackerEntry>
                    )
                }
            }
        }

    val uiState: StateFlow<DogHistoryUiState> = combine(
        dogsFlow,
        historyBundleFlow,
        _selectedCategory
    ) { dogs, bundle, category ->
        val trackerById = bundle.trackers.associateBy { it.id }
        val symptomTrackers = bundle.trackers.filter {
            it.trackerCategory == HealthTracker.CATEGORY_SYMPTOM
        }
        val customTrackers = bundle.trackers.filter {
            it.trackerCategory != HealthTracker.CATEGORY_SYMPTOM
        }
        val merged = buildList<TimelineEvent> {
            bundle.bathroomLogs.forEach { add(TimelineEvent.Bathroom(it)) }
            bundle.coughLogs.forEach { add(TimelineEvent.Cough(it)) }
            bundle.growthPhotos.forEach { add(TimelineEvent.GrowthPhoto(it)) }
            bundle.medicalRecords.forEach { add(TimelineEvent.Medical(it)) }
            bundle.customEntries.forEach { entry ->
                val tracker = trackerById[entry.trackerId]
                add(
                    TimelineEvent.CustomReading(
                        entry = entry,
                        trackerName = tracker?.name ?: "Custom Tracker",
                        trackerType = tracker?.trackerType ?: HealthTracker.TYPE_LAB_INPUT
                    )
                )
            }
        }.sortedByDescending { it.timestampEpochMs }

        DogHistoryUiState(
            dogs = dogs,
            selectedDog = bundle.dog,
            selectedCategory = category,
            bathroomLogs = bundle.bathroomLogs,
            coughLogs = bundle.coughLogs,
            growthPhotos = bundle.growthPhotos,
            medicalRecords = bundle.medicalRecords,
            symptomTrackers = symptomTrackers,
            customTrackers = customTrackers,
            customTrackerEntries = bundle.customEntries,
            allChronologicalEvents = merged,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DogHistoryUiState()
    )

    fun selectDog(dogId: Long) {
        selectedDogStore.selectDog(dogId)
    }

    fun selectCategory(category: HistoryCategory) {
        _selectedCategory.value = category
    }

    fun addBathroomLog(dogId: Long, bathroomType: String, notes: String) {
        viewModelScope.launch {
            repository.addBathroomLog(
                BathroomLog(
                    dogId = dogId,
                    timestampEpochMs = System.currentTimeMillis(),
                    bathroomType = bathroomType,
                    notes = notes.trim()
                )
            )
        }
    }

    fun deleteBathroomLog(log: BathroomLog) {
        viewModelScope.launch {
            repository.deleteBathroomLog(log)
        }
    }

    fun addCoughLog(dogId: Long, fatigueLevel: String, episodeTag: String, notes: String) {
        viewModelScope.launch {
            repository.addCoughLog(
                CoughLog(
                    dogId = dogId,
                    timestampEpochMs = System.currentTimeMillis(),
                    fatigueLevel = fatigueLevel,
                    episodeTag = episodeTag.trim(),
                    notes = notes.trim()
                )
            )
        }
    }

    fun deleteCoughLog(log: CoughLog) {
        viewModelScope.launch {
            repository.deleteCoughLog(log)
        }
    }

    fun addGrowthPhotoLog(dogId: Long, photoPath: String, notes: String) {
        viewModelScope.launch {
            repository.addGrowthPhoto(
                GrowthPhotoLog(
                    dogId = dogId,
                    timestampEpochMs = System.currentTimeMillis(),
                    photoPath = photoPath.trim(),
                    notes = notes.trim()
                )
            )
        }
    }

    fun deleteGrowthPhotoLog(log: GrowthPhotoLog) {
        viewModelScope.launch {
            repository.deleteGrowthPhoto(log)
        }
    }

    fun saveMedicalRecord(record: MedicalRecord) {
        viewModelScope.launch {
            if (record.id == 0L) {
                repository.addMedicalRecord(record)
            } else {
                repository.updateMedicalRecord(record)
            }
        }
    }

    fun deleteMedicalRecord(record: MedicalRecord) {
        viewModelScope.launch {
            repository.deleteMedicalRecord(record)
        }
    }

    fun logCustomTrackerEntry(tracker: HealthTracker, valueText: String, notes: String) {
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

    fun deleteCustomTrackerEntry(entry: CustomTrackerEntry) {
        viewModelScope.launch {
            repository.deleteCustomTrackerEntry(entry)
        }
    }

    class Factory(
        private val repository: PackPulseRepository,
        private val selectedDogStore: SelectedDogStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(DogHistoryViewModel::class.java)) {
                return DogHistoryViewModel(repository, selectedDogStore) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
