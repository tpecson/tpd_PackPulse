package com.tapocdev.packpulse

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.graphics.Bitmap
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.tapocdev.packpulse.data.local.PackPulseDatabase
import com.tapocdev.packpulse.data.local.entity.GrowthPhotoLog
import com.tapocdev.packpulse.data.repository.PackPulseRepository
import com.tapocdev.packpulse.data.storage.DogMediaStorage
import com.tapocdev.packpulse.reminders.AlarmDeliveryMode
import com.tapocdev.packpulse.reminders.GrowthReminderNotificationManager
import com.tapocdev.packpulse.reminders.GrowthReminderScheduleCalculator
import com.tapocdev.packpulse.reminders.GrowthReminderScheduler
import com.tapocdev.packpulse.reminders.GrowthReminderSettingsStore
import com.tapocdev.packpulse.ui.GrowthPhotoCaptureActivity
import com.tapocdev.packpulse.ui.components.formatRelativeGrowthDay
import com.tapocdev.packpulse.ui.viewmodel.DogHistoryViewModel
import com.tapocdev.packpulse.ui.viewmodel.HistoryCategory
import com.tapocdev.packpulse.ui.viewmodel.SelectedDogStore
import com.tapocdev.packpulse.ui.viewmodel.TodayViewModel
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class GrowthPhotoReminderAndLogTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var context: Context
    private lateinit var database: PackPulseDatabase
    private lateinit var settingsStore: GrowthReminderSettingsStore
    private lateinit var scheduler: GrowthReminderScheduler

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        val config = Configuration.Builder()
            .setExecutor(SynchronousExecutor())
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, config)

        database = Room.inMemoryDatabaseBuilder(context, PackPulseDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        settingsStore = GrowthReminderSettingsStore(context)
        scheduler = GrowthReminderScheduler(
            context = context,
            settingsStore = settingsStore,
            databaseProvider = { database }
        )
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun scheduleCalculator_computesExpected3_7_14DayCadencesAndStepsPastAnchors() {
        val zone = ZoneId.of("America/New_York")
        val nowMs = LocalDateTime.of(2026, 12, 10, 14, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

        val next3 = GrowthReminderScheduleCalculator.computeNextTriggerEpochMs(
            nowEpochMs = nowMs,
            intervalDays = 3,
            hourOfDay = 9,
            minute = 30,
            zoneId = zone
        )
        val next7 = GrowthReminderScheduleCalculator.computeNextTriggerEpochMs(
            nowEpochMs = nowMs,
            intervalDays = 7,
            hourOfDay = 9,
            minute = 0,
            zoneId = zone
        )
        val next14 = GrowthReminderScheduleCalculator.computeNextTriggerEpochMs(
            nowEpochMs = nowMs,
            intervalDays = 14,
            hourOfDay = 18,
            minute = 15,
            zoneId = zone
        )

        val zdt3 = Instant.ofEpochMilli(next3).atZone(zone)
        assertEquals(2026, zdt3.year)
        assertEquals(12, zdt3.monthValue)
        assertEquals(13, zdt3.dayOfMonth)
        assertEquals(9, zdt3.hour)
        assertEquals(30, zdt3.minute)

        val zdt7 = Instant.ofEpochMilli(next7).atZone(zone)
        assertEquals(17, zdt7.dayOfMonth)
        assertEquals(9, zdt7.hour)

        val zdt14 = Instant.ofEpochMilli(next14).atZone(zone)
        assertEquals(24, zdt14.dayOfMonth)
        assertEquals(18, zdt14.hour)
        assertEquals(15, zdt14.minute)

        // Past anchor 10 days ago with 7-day cadence should advance to +4 days from now (Dec 14)
        val pastAnchorMs = LocalDateTime.of(2026, 11, 30, 8, 0)
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
        val fromPastAnchor = GrowthReminderScheduleCalculator.computeNextTriggerEpochMs(
            nowEpochMs = nowMs,
            intervalDays = 7,
            hourOfDay = 9,
            minute = 0,
            anchorEpochMs = pastAnchorMs,
            zoneId = zone
        )
        val zdtPast = Instant.ofEpochMilli(fromPastAnchor).atZone(zone)
        assertTrue(fromPastAnchor > nowMs)
        assertEquals(14, zdtPast.dayOfMonth)
    }

    @Test
    fun reminderScheduler_armsAlarmManagerAndWorkManager_withExactAndInexactFallback() {
        val alarmManager = context.getSystemService(AlarmManager::class.java)
        val shadowAlarmManager = shadowOf(alarmManager)
        val nowMs = 1_796_910_000_000L

        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        val saved = scheduler.scheduleReminder(
            dogId = 3L,
            intervalDays = 7,
            hourOfDay = 9,
            minute = 0,
            nowEpochMs = nowMs
        )
        assertTrue(saved.enabled)
        assertEquals(7, saved.intervalDays)
        assertNotNull(saved.nextTriggerEpochMs)
        assertTrue(shadowAlarmManager.scheduledAlarms.isNotEmpty())

        // Verify both dog-specific fallback OneTimeWork and periodic sweep are enqueued in WorkManager
        val workManager = WorkManager.getInstance(context)
        val dogWork = workManager.getWorkInfosForUniqueWork(
            GrowthReminderScheduler.uniqueScheduledWorkName(3L)
        ).get()
        assertTrue(dogWork.any { it.state == WorkInfo.State.ENQUEUED })

        val periodicWork = workManager.getWorkInfosForUniqueWork(
            GrowthReminderScheduler.PERIODIC_BACKUP_WORK_NAME
        ).get()
        assertTrue(periodicWork.any { it.state == WorkInfo.State.ENQUEUED })

        // Verify graceful fallback to inexact Doze-safe alarm when exact alarm permission is denied
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        val fallbackMode = scheduler.armAlarm(3L, saved.nextTriggerEpochMs!!)
        assertEquals(AlarmDeliveryMode.INEXACT_ALLOW_WHILE_IDLE, fallbackMode)

        // Cancel reminder and confirm settings & WorkManager work are cancelled
        val disabled = scheduler.cancelReminder(3L)
        assertFalse(disabled.enabled)
        assertNull(disabled.nextTriggerEpochMs)
        val cancelledWork = workManager.getWorkInfosForUniqueWork(
            GrowthReminderScheduler.uniqueScheduledWorkName(3L)
        ).get()
        assertTrue(cancelledWork.all { it.state == WorkInfo.State.CANCELLED })
    }

    @Test
    fun notificationDelivery_checksRuntimePermission_postsChannelNotification_andReschedules() =
        runTest(testDispatcher) {
            val repository = PackPulseRepository(database)
            repository.ensureSeeded()
            val luna = repository.observeDogs().first { it.size == 3 }.first { it.name == "Luna" }

            val notificationManager = context.getSystemService(NotificationManager::class.java)
            val shadowNotificationManager = shadowOf(notificationManager)
            val shadowApp = shadowOf(context as Application)

            val baseNow = 1_796_910_000_000L
            scheduler.scheduleReminder(
                dogId = luna.id,
                intervalDays = 3,
                hourOfDay = 9,
                minute = 0,
                nowEpochMs = baseNow
            )

            // Without POST_NOTIFICATIONS permission, posting fails gracefully without throwing
            shadowApp.denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
            val postedWithoutPerm = scheduler.handleReminderDue(
                dogId = luna.id,
                nowEpochMs = baseNow + 3 * 86_400_000L
            )
            assertFalse(postedWithoutPerm)
            assertTrue(shadowNotificationManager.allNotifications.isEmpty())

            // With POST_NOTIFICATIONS granted, notification posts on high-importance channel
            shadowApp.grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            val dueNow = baseNow + 6 * 86_400_000L
            val postedWithPerm = scheduler.handleReminderDue(
                dogId = luna.id,
                nowEpochMs = dueNow,
                forceNotify = true
            )
            assertTrue(postedWithPerm)

            val channel = notificationManager.getNotificationChannel(
                GrowthReminderNotificationManager.CHANNEL_ID
            )
            assertNotNull(channel)
            assertEquals(NotificationManager.IMPORTANCE_HIGH, channel.importance)

            val posted = shadowNotificationManager.getNotification(
                GrowthReminderNotificationManager.notificationIdForDog(luna.id)
            )
            assertNotNull(posted)
            assertEquals(2, posted.actions.size)
            val pendingIntentShadow = shadowOf(posted.contentIntent)
            assertEquals(
                GrowthPhotoCaptureActivity::class.java.name,
                pendingIntentShadow.savedIntent.component?.className
            )
            assertTrue(
                pendingIntentShadow.savedIntent.getBooleanExtra(
                    GrowthPhotoCaptureActivity.EXTRA_LAUNCHED_FROM_REMINDER,
                    false
                )
            )

            // Snooze cancels posted notification and pushes next trigger by 24 hours
            val snoozed = scheduler.snoozeReminder(luna.id, snoozeHours = 24L, nowEpochMs = dueNow)
            assertNotNull(snoozed)
            assertEquals(dueNow + 24 * 3_600_000L, snoozed!!.nextTriggerEpochMs)
            assertNull(
                shadowNotificationManager.getNotification(
                    GrowthReminderNotificationManager.notificationIdForDog(luna.id)
                )
            )
        }

    @Test
    fun growthPhotoLogging_persistsToGrowthPhotosDir_advancesReminder_andUpdatesViewModels() =
        runTest(testDispatcher) {
            val widgetRefreshCount = AtomicInteger(0)
            val repository = PackPulseRepository(
                database = database,
                onDataChanged = { widgetRefreshCount.incrementAndGet() },
                onGrowthPhotoAdded = { dogId, timestamp ->
                    scheduler.onGrowthPhotoLogged(dogId, timestamp)
                }
            )
            repository.ensureSeeded()
            val luna = repository.observeDogs().first { it.size == 3 }.first { it.name == "Luna" }

            // Create a real temporary JPEG and persist it into filesDir/growth_photos
            val tempFile = DogMediaStorage.createTempGrowthCaptureFile(context, luna.id)
            val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
            FileOutputStream(tempFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            bmp.recycle()

            val savedPath = DogMediaStorage.saveGrowthPhotoFromFile(context, luna.id, tempFile)
            assertNotNull(savedPath)
            val savedFile = File(savedPath!!)
            assertTrue(savedFile.exists())
            assertTrue(savedFile.parentFile?.name == "growth_photos")
            assertFalse(tempFile.exists())

            val decoded = DogMediaStorage.decodeOrientedBitmap(savedPath, maxDimensionPx = 256)
            assertNotNull(decoded)
            decoded!!.recycle()

            // Schedule a 14-day reminder for Luna
            val day0 = 1_796_910_000_000L
            scheduler.scheduleReminder(
                dogId = luna.id,
                intervalDays = 14,
                hourOfDay = 9,
                minute = 0,
                nowEpochMs = day0
            )
            val refreshesBeforePhoto = widgetRefreshCount.get()

            // Record baseline and day+7 growth photo logs
            val baselineId = repository.addGrowthPhoto(
                GrowthPhotoLog(
                    dogId = luna.id,
                    timestampEpochMs = day0,
                    photoPath = savedPath,
                    notes = "Baseline muzzle photo - 7.5 mm"
                )
            )
            val day7 = day0 + 7 * 86_400_000L
            repository.addGrowthPhoto(
                GrowthPhotoLog(
                    dogId = luna.id,
                    timestampEpochMs = day7,
                    photoPath = savedPath,
                    notes = "Day 7 check - unchanged"
                )
            )

            assertTrue(widgetRefreshCount.get() >= refreshesBeforePhoto + 2)
            assertEquals(day7, settingsStore.getConfig(luna.id).lastPhotoLoggedEpochMs)
            assertTrue(settingsStore.getConfig(luna.id).nextTriggerEpochMs!! > day7)

            // Verify TodayViewModel and DogHistoryViewModel expose growth photos & reminder state
            val selectedDogStore = SelectedDogStore().apply { selectDog(luna.id) }
            val todayVm = TodayViewModel(
                repository = repository,
                selectedDogStore = selectedDogStore,
                nowProvider = { day7 },
                reminderSettingsStore = settingsStore
            )
            val historyVm = DogHistoryViewModel(
                repository = repository,
                selectedDogStore = selectedDogStore,
                reminderScheduler = scheduler
            )

            val todayState = todayVm.uiState.first {
                !it.isLoading && it.selectedDog?.id == luna.id && it.growthPhotoCount == 2
            }
            assertTrue(todayState.hasFacialGrowthFocus)
            assertEquals(day7, todayState.latestGrowthPhoto?.timestampEpochMs)
            assertEquals(14, todayState.growthReminderConfig?.intervalDays)

            historyVm.selectCategory(HistoryCategory.GROWTH_PHOTOS)
            val historyState = historyVm.uiState.first {
                !it.isLoading &&
                    it.selectedDog?.id == luna.id &&
                    it.isGrowthPhotoView &&
                    it.growthPhotos.size == 2
            }
            assertEquals(2, historyState.countFor(HistoryCategory.GROWTH_PHOTOS))
            assertEquals("Baseline • Day 0", formatRelativeGrowthDay(day0, day0))
            assertEquals("+7 days", formatRelativeGrowthDay(day7, day0))

            // Update notes on baseline entry via DogHistoryViewModel
            val baselineLog = historyState.growthPhotos.first { it.id == baselineId }
            historyVm.updateGrowthPhotoNotes(baselineLog, "Baseline muzzle photo - 7.5 mm, no redness")
            val afterNoteUpdate = historyVm.uiState.first { state ->
                state.growthPhotos.any { it.id == baselineId && it.notes.contains("no redness") }
            }
            assertTrue(afterNoteUpdate.growthPhotos.any { it.id == baselineId && it.notes.contains("no redness") })
        }
}
