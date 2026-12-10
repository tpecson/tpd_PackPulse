package com.tapocdev.packpulse.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.tapocdev.packpulse.data.local.entity.BathroomLog
import com.tapocdev.packpulse.data.local.entity.CoughLog
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.GrowthPhotoLog
import com.tapocdev.packpulse.data.local.entity.MeasurementLog
import com.tapocdev.packpulse.data.local.entity.MedicalRecord
import com.tapocdev.packpulse.data.local.entity.MedicationSchedule
import com.tapocdev.packpulse.data.repository.PackPulseRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DogDetailState(
    val dog: DogProfile,
    val medications: List<MedicationSchedule> = emptyList(),
    val measurements: List<MeasurementLog> = emptyList(),
    val bathroomLogs: List<BathroomLog> = emptyList(),
    val coughLogs: List<CoughLog> = emptyList(),
    val growthPhotos: List<GrowthPhotoLog> = emptyList(),
    val medicalRecords: List<MedicalRecord> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class PackPulseViewModel(
    private val repository: PackPulseRepository
) : ViewModel() {

    val dogs: StateFlow<List<DogProfile>> = repository.observeDogs()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val activeMedications: StateFlow<List<MedicationSchedule>> =
        repository.observeActiveMedications()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    val recentBathroomLogs: StateFlow<List<BathroomLog>> =
        repository.observeRecentBathroomLogs()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    val recentCoughLogs: StateFlow<List<CoughLog>> =
        repository.observeRecentCoughLogs()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    val allMedicalRecords: StateFlow<List<MedicalRecord>> =
        repository.observeAllMedicalRecords()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    private val _selectedDogId = MutableStateFlow<Long?>(null)
    val selectedDogId: StateFlow<Long?> = _selectedDogId.asStateFlow()

    val selectedDogDetail: StateFlow<DogDetailState?> = _selectedDogId
        .flatMapLatest { dogId ->
            if (dogId == null) {
                flowOf(null)
            } else {
                observeDogDetail(dogId)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
        }
    }

    fun selectDog(dogId: Long?) {
        _selectedDogId.value = dogId
    }

    fun observeDogDetail(dogId: Long) = combine(
        repository.observeDog(dogId),
        repository.observeMedications(dogId),
        repository.observeMeasurements(dogId),
        repository.observeBathroomLogs(dogId),
        repository.observeCoughLogs(dogId),
        repository.observeGrowthPhotos(dogId),
        repository.observeMedicalRecords(dogId)
    ) { values ->
        val dog = values[0] as DogProfile? ?: return@combine null
        @Suppress("UNCHECKED_CAST")
        DogDetailState(
            dog = dog,
            medications = values[1] as List<MedicationSchedule>,
            measurements = values[2] as List<MeasurementLog>,
            bathroomLogs = values[3] as List<BathroomLog>,
            coughLogs = values[4] as List<CoughLog>,
            growthPhotos = values[5] as List<GrowthPhotoLog>,
            medicalRecords = values[6] as List<MedicalRecord>
        )
    }

    fun saveDogProfile(dog: DogProfile) {
        viewModelScope.launch {
            if (dog.id == 0L) {
                repository.insertDog(dog)
            } else {
                repository.updateDog(dog)
            }
        }
    }

    fun logBathroom(dogId: Long, bathroomType: String, notes: String = "") {
        viewModelScope.launch {
            repository.addBathroomLog(
                BathroomLog(
                    dogId = dogId,
                    timestampEpochMs = System.currentTimeMillis(),
                    bathroomType = bathroomType,
                    notes = notes
                )
            )
        }
    }

    fun logCough(dogId: Long, fatigueLevel: String, episodeTag: String = "", notes: String = "") {
        viewModelScope.launch {
            repository.addCoughLog(
                CoughLog(
                    dogId = dogId,
                    timestampEpochMs = System.currentTimeMillis(),
                    fatigueLevel = fatigueLevel,
                    episodeTag = episodeTag,
                    notes = notes
                )
            )
        }
    }

    class Factory(
        private val repository: PackPulseRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(PackPulseViewModel::class.java)) {
                return PackPulseViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
