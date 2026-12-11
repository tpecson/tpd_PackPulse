package com.tapocdev.packpulse

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.test.core.app.ApplicationProvider
import com.tapocdev.packpulse.data.local.PackPulseDatabase
import com.tapocdev.packpulse.data.local.entity.ClothingAndBootMeasurements
import com.tapocdev.packpulse.data.repository.PackPulseRepository
import com.tapocdev.packpulse.data.settings.AppSettingsStore
import com.tapocdev.packpulse.data.settings.MeasurementUnitConverter
import com.tapocdev.packpulse.data.settings.UnitSystem
import com.tapocdev.packpulse.ui.viewmodel.DogProfileViewModel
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ClothingAndBootSizesTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var context: Context
    private lateinit var database: PackPulseDatabase
    private lateinit var repository: PackPulseRepository
    private lateinit var selectedDogStore: SelectedDogStore
    private lateinit var settingsStore: AppSettingsStore
    private var widgetRefreshCount = 0

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("packpulse_app_settings", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
        widgetRefreshCount = 0
        database = Room.inMemoryDatabaseBuilder(context, PackPulseDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = PackPulseRepository(
            database = database,
            onDataChanged = { widgetRefreshCount++ }
        )
        selectedDogStore = SelectedDogStore()
        settingsStore = AppSettingsStore(context)
    }

    @After
    fun tearDown() {
        database.close()
        Dispatchers.resetMain()
    }

    @Test
    fun unitConverter_fineLengthRoundTripsInchesAndCentimeters() {
        // Fractional paw width: 2.25 in <-> 5.715 cm
        val pawWidthCm = MeasurementUnitConverter.displayLengthToCm(2.25, UnitSystem.IMPERIAL)
        assertEquals(5.715, pawWidthCm, 0.0001)
        assertEquals(2.25, MeasurementUnitConverter.lengthCmToDisplay(pawWidthCm, UnitSystem.IMPERIAL), 0.001)
        assertEquals("2.25 in", MeasurementUnitConverter.formatFineLength(pawWidthCm, UnitSystem.IMPERIAL))
        assertEquals("2.25", MeasurementUnitConverter.formatEditableFineLength(pawWidthCm, UnitSystem.IMPERIAL))
        assertEquals("5.72 cm", MeasurementUnitConverter.formatFineLength(pawWidthCm, UnitSystem.METRIC))
        assertEquals("5.72", MeasurementUnitConverter.formatEditableFineLength(pawWidthCm, UnitSystem.METRIC))

        // Whole value trimming: 24.0 in -> "24 in"
        val backLengthCm = MeasurementUnitConverter.displayLengthToCm(24.0, UnitSystem.IMPERIAL)
        assertEquals("24 in", MeasurementUnitConverter.formatFineLength(backLengthCm, UnitSystem.IMPERIAL))
        assertEquals("24", MeasurementUnitConverter.formatEditableFineLength(backLengthCm, UnitSystem.IMPERIAL))

        // Metric identity: 62.5 cm -> "62.5 cm"
        val chestCm = MeasurementUnitConverter.displayLengthToCm(62.5, UnitSystem.METRIC)
        assertEquals(62.5, chestCm, 0.0001)
        assertEquals("62.5 cm", MeasurementUnitConverter.formatFineLength(chestCm, UnitSystem.METRIC))
        assertEquals("62.5", MeasurementUnitConverter.formatEditableFineLength(chestCm, UnitSystem.METRIC))
    }

    @Test
    fun saveClothingAndBootSizes_persistsAllTenFieldsUpdatesStateAndAllowsClearing() = runTest(testDispatcher) {
        repository.ensureSeeded()
        val viewModel = DogProfileViewModel(repository, selectedDogStore, settingsStore)

        val initialState = viewModel.uiState.first { !it.isLoading && it.selectedDog != null }
        val dog = initialState.selectedDog!!
        assertEquals(0, dog.clothingAndBootMeasurementCount())

        val fullSizes = ClothingAndBootMeasurements(
            backLengthCm = 55.88,         // 22 in
            chestGirthCm = 71.12,         // 28 in
            neckCircumferenceCm = 43.18,  // 17 in
            bellyWaistGirthCm = 58.42,    // 23 in
            frontLegLengthCm = 27.94,     // 11 in
            frontPawWidthCm = 6.35,       // 2.5 in
            frontPawLengthCm = 7.62,      // 3 in
            rearPawWidthCm = 5.715,       // 2.25 in
            rearPawLengthCm = 6.985,      // 2.75 in
            ankleCircumferenceCm = 13.97  // 5.5 in
        )
        assertEquals(ClothingAndBootMeasurements.TOTAL_FIELD_COUNT, fullSizes.filledCount())

        val refreshesBeforeSave = widgetRefreshCount
        viewModel.saveClothingAndBootSizes(dog, fullSizes)

        val afterSaveState = viewModel.uiState.first { state ->
            state.selectedDog?.id == dog.id &&
                state.selectedDog.clothingAndBootMeasurementCount() == 10
        }
        val savedDog = afterSaveState.selectedDog!!
        assertEquals(fullSizes, savedDog.clothingAndBootMeasurements())
        assertTrue(widgetRefreshCount > refreshesBeforeSave)

        // Verify direct Room persistence reload
        val reloadedFromDb = repository.observeDog(dog.id).first()!!
        assertEquals(55.88, reloadedFromDb.backLengthCm!!, 0.0001)
        assertEquals(71.12, reloadedFromDb.chestGirthCm!!, 0.0001)
        assertEquals(43.18, reloadedFromDb.neckCircumferenceCm!!, 0.0001)
        assertEquals(58.42, reloadedFromDb.bellyWaistGirthCm!!, 0.0001)
        assertEquals(27.94, reloadedFromDb.frontLegLengthCm!!, 0.0001)
        assertEquals(6.35, reloadedFromDb.frontPawWidthCm!!, 0.0001)
        assertEquals(7.62, reloadedFromDb.frontPawLengthCm!!, 0.0001)
        assertEquals(5.715, reloadedFromDb.rearPawWidthCm!!, 0.0001)
        assertEquals(6.985, reloadedFromDb.rearPawLengthCm!!, 0.0001)
        assertEquals(13.97, reloadedFromDb.ankleCircumferenceCm!!, 0.0001)

        // Clearing fields persists null values
        val partialSizes = fullSizes.copy(
            bellyWaistGirthCm = null,
            rearPawWidthCm = null,
            rearPawLengthCm = null
        )
        viewModel.saveClothingAndBootSizes(savedDog, partialSizes)

        val afterClearState = viewModel.uiState.first { state ->
            state.selectedDog?.id == dog.id &&
                state.selectedDog.clothingAndBootMeasurementCount() == 7
        }
        assertNull(afterClearState.selectedDog!!.bellyWaistGirthCm)
        assertNull(afterClearState.selectedDog.rearPawWidthCm)
        assertNull(afterClearState.selectedDog.rearPawLengthCm)
        assertEquals(6.35, afterClearState.selectedDog.frontPawWidthCm!!, 0.0001)
    }

    @Test
    fun unitSystemSwitch_persistsAcrossSettingsStoreAndViewModel() = runTest(testDispatcher) {
        repository.ensureSeeded()
        val viewModel = DogProfileViewModel(repository, selectedDogStore, settingsStore)

        val initial = viewModel.uiState.first { !it.isLoading }
        assertEquals(UnitSystem.METRIC, initial.unitSystem)

        viewModel.setUnitSystem(UnitSystem.IMPERIAL)
        val afterImperial = viewModel.uiState.first { it.unitSystem == UnitSystem.IMPERIAL }
        assertEquals(UnitSystem.IMPERIAL, afterImperial.unitSystem)
        assertEquals(UnitSystem.IMPERIAL, AppSettingsStore(context).current.unitSystem)

        viewModel.setUnitSystem(UnitSystem.METRIC)
        val afterMetric = viewModel.uiState.first { it.unitSystem == UnitSystem.METRIC }
        assertEquals(UnitSystem.METRIC, afterMetric.unitSystem)
        assertEquals(UnitSystem.METRIC, AppSettingsStore(context).current.unitSystem)
    }

    @Test
    fun migration5To6_addsAllTenClothingAndBootColumnsPreservingExistingDogs() {
        val dbName = "migration_5_6_test.db"
        context.deleteDatabase(dbName)
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(
                    object : SupportSQLiteOpenHelper.Callback(5) {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            db.execSQL(
                                """
                                CREATE TABLE IF NOT EXISTS `dog_profiles` (
                                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                    `name` TEXT NOT NULL,
                                    `breed` TEXT NOT NULL,
                                    `heightCm` REAL,
                                    `weightKg` REAL,
                                    `notes` TEXT NOT NULL,
                                    `avatarColorHex` INTEGER NOT NULL,
                                    `avatarPath` TEXT,
                                    `avatarPreset` TEXT NOT NULL,
                                    `primaryFocus` TEXT NOT NULL,
                                    `createdAtEpochMs` INTEGER NOT NULL
                                )
                                """.trimIndent()
                            )
                            db.execSQL(
                                """
                                INSERT INTO `dog_profiles`
                                (`id`, `name`, `breed`, `heightCm`, `weightKg`, `notes`, `avatarColorHex`, `avatarPath`, `avatarPreset`, `primaryFocus`, `createdAtEpochMs`)
                                VALUES (1, 'Bella', 'Labrador', 54.0, 24.5, 'Proin dog', 4281239935, NULL, 'PAW', 'URINARY', 1700000000000)
                                """.trimIndent()
                            )
                        }

                        override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                    }
                )
                .build()
        )

        val db = helper.writableDatabase
        PackPulseDatabase.MIGRATION_5_6.migrate(db)

        // Existing row should be preserved with null values for the 10 new columns
        db.query(
            """
            SELECT name, heightCm, weightKg,
                backLengthCm, chestGirthCm, neckCircumferenceCm, bellyWaistGirthCm,
                frontLegLengthCm, frontPawWidthCm, frontPawLengthCm,
                rearPawWidthCm, rearPawLengthCm, ankleCircumferenceCm
            FROM dog_profiles WHERE id = 1
            """.trimIndent()
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Bella", cursor.getString(0))
            assertEquals(54.0, cursor.getDouble(1), 0.001)
            assertEquals(24.5, cursor.getDouble(2), 0.001)
            for (colIndex in 3..12) {
                assertTrue("Expected column $colIndex to be NULL after migration", cursor.isNull(colIndex))
            }
        }

        // Updating the migrated row with new fit values should succeed
        db.execSQL(
            """
            UPDATE dog_profiles
            SET backLengthCm = 56.0, chestGirthCm = 70.0, ankleCircumferenceCm = 14.5
            WHERE id = 1
            """.trimIndent()
        )
        db.query("SELECT backLengthCm, chestGirthCm, ankleCircumferenceCm FROM dog_profiles WHERE id = 1").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(56.0, cursor.getDouble(0), 0.001)
            assertEquals(70.0, cursor.getDouble(1), 0.001)
            assertEquals(14.5, cursor.getDouble(2), 0.001)
        }

        helper.close()
        context.deleteDatabase(dbName)
    }
}
