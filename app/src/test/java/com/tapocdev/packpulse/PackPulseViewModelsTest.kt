package com.tapocdev.packpulse

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.tapocdev.packpulse.data.local.PackPulseDatabase
import com.tapocdev.packpulse.data.local.entity.BathroomLog
import com.tapocdev.packpulse.data.local.entity.CoughLog
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.HealthTracker
import com.tapocdev.packpulse.data.local.entity.MedicalRecord
import com.tapocdev.packpulse.data.repository.PackPulseRepository
import com.tapocdev.packpulse.ui.viewmodel.DogHistoryViewModel
import com.tapocdev.packpulse.ui.viewmodel.DogProfileViewModel
import com.tapocdev.packpulse.ui.viewmodel.HistoryCategory
import com.tapocdev.packpulse.ui.viewmodel.SelectedDogStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PackPulseViewModelsTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var database: PackPulseDatabase
    private lateinit var repository: PackPulseRepository
    private lateinit var selectedDogStore: SelectedDogStore

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, PackPulseDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = PackPulseRepository(database)
        selectedDogStore = SelectedDogStore()
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun profileAndHistoryViewModels_syncSelectedDogAndManageTrackersAndMeds() = runTest(testDispatcher) {
        repository.ensureSeeded()
        val profileVm = DogProfileViewModel(repository, selectedDogStore)
        val historyVm = DogHistoryViewModel(repository, selectedDogStore)

        val initialProfile = profileVm.uiState.first { !it.isLoading && it.selectedDog != null }
        assertEquals(3, initialProfile.dogs.size)
        val bella = initialProfile.selectedDog!!
        assertEquals("Bella", bella.name)

        // Toggle Proin medication off via ViewModel
        val proin = initialProfile.medications.first()
        assertTrue(proin.active)
        profileVm.toggleMedication(proin)
        val afterMedToggle = profileVm.uiState.first { state ->
            state.medications.any { it.id == proin.id && !it.active }
        }
        assertFalse(afterMedToggle.medications.first { it.id == proin.id }.active)

        // Add future custom lab tracker (White Blood Cell Count) and log a value
        profileVm.saveTracker(
            HealthTracker(
                dogId = bella.id,
                name = "White Blood Cell Count",
                trackerCategory = HealthTracker.CATEGORY_CUSTOM,
                trackerType = HealthTracker.TYPE_LAB_INPUT,
                unit = "K/µL",
                referenceRange = "5.5 - 16.9 K/µL",
                active = true
            )
        )
        val afterTrackerAdded = profileVm.uiState.first { state ->
            state.customTrackers.any { it.name == "White Blood Cell Count" }
        }
        val wbcTracker = afterTrackerAdded.customTrackers.first { it.name == "White Blood Cell Count" }
        profileVm.logCustomTrackerEntry(wbcTracker, "10.8", "Annual CBC")

        val historyForBella = historyVm.uiState.first { state ->
            state.selectedDog?.id == bella.id && state.customTrackerEntries.any { it.valueText == "10.8" }
        }
        assertEquals("Bella", historyForBella.selectedDog?.name)
        assertTrue(historyForBella.countFor(HistoryCategory.CUSTOM_TRACKERS) >= 1)

        // Switch dog to Max and confirm both ViewModels stay synchronized
        val max = initialProfile.dogs.first { it.name == "Max" }
        profileVm.selectDog(max.id)

        val maxProfile = profileVm.uiState.first { it.selectedDog?.id == max.id }
        val maxHistory = historyVm.uiState.first { it.selectedDog?.id == max.id }
        assertEquals("Max", maxProfile.selectedDog?.name)
        assertEquals("Max", maxHistory.selectedDog?.name)

        // Update Max's avatar preset
        profileVm.updateDogAvatar(max, avatarPath = null, avatarPreset = DogProfile.AVATAR_LEAF)
        val maxUpdatedAvatar = profileVm.uiState.first {
            val dog = it.selectedDog
            dog != null && dog.id == max.id && dog.avatarPreset == DogProfile.AVATAR_LEAF
        }
        assertEquals(DogProfile.AVATAR_LEAF, maxUpdatedAvatar.selectedDog?.avatarPreset)

        // Log cough, bathroom, growth photo, and Vet Clinic record for Max and verify chronological sorting
        historyVm.addBathroomLog(max.id, BathroomLog.TYPE_NORMAL_URINATION, "Yard break")
        historyVm.addCoughLog(max.id, CoughLog.FATIGUE_MODERATE, "After walk", "Short cough")
        historyVm.addGrowthPhotoLog(max.id, "growth_photos/max_check.jpg", "Check photo")
        historyVm.saveMedicalRecord(
            MedicalRecord(
                dogId = max.id,
                sourceType = MedicalRecord.SOURCE_VET_CLINIC_PDF,
                visitDateEpochMs = System.currentTimeMillis(),
                title = "Vet Clinic Chest X-Ray",
                summary = "Clear lungs, monitor mild intermittent cough."
            )
        )

        val populatedHistory = historyVm.uiState.first { state ->
            state.selectedDog?.id == max.id &&
                state.bathroomLogs.isNotEmpty() &&
                state.coughLogs.size >= 2 &&
                state.growthPhotos.isNotEmpty() &&
                state.medicalRecords.isNotEmpty()
        }
        assertNotNull(populatedHistory.selectedDog)
        val timestamps = populatedHistory.allChronologicalEvents.map { it.timestampEpochMs }
        assertEquals(timestamps.sortedDescending(), timestamps)
    }

    @Test
    fun symptomTrackers_supportThreeTypesAndAppearInSelectionList() = runTest(testDispatcher) {
        repository.ensureSeeded()
        val profileVm = DogProfileViewModel(repository, selectedDogStore)
        val historyVm = DogHistoryViewModel(repository, selectedDogStore)

        val initialState = profileVm.uiState.first { !it.isLoading && it.selectedDog != null }
        val bella = initialState.selectedDog!!
        val max = initialState.dogs.first { it.name == "Max" }

        // Default button selection templates include Urination, Cough, and Facial Growth
        assertTrue(
            initialState.availableSymptomTemplates.any {
                it.name == "Urination Tracker" && it.trackerType == HealthTracker.TYPE_COUNTER
            }
        )
        assertTrue(
            initialState.availableSymptomTemplates.any {
                it.name == "Cough Tracker" && it.trackerType == HealthTracker.TYPE_COUNTER
            }
        )
        assertTrue(
            initialState.availableSymptomTemplates.any {
                it.name == "Facial Growth Tracker" && it.trackerType == HealthTracker.TYPE_IMAGE_MEDIA
            }
        )

        // Create one custom symptom tracker of each of the 3 required types
        profileVm.saveTracker(
            HealthTracker(
                dogId = bella.id,
                name = "Sneezing Episodes",
                trackerCategory = HealthTracker.CATEGORY_SYMPTOM,
                trackerType = HealthTracker.TYPE_COUNTER,
                active = true
            )
        )
        profileVm.saveTracker(
            HealthTracker(
                dogId = bella.id,
                name = "Resting Temperature",
                trackerCategory = HealthTracker.CATEGORY_SYMPTOM,
                trackerType = HealthTracker.TYPE_NUMERICAL_INPUT,
                unit = "°F",
                active = true
            )
        )
        profileVm.saveTracker(
            HealthTracker(
                dogId = bella.id,
                name = "Gait Clip",
                trackerCategory = HealthTracker.CATEGORY_SYMPTOM,
                trackerType = HealthTracker.TYPE_IMAGE_MEDIA,
                active = true
            )
        )

        val updatedState = profileVm.uiState.first { state ->
            state.availableSymptomTemplates.any { it.name == "Sneezing Episodes" } &&
                state.availableSymptomTemplates.any { it.name == "Resting Temperature" } &&
                state.availableSymptomTemplates.any { it.name == "Gait Clip" } &&
                state.symptomTrackers.any { it.name == "Sneezing Episodes" } &&
                state.symptomTrackers.any { it.name == "Resting Temperature" } &&
                state.symptomTrackers.any { it.name == "Gait Clip" }
        }

        // Verify all 3 created trackers appear in the button selection list with their exact types
        assertEquals(
            HealthTracker.TYPE_COUNTER,
            updatedState.availableSymptomTemplates.first { it.name == "Sneezing Episodes" }.trackerType
        )
        val tempTemplate = updatedState.availableSymptomTemplates.first { it.name == "Resting Temperature" }
        assertEquals(HealthTracker.TYPE_NUMERICAL_INPUT, tempTemplate.trackerType)
        assertEquals("°F", tempTemplate.unit)
        assertEquals(
            HealthTracker.TYPE_IMAGE_MEDIA,
            updatedState.availableSymptomTemplates.first { it.name == "Gait Clip" }.trackerType
        )

        // Log entries for each of the 3 symptom tracker types
        val sneezeTracker = updatedState.symptomTrackers.first { it.name == "Sneezing Episodes" }
        val tempTracker = updatedState.symptomTrackers.first { it.name == "Resting Temperature" }
        val gaitTracker = updatedState.symptomTrackers.first { it.name == "Gait Clip" }

        profileVm.logCustomTrackerEntry(sneezeTracker, "2", "Morning sneezes")
        profileVm.logCustomTrackerEntry(tempTracker, "101.4", "Calm after rest")
        profileVm.logCustomTrackerEntry(gaitTracker, "symptom_media/dog_1_gait.mp4", "Short video clip")

        val bellaHistory = historyVm.uiState.first { state ->
            state.selectedDog?.id == bella.id &&
                state.customTrackerEntries.size >= 3 &&
                state.symptomTrackers.any { it.id == gaitTracker.id }
        }
        assertTrue(bellaHistory.customTrackerEntries.any { it.trackerId == sneezeTracker.id && it.valueText == "2" })
        assertTrue(bellaHistory.customTrackerEntries.any { it.trackerId == tempTracker.id && it.valueText == "101.4" })
        assertTrue(
            bellaHistory.customTrackerEntries.any {
                it.trackerId == gaitTracker.id && it.valueText == "symptom_media/dog_1_gait.mp4"
            }
        )

        // Switching to another dog keeps newly created symptom trackers available in the selection list
        profileVm.selectDog(max.id)
        val maxState = profileVm.uiState.first { it.selectedDog?.id == max.id }
        assertTrue(maxState.availableSymptomTemplates.any { it.name == "Sneezing Episodes" })
        assertTrue(maxState.availableSymptomTemplates.any { it.name == "Resting Temperature" })
        assertTrue(maxState.availableSymptomTemplates.any { it.name == "Gait Clip" })
    }

    @Test
    fun todayViewModel_tracksDailyMedicationDosesAndFiltersTodayVsFullHistoryTimeline() = runTest(testDispatcher) {
        repository.ensureSeeded()
        val now = System.currentTimeMillis()
        val twoDaysAgo = now - 2 * 86_400_000L

        val todayVm = com.tapocdev.packpulse.ui.viewmodel.TodayViewModel(
            repository = repository,
            selectedDogStore = selectedDogStore,
            nowProvider = { now }
        )
        val historyVm = DogHistoryViewModel(repository, selectedDogStore)

        val initialToday = todayVm.uiState.first { !it.isLoading && it.selectedDog != null }
        val bella = initialToday.selectedDog!!
        assertEquals("Bella", bella.name)
        assertEquals(1, initialToday.dailyMedications.size)

        val proin = initialToday.dailyMedications.first().schedule
        assertEquals(2, initialToday.totalDosesDueToday)
        assertEquals(0, initialToday.totalDosesGivenToday)

        // Log both doses for today, then undo one
        todayVm.markMedicationDoseGiven(proin)
        todayVm.markMedicationDoseGiven(proin)
        val completedMeds = todayVm.uiState.first { it.totalDosesGivenToday == 2 }
        assertTrue(completedMeds.dailyMedications.first().isComplete)

        todayVm.undoLastMedicationDoseToday(proin)
        val afterUndo = todayVm.uiState.first { it.totalDosesGivenToday == 1 }
        assertFalse(afterUndo.dailyMedications.first().isComplete)

        // Insert a historical bathroom log from 2 days ago directly via repository
        repository.addBathroomLog(
            BathroomLog(
                dogId = bella.id,
                timestampEpochMs = twoDaysAgo,
                bathroomType = BathroomLog.TYPE_ACCIDENT,
                notes = "Historical accident two days ago"
            )
        )
        // Log a fresh bathroom event today via TodayViewModel
        todayVm.addBathroomLog(bella.id, BathroomLog.TYPE_FREQUENT_SMALL_VOLUME, "Today quick log")

        val refreshedToday = todayVm.uiState.first { state ->
            state.todaySymptomTimeline.any {
                it is com.tapocdev.packpulse.ui.viewmodel.TimelineEvent.Bathroom &&
                    it.log.notes == "Today quick log"
            }
        }
        // Today's timeline must NOT include the 2-days-ago entry
        assertFalse(
            refreshedToday.todaySymptomTimeline.any {
                it is com.tapocdev.packpulse.ui.viewmodel.TimelineEvent.Bathroom &&
                    it.log.notes == "Historical accident two days ago"
            }
        )

        // Full history timeline groups events across multiple days and filters by specific symptom
        val urinationTracker = refreshedToday.symptomTrackers.first {
            it.builtInKey == HealthTracker.BUILTIN_URINATION
        }
        historyVm.selectSymptomTracker(urinationTracker.id)
        val filteredHistory = historyVm.uiState.first { state ->
            state.selectedSymptomTrackerId == urinationTracker.id &&
                state.filteredTimelineEvents.size >= 3
        }
        assertTrue(filteredHistory.timelineByDay.size >= 2)
        assertTrue(
            filteredHistory.filteredTimelineEvents.all {
                it is com.tapocdev.packpulse.ui.viewmodel.TimelineEvent.Bathroom
            }
        )
    }
}
