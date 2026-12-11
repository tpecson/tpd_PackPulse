package com.tapocdev.packpulse

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.tapocdev.packpulse.data.local.PackPulseDatabase
import com.tapocdev.packpulse.data.local.entity.ClothingAndBootMeasurements
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.TrackedMeasurementMetric
import com.tapocdev.packpulse.data.repository.PackPulseRepository
import com.tapocdev.packpulse.data.settings.MeasurementUnitConverter
import com.tapocdev.packpulse.data.settings.UnitSystem
import com.tapocdev.packpulse.ui.components.buildMeasurementTrendSeries
import com.tapocdev.packpulse.ui.components.formatMeasurementDelta
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class MeasurementChangeTrackingAndTrendsTest {

    private lateinit var context: Context
    private lateinit var database: PackPulseDatabase
    private lateinit var repository: PackPulseRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, PackPulseDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = PackPulseRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun updateDog_recordsMeasurementLogsOnlyWhenWeightHeightOrFitSizesChange() = runTest {
        repository.ensureSeeded()
        val bella = repository.observeDogs().first().first { it.name == "Bella" }
        val initialLogs = repository.observeMeasurements(bella.id).first()
        val initialCount = initialLogs.size
        val baseTs = System.currentTimeMillis() + 60_000L

        // 1. Updating non-measurement fields (notes/breed) creates 0 measurement logs
        val notesOnlyEdit = bella.copy(notes = "Updated notes without measurement change")
        repository.updateDog(notesOnlyEdit, timestampEpochMs = baseTs + 1_000L)
        assertEquals(initialCount, repository.observeMeasurements(bella.id).first().size)

        // 2. Updating weight only logs weight (height stays null on the change entry)
        val weightEdit = notesOnlyEdit.copy(weightKg = (bella.weightKg ?: 24.5) + 1.2)
        repository.updateDog(weightEdit, timestampEpochMs = baseTs + 2_000L)
        val afterWeight = repository.observeMeasurements(bella.id).first()
        assertEquals(initialCount + 1, afterWeight.size)
        val weightLog = afterWeight.first()
        assertEquals(weightEdit.weightKg!!, weightLog.weightKg!!, 0.0001)
        assertNull(weightLog.heightCm)

        // 3. Updating height only logs height (weight stays null on the change entry)
        val heightEdit = weightEdit.copy(heightCm = (bella.heightCm ?: 54.0) + 1.5)
        repository.updateDog(heightEdit, timestampEpochMs = baseTs + 3_000L)
        val afterHeight = repository.observeMeasurements(bella.id).first()
        assertEquals(initialCount + 2, afterHeight.size)
        val heightLog = afterHeight.first()
        assertNull(heightLog.weightKg)
        assertEquals(heightEdit.heightCm!!, heightLog.heightCm!!, 0.0001)

        // 4. Saving initial clothing & boot sizes logs 1 entry per newly set field
        val firstFit = heightEdit.withClothingAndBootMeasurements(
            ClothingAndBootMeasurements(
                backLengthCm = 55.88,    // 22 in
                chestGirthCm = 71.12,    // 28 in
                frontPawWidthCm = 6.35   // 2.5 in
            )
        )
        repository.updateDog(firstFit, timestampEpochMs = baseTs + 4_000L)
        val afterFirstFit = repository.observeMeasurements(bella.id).first()
        assertEquals(initialCount + 5, afterFirstFit.size)
        assertTrue(afterFirstFit.any { it.measurementKey == TrackedMeasurementMetric.BACK_LENGTH.key && it.canonicalLengthCm == 55.88 })
        assertTrue(afterFirstFit.any { it.measurementKey == TrackedMeasurementMetric.CHEST_GIRTH.key && it.canonicalLengthCm == 71.12 })
        assertTrue(afterFirstFit.any { it.measurementKey == TrackedMeasurementMetric.FRONT_PAW_WIDTH.key && it.canonicalLengthCm == 6.35 })

        // 5. Re-saving unchanged values (including sub-epsilon unit rounding noise) logs 0 new entries
        val roundingNoiseSave = firstFit.copy(frontPawWidthCm = 6.355) // 0.005 cm < 0.02 cm epsilon
        repository.updateDog(roundingNoiseSave, timestampEpochMs = baseTs + 5_000L)
        assertEquals(initialCount + 5, repository.observeMeasurements(bella.id).first().size)

        // 6. Changing only chest girth and front paw width logs exactly 2 new entries
        val updatedFit = roundingNoiseSave.copy(
            chestGirthCm = 73.66,    // 29 in
            frontPawWidthCm = 6.604  // 2.6 in
        )
        repository.updateDog(updatedFit, timestampEpochMs = baseTs + 6_000L)
        val afterSecondFit = repository.observeMeasurements(bella.id).first()
        assertEquals(initialCount + 7, afterSecondFit.size)
        assertEquals(
            1,
            afterSecondFit.count { it.measurementKey == TrackedMeasurementMetric.BACK_LENGTH.key }
        )
        assertEquals(
            2,
            afterSecondFit.count { it.measurementKey == TrackedMeasurementMetric.CHEST_GIRTH.key }
        )
        assertEquals(
            2,
            afterSecondFit.count { it.measurementKey == TrackedMeasurementMetric.FRONT_PAW_WIDTH.key }
        )
    }

    @Test
    fun updateDog_preservesPriorBaselineWhenExistingProfileValueHadNoPriorLog() = runTest {
        val dogId = repository.insertDog(
            dog = DogProfile(
                name = "Milo",
                breed = "Corgi",
                weightKg = 12.0,
                backLengthCm = 50.0
            ),
            recordInitialMeasurements = false
        )
        assertTrue(repository.observeMeasurements(dogId).first().isEmpty())

        val existing = repository.getDogById(dogId)!!
        val updated = existing.copy(backLengthCm = 53.0)
        repository.updateDog(updated, timestampEpochMs = 1_700_000_100_000L)

        val logs = repository.observeMeasurements(dogId).first()
            .filter { it.measurementKey == TrackedMeasurementMetric.BACK_LENGTH.key }
            .sortedBy { it.timestampEpochMs }
        assertEquals(2, logs.size)
        assertEquals(50.0, logs[0].canonicalLengthCm!!, 0.0001)
        assertEquals(53.0, logs[1].canonicalLengthCm!!, 0.0001)
        assertTrue(logs[0].timestampEpochMs < logs[1].timestampEpochMs)
    }

    @Test
    fun buildMeasurementTrendSeries_graphsWeightHeightAndClothingBootAcrossUnits() = runTest {
        val t1 = 1_700_000_000_000L
        val t2 = 1_700_864_000_000L // +10 days
        val t3 = 1_701_728_000_000L // +20 days

        val dogId = repository.insertDog(
            dog = DogProfile(
                name = "Nora",
                breed = "Golden Retriever",
                weightKg = 25.0,
                heightCm = 54.0,
                chestGirthCm = 71.12,   // 28 in
                rearPawWidthCm = 5.715  // 2.25 in
            ),
            recordInitialMeasurements = true,
            timestampEpochMs = t1
        )

        val d1 = repository.getDogById(dogId)!!
        repository.updateDog(
            d1.copy(
                weightKg = 26.5,
                chestGirthCm = 73.66,   // 29 in
                rearPawWidthCm = 6.35   // 2.5 in
            ),
            timestampEpochMs = t2
        )

        val d2 = repository.getDogById(dogId)!!
        repository.updateDog(
            d2.copy(
                weightKg = 26.0,
                heightCm = 55.5,
                chestGirthCm = 76.2     // 30 in
            ),
            timestampEpochMs = t3
        )

        val latestDog = repository.getDogById(dogId)!!
        val logs = repository.observeMeasurements(dogId).first()

        // Metric series assertions
        val metricSeries = buildMeasurementTrendSeries(logs, latestDog, UnitSystem.METRIC)
        val weightMetric = metricSeries.first { it.metric == TrackedMeasurementMetric.WEIGHT }
        assertEquals(3, weightMetric.points.size)
        assertEquals("kg", weightMetric.unitLabel)
        assertEquals(25.0, weightMetric.points[0].displayValue, 0.001)
        assertEquals(26.5, weightMetric.points[1].displayValue, 0.001)
        assertEquals(26.0, weightMetric.points[2].displayValue, 0.001)
        assertEquals(-0.5, weightMetric.deltaFromPrevious!!, 0.001)
        assertEquals(1.0, weightMetric.netDelta!!, 0.001)
        assertEquals("-0.5 kg", formatMeasurementDelta(weightMetric.deltaFromPrevious!!, weightMetric.metric, weightMetric.unitLabel))

        val heightMetric = metricSeries.first { it.metric == TrackedMeasurementMetric.HEIGHT }
        assertEquals(2, heightMetric.points.size)
        assertEquals(1.5, heightMetric.deltaFromPrevious!!, 0.001)

        // Imperial series assertions
        val imperialSeries = buildMeasurementTrendSeries(logs, latestDog, UnitSystem.IMPERIAL)
        val chestImperial = imperialSeries.first { it.metric == TrackedMeasurementMetric.CHEST_GIRTH }
        assertEquals(3, chestImperial.points.size)
        assertEquals("in", chestImperial.unitLabel)
        assertEquals("28 in", chestImperial.points[0].formattedValue)
        assertEquals("29 in", chestImperial.points[1].formattedValue)
        assertEquals("30 in", chestImperial.points[2].formattedValue)
        assertEquals("+1 in", formatMeasurementDelta(chestImperial.deltaFromPrevious!!, chestImperial.metric, chestImperial.unitLabel))
        assertEquals("+2 in", formatMeasurementDelta(chestImperial.netDelta!!, chestImperial.metric, chestImperial.unitLabel))

        val rearPawImperial = imperialSeries.first { it.metric == TrackedMeasurementMetric.REAR_PAW_WIDTH }
        assertEquals(2, rearPawImperial.points.size)
        assertEquals("2.25 in", rearPawImperial.points[0].formattedValue)
        assertEquals("2.5 in", rearPawImperial.points[1].formattedValue)
        assertEquals("+0.25 in", formatMeasurementDelta(rearPawImperial.deltaFromPrevious!!, rearPawImperial.metric, rearPawImperial.unitLabel))

        // Unset metric has 0 points
        val ankleSeries = imperialSeries.first { it.metric == TrackedMeasurementMetric.ANKLE_CIRCUMFERENCE }
        assertTrue(ankleSeries.points.isEmpty())
        assertNull(ankleSeries.latest)
    }

    @Test
    fun parseLengthCmFromText_parsesInchesCentimetersAndMillimeters() {
        assertEquals(55.88, MeasurementUnitConverter.parseLengthCmFromText("22 in")!!, 0.001)
        assertEquals(55.88, MeasurementUnitConverter.parseLengthCmFromText("22\"")!!, 0.001)
        assertEquals(62.5, MeasurementUnitConverter.parseLengthCmFromText("62.5 cm")!!, 0.001)
        assertEquals(5.5, MeasurementUnitConverter.parseLengthCmFromText("55 mm")!!, 0.001)
        assertEquals(5.715, MeasurementUnitConverter.parseLengthCmFromText("2.25", UnitSystem.IMPERIAL)!!, 0.001)
        assertEquals(62.0, MeasurementUnitConverter.parseLengthCmFromText("62", UnitSystem.METRIC)!!, 0.001)
        assertNull(MeasurementUnitConverter.parseLengthCmFromText("not a length"))
    }

    @Test
    fun migration6To7_addsMeasurementKeyAndCanonicalLengthCmPreservingExistingLogs() {
        val dbName = "migration_6_7_test.db"
        context.deleteDatabase(dbName)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(6) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS `measurement_logs` (
                                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                    `dogId` INTEGER NOT NULL,
                                    `timestampEpochMs` INTEGER NOT NULL,
                                    `weightKg` REAL,
                                    `heightCm` REAL,
                                    `measurementLabel` TEXT NOT NULL,
                                    `measurementValue` TEXT NOT NULL,
                                    `notes` TEXT NOT NULL
                                )
                                """.trimIndent()
                            )
                            db.execSQL(
                                """
                                INSERT INTO `measurement_logs`
                                (`id`, `dogId`, `timestampEpochMs`, `weightKg`, `heightCm`, `measurementLabel`, `measurementValue`, `notes`)
                                VALUES (1, 1, 1700000000000, 24.5, 54.0, 'Weight', '24.5 kg', 'Baseline')
                                """.trimIndent()
                            )
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    }
                )
                .build()
        )

        val db = helper.writableDatabase
        PackPulseDatabase.MIGRATION_6_7.migrate(db)

        db.query(
            "SELECT weightKg, heightCm, measurementKey, canonicalLengthCm FROM measurement_logs WHERE id = 1"
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(24.5, cursor.getDouble(0), 0.001)
            assertEquals(54.0, cursor.getDouble(1), 0.001)
            assertTrue(cursor.isNull(2))
            assertTrue(cursor.isNull(3))
        }

        db.execSQL(
            """
            INSERT INTO `measurement_logs`
            (`dogId`, `timestampEpochMs`, `weightKg`, `heightCm`, `measurementLabel`, `measurementValue`, `notes`, `measurementKey`, `canonicalLengthCm`)
            VALUES (1, 1700000005000, NULL, NULL, 'Chest Girth', '71.12 cm', 'Initial fit measurement', 'chest_girth', 71.12)
            """.trimIndent()
        )
        db.query(
            "SELECT measurementKey, canonicalLengthCm FROM measurement_logs WHERE measurementKey = 'chest_girth'"
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("chest_girth", cursor.getString(0))
            assertNotNull(cursor.getDouble(1))
            assertEquals(71.12, cursor.getDouble(1), 0.001)
        }

        helper.close()
        context.deleteDatabase(dbName)
    }
}
