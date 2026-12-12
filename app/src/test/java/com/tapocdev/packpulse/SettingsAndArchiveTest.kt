package com.tapocdev.packpulse

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.tapocdev.packpulse.data.local.PackPulseDatabase
import com.tapocdev.packpulse.data.local.entity.BathroomLog
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.HealthTracker
import com.tapocdev.packpulse.data.repository.PackPulseRepository
import com.tapocdev.packpulse.data.settings.AppSettingsStore
import com.tapocdev.packpulse.data.settings.LegalDocumentsRepository
import com.tapocdev.packpulse.data.settings.MeasurementUnitConverter
import com.tapocdev.packpulse.data.settings.UnitSystem
import com.tapocdev.packpulse.ui.viewmodel.DogHistoryViewModel
import com.tapocdev.packpulse.ui.viewmodel.DogProfileViewModel
import com.tapocdev.packpulse.ui.viewmodel.SelectedDogStore
import com.tapocdev.packpulse.ui.viewmodel.TodayViewModel
import com.tapocdev.packpulse.widget.observePackPulseWidgetData
import java.util.concurrent.atomic.AtomicInteger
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
class SettingsAndArchiveTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var context: Context
    private lateinit var database: PackPulseDatabase
    private lateinit var repository: PackPulseRepository
    private lateinit var selectedDogStore: SelectedDogStore
    private lateinit var settingsStore: AppSettingsStore
    private val widgetRefreshCount = AtomicInteger(0)

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("packpulse_app_settings", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        database = Room.inMemoryDatabaseBuilder(context, PackPulseDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        widgetRefreshCount.set(0)
        repository = PackPulseRepository(database) { widgetRefreshCount.incrementAndGet() }
        selectedDogStore = SelectedDogStore()
        settingsStore = AppSettingsStore(context)
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun unitSystemConversionAndPersistence_roundTripsMetricAndImperialAccurately() {
        assertEquals(UnitSystem.METRIC, settingsStore.current.unitSystem)
        assertEquals("20 kg", MeasurementUnitConverter.formatWeight(20.0, UnitSystem.METRIC))
        assertEquals("44.1 lb", MeasurementUnitConverter.formatWeight(20.0, UnitSystem.IMPERIAL))
        assertEquals("50.8 cm", MeasurementUnitConverter.formatHeight(50.8, UnitSystem.METRIC))
        assertEquals("20 in", MeasurementUnitConverter.formatHeight(50.8, UnitSystem.IMPERIAL))

        val kgFromLb = MeasurementUnitConverter.displayWeightToKg(44.1, UnitSystem.IMPERIAL)
        assertEquals(20.0, kgFromLb, 0.05)

        val cmFromIn = MeasurementUnitConverter.displayHeightToCm(20.0, UnitSystem.IMPERIAL)
        assertEquals(50.8, cmFromIn, 0.05)

        settingsStore.setUnitSystem(UnitSystem.IMPERIAL)
        assertEquals(UnitSystem.IMPERIAL, settingsStore.current.unitSystem)

        // Verify persistence across store instances
        val reloadedStore = AppSettingsStore(context)
        assertEquals(UnitSystem.IMPERIAL, reloadedStore.current.unitSystem)
    }

    @Test
    fun addNewDogAndArchiveDog_hidesDogFromAppAndWidgetWithoutDeletingHistory() = runTest(testDispatcher) {
        repository.ensureSeeded()
        val profileVm = DogProfileViewModel(repository, selectedDogStore, settingsStore)
        val todayVm = TodayViewModel(repository, selectedDogStore)
        val historyVm = DogHistoryViewModel(repository, selectedDogStore)

        val initial = profileVm.uiState.first { !it.isLoading && it.dogs.size == 3 }
        val bella = initial.dogs.first { it.name == "Bella" }

        // Add a bathroom log and measurement for Bella so we can verify history preservation
        repository.addBathroomLog(
            BathroomLog(
                dogId = bella.id,
                timestampEpochMs = System.currentTimeMillis(),
                bathroomType = BathroomLog.TYPE_NORMAL_URINATION,
                notes = "Pre-archive history record"
            )
        )
        profileVm.logMeasurement(
            dogId = bella.id,
            weightKg = 24.5,
            heightCm = 55.0,
            measurementLabel = "Chest",
            measurementValue = "62 cm",
            notes = "Annual sizing",
            updateBaseline = true
        )
        val bellaLogsBeforeArchive = repository.observeBathroomLogs(bella.id).first { logs ->
            logs.any { it.notes == "Pre-archive history record" }
        }
        val bellaMeasurementsBeforeArchive = repository.observeMeasurements(bella.id).first { logs ->
            logs.any { it.measurementLabel == "Chest" }
        }

        // Create a brand new dog via Settings
        profileVm.saveDogProfile(
            DogProfile(
                name = "Charlie",
                breed = "Beagle",
                heightCm = 38.0,
                weightKg = 11.2,
                notes = "Adopted pup",
                avatarPreset = DogProfile.AVATAR_SUN
            )
        )
        val afterAdd = profileVm.uiState.first { state ->
            state.dogs.size == 4 && state.dogs.any { it.name == "Charlie" }
        }
        assertEquals("Charlie", afterAdd.selectedDog?.name)

        // Archive Bella
        val refreshesBeforeArchive = widgetRefreshCount.get()
        profileVm.setDogArchived(bella, archived = true)

        val afterArchiveProfile = profileVm.uiState.first { state ->
            state.dogs.none { it.id == bella.id } &&
                state.allDogsIncludingArchived.any { it.id == bella.id && it.archived }
        }
        assertEquals(3, afterArchiveProfile.dogs.size)
        assertEquals(4, afterArchiveProfile.allDogsIncludingArchived.size)

        val afterArchiveToday = todayVm.uiState.first { state ->
            state.dogs.none { it.id == bella.id }
        }
        assertFalse(afterArchiveToday.dogs.any { it.id == bella.id })

        val afterArchiveHistory = historyVm.uiState.first { state ->
            state.dogs.none { it.id == bella.id }
        }
        assertFalse(afterArchiveHistory.dogs.any { it.id == bella.id })

        // Verify widget omits archived dog and received a reactive refresh signal
        val widgetData = observePackPulseWidgetData(database).first { data ->
            data.dogs.none { it.id == bella.id }
        }
        assertFalse(widgetData.dogs.any { it.id == bella.id })
        assertTrue(widgetRefreshCount.get() > refreshesBeforeArchive)

        // Verify Bella's history was NOT deleted
        val bellaLogsAfterArchive = repository.observeBathroomLogs(bella.id).first()
        val bellaMeasurementsAfterArchive = repository.observeMeasurements(bella.id).first()
        assertEquals(bellaLogsBeforeArchive.size, bellaLogsAfterArchive.size)
        assertEquals(bellaMeasurementsBeforeArchive.size, bellaMeasurementsAfterArchive.size)
        assertNotNull(repository.observeDog(bella.id).first())

        // Restore Bella and verify she reappears with history intact
        profileVm.setDogArchived(bella, archived = false)
        val afterRestore = profileVm.uiState.first { state ->
            state.dogs.any { it.id == bella.id } && state.selectedDog?.id == bella.id
        }
        assertEquals(4, afterRestore.dogs.size)
        assertTrue(afterRestore.measurements.any { it.measurementLabel == "Chest" })
    }

    @Test
    fun symptomTrackerRemovalFromProfileAndGlobalList_worksIndependently() = runTest(testDispatcher) {
        repository.ensureSeeded()
        val profileVm = DogProfileViewModel(repository, selectedDogStore, settingsStore)

        val initial = profileVm.uiState.first { !it.isLoading && it.selectedDog != null }
        val bella = initial.selectedDog!!
        val urinationTracker = initial.symptomTrackers.first {
            it.builtInKey == HealthTracker.BUILTIN_URINATION
        }

        // 1. Remove symptom tracker from Bella's profile
        profileVm.deleteTracker(urinationTracker)
        val afterProfileRemove = profileVm.uiState.first { state ->
            state.symptomTrackers.none { it.id == urinationTracker.id }
        }
        assertFalse(afterProfileRemove.symptomTrackers.any { it.id == urinationTracker.id })

        // 2. Add a new tracker to the global list AND to Bella's profile
        profileVm.addGlobalSymptomTracker(
            name = "Water Intake",
            trackerType = HealthTracker.TYPE_NUMERICAL_INPUT,
            unit = "oz",
            notes = "Daily bowl intake",
            addToDogId = bella.id
        )
        val afterGlobalAdd = profileVm.uiState.first { state ->
            state.availableSymptomTemplates.any { it.name == "Water Intake" } &&
                state.symptomTrackers.any { it.name == "Water Intake" }
        }
        assertTrue(afterGlobalAdd.availableSymptomTemplates.any { it.name == "Water Intake" })
        assertTrue(afterGlobalAdd.symptomTrackers.any { it.name == "Water Intake" })

        // 3. Remove "Water Intake" from the global symptom tracker list
        profileVm.removeGlobalSymptomTracker("Water Intake")
        val afterGlobalRemove = profileVm.uiState.first { state ->
            state.availableSymptomTemplates.none { it.name == "Water Intake" }
        }
        assertFalse(afterGlobalRemove.availableSymptomTemplates.any { it.name == "Water Intake" })
        // Existing dog profile row remains intact until removed from the dog's profile
        assertTrue(afterGlobalRemove.symptomTrackers.any { it.name == "Water Intake" })
    }

    @Test
    fun customMeasurements_defaultsIncludeBackAndChestAndSupportsAddingNewMeasurement() = runTest(testDispatcher) {
        repository.ensureSeeded()
        val profileVm = DogProfileViewModel(repository, selectedDogStore, settingsStore)

        val initial = profileVm.uiState.first { !it.isLoading && it.selectedDog != null }
        val bella = initial.selectedDog!!
        assertTrue(initial.measurementTypes.contains("Back"))
        assertTrue(initial.measurementTypes.contains("Chest"))

        profileVm.addMeasurementType(
            label = "Neck",
            logForDogId = bella.id,
            initialValue = "16 in",
            notes = "Harness fit"
        )

        val updated = profileVm.uiState.first { state ->
            state.measurementTypes.contains("Neck") &&
                state.measurements.any { it.measurementLabel == "Neck" && it.measurementValue == "16 in" }
        }
        assertTrue(updated.measurementTypes.contains("Neck"))
        assertTrue(updated.measurements.any { it.measurementLabel == "Neck" && it.measurementValue == "16 in" })

        profileVm.removeMeasurementType("Neck")
        val afterRemove = profileVm.uiState.first { state ->
            !state.measurementTypes.contains("Neck")
        }
        assertFalse(afterRemove.measurementTypes.contains("Neck"))
    }

    @Test
    fun firstLaunchDisclaimer_defaultsUnacceptedAndPersistsAcrossStoreInstances() = runTest(testDispatcher) {
        repository.ensureSeeded()
        val profileVm = DogProfileViewModel(repository, selectedDogStore, settingsStore)

        val initial = profileVm.uiState.first { !it.isLoading }
        assertFalse(initial.firstLaunchDisclaimerAccepted)
        assertFalse(settingsStore.current.firstLaunchDisclaimerAccepted)

        profileVm.acceptFirstLaunchDisclaimer()

        val afterAccept = profileVm.uiState.first { it.firstLaunchDisclaimerAccepted }
        assertTrue(afterAccept.firstLaunchDisclaimerAccepted)
        assertNotNull(settingsStore.current.firstLaunchDisclaimerAcceptedAtEpochMs)

        // Verify acceptance persists when a fresh AppSettingsStore reads SharedPreferences on next launch
        val reloadedStore = AppSettingsStore(context)
        assertTrue(reloadedStore.current.firstLaunchDisclaimerAccepted)
        val reloadedVm = DogProfileViewModel(repository, selectedDogStore, reloadedStore)
        assertTrue(reloadedVm.uiState.value.firstLaunchDisclaimerAccepted)
    }

    @Test
    fun legalDocumentsRepository_loadsOfflineLegalTextsAndFormatsVersionSummary() {
        val summary = LegalDocumentsRepository.buildVersionCopySummary()
        assertTrue(summary.contains("PackPulse"))
        assertTrue(summary.contains(BuildConfig.VERSION_NAME))
        assertTrue(summary.contains(BuildConfig.VERSION_CODE.toString()))
        assertTrue(summary.contains(LegalDocumentsRepository.GITHUB_REPO_URL))

        val licenseText = LegalDocumentsRepository.loadLicenseAndOpenSourceNotices(context)
        assertTrue(licenseText.contains("Apache License, Version 2.0"))
        assertTrue(licenseText.contains("Jetpack Compose"))
        assertTrue(licenseText.contains("Glance"))
        assertTrue(licenseText.contains("Room"))
        assertTrue(licenseText.contains("CameraX"))

        val termsText = LegalDocumentsRepository.loadTermsAndConditions(context)
        assertTrue(termsText.contains("personal", ignoreCase = true))
        assertTrue(termsText.contains("SQLite database", ignoreCase = true))
        assertTrue(termsText.contains("growth photos", ignoreCase = true))
        assertTrue(termsText.contains("AlarmManager", ignoreCase = true))
        assertTrue(termsText.contains("AS IS", ignoreCase = true))

        val disclaimerText = LegalDocumentsRepository.loadDisclaimerAndIndemnity(context)
        assertTrue(disclaimerText.contains("Not Veterinary", ignoreCase = true))
        assertTrue(disclaimerText.contains("AS IS", ignoreCase = true))
        assertTrue(disclaimerText.contains("Limitation of Liability", ignoreCase = true))
        assertTrue(disclaimerText.contains("indemnify", ignoreCase = true))
        assertTrue(disclaimerText.contains("Proin", ignoreCase = true))
    }
}
