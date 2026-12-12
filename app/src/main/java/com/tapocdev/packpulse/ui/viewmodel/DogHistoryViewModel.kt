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
import com.tapocdev.packpulse.data.local.entity.MedicalLabValue
import com.tapocdev.packpulse.data.local.entity.MedicalRecord
import com.tapocdev.packpulse.data.repository.DogSummarySnapshot
import com.tapocdev.packpulse.data.repository.PackPulseRepository
import com.tapocdev.packpulse.reminders.GrowthReminderConfig
import com.tapocdev.packpulse.reminders.GrowthReminderScheduler
import com.tapocdev.packpulse.ui.components.LabMetricSeries
import com.tapocdev.packpulse.ui.components.XrayTimelineItem
import com.tapocdev.packpulse.ui.components.buildLabMetricSeries
import com.tapocdev.packpulse.ui.components.buildXrayTimelineItems
import com.tapocdev.packpulse.ui.components.dayStartEpochMs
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
    CUSTOM_TRACKERS("Symptoms & Labs"),
    MEDICAL_RECORDS("Vet Clinic Records")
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

    data class Medical(
        val record: MedicalRecord,
        val labValues: List<MedicalLabValue> = emptyList()
    ) : TimelineEvent {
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

data class TimelineDayGroup(
    val dayStartEpochMs: Long,
    val events: List<TimelineEvent>
)

data class DogHistoryUiState(
    val dogs: List<DogProfile> = emptyList(),
    val selectedDog: DogProfile? = null,
    val selectedCategory: HistoryCategory = HistoryCategory.ALL,
    val selectedSymptomTrackerId: Long? = null,
    val bathroomLogs: List<BathroomLog> = emptyList(),
    val coughLogs: List<CoughLog> = emptyList(),
    val growthPhotos: List<GrowthPhotoLog> = emptyList(),
    val medicalRecords: List<MedicalRecord> = emptyList(),
    val medicalLabValues: List<MedicalLabValue> = emptyList(),
    val labMetricSeries: List<LabMetricSeries> = emptyList(),
    val xrayTimelineItems: List<XrayTimelineItem> = emptyList(),
    val symptomTrackers: List<HealthTracker> = emptyList(),
    val customTrackers: List<HealthTracker> = emptyList(),
    val customTrackerEntries: List<CustomTrackerEntry> = emptyList(),
    val allChronologicalEvents: List<TimelineEvent> = emptyList(),
    val filteredTimelineEvents: List<TimelineEvent> = emptyList(),
    val timelineByDay: List<TimelineDayGroup> = emptyList(),
    val growthReminderConfig: GrowthReminderConfig? = null,
    val canScheduleExactAlarms: Boolean = true,
    val isLoading: Boolean = true
) {
    val labValuesByRecordId: Map<Long, List<MedicalLabValue>>
        get() = medicalLabValues
            .filter { it.medicalRecordId != null }
            .groupBy { it.medicalRecordId!! }

    val recordsById: Map<Long, MedicalRecord>
        get() = medicalRecords.associateBy { it.id }
    val selectedSymptomTracker: HealthTracker?
        get() = selectedSymptomTrackerId?.let { id ->
            symptomTrackers.find { it.id == id } ?: customTrackers.find { it.id == id }
        }

    val isGrowthPhotoView: Boolean
        get() = selectedCategory == HistoryCategory.GROWTH_PHOTOS ||
            selectedSymptomTracker?.builtInKey == HealthTracker.BUILTIN_FACIAL_GROWTH

    fun countFor(category: HistoryCategory): Int = when (category) {
        HistoryCategory.ALL -> allChronologicalEvents.size
        HistoryCategory.BATHROOM -> bathroomLogs.size
        HistoryCategory.COUGH -> coughLogs.size
        HistoryCategory.GROWTH_PHOTOS -> growthPhotos.size
        HistoryCategory.MEDICAL_RECORDS -> medicalRecords.size
        HistoryCategory.CUSTOM_TRACKERS -> customTrackerEntries.size
    }

    fun countForTracker(tracker: HealthTracker): Int = when (tracker.builtInKey) {
        HealthTracker.BUILTIN_URINATION -> bathroomLogs.size
        HealthTracker.BUILTIN_COUGH -> coughLogs.size
        HealthTracker.BUILTIN_FACIAL_GROWTH -> growthPhotos.size
        else -> customTrackerEntries.count { it.trackerId == tracker.id }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class DogHistoryViewModel(
    private val repository: PackPulseRepository,
    private val selectedDogStore: SelectedDogStore,
    private val reminderScheduler: GrowthReminderScheduler? = null
) : ViewModel() {

    private val _selectedCategory = MutableStateFlow(HistoryCategory.ALL)
    private val _selectedSymptomTrackerId = MutableStateFlow<Long?>(null)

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
        val medicalLabValues: List<MedicalLabValue>,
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
                        medicalLabValues = emptyList(),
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
                    repository.observeMedicalLabValues(dogId),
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
                        medicalLabValues = values[5] as List<MedicalLabValue>,
                        trackers = values[6] as List<HealthTracker>,
                        customEntries = values[7] as List<CustomTrackerEntry>
                    )
                }
            }
        }

    private val reminderConfigsFlow: Flow<Map<Long, GrowthReminderConfig>> =
        reminderScheduler?.settingsStore?.configs ?: flowOf(emptyMap())

    val uiState: StateFlow<DogHistoryUiState> = combine(
        dogsFlow,
        historyBundleFlow,
        _selectedCategory,
        _selectedSymptomTrackerId,
        reminderConfigsFlow
    ) { dogs, bundle, category, requestedTrackerId, reminderConfigs ->
        val trackerById = bundle.trackers.associateBy { it.id }
        val symptomTrackers = bundle.trackers.filter {
            it.trackerCategory == HealthTracker.CATEGORY_SYMPTOM
        }
        val customTrackers = bundle.trackers.filter {
            it.trackerCategory != HealthTracker.CATEGORY_SYMPTOM
        }

        // Only keep tracker filter if it belongs to the currently selected dog
        val activeTrackerFilter = requestedTrackerId?.let { trackerById[it] }

        val labsByRecordId = bundle.medicalLabValues
            .filter { it.medicalRecordId != null }
            .groupBy { it.medicalRecordId!! }

        val merged = buildList<TimelineEvent> {
            bundle.bathroomLogs.forEach { add(TimelineEvent.Bathroom(it)) }
            bundle.coughLogs.forEach { add(TimelineEvent.Cough(it)) }
            bundle.growthPhotos.forEach { add(TimelineEvent.GrowthPhoto(it)) }
            bundle.medicalRecords.forEach { rec ->
                add(TimelineEvent.Medical(rec, labsByRecordId[rec.id].orEmpty()))
            }
            bundle.customEntries.forEach { entry ->
                val tracker = trackerById[entry.trackerId]
                val effectiveType = when {
                    tracker == null -> HealthTracker.TYPE_LAB_INPUT
                    tracker.trackerCategory == HealthTracker.CATEGORY_SYMPTOM ->
                        HealthTracker.normalizeSymptomType(tracker.trackerType)
                    else -> tracker.trackerType
                }
                add(
                    TimelineEvent.CustomReading(
                        entry = entry,
                        trackerName = tracker?.name ?: "Custom Tracker",
                        trackerType = effectiveType
                    )
                )
            }
        }.sortedByDescending { it.timestampEpochMs }

        val filtered = if (activeTrackerFilter != null) {
            when (activeTrackerFilter.builtInKey) {
                HealthTracker.BUILTIN_URINATION -> merged.filterIsInstance<TimelineEvent.Bathroom>()
                HealthTracker.BUILTIN_COUGH -> merged.filterIsInstance<TimelineEvent.Cough>()
                HealthTracker.BUILTIN_FACIAL_GROWTH -> merged.filterIsInstance<TimelineEvent.GrowthPhoto>()
                else -> merged.filter {
                    it is TimelineEvent.CustomReading && it.entry.trackerId == activeTrackerFilter.id
                }
            }
        } else {
            when (category) {
                HistoryCategory.ALL -> merged
                HistoryCategory.BATHROOM -> merged.filterIsInstance<TimelineEvent.Bathroom>()
                HistoryCategory.COUGH -> merged.filterIsInstance<TimelineEvent.Cough>()
                HistoryCategory.GROWTH_PHOTOS -> merged.filterIsInstance<TimelineEvent.GrowthPhoto>()
                HistoryCategory.MEDICAL_RECORDS -> merged.filterIsInstance<TimelineEvent.Medical>()
                HistoryCategory.CUSTOM_TRACKERS -> merged.filterIsInstance<TimelineEvent.CustomReading>()
            }
        }

        val groupedByDay = filtered
            .groupBy { dayStartEpochMs(it.timestampEpochMs) }
            .entries
            .sortedByDescending { it.key }
            .map { (dayStart, dayEvents) ->
                TimelineDayGroup(
                    dayStartEpochMs = dayStart,
                    events = dayEvents.sortedByDescending { it.timestampEpochMs }
                )
            }

        val reminderConfig = bundle.dog?.id?.let { dogId ->
            reminderConfigs[dogId] ?: GrowthReminderConfig.defaultForDog(dogId)
        }

        val labSeries = buildLabMetricSeries(bundle.medicalLabValues)
        val xrayItems = buildXrayTimelineItems(bundle.medicalRecords)

        DogHistoryUiState(
            dogs = dogs,
            selectedDog = bundle.dog,
            selectedCategory = category,
            selectedSymptomTrackerId = activeTrackerFilter?.id,
            bathroomLogs = bundle.bathroomLogs,
            coughLogs = bundle.coughLogs,
            growthPhotos = bundle.growthPhotos,
            medicalRecords = bundle.medicalRecords,
            medicalLabValues = bundle.medicalLabValues,
            labMetricSeries = labSeries,
            xrayTimelineItems = xrayItems,
            symptomTrackers = symptomTrackers,
            customTrackers = customTrackers,
            customTrackerEntries = bundle.customEntries,
            allChronologicalEvents = merged,
            filteredTimelineEvents = filtered,
            timelineByDay = groupedByDay,
            growthReminderConfig = reminderConfig,
            canScheduleExactAlarms = reminderScheduler?.canScheduleExactAlarms() ?: true,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DogHistoryUiState()
    )

    fun selectDog(dogId: Long) {
        _selectedSymptomTrackerId.value = null
        selectedDogStore.selectDog(dogId)
    }

    fun selectCategory(category: HistoryCategory) {
        _selectedSymptomTrackerId.value = null
        _selectedCategory.value = category
    }

    fun selectSymptomTracker(trackerId: Long?) {
        _selectedSymptomTrackerId.value = trackerId
        if (trackerId != null) {
            _selectedCategory.value = HistoryCategory.ALL
        }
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

    fun updateGrowthPhotoNotes(log: GrowthPhotoLog, notes: String) {
        viewModelScope.launch {
            repository.updateGrowthPhoto(log.copy(notes = notes.trim()))
        }
    }

    fun deleteGrowthPhotoLog(log: GrowthPhotoLog) {
        viewModelScope.launch {
            repository.deleteGrowthPhoto(log)
        }
    }

    fun scheduleGrowthReminder(dogId: Long, intervalDays: Int, hourOfDay: Int, minute: Int) {
        val scheduler = reminderScheduler ?: return
        scheduler.scheduleReminder(
            dogId = dogId,
            intervalDays = intervalDays,
            hourOfDay = hourOfDay,
            minute = minute
        )
    }

    fun disableGrowthReminder(dogId: Long) {
        reminderScheduler?.cancelReminder(dogId)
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

    fun saveMedicalRecordWithLabValues(
        record: MedicalRecord,
        labValues: List<MedicalLabValue>
    ) {
        viewModelScope.launch {
            repository.saveMedicalRecordWithLabValues(record, labValues)
        }
    }

    fun deleteMedicalRecord(record: MedicalRecord) {
        viewModelScope.launch {
            repository.deleteMedicalRecord(record)
        }
    }

    suspend fun loadDogSummarySnapshot(dogId: Long): DogSummarySnapshot? =
        repository.loadDogSummarySnapshot(dogId)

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
        private val selectedDogStore: SelectedDogStore,
        private val reminderScheduler: GrowthReminderScheduler? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(DogHistoryViewModel::class.java)) {
                return DogHistoryViewModel(
                    repository = repository,
                    selectedDogStore = selectedDogStore,
                    reminderScheduler = reminderScheduler
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
