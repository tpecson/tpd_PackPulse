package com.tapocdev.packpulse.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.tapocdev.packpulse.data.local.entity.CustomTrackerEntry
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomTrackerEntryDao {
    @Query("SELECT * FROM custom_tracker_entries WHERE dogId = :dogId ORDER BY timestampEpochMs DESC")
    fun observeForDog(dogId: Long): Flow<List<CustomTrackerEntry>>

    @Query("SELECT * FROM custom_tracker_entries WHERE trackerId = :trackerId ORDER BY timestampEpochMs DESC")
    fun observeForTracker(trackerId: Long): Flow<List<CustomTrackerEntry>>

    @Query("SELECT * FROM custom_tracker_entries ORDER BY timestampEpochMs DESC LIMIT :limit")
    fun observeRecent(limit: Int = 100): Flow<List<CustomTrackerEntry>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: CustomTrackerEntry): Long

    @Update
    suspend fun update(entry: CustomTrackerEntry)

    @Delete
    suspend fun delete(entry: CustomTrackerEntry)
}
