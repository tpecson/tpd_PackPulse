package com.tapocdev.packpulse.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.tapocdev.packpulse.data.local.entity.MedicalLabValue
import kotlinx.coroutines.flow.Flow

@Dao
interface MedicalLabValueDao {
    @Query("SELECT * FROM medical_lab_values WHERE dogId = :dogId ORDER BY measuredAtEpochMs ASC, id ASC")
    fun observeForDog(dogId: Long): Flow<List<MedicalLabValue>>

    @Query("SELECT * FROM medical_lab_values WHERE medicalRecordId = :recordId ORDER BY metricName ASC, id ASC")
    fun observeForRecord(recordId: Long): Flow<List<MedicalLabValue>>

    @Query("SELECT * FROM medical_lab_values WHERE medicalRecordId = :recordId ORDER BY metricName ASC, id ASC")
    suspend fun getForRecord(recordId: Long): List<MedicalLabValue>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(value: MedicalLabValue): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(values: List<MedicalLabValue>): List<Long>

    @Update
    suspend fun update(value: MedicalLabValue)

    @Delete
    suspend fun delete(value: MedicalLabValue)

    @Query("DELETE FROM medical_lab_values WHERE medicalRecordId = :recordId")
    suspend fun deleteForRecord(recordId: Long)
}
