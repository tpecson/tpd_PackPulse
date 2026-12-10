package com.tapocdev.packpulse.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.tapocdev.packpulse.data.local.entity.BathroomLog
import kotlinx.coroutines.flow.Flow

@Dao
interface BathroomLogDao {
    @Query("SELECT * FROM bathroom_logs WHERE dogId = :dogId ORDER BY timestampEpochMs DESC")
    fun observeForDog(dogId: Long): Flow<List<BathroomLog>>

    @Query("SELECT * FROM bathroom_logs ORDER BY timestampEpochMs DESC LIMIT :limit")
    fun observeRecent(limit: Int = 50): Flow<List<BathroomLog>>

    @Query("SELECT * FROM bathroom_logs WHERE dogId = :dogId ORDER BY timestampEpochMs DESC LIMIT 1")
    fun observeLatestForDog(dogId: Long): Flow<BathroomLog?>

    @Query("SELECT * FROM bathroom_logs WHERE id = :id")
    suspend fun getById(id: Long): BathroomLog?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: BathroomLog): Long

    @Update
    suspend fun update(log: BathroomLog)

    @Delete
    suspend fun delete(log: BathroomLog)
}
