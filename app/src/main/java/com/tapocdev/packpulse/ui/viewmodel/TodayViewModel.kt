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
import com.tapocdev.packpulse.data.local.entity.MedicationDoseLog
import com.tapocdev.packpulse.data.local.entity.MedicationSchedule
import com.tapocdev.packpulse.data.repository.PackPulseRepository
import com.tapocdev.packpulse.reminders.GrowthReminderConfig
import com.tapocdev.packpulse.reminders.GrowthReminderSettingsStore
import com.tapocdev.packpulse.ui.components.dayEndEpochMs
import com.tapocdev.packpulse.ui.components.dayStartEpochMs
import kotlinx.coroutines.ExperimentalCoroutinesApi
import com.tapocdev.packpulse.data.local.entity.MedicationIntervalUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DailyMedicationStatus(
    val schedule: MedicationSchedule,
    val dosesGivenToday: List<MedicationDoseLog>
) {
    val targetDoses: Int get() = schedule.doseCount
    val givenCount: Int get() = dosesGivenToday.size
    val isComplete: Boolean get() = givenCount >= targetDoses
    val latestDoseEpochMs: Long? get() = dosesGivenToday.maxOfOrNull { it.timestampEpochMs }
    val periodLabel: String get() = schedule.periodWindowLabel()
}

data class TodayUiState(
    val dogs: List<DogProfile> = emptyList(),
    val selectedDog: DogProfile? = null,
    val dayStartEpochMs: Long = 0L,
    val dailyMedications: List<DailyMedicationStatus> = emptyList(),
    val symptomTrackers: List<HealthTracker> = emptyList(),
    val todaySymptomTimeline: List<TimelineEvent> = emptyList(),
    val latestGrowthPhoto: GrowthPhotoLog? = null,
    val growthPhotoCount: Int = 0,
    val growthReminderConfig: GrowthReminderConfig? = null,
    val isLoading: Boolean = true
) {
    val totalDosesDueToday: Int get() = dailyMedications.sumOf { it.targetDoses }
    val totalDosesGivenToday: Int get() = dailyMedications.sumOf { it.givenCount.coerceAtMost(it.targetDoses) }
    val activeSymptomTrackers: List<HealthTracker> get() = symptomTrackers.filter { it.active }
    val hasFacialGrowthFocus: Boolean
        get() = activeSymptomTrackers.any { it.builtInKey == HealthTracker.BUILTIN_FACIAL_GROWTH } ||
            growthPhotoCount > 0 ||
            growthReminderConfig?.enabled == true
}

