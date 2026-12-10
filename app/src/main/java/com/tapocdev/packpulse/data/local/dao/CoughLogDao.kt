package com.tapocdev.packpulse.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.tapocdev.packpulse.data.local.entity.CoughLog
import kotlinx.coroutines.flow.Flow

@Dao
interface CoughLogDao {
    @Query("SELECT * FROM cough_logs WHERE dogId = :dogId ORDER BY timestampEpochMs DESC")
    fun observeForDog(dogId: Long): Flow<List<CoughLog>>

    @Query("SELECT * FROM cough_logs ORDER BY timestampEpochMs DESC LIMIT :limit")
    fun observeRecent(limit: Int = 50): Flow<List<CoughLog>>

    @Query("SELECT * FROM cough_logs WHERE dogId = :dogId ORDER BY timestampEpochMs DESC LIMIT 1")
    fun observeLatestForDog(dogId: Long): Flow<CoughLog?>

    @Query("SELECT * FROM cough_logs WHERE id = :id")
    suspend fun getById(id: Long): CoughLog?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: CoughLog): Long

    @Update
    suspend fun update(log: CoughLog)

    @Delete
    suspend fun delete(log: CoughLog)
}
