package com.tapocdev.packpulse.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.tapocdev.packpulse.data.local.dao.BathroomLogDao
import com.tapocdev.packpulse.data.local.dao.CoughLogDao
import com.tapocdev.packpulse.data.local.dao.CustomTrackerEntryDao
import com.tapocdev.packpulse.data.local.dao.DogProfileDao
import com.tapocdev.packpulse.data.local.dao.GrowthPhotoLogDao
import com.tapocdev.packpulse.data.local.dao.HealthTrackerDao
import com.tapocdev.packpulse.data.local.dao.MeasurementLogDao
import com.tapocdev.packpulse.data.local.dao.MedicalRecordDao
import com.tapocdev.packpulse.data.local.dao.MedicationDoseLogDao
import com.tapocdev.packpulse.data.local.dao.MedicationScheduleDao
import com.tapocdev.packpulse.data.local.entity.BathroomLog
import com.tapocdev.packpulse.data.local.entity.CoughLog
import com.tapocdev.packpulse.data.local.entity.CustomTrackerEntry
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.GrowthPhotoLog
import com.tapocdev.packpulse.data.local.entity.HealthTracker
import com.tapocdev.packpulse.data.local.entity.MeasurementLog
import com.tapocdev.packpulse.data.local.entity.MedicalRecord
import com.tapocdev.packpulse.data.local.entity.MedicationDoseLog
import com.tapocdev.packpulse.data.local.entity.MedicationSchedule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@Database(
    entities = [
        DogProfile::class,
        MeasurementLog::class,
        MedicationSchedule::class,
        MedicationDoseLog::class,
        BathroomLog::class,
        CoughLog::class,
        GrowthPhotoLog::class,
        MedicalRecord::class,
        HealthTracker::class,
        CustomTrackerEntry::class
    ],
    version = 4,
    exportSchema = true
)
abstract class PackPulseDatabase : RoomDatabase() {
    abstract fun dogProfileDao(): DogProfileDao
    abstract fun measurementLogDao(): MeasurementLogDao
    abstract fun medicationScheduleDao(): MedicationScheduleDao
    abstract fun medicationDoseLogDao(): MedicationDoseLogDao
    abstract fun bathroomLogDao(): BathroomLogDao
    abstract fun coughLogDao(): CoughLogDao
    abstract fun growthPhotoLogDao(): GrowthPhotoLogDao
    abstract fun medicalRecordDao(): MedicalRecordDao
    abstract fun healthTrackerDao(): HealthTrackerDao
    abstract fun customTrackerEntryDao(): CustomTrackerEntryDao

    companion object {
        private const val DATABASE_NAME = "packpulse.db"

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE dog_profiles ADD COLUMN avatarPath TEXT")
                db.execSQL("ALTER TABLE dog_profiles ADD COLUMN avatarPreset TEXT NOT NULL DEFAULT 'PAW'")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `health_trackers` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `dogId` INTEGER NOT NULL,
                        `name` TEXT NOT NULL,
                        `trackerCategory` TEXT NOT NULL,
                        `trackerType` TEXT NOT NULL,
                        `builtInKey` TEXT,
                        `unit` TEXT NOT NULL,
                        `referenceRange` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        `active` INTEGER NOT NULL,
                        `createdAtEpochMs` INTEGER NOT NULL,
                        FOREIGN KEY(`dogId`) REFERENCES `dog_profiles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_health_trackers_dogId` ON `health_trackers` (`dogId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_health_trackers_trackerCategory` ON `health_trackers` (`trackerCategory`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_tracker_entries` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `trackerId` INTEGER NOT NULL,
                        `dogId` INTEGER NOT NULL,
                        `timestampEpochMs` INTEGER NOT NULL,
                        `valueText` TEXT NOT NULL,
                        `unit` TEXT NOT NULL,
                        `notes` TEXT NOT NULL,
                        FOREIGN KEY(`trackerId`) REFERENCES `health_trackers`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`dogId`) REFERENCES `dog_profiles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_custom_tracker_entries_trackerId` ON `custom_tracker_entries` (`trackerId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_custom_tracker_entries_dogId` ON `custom_tracker_entries` (`dogId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_custom_tracker_entries_timestampEpochMs` ON `custom_tracker_entries` (`timestampEpochMs`)")
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE medication_schedules ADD COLUMN prescriptionPhotoPath TEXT")
                db.execSQL("ALTER TABLE medication_schedules ADD COLUMN prescriptionTranscript TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `medication_dose_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `medicationId` INTEGER NOT NULL,
                        `dogId` INTEGER NOT NULL,
                        `timestampEpochMs` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        FOREIGN KEY(`medicationId`) REFERENCES `medication_schedules`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`dogId`) REFERENCES `dog_profiles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_medication_dose_logs_medicationId` ON `medication_dose_logs` (`medicationId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_medication_dose_logs_dogId` ON `medication_dose_logs` (`dogId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_medication_dose_logs_timestampEpochMs` ON `medication_dose_logs` (`timestampEpochMs`)")
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE dog_profiles ADD COLUMN archived INTEGER NOT NULL DEFAULT 0")
            }
        }

        @Volatile
        private var INSTANCE: PackPulseDatabase? = null

        fun getInstance(context: Context): PackPulseDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(appContext: Context): PackPulseDatabase {
            val seedScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            return Room.databaseBuilder(
                appContext,
                PackPulseDatabase::class.java,
                DATABASE_NAME
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                .addCallback(
                    object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            seedScope.launch {
                                INSTANCE?.let { PackPulseSeedData.seedIfEmpty(it) }
                            }
                        }
                    }
                )
                .build()
        }
    }
}
