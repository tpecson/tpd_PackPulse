package com.tapocdev.packpulse.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.tapocdev.packpulse.data.local.entity.MedicationSchedule
import kotlinx.coroutines.flow.Flow

@Dao
interface MedicationScheduleDao {
    @Query("SELECT * FROM medication_schedules WHERE dogId = :dogId ORDER BY active DESC, medicationName ASC")
    fun observeForDog(dogId: Long): Flow<List<MedicationSchedule>>

    @Query("SELECT * FROM medication_schedules ORDER BY id DESC")
    fun observeAll(): Flow<List<MedicationSchedule>>

    @Query("SELECT * FROM medication_schedules WHERE active = 1 ORDER BY dogId ASC, medicationName ASC")
    fun observeActive(): Flow<List<MedicationSchedule>>

    @Query("SELECT * FROM medication_schedules WHERE active = 1 AND reminderEnabled = 1 ORDER BY id ASC")
    suspend fun getReminderEnabledSchedules(): List<MedicationSchedule>

    @Query("SELECT * FROM medication_schedules WHERE id = :id")
    suspend fun getById(id: Long): MedicationSchedule?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(schedule: MedicationSchedule): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(schedules: List<MedicationSchedule>): List<Long>

    @Update
    suspend fun update(schedule: MedicationSchedule)

    @Delete
    suspend fun delete(schedule: MedicationSchedule)
}
