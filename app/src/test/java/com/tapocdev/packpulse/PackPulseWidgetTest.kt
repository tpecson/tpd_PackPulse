package com.tapocdev.packpulse

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.tapocdev.packpulse.data.local.PackPulseDatabase
import com.tapocdev.packpulse.data.local.entity.BathroomLog
import com.tapocdev.packpulse.data.local.entity.CoughLog
import com.tapocdev.packpulse.data.local.entity.CustomTrackerEntry
import com.tapocdev.packpulse.data.local.entity.GrowthPhotoLog
import com.tapocdev.packpulse.data.local.entity.HealthTracker
import com.tapocdev.packpulse.data.repository.PackPulseRepository
import com.tapocdev.packpulse.ui.CoughQuickLogActivity
import com.tapocdev.packpulse.ui.WidgetCameraLogActivity
import com.tapocdev.packpulse.ui.WidgetNumericalLogActivity
import com.tapocdev.packpulse.widget.LogBathroomAction
import com.tapocdev.packpulse.widget.LogCustomCounterAction
import com.tapocdev.packpulse.widget.PackPulseWidget
import com.tapocdev.packpulse.widget.PackPulseWidgetReceiver
import com.tapocdev.packpulse.widget.SelectDogAction
import com.tapocdev.packpulse.widget.formatNumericalReading
import com.tapocdev.packpulse.widget.formatWidgetBathroomType
import com.tapocdev.packpulse.widget.formatWidgetFatigueLevel
import com.tapocdev.packpulse.widget.formatWidgetTimestamp
import com.tapocdev.packpulse.widget.isValidNumericalInput
import com.tapocdev.packpulse.widget.observePackPulseWidgetData
import com.tapocdev.packpulse.widget.sanitizeNumericalInput
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PackPulseWidgetTest {

    private lateinit var context: Context
    private lateinit var database: PackPulseDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, PackPulseDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun widgetDataFlow_readsLiveRoomDataForUrinationCoughAndImageTrackers() = runTest {
        val repository = PackPulseRepository(database)
        repository.ensureSeeded()

        val initial = observePackPulseWidgetData(database).first { it.dogs.size == 3 }
        val bella = initial.dogs.first { it.name == "Bella" }
        val max = initial.dogs.first { it.name == "Max" }
        val luna = initial.dogs.first { it.name == "Luna" }

        // Bella: Urination counter dog with last bathroom log
        val bellaSummary = initial.summaryFor(bella.id)!!
        assertTrue(bellaSummary.hasActiveUrinationTracker)
        assertFalse(bellaSummary.isCoughPrimaryDog)
        assertNotNull(bellaSummary.latestBathroomLog)
        assertEquals(BathroomLog.TYPE_NORMAL_URINATION, bellaSummary.latestBathroomLog!!.bathroomType)

        // Max: Cough primary dog
        val maxSummary = initial.summaryFor(max.id)!!
        assertTrue(maxSummary.hasActiveCoughTracker)
        assertTrue(maxSummary.isCoughPrimaryDog)
        assertNotNull(maxSummary.latestCoughLog)

        // Luna: Image tracker dog (Facial Growth)
        val lunaSummary = initial.summaryFor(luna.id)!!
        assertFalse(lunaSummary.isCoughPrimaryDog)
        assertEquals(1, lunaSummary.activeImageTrackers.size)
        val growthTracker = lunaSummary.activeImageTrackers.first()
        assertEquals(HealthTracker.BUILTIN_FACIAL_GROWTH, growthTracker.builtInKey)

        // Add new bathroom log for Bella and verify live Room flow updates immediately
        val now = System.currentTimeMillis()
        repository.addBathroomLog(
            BathroomLog(
                dogId = bella.id,
                timestampEpochMs = now,
                bathroomType = BathroomLog.TYPE_FREQUENT_SMALL_VOLUME,
                notes = "Logged from widget"
            )
        )
        val afterBathroom = observePackPulseWidgetData(database).first { data ->
            data.summaryFor(bella.id, now)?.latestBathroomLog?.timestampEpochMs == now
        }
        val updatedBella = afterBathroom.summaryFor(bella.id, now)!!
        assertEquals(BathroomLog.TYPE_FREQUENT_SMALL_VOLUME, updatedBella.latestBathroomLog!!.bathroomType)
        assertTrue(updatedBella.todayBathroomCount >= 2)

        // Add growth photo for Luna and verify image tracker timestamp updates
        val photoTs = now + 1_000L
        repository.addGrowthPhoto(
            GrowthPhotoLog(
                dogId = luna.id,
                timestampEpochMs = photoTs,
                photoPath = "/tmp/growth_luna.jpg",
                notes = "Widget camera capture"
            )
        )
        val afterPhoto = observePackPulseWidgetData(database).first { data ->
            data.summaryFor(luna.id, photoTs)?.latestPhotoTimestampFor(growthTracker) == photoTs
        }
        assertEquals(photoTs, afterPhoto.summaryFor(luna.id, photoTs)!!.latestPhotoTimestampFor(growthTracker))
    }

    @Test
    fun repositoryMutations_triggerReactiveWidgetRefreshAndSupportCustomCounterAndImageTrackers() = runTest {
        val refreshCalls = AtomicInteger(0)
        val repository = PackPulseRepository(database) {
            refreshCalls.incrementAndGet()
        }
        repository.ensureSeeded()
        val baselineRefreshes = refreshCalls.get()
        assertTrue(baselineRefreshes >= 1)

        val dogs = repository.observeDogs().first { it.size == 3 }
        val bella = dogs.first { it.name == "Bella" }
        val luna = dogs.first { it.name == "Luna" }

        // Add custom counter tracker + custom image tracker
        val sneezeTrackerId = repository.addTracker(
            HealthTracker(
                dogId = bella.id,
                name = "Reverse Sneeze",
                trackerCategory = HealthTracker.CATEGORY_SYMPTOM,
                trackerType = HealthTracker.TYPE_COUNTER,
                active = true
            )
        )
        val pawPhotoTrackerId = repository.addTracker(
            HealthTracker(
                dogId = luna.id,
                name = "Paw Pad Check",
                trackerCategory = HealthTracker.CATEGORY_SYMPTOM,
                trackerType = HealthTracker.TYPE_IMAGE_MEDIA,
                active = true
            )
        )

        val now = System.currentTimeMillis()
        repository.addBathroomLog(
            BathroomLog(
                dogId = bella.id,
                timestampEpochMs = now,
                bathroomType = BathroomLog.TYPE_ACCIDENT
            )
        )
        repository.addCoughLog(
            CoughLog(
                dogId = dogs.first { it.name == "Max" }.id,
                timestampEpochMs = now,
                fatigueLevel = CoughLog.FATIGUE_MODERATE,
                episodeTag = "After walk"
            )
        )
        repository.addCustomTrackerEntry(
            CustomTrackerEntry(
                trackerId = sneezeTrackerId,
                dogId = bella.id,
                timestampEpochMs = now,
                valueText = "1"
            )
        )
        repository.addCustomTrackerEntry(
            CustomTrackerEntry(
                trackerId = pawPhotoTrackerId,
                dogId = luna.id,
                timestampEpochMs = now,
                valueText = "/tmp/paw_pad.jpg"
            )
        )

        // Every mutation must notify the reactive widget refresh hook
        assertEquals(baselineRefreshes + 6, refreshCalls.get())

        val snapshot = observePackPulseWidgetData(database).first { data ->
            data.recentCustomEntries.size >= 2
        }
        val bellaSummary = snapshot.summaryFor(bella.id, now)!!
        assertEquals(1, bellaSummary.activeCustomCounterTrackers.size)
        assertEquals(1, bellaSummary.todayCountByTrackerId[sneezeTrackerId])

        val lunaSummary = snapshot.summaryFor(luna.id, now)!!
        assertEquals(2, lunaSummary.activeImageTrackers.size)
        val customImageTracker = lunaSummary.activeImageTrackers.first { it.id == pawPhotoTrackerId }
        assertEquals(now, lunaSummary.latestPhotoTimestampFor(customImageTracker))
    }

    @Test
    fun widgetIntentsFormattingAndActionCallbacks_areConfiguredCorrectly() {
        val coughMildIntent = CoughQuickLogActivity.createIntent(context, dogId = 2L, initialFatigueLevel = CoughLog.FATIGUE_MILD)
        val coughSevereIntent = CoughQuickLogActivity.createIntent(context, dogId = 2L, initialFatigueLevel = CoughLog.FATIGUE_SEVERE)
        assertEquals(2L, coughMildIntent.getLongExtra(CoughQuickLogActivity.EXTRA_DOG_ID, -1L))
        assertEquals(CoughLog.FATIGUE_MILD, coughMildIntent.getStringExtra(CoughQuickLogActivity.EXTRA_INITIAL_FATIGUE))
        assertNotEquals(coughMildIntent.data, coughSevereIntent.data)

        val camIntentA = WidgetCameraLogActivity.createIntent(context, dogId = 3L, trackerId = 10L)
        val camIntentB = WidgetCameraLogActivity.createIntent(context, dogId = 3L, trackerId = 11L)
        assertEquals(3L, camIntentA.getLongExtra(WidgetCameraLogActivity.EXTRA_DOG_ID, -1L))
        assertEquals(10L, camIntentA.getLongExtra(WidgetCameraLogActivity.EXTRA_TRACKER_ID, -1L))
        assertNotEquals(camIntentA.data, camIntentB.data)

        val mainIntent = MainActivity.createIntent(context, dogId = 1L)
        assertEquals(1L, mainIntent.getLongExtra(MainActivity.EXTRA_DOG_ID, -1L))

        val numIntentA = WidgetNumericalLogActivity.createIntent(context, dogId = 1L, trackerId = 20L)
        val numIntentB = WidgetNumericalLogActivity.createIntent(context, dogId = 1L, trackerId = 21L)
        assertEquals(1L, numIntentA.getLongExtra(WidgetNumericalLogActivity.EXTRA_DOG_ID, -1L))
        assertEquals(20L, numIntentA.getLongExtra(WidgetNumericalLogActivity.EXTRA_TRACKER_ID, -1L))
        assertNotEquals(numIntentA.data, numIntentB.data)

        // Formatting & numerical input helpers
        assertEquals("Normal Urine", formatWidgetBathroomType(BathroomLog.TYPE_NORMAL_URINATION))
        assertEquals("Frequent/Small", formatWidgetBathroomType(BathroomLog.TYPE_FREQUENT_SMALL_VOLUME))
        assertEquals("Accident", formatWidgetBathroomType(BathroomLog.TYPE_ACCIDENT))
        assertEquals("Bowel", formatWidgetBathroomType(BathroomLog.TYPE_BOWEL_MOVEMENT))
        assertEquals("Moderate", formatWidgetFatigueLevel(CoughLog.FATIGUE_MODERATE))

        assertEquals("101.4 °F", formatNumericalReading("101.4", "°F"))
        assertEquals("24", formatNumericalReading("24", ""))
        assertEquals("101.45", sanitizeNumericalInput("101.4.5abc"))
        assertEquals("-2.5", sanitizeNumericalInput("-2.5-"))
        assertTrue(isValidNumericalInput("101.4"))
        assertFalse(isValidNumericalInput(""))
        assertFalse(isValidNumericalInput("."))
        assertFalse(isValidNumericalInput("-"))

        val now = 1_765_384_000_000L
        val yesterday = now - 86_400_000L
        assertFalse(formatWidgetTimestamp(now, now).startsWith("Yesterday"))
        assertTrue(formatWidgetTimestamp(yesterday, now).startsWith("Yesterday"))

        // Verify zero-arg ActionCallback constructors and receiver wiring
        assertNotNull(SelectDogAction::class.java.getDeclaredConstructor().newInstance())
        assertNotNull(LogBathroomAction::class.java.getDeclaredConstructor().newInstance())
        assertNotNull(LogCustomCounterAction::class.java.getDeclaredConstructor().newInstance())
        assertTrue(PackPulseWidgetReceiver().glanceAppWidget is PackPulseWidget)
    }

    @Test
    fun widgetDataFlow_resolvesNumericalTrackersAndUpdatesLatestReadingLive() = runTest {
        val refreshCalls = AtomicInteger(0)
        val repository = PackPulseRepository(database) {
            refreshCalls.incrementAndGet()
        }
        repository.ensureSeeded()

        val dogs = repository.observeDogs().first { it.size == 3 }
        val bella = dogs.first { it.name == "Bella" }

        val tempTrackerId = repository.addTracker(
            HealthTracker(
                dogId = bella.id,
                name = "Body Temperature",
                trackerCategory = HealthTracker.CATEGORY_SYMPTOM,
                trackerType = HealthTracker.TYPE_NUMERICAL_INPUT,
                unit = "°F",
                referenceRange = "100.0 - 102.5 °F",
                active = true
            )
        )
        val wbcTrackerId = repository.addTracker(
            HealthTracker(
                dogId = bella.id,
                name = "WBC Count",
                trackerCategory = HealthTracker.CATEGORY_CUSTOM,
                trackerType = HealthTracker.TYPE_LAB_INPUT,
                unit = "K/µL",
                active = true
            )
        )

        val now = System.currentTimeMillis()
        val beforeLog = refreshCalls.get()
        repository.addCustomTrackerEntry(
            CustomTrackerEntry(
                trackerId = tempTrackerId,
                dogId = bella.id,
                timestampEpochMs = now,
                valueText = "101.3",
                unit = "°F",
                notes = "Morning check"
            )
        )
        assertEquals(beforeLog + 1, refreshCalls.get())

        val snapshot = observePackPulseWidgetData(database).first { data ->
            data.summaryFor(bella.id, now)?.activeNumericalTrackers?.size == 2 &&
                data.recentCustomEntries.any { it.trackerId == tempTrackerId && it.valueText == "101.3" }
        }
        val bellaSummary = snapshot.summaryFor(bella.id, now)!!
        assertEquals(2, bellaSummary.activeNumericalTrackers.size)
        assertTrue(bellaSummary.activeCustomCounterTrackers.isEmpty())

        val tempTracker = bellaSummary.activeNumericalTrackers.first { it.id == tempTrackerId }
        val wbcTracker = bellaSummary.activeNumericalTrackers.first { it.id == wbcTrackerId }
        assertEquals("101.3", bellaSummary.latestEntryFor(tempTracker)?.valueText)
        assertEquals(null, bellaSummary.latestEntryFor(wbcTracker))
    }
}