@OptIn(ExperimentalCoroutinesApi::class)
class TodayViewModel(
    private val repository: PackPulseRepository,
    private val selectedDogStore: SelectedDogStore,
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
    private val reminderSettingsStore: GrowthReminderSettingsStore? = null
) : ViewModel() {

    private val _dayAnchorMs = MutableStateFlow(dayStartEpochMs(nowProvider()))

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

    private data class TodayDogBundle(
        val dog: DogProfile?,
        val medications: List<MedicationSchedule>,
        val todayDoseLogs: List<MedicationDoseLog>,
        val bathroomLogs: List<BathroomLog>,
        val coughLogs: List<CoughLog>,
        val growthPhotos: List<GrowthPhotoLog>,
        val trackers: List<HealthTracker>,
        val customEntries: List<CustomTrackerEntry>,
        val dayStartMs: Long,
        val dayEndMs: Long
    )

    private val dogBundleFlow: Flow<TodayDogBundle> = combine(
        effectiveDogIdFlow,
        _dayAnchorMs
    ) { dogId, dayStartMs ->
        dogId to dayStartMs
    }.flatMapLatest { (dogId, dayStartMs) ->
        val dayEndMs = dayEndEpochMs(dayStartMs)
        if (dogId == null) {
            flowOf(
                TodayDogBundle(
                    dog = null,
                    medications = emptyList(),
                    todayDoseLogs = emptyList(),
                    bathroomLogs = emptyList(),
                    coughLogs = emptyList(),
                    growthPhotos = emptyList(),
                    trackers = emptyList(),
                    customEntries = emptyList(),
                    dayStartMs = dayStartMs,
                    dayEndMs = dayEndMs
                )
            )
        } else {
            combine(
                repository.observeDog(dogId),
                repository.observeMedications(dogId),
                repository.observeMedicationDoseLogs(dogId),
                repository.observeBathroomLogs(dogId),
                repository.observeCoughLogs(dogId),
                repository.observeGrowthPhotos(dogId),
                repository.observeTrackersForDog(dogId),
                repository.observeCustomTrackerEntries(dogId)
            ) { values ->
                @Suppress("UNCHECKED_CAST")
                TodayDogBundle(
                    dog = values[0] as DogProfile?,
                    medications = values[1] as List<MedicationSchedule>,
                    todayDoseLogs = values[2] as List<MedicationDoseLog>,
                    bathroomLogs = values[3] as List<BathroomLog>,
                    coughLogs = values[4] as List<CoughLog>,
                    growthPhotos = values[5] as List<GrowthPhotoLog>,
                    trackers = values[6] as List<HealthTracker>,
                    customEntries = values[7] as List<CustomTrackerEntry>,
                    dayStartMs = dayStartMs,
                    dayEndMs = dayEndMs
                )
            }
        }
    }

    private val reminderConfigsFlow: Flow<Map<Long, GrowthReminderConfig>> =
        reminderSettingsStore?.configs ?: flowOf(emptyMap())

    val uiState: StateFlow<TodayUiState> = combine(
        dogsFlow,
        dogBundleFlow,
        reminderConfigsFlow
    ) { dogs, bundle, reminderConfigs ->
        val activeMeds = bundle.medications.filter { it.active }
        val dosesByMedId = bundle.todayDoseLogs.groupBy { it.medicationId }
        val dailyMedications = activeMeds.map { med ->
            val windowStart = medicationWindowStartMs(med, bundle.dayStartMs, bundle.dayEndMs)
            val dosesInWindow = dosesByMedId[med.id].orEmpty().filter { dose ->
                dose.timestampEpochMs in windowStart until bundle.dayEndMs
            }
            DailyMedicationStatus(
                schedule = med,
                dosesGivenToday = dosesInWindow
            )
        }

        val symptomTrackers = bundle.trackers
            .filter { it.trackerCategory == HealthTracker.CATEGORY_SYMPTOM }
            .sortedWith(compareByDescending<HealthTracker> { it.active }.thenBy { it.name })
        val symptomTrackerById = symptomTrackers.associateBy { it.id }

        val todayEvents = buildList<TimelineEvent> {
            bundle.bathroomLogs
                .filter { it.timestampEpochMs in bundle.dayStartMs until bundle.dayEndMs }
                .forEach { add(TimelineEvent.Bathroom(it)) }
            bundle.coughLogs
                .filter { it.timestampEpochMs in bundle.dayStartMs until bundle.dayEndMs }
                .forEach { add(TimelineEvent.Cough(it)) }
            bundle.growthPhotos
                .filter { it.timestampEpochMs in bundle.dayStartMs until bundle.dayEndMs }
                .forEach { add(TimelineEvent.GrowthPhoto(it)) }
            bundle.customEntries
                .filter { it.timestampEpochMs in bundle.dayStartMs until bundle.dayEndMs }
                .forEach { entry ->
                    val symptomTracker = symptomTrackerById[entry.trackerId]
                    if (symptomTracker != null) {
                        add(
                            TimelineEvent.CustomReading(
                                entry = entry,
                                trackerName = symptomTracker.name,
                                trackerType = HealthTracker.normalizeSymptomType(symptomTracker.trackerType)
                            )
                        )
                    }
                }
        }.sortedByDescending { it.timestampEpochMs }

        val selectedDogId = bundle.dog?.id
        val reminderConfig = selectedDogId?.let {
            reminderConfigs[it] ?: GrowthReminderConfig.defaultForDog(it)
        }

        TodayUiState(
            dogs = dogs,
            selectedDog = bundle.dog,
            dayStartEpochMs = bundle.dayStartMs,
            dailyMedications = dailyMedications,
            symptomTrackers = symptomTrackers,
            todaySymptomTimeline = todayEvents,
            latestGrowthPhoto = bundle.growthPhotos.maxByOrNull { it.timestampEpochMs },
            growthPhotoCount = bundle.growthPhotos.size,
            growthReminderConfig = reminderConfig,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TodayUiState(dayStartEpochMs = dayStartEpochMs(nowProvider()))
    )

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    fun selectDog(dogId: Long) {
        selectedDogStore.selectDog(dogId)
    }

    fun refreshTodayWindow() {
        val currentStart = dayStartEpochMs(nowProvider())
        if (_dayAnchorMs.value != currentStart) {
            _dayAnchorMs.value = currentStart
        }
    }

    fun markMedicationDoseGiven(schedule: MedicationSchedule, notes: String = "") {
        viewModelScope.launch {
            refreshTodayWindow()
            repository.logMedicationDose(
                MedicationDoseLog(
                    medicationId = schedule.id,
                    dogId = schedule.dogId,
                    timestampEpochMs = nowProvider(),
                    notes = notes.trim()
                )
            )
        }
    }

    fun undoLastMedicationDoseToday(schedule: MedicationSchedule) {
        viewModelScope.launch {
            val dayStart = _dayAnchorMs.value
            val dayEnd = dayEndEpochMs(dayStart)
            val windowStart = medicationWindowStartMs(schedule, dayStart, dayEnd)
            repository.undoLatestMedicationDoseInRange(
                medicationId = schedule.id,
                startEpochMs = windowStart,
                endEpochMs = dayEnd
            )
        }
    }

    private fun medicationWindowStartMs(
        schedule: MedicationSchedule,
        dayStartMs: Long,
        dayEndMs: Long
    ): Long {
        val unit = schedule.resolvedIntervalUnit()
        val every = schedule.normalizedIntervalValue()
        return if (unit == MedicationIntervalUnit.HOURS || (unit == MedicationIntervalUnit.DAY && every == 1)) {
            dayStartMs
        } else {
            (dayEndMs - schedule.periodDurationMillis()).coerceAtLeast(0L)
        }
    }

    fun addBathroomLog(dogId: Long, bathroomType: String, notes: String) {
        viewModelScope.launch {
            refreshTodayWindow()
            repository.addBathroomLog(
                BathroomLog(
                    dogId = dogId,
                    timestampEpochMs = nowProvider(),
                    bathroomType = bathroomType,
                    notes = notes.trim()
                )
            )
        }
    }

    fun addCoughLog(dogId: Long, fatigueLevel: String, episodeTag: String, notes: String) {
        viewModelScope.launch {
            refreshTodayWindow()
            repository.addCoughLog(
                CoughLog(
                    dogId = dogId,
                    timestampEpochMs = nowProvider(),
                    fatigueLevel = fatigueLevel,
                    episodeTag = episodeTag.trim(),
                    notes = notes.trim()
                )
            )
        }
    }

    fun addGrowthPhotoLog(dogId: Long, photoPath: String, notes: String) {
        viewModelScope.launch {
            refreshTodayWindow()
            repository.addGrowthPhoto(
                GrowthPhotoLog(
                    dogId = dogId,
                    timestampEpochMs = nowProvider(),
                    photoPath = photoPath.trim(),
                    notes = notes.trim()
                )
            )
        }
    }

    fun logSymptomTrackerEntry(tracker: HealthTracker, valueText: String, notes: String) {
        viewModelScope.launch {
            refreshTodayWindow()
            repository.addCustomTrackerEntry(
                CustomTrackerEntry(
                    trackerId = tracker.id,
                    dogId = tracker.dogId,
                    timestampEpochMs = nowProvider(),
                    valueText = valueText.trim(),
                    unit = tracker.unit,
                    notes = notes.trim()
                )
            )
        }
    }

    fun deleteBathroomLog(log: BathroomLog) {
        viewModelScope.launch { repository.deleteBathroomLog(log) }
    }

    fun deleteCoughLog(log: CoughLog) {
        viewModelScope.launch { repository.deleteCoughLog(log) }
    }

    fun deleteGrowthPhotoLog(log: GrowthPhotoLog) {
        viewModelScope.launch { repository.deleteGrowthPhoto(log) }
    }

    fun deleteCustomTrackerEntry(entry: CustomTrackerEntry) {
        viewModelScope.launch { repository.deleteCustomTrackerEntry(entry) }
    }

    class Factory(
        private val repository: PackPulseRepository,
        private val selectedDogStore: SelectedDogStore,
        private val reminderSettingsStore: GrowthReminderSettingsStore? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(TodayViewModel::class.java)) {
                return TodayViewModel(
                    repository = repository,
                    selectedDogStore = selectedDogStore,
                    reminderSettingsStore = reminderSettingsStore
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
