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
import com.tapocdev.packpulse.data.local.dao.MedicalLabValueDao
import com.tapocdev.packpulse.data.local.dao.MedicalRecordDao
import com.tapocdev.packpulse.data.local.dao.MedicationAiSummaryDao
import com.tapocdev.packpulse.data.local.dao.MedicationDoseLogDao
import com.tapocdev.packpulse.data.local.dao.MedicationScheduleDao
import com.tapocdev.packpulse.data.local.entity.BathroomLog
import com.tapocdev.packpulse.data.local.entity.CoughLog
import com.tapocdev.packpulse.data.local.entity.CustomTrackerEntry
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.GrowthPhotoLog
import com.tapocdev.packpulse.data.local.entity.HealthTracker
import com.tapocdev.packpulse.data.local.entity.MeasurementLog
import com.tapocdev.packpulse.data.local.entity.MedicalLabValue
import com.tapocdev.packpulse.data.local.entity.MedicalRecord
import com.tapocdev.packpulse.data.local.entity.MedicationAiSummary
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
        MedicationAiSummary::class,
        BathroomLog::class,
        CoughLog::class,
        GrowthPhotoLog::class,
        MedicalRecord::class,
        MedicalLabValue::class,
        HealthTracker::class,
        CustomTrackerEntry::class
    ],
    version = 12,
    exportSchema = true
)
abstract class PackPulseDatabase : RoomDatabase() {
    abstract fun dogProfileDao(): DogProfileDao
    abstract fun measurementLogDao(): MeasurementLogDao
    abstract fun medicationScheduleDao(): MedicationScheduleDao
    abstract fun medicationDoseLogDao(): MedicationDoseLogDao
    abstract fun medicationAiSummaryDao(): MedicationAiSummaryDao
    abstract fun bathroomLogDao(): BathroomLogDao
    abstract fun coughLogDao(): CoughLogDao
    abstract fun growthPhotoLogDao(): GrowthPhotoLogDao
    abstract fun medicalRecordDao(): MedicalRecordDao
    abstract fun medicalLabValueDao(): MedicalLabValueDao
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

        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE medical_records ADD COLUMN diagnosesText TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE medical_records ADD COLUMN vaccinesText TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE medical_records ADD COLUMN extractedRawText TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE medical_records ADD COLUMN originalFileName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE medical_records ADD COLUMN originalMimeType TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE medical_records ADD COLUMN originalSourceUri TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE medical_records ADD COLUMN xrayImagePathsJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `medical_lab_values` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `dogId` INTEGER NOT NULL,
                        `medicalRecordId` INTEGER,
                        `metricName` TEXT NOT NULL,
                        `numericValue` REAL NOT NULL,
                        `unit` TEXT NOT NULL,
                        `referenceMin` REAL,
                        `referenceMax` REAL,
                        `referenceRangeText` TEXT NOT NULL,
                        `measuredAtEpochMs` INTEGER NOT NULL,
                        `notes` TEXT NOT NULL,
                        FOREIGN KEY(`dogId`) REFERENCES `dog_profiles`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`medicalRecordId`) REFERENCES `medical_records`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_medical_lab_values_dogId` ON `medical_lab_values` (`dogId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_medical_lab_values_medicalRecordId` ON `medical_lab_values` (`medicalRecordId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_medical_lab_values_metricName` ON `medical_lab_values` (`metricName`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_medical_lab_values_measuredAtEpochMs` ON `medical_lab_values` (`measuredAtEpochMs`)")
            }
        }

        val MIGRATION_5_6: Migration = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE dog_profiles ADD COLUMN backLengthCm REAL")
                db.execSQL("ALTER TABLE dog_profiles ADD COLUMN chestGirthCm REAL")
                db.execSQL("ALTER TABLE dog_profiles ADD COLUMN neckCircumferenceCm REAL")
                db.execSQL("ALTER TABLE dog_profiles ADD COLUMN bellyWaistGirthCm REAL")
                db.execSQL("ALTER TABLE dog_profiles ADD COLUMN frontLegLengthCm REAL")
                db.execSQL("ALTER TABLE dog_profiles ADD COLUMN frontPawWidthCm REAL")
                db.execSQL("ALTER TABLE dog_profiles ADD COLUMN frontPawLengthCm REAL")
                db.execSQL("ALTER TABLE dog_profiles ADD COLUMN rearPawWidthCm REAL")
                db.execSQL("ALTER TABLE dog_profiles ADD COLUMN rearPawLengthCm REAL")
                db.execSQL("ALTER TABLE dog_profiles ADD COLUMN ankleCircumferenceCm REAL")
            }
        }

        val MIGRATION_6_7: Migration = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE measurement_logs ADD COLUMN measurementKey TEXT")
                db.execSQL("ALTER TABLE measurement_logs ADD COLUMN canonicalLengthCm REAL")
            }
        }

        val MIGRATION_7_8: Migration = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE medication_schedules ADD COLUMN intervalValue INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE medication_schedules ADD COLUMN intervalUnit TEXT NOT NULL DEFAULT 'DAY'")
            }
        }

        val MIGRATION_8_9: Migration = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `medication_ai_summaries` (
                        `medicationKey` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `shortSummary` TEXT NOT NULL,
                        `detailedSummary` TEXT NOT NULL,
                        `sourcesJson` TEXT NOT NULL,
                        `updatedAtEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`medicationKey`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_9_10: Migration = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE medication_schedules ADD COLUMN reminderEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE medication_schedules ADD COLUMN reminderAlarmEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE medication_schedules ADD COLUMN reminderRuleType TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE medication_schedules ADD COLUMN reminderDaysOfWeek TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE medication_schedules ADD COLUMN reminderDayOfMonth INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE medication_schedules ADD COLUMN reminderOrdinalWeek INTEGER NOT NULL DEFAULT -1")
                db.execSQL("ALTER TABLE medication_schedules ADD COLUMN reminderOrdinalDayOfWeek INTEGER NOT NULL DEFAULT 4")
                db.execSQL("ALTER TABLE medication_schedules ADD COLUMN reminderHour INTEGER NOT NULL DEFAULT 8")
                db.execSQL("ALTER TABLE medication_schedules ADD COLUMN reminderMinute INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_10_11: Migration = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Migrate any legacy clinic PDF / text sourceType values to VET_CLINIC_*
                db.execSQL(
                    """
                    UPDATE medical_records
                    SET sourceType = '${MedicalRecord.SOURCE_VET_CLINIC_PDF}'
                    WHERE UPPER(TRIM(sourceType)) LIKE '%_PDF'
                      AND sourceType != '${MedicalRecord.SOURCE_VET_CLINIC_PDF}'
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    UPDATE medical_records
                    SET sourceType = '${MedicalRecord.SOURCE_VET_CLINIC_TEXT}'
                    WHERE UPPER(TRIM(sourceType)) LIKE '%_TEXT'
                      AND sourceType != '${MedicalRecord.SOURCE_VET_CLINIC_TEXT}'
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    UPDATE medical_records
                    SET sourceType = '${MedicalRecord.SOURCE_VET_CLINIC_TEXT}'
                    WHERE sourceType NOT IN (
                        '${MedicalRecord.SOURCE_VET_CLINIC_PDF}',
                        '${MedicalRecord.SOURCE_VET_CLINIC_TEXT}',
                        '${MedicalRecord.SOURCE_XRAY_IMAGE}',
                        '${MedicalRecord.SOURCE_VET_SUMMARY}',
                        '${MedicalRecord.SOURCE_MANUAL}'
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_11_12: Migration = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE dog_profiles ADD COLUMN gender TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE dog_profiles ADD COLUMN birthDateEpochMs INTEGER")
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
                .addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7,
                    MIGRATION_7_8,
                    MIGRATION_8_9,
                    MIGRATION_9_10,
                    MIGRATION_10_11,
                    MIGRATION_11_12
                )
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
