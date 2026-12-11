package com.tapocdev.packpulse.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.tapocdev.packpulse.data.local.entity.MeasurementLog
import kotlinx.coroutines.flow.Flow

@Dao
interface MeasurementLogDao {
    @Query("SELECT * FROM measurement_logs WHERE dogId = :dogId ORDER BY timestampEpochMs DESC")
    fun observeForDog(dogId: Long): Flow<List<MeasurementLog>>

    @Query("SELECT * FROM measurement_logs WHERE dogId = :dogId ORDER BY timestampEpochMs DESC")
    suspend fun getAllForDog(dogId: Long): List<MeasurementLog>

    @Query("SELECT * FROM measurement_logs ORDER BY timestampEpochMs DESC")
    fun observeAll(): Flow<List<MeasurementLog>>

    @Query("SELECT * FROM measurement_logs WHERE id = :id")
    suspend fun getById(id: Long): MeasurementLog?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: MeasurementLog): Long

    @Update
    suspend fun update(log: MeasurementLog)

    @Delete
    suspend fun delete(log: MeasurementLog)
}
