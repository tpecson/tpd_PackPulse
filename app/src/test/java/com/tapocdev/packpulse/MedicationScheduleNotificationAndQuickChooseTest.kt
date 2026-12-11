package com.tapocdev.packpulse

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.tapocdev.packpulse.data.local.PackPulseDatabase
import com.tapocdev.packpulse.data.local.entity.MedicationReminderOrdinal
import com.tapocdev.packpulse.data.local.entity.MedicationReminderRuleType
import com.tapocdev.packpulse.data.local.entity.MedicationSchedule
import com.tapocdev.packpulse.data.repository.PackPulseRepository
import com.tapocdev.packpulse.data.settings.AppSettingsStore
import com.tapocdev.packpulse.reminders.MedicationReminderNotificationManager
import com.tapocdev.packpulse.reminders.MedicationReminderScheduleCalculator
import com.tapocdev.packpulse.reminders.MedicationReminderScheduler
import com.tapocdev.packpulse.ui.viewmodel.DogProfileViewModel
import com.tapocdev.packpulse.ui.viewmodel.SelectedDogStore
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class MedicationScheduleNotificationAndQuickChooseTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var context: Context
    private lateinit var database: PackPulseDatabase
    private lateinit var repository: PackPulseRepository
    private lateinit var appSettingsStore: AppSettingsStore
    private lateinit var selectedDogStore: SelectedDogStore
    private lateinit var medicationReminderScheduler: MedicationReminderScheduler

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("packpulse_app_settings", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("packpulse_medication_reminder_state", Context.MODE_PRIVATE).edit().clear().commit()

        database = Room.inMemoryDatabaseBuilder(context, PackPulseDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = PackPulseRepository(database)
        appSettingsStore = AppSettingsStore(context)
        selectedDogStore = SelectedDogStore()
        medicationReminderScheduler = MedicationReminderScheduler(
            context = context,
            databaseProvider = { database },
            onWidgetRefreshRequested = {}
        )
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun creatingNewMedication_addsItToQuickChoosePresetsAndPersistsInSettings() = runTest(testDispatcher) {
        repository.ensureSeeded()
        val viewModel = DogProfileViewModel(
            repository = repository,
            selectedDogStore = selectedDogStore,
            appSettingsStore = appSettingsStore,
            medicationReminderScheduler = medicationReminderScheduler
        )

        val initial = viewModel.uiState.first { !it.isLoading && it.selectedDog != null }
        val dog = initial.selectedDog!!
        assertTrue(initial.medicationQuickPresets.any { it.medicationName.contains("Proin", ignoreCase = true) })
        assertTrue(initial.medicationQuickPresets.any { it.medicationName.contains("Simparica Trio", ignoreCase = true) })

        // Create a brand-new medication
        viewModel.saveMedication(
            MedicationSchedule(
                dogId = dog.id,
                medicationName = "Apoquel",
                dosage = "16 mg",
                timesPerDay = 1,
                intervalValue = 1,
                intervalUnit = MedicationSchedule.INTERVAL_DAY,
                scheduleNotes = "Give once daily for itching.",
                active = true
            )
        )

        val updated = viewModel.uiState.first { state ->
            state.medicationQuickPresets.any { it.medicationName == "Apoquel" }
        }
        val apoquelPreset = updated.medicationQuickPresets.first { it.medicationName == "Apoquel" }
        assertEquals("16 mg", apoquelPreset.dosage)
        assertEquals("Apoquel 16 mg (1x / day)", apoquelPreset.chipLabel())

        // Persisted in AppSettingsStore across fresh instances
        val reloadedStore = AppSettingsStore(context)
        assertTrue(reloadedStore.current.medicationQuickPresets.any { it.medicationName == "Apoquel" })
    }

    @Test
    fun reminderScheduleCalculator_handlesWeeklyDaysMonthlyDayAndLastWeekdayOfMonth() {
        val utc = ZoneOffset.UTC

        // 1. Every Tuesday & Wednesday at 8:00 AM
        val tueWedSchedule = MedicationSchedule(
            id = 1L,
            dogId = 1L,
            medicationName = "Galliprant",
            dosage = "60 mg",
            timesPerDay = 1,
            reminderEnabled = true,
            reminderAlarmEnabled = false,
            reminderRuleType = MedicationSchedule.REMINDER_RULE_WEEKLY_DAYS,
            reminderDaysOfWeek = MedicationSchedule.encodeDaysOfWeek(setOf(DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY)),
            reminderHour = 8,
            reminderMinute = 0
        )
        assertEquals(
            "Every Tuesday & Wednesday at 8:00 AM • Notification",
            tueWedSchedule.formattedReminderSummary()
        )

        // Monday Dec 14, 2026 10:00 UTC -> Tuesday Dec 15, 2026 08:00 UTC
        val monMorning = ZonedDateTime.of(2026, 12, 14, 10, 0, 0, 0, utc).toInstant().toEpochMilli()
        val nextFromMon = MedicationReminderScheduleCalculator.computeNextTriggerEpochMs(
            schedule = tueWedSchedule,
            nowEpochMs = monMorning,
            zoneId = utc
        )
        assertEquals(
            ZonedDateTime.of(2026, 12, 15, 8, 0, 0, 0, utc),
            Instant.ofEpochMilli(nextFromMon!!).atZone(utc)
        )

        // Tuesday Dec 15, 2026 09:00 UTC -> Wednesday Dec 16, 2026 08:00 UTC
        val tueAfterDose = ZonedDateTime.of(2026, 12, 15, 9, 0, 0, 0, utc).toInstant().toEpochMilli()
        val nextFromTue = MedicationReminderScheduleCalculator.computeNextTriggerEpochMs(
            schedule = tueWedSchedule,
            nowEpochMs = tueAfterDose,
            zoneId = utc
        )
        assertEquals(
            ZonedDateTime.of(2026, 12, 16, 8, 0, 0, 0, utc),
            Instant.ofEpochMilli(nextFromTue!!).atZone(utc)
        )

        // Wednesday Dec 16, 2026 09:00 UTC -> Tuesday Dec 22, 2026 08:00 UTC
        val wedAfterDose = ZonedDateTime.of(2026, 12, 16, 9, 0, 0, 0, utc).toInstant().toEpochMilli()
        val nextFromWed = MedicationReminderScheduleCalculator.computeNextTriggerEpochMs(
            schedule = tueWedSchedule,
            nowEpochMs = wedAfterDose,
            zoneId = utc
        )
        assertEquals(
            ZonedDateTime.of(2026, 12, 22, 8, 0, 0, 0, utc),
            Instant.ofEpochMilli(nextFromWed!!).atZone(utc)
        )

        // 2. Every 1st of the Month at 8:00 AM (Alarm)
        val firstOfMonth = MedicationSchedule(
            id = 2L,
            dogId = 1L,
            medicationName = "Simparica Trio",
            dosage = "1 chewable",
            timesPerDay = 1,
            intervalValue = 1,
            intervalUnit = MedicationSchedule.INTERVAL_MONTH,
            reminderEnabled = true,
            reminderAlarmEnabled = true,
            reminderRuleType = MedicationSchedule.REMINDER_RULE_MONTHLY_DAY,
            reminderDayOfMonth = 1,
            reminderHour = 8,
            reminderMinute = 0
        )
        assertEquals(
            "Every 1st of the Month at 8:00 AM • Alarm",
            firstOfMonth.formattedReminderSummary()
        )
        val dec11 = ZonedDateTime.of(2026, 12, 11, 12, 0, 0, 0, utc).toInstant().toEpochMilli()
        val nextFirst = MedicationReminderScheduleCalculator.computeNextTriggerEpochMs(
            schedule = firstOfMonth,
            nowEpochMs = dec11,
            zoneId = utc
        )
        assertEquals(
            ZonedDateTime.of(2027, 1, 1, 8, 0, 0, 0, utc),
            Instant.ofEpochMilli(nextFirst!!).atZone(utc)
        )

        // Clamping day 31 in February 2027 -> Feb 28, 2027
        val feb1 = ZonedDateTime.of(2027, 2, 1, 10, 0, 0, 0, utc).toInstant().toEpochMilli()
        val next31st = MedicationReminderScheduleCalculator.computeNextTriggerEpochMs(
            schedule = firstOfMonth.copy(reminderDayOfMonth = 31),
            nowEpochMs = feb1,
            zoneId = utc
        )
        assertEquals(
            ZonedDateTime.of(2027, 2, 28, 8, 0, 0, 0, utc),
            Instant.ofEpochMilli(next31st!!).atZone(utc)
        )

        // 3. Every last Thursday of the month at 8:00 AM (Alarm)
        val lastThursday = MedicationSchedule(
            id = 3L,
            dogId = 1L,
            medicationName = "Heartgard",
            dosage = "1 chew",
            timesPerDay = 1,
            intervalValue = 1,
            intervalUnit = MedicationSchedule.INTERVAL_MONTH,
            reminderEnabled = true,
            reminderAlarmEnabled = true,
            reminderRuleType = MedicationSchedule.REMINDER_RULE_MONTHLY_ORDINAL_WEEKDAY,
            reminderOrdinalWeek = MedicationReminderOrdinal.LAST.value,
            reminderOrdinalDayOfWeek = DayOfWeek.THURSDAY.value,
            reminderHour = 8,
            reminderMinute = 0
        )
        assertEquals(
            "Every last Thursday of the month at 8:00 AM • Alarm",
            lastThursday.formattedReminderSummary()
        )
        val nextLastThuDec = MedicationReminderScheduleCalculator.computeNextTriggerEpochMs(
            schedule = lastThursday,
            nowEpochMs = dec11,
            zoneId = utc
        )
        assertEquals(
            ZonedDateTime.of(2026, 12, 31, 8, 0, 0, 0, utc),
            Instant.ofEpochMilli(nextLastThuDec!!).atZone(utc)
        )

        val afterDec31 = ZonedDateTime.of(2026, 12, 31, 9, 0, 0, 0, utc).toInstant().toEpochMilli()
        val nextLastThuJan = MedicationReminderScheduleCalculator.computeNextTriggerEpochMs(
            schedule = lastThursday,
            nowEpochMs = afterDec31,
            zoneId = utc
        )
        assertEquals(
            ZonedDateTime.of(2027, 1, 28, 8, 0, 0, 0, utc),
            Instant.ofEpochMilli(nextLastThuJan!!).atZone(utc)
        )
    }

    @Test
    fun medicationReminderScheduler_armsAlarmCreatesChannelsCancelsAndLogsGivenDose() = runTest {
        repository.ensureSeeded()
        val dog = repository.observeDogs().first().first()
        val nowMs = ZonedDateTime.of(2026, 12, 11, 12, 0, 0, 0, ZoneOffset.UTC).toInstant().toEpochMilli()

        val medId = repository.addMedication(
            MedicationSchedule(
                dogId = dog.id,
                medicationName = "Simparica Trio",
                dosage = "1 chewable",
                timesPerDay = 1,
                intervalValue = 1,
                intervalUnit = MedicationSchedule.INTERVAL_MONTH,
                active = true,
                reminderEnabled = true,
                reminderAlarmEnabled = true,
                reminderRuleType = MedicationReminderRuleType.MONTHLY_DAY.storageKey,
                reminderDayOfMonth = 1,
                reminderHour = 8,
                reminderMinute = 0
            )
        )
        val saved = repository.getMedicationById(medId)!!

        val triggerMs = medicationReminderScheduler.scheduleOrCancelForMedication(
            schedule = saved,
            nowEpochMs = nowMs,
            zoneId = ZoneOffset.UTC
        )
        assertNotNull(triggerMs)

        // Verify both notification and alarm channels were created
        val notificationManager = context.getSystemService(NotificationManager::class.java)
        assertNotNull(notificationManager.getNotificationChannel(MedicationReminderNotificationManager.CHANNEL_ID_NOTIFICATION))
        assertNotNull(notificationManager.getNotificationChannel(MedicationReminderNotificationManager.CHANNEL_ID_ALARM))

        // Verify AlarmManager received the scheduled trigger
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val shadowAlarmManager = Shadows.shadowOf(alarmManager)
        assertTrue(shadowAlarmManager.scheduledAlarms.isNotEmpty())

        // Verify Mark Given from notification logs a MedicationDoseLog
        val marked = medicationReminderScheduler.markMedicationGivenFromNotification(medId, nowEpochMs = nowMs)
        assertTrue(marked)
        val doseLogs = repository.observeMedicationDoseLogs(dog.id).first()
        assertTrue(doseLogs.any { it.medicationId == medId })

        // Disabling reminder cancels alarm
        val disabled = saved.copy(reminderEnabled = false)
        assertNull(medicationReminderScheduler.scheduleOrCancelForMedication(disabled, nowEpochMs = nowMs))
        assertTrue(shadowAlarmManager.scheduledAlarms.isEmpty())
    }

    @Test
    fun migration9To10_addsReminderColumnsWithSafeDefaults() {
        val dbName = "migration_9_10_test.db"
        context.deleteDatabase(dbName)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(9) {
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
                                    `prescriptionTranscript` TEXT NOT NULL,
                                    `intervalValue` INTEGER NOT NULL DEFAULT 1,
                                    `intervalUnit` TEXT NOT NULL DEFAULT 'DAY'
                                )
                                """.trimIndent()
                            )
                            db.execSQL(
                                """
                                INSERT INTO `medication_schedules`
                                (`id`, `dogId`, `medicationName`, `dosage`, `timesPerDay`, `scheduleNotes`, `active`, `prescriptionPhotoPath`, `prescriptionTranscript`, `intervalValue`, `intervalUnit`)
                                VALUES (1, 1, 'Proin', '25 mg', 2, 'With meals', 1, NULL, '', 1, 'DAY')
                                """.trimIndent()
                            )
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    }
                )
                .build()
        )

        val db = helper.writableDatabase
        PackPulseDatabase.MIGRATION_9_10.migrate(db)

        db.query(
            """
            SELECT reminderEnabled, reminderAlarmEnabled, reminderRuleType, reminderDaysOfWeek,
                   reminderDayOfMonth, reminderOrdinalWeek, reminderOrdinalDayOfWeek, reminderHour, reminderMinute
            FROM medication_schedules WHERE id = 1
            """.trimIndent()
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(0, cursor.getInt(0))
            assertEquals(0, cursor.getInt(1))
            assertEquals("NONE", cursor.getString(2))
            assertEquals("", cursor.getString(3))
            assertEquals(1, cursor.getInt(4))
            assertEquals(-1, cursor.getInt(5))
            assertEquals(4, cursor.getInt(6))
            assertEquals(8, cursor.getInt(7))
            assertEquals(0, cursor.getInt(8))
        }

        helper.close()
        context.deleteDatabase(dbName)
    }
}
