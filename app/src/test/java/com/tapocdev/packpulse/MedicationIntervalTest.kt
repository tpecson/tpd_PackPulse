package com.tapocdev.packpulse

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.tapocdev.packpulse.data.ai.GeminiPrescriptionTranscriber
import com.tapocdev.packpulse.data.local.PackPulseDatabase
import com.tapocdev.packpulse.data.local.entity.MedicationDoseLog
import com.tapocdev.packpulse.data.local.entity.MedicationIntervalUnit
import com.tapocdev.packpulse.data.local.entity.MedicationSchedule
import com.tapocdev.packpulse.data.repository.PackPulseRepository
import com.tapocdev.packpulse.ui.viewmodel.DogProfileViewModel
import com.tapocdev.packpulse.ui.viewmodel.SelectedDogStore
import com.tapocdev.packpulse.ui.viewmodel.TodayViewModel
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
class MedicationIntervalTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var context: Context
    private lateinit var database: PackPulseDatabase
    private lateinit var repository: PackPulseRepository
    private lateinit var selectedDogStore: SelectedDogStore

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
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
    fun dropdownOptionsAndFormatting_supportHrsDayWeekAndMonth() {
        assertEquals(
            listOf("hrs", "day", "week", "month"),
            MedicationIntervalUnit.entries.map { it.dropdownLabel }
        )

        val simparica = MedicationSchedule(
            dogId = 1L,
            medicationName = "Simparica Trio",
            dosage = "1 chewable",
            timesPerDay = 1,
            intervalValue = 1,
            intervalUnit = MedicationSchedule.INTERVAL_MONTH
        )
        assertEquals("1x / month", simparica.formattedScheduleSummary())
        assertEquals("this month", simparica.periodWindowLabel())

        val q8h = MedicationSchedule(
            dogId = 1L,
            medicationName = "Antibiotic",
            dosage = "100 mg",
            timesPerDay = 2,
            intervalValue = 8,
            intervalUnit = MedicationSchedule.INTERVAL_HOURS
        )
        assertEquals("2 every 8 hrs", q8h.formattedScheduleSummary())
        assertEquals("today", q8h.periodWindowLabel())

        val proin = MedicationSchedule(
            dogId = 1L,
            medicationName = "Proin",
            dosage = "25 mg",
            timesPerDay = 2,
            intervalValue = 1,
            intervalUnit = MedicationSchedule.INTERVAL_DAY
        )
        assertEquals("2x / day", proin.formattedScheduleSummary())
        assertEquals("today", proin.periodWindowLabel())

        val weekly = MedicationSchedule(
            dogId = 1L,
            medicationName = "Supplement",
            dosage = "1 scoop",
            timesPerDay = 1,
            intervalValue = 1,
            intervalUnit = MedicationSchedule.INTERVAL_WEEK
        )
        assertEquals("1x / week", weekly.formattedScheduleSummary())
        assertEquals("this week", weekly.periodWindowLabel())

        val biWeekly = weekly.copy(intervalValue = 2)
        assertEquals("1 every 2 weeks", biWeekly.formattedScheduleSummary())
        assertEquals("in 2w", biWeekly.periodWindowLabel())
    }

    @Test
    fun medicationIntervals_persistInRoomAndTrackMonthlyWindowInTodayViewModel() = runTest(testDispatcher) {
        repository.ensureSeeded()
        val nowMs = 1_760_000_000_000L
        val oneDayMs = 24L * 60L * 60L * 1000L

        val profileVm = DogProfileViewModel(repository, selectedDogStore)
        val todayVm = TodayViewModel(
            repository = repository,
            selectedDogStore = selectedDogStore,
            nowProvider = { nowMs }
        )

        val initial = profileVm.uiState.first { !it.isLoading && it.selectedDog != null }
        val bella = initial.selectedDog!!

        // Save Simparica Trio (monthly) and an hourly med (2 every 8 hrs)
        profileVm.saveMedication(
            MedicationSchedule(
                dogId = bella.id,
                medicationName = "Simparica Trio",
                dosage = "1 chewable",
                timesPerDay = 1,
                intervalValue = 1,
                intervalUnit = MedicationSchedule.INTERVAL_MONTH,
                scheduleNotes = "Monthly heartworm, flea & tick preventative"
            )
        )
        profileVm.saveMedication(
            MedicationSchedule(
                dogId = bella.id,
                medicationName = "Gabapentin",
                dosage = "100 mg",
                timesPerDay = 2,
                intervalValue = 8,
                intervalUnit = MedicationSchedule.INTERVAL_HOURS,
                scheduleNotes = "2 every 8 hrs as directed"
            )
        )

        val updatedProfile = profileVm.uiState.first { state ->
            state.medications.any { it.medicationName == "Simparica Trio" } &&
                state.medications.any { it.medicationName == "Gabapentin" }
        }
        val simparica = updatedProfile.medications.first { it.medicationName == "Simparica Trio" }
        val gabapentin = updatedProfile.medications.first { it.medicationName == "Gabapentin" }

        assertEquals(1, simparica.intervalValue)
        assertEquals(MedicationSchedule.INTERVAL_MONTH, simparica.intervalUnit)
        assertEquals("1x / month", simparica.formattedScheduleSummary())

        assertEquals(2, gabapentin.timesPerDay)
        assertEquals(8, gabapentin.intervalValue)
        assertEquals(MedicationSchedule.INTERVAL_HOURS, gabapentin.intervalUnit)
        assertEquals("2 every 8 hrs", gabapentin.formattedScheduleSummary())

        // Log a Simparica Trio dose 40 days ago (outside 30-day monthly window) -> not complete
        repository.logMedicationDose(
            MedicationDoseLog(
                medicationId = simparica.id,
                dogId = bella.id,
                timestampEpochMs = nowMs - 40L * oneDayMs
            )
        )
        val beforeCurrentMonthDose = todayVm.uiState.first { state ->
            state.dailyMedications.any { it.schedule.id == simparica.id }
        }
        val simparicaBefore = beforeCurrentMonthDose.dailyMedications.first { it.schedule.id == simparica.id }
        assertFalse(simparicaBefore.isComplete)
        assertEquals("this month", simparicaBefore.periodLabel)

        // Log a Simparica Trio dose 10 days ago (inside 30-day monthly window) -> complete!
        repository.logMedicationDose(
            MedicationDoseLog(
                medicationId = simparica.id,
                dogId = bella.id,
                timestampEpochMs = nowMs - 10L * oneDayMs
            )
        )
        val afterRecentMonthDose = todayVm.uiState.first { state ->
            state.dailyMedications.any { it.schedule.id == simparica.id && it.isComplete }
        }
        val simparicaAfter = afterRecentMonthDose.dailyMedications.first { it.schedule.id == simparica.id }
        assertTrue(simparicaAfter.isComplete)
        assertEquals(1, simparicaAfter.givenCount)
    }

    @Test
    fun prescriptionTranscriber_parsesHourlyAndMonthlyIntervals() {
        val hourlyJson = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "text": "{\"medicationName\":\"Cephalexin\",\"dosage\":\"250 mg capsule\",\"timesPerDay\":2,\"intervalValue\":8,\"intervalUnit\":\"HOURS\",\"scheduleNotes\":\"Give 2 capsules every 8 hours\",\"rawTranscript\":\"CEPHALEXIN 250MG - GIVE 2 CAPS Q8H\"}"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val parsedHourly = GeminiPrescriptionTranscriber.parsePrescriptionResponseJson(hourlyJson)
        assertNotNull(parsedHourly)
        assertEquals(2, parsedHourly!!.timesPerDay)
        assertEquals(8, parsedHourly.intervalValue)
        assertEquals(MedicationSchedule.INTERVAL_HOURS, parsedHourly.intervalUnit)

        val monthlyJson = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "text": "{\"medicationName\":\"Simparica Trio\",\"dosage\":\"1 chewable\",\"timesPerDay\":1,\"intervalValue\":1,\"intervalUnit\":\"MONTH\",\"scheduleNotes\":\"Once monthly\",\"rawTranscript\":\"SIMPARICA TRIO MONTHLY\"}"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val parsedMonthly = GeminiPrescriptionTranscriber.parsePrescriptionResponseJson(monthlyJson)
        assertNotNull(parsedMonthly)
        assertEquals(1, parsedMonthly!!.timesPerDay)
        assertEquals(1, parsedMonthly.intervalValue)
        assertEquals(MedicationSchedule.INTERVAL_MONTH, parsedMonthly.intervalUnit)
    }

    @Test
    fun migration7To8_addsIntervalColumnsWithDailyDefaults() {
        val dbName = "migration_7_8_test.db"
        context.deleteDatabase(dbName)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(7) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS `medication_schedules` (
                                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                    `dogId` INTEGER NOT NULL,
                                    `medicationName` TEXT NOT NULL,
                                    `dosage` TEXT NOT NULL,
                                    `timesPerDay` INTEGER NOT NULL,
                                    `scheduleNotes` TEXT NOT NULL,
                                    `active` INTEGER NOT NULL,
                                    `prescriptionPhotoPath` TEXT,
                                    `prescriptionTranscript` TEXT NOT NULL
                                )
                                """.trimIndent()
                            )
                            db.execSQL(
                                """
                                INSERT INTO `medication_schedules`
                                (`id`, `dogId`, `medicationName`, `dosage`, `timesPerDay`, `scheduleNotes`, `active`, `prescriptionPhotoPath`, `prescriptionTranscript`)
                                VALUES (1, 1, 'Proin', '25 mg', 2, 'With meals', 1, NULL, '')
                                """.trimIndent()
                            )
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    }
                )
                .build()
        )

        val db = helper.writableDatabase
        PackPulseDatabase.MIGRATION_7_8.migrate(db)

        db.query("SELECT medicationName, timesPerDay, intervalValue, intervalUnit FROM medication_schedules WHERE id = 1")
            .use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("Proin", cursor.getString(0))
                assertEquals(2, cursor.getInt(1))
                assertEquals(1, cursor.getInt(2))
                assertEquals(MedicationSchedule.INTERVAL_DAY, cursor.getString(3))
            }

        db.execSQL(
            """
            INSERT INTO `medication_schedules`
            (`dogId`, `medicationName`, `dosage`, `timesPerDay`, `scheduleNotes`, `active`, `prescriptionPhotoPath`, `prescriptionTranscript`, `intervalValue`, `intervalUnit`)
            VALUES (1, 'Simparica Trio', '1 chewable', 1, 'Monthly', 1, NULL, '', 1, 'MONTH')
            """.trimIndent()
        )
        db.query("SELECT intervalValue, intervalUnit FROM medication_schedules WHERE medicationName = 'Simparica Trio'")
            .use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1, cursor.getInt(0))
                assertEquals(MedicationSchedule.INTERVAL_MONTH, cursor.getString(1))
            }

        helper.close()
        context.deleteDatabase(dbName)
    }
}
