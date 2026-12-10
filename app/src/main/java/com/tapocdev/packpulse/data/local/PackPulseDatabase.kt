package com.tapocdev.packpulse.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.tapocdev.packpulse.data.local.dao.BathroomLogDao
import com.tapocdev.packpulse.data.local.dao.CoughLogDao
import com.tapocdev.packpulse.data.local.dao.DogProfileDao
import com.tapocdev.packpulse.data.local.dao.GrowthPhotoLogDao
import com.tapocdev.packpulse.data.local.dao.MeasurementLogDao
import com.tapocdev.packpulse.data.local.dao.MedicalRecordDao
import com.tapocdev.packpulse.data.local.dao.MedicationScheduleDao
import com.tapocdev.packpulse.data.local.entity.BathroomLog
import com.tapocdev.packpulse.data.local.entity.CoughLog
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.GrowthPhotoLog
import com.tapocdev.packpulse.data.local.entity.MeasurementLog
import com.tapocdev.packpulse.data.local.entity.MedicalRecord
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
        BathroomLog::class,
        CoughLog::class,
        GrowthPhotoLog::class,
        MedicalRecord::class
    ],
    version = 1,
    exportSchema = true
)
abstract class PackPulseDatabase : RoomDatabase() {
    abstract fun dogProfileDao(): DogProfileDao
    abstract fun measurementLogDao(): MeasurementLogDao
    abstract fun medicationScheduleDao(): MedicationScheduleDao
    abstract fun bathroomLogDao(): BathroomLogDao
    abstract fun coughLogDao(): CoughLogDao
    abstract fun growthPhotoLogDao(): GrowthPhotoLogDao
    abstract fun medicalRecordDao(): MedicalRecordDao

    companion object {
        private const val DATABASE_NAME = "packpulse.db"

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
