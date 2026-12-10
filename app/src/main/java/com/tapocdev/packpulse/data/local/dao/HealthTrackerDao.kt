package com.tapocdev.packpulse.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.tapocdev.packpulse.data.local.entity.HealthTracker
import kotlinx.coroutines.flow.Flow

@Dao
interface HealthTrackerDao {
    @Query("SELECT * FROM health_trackers WHERE dogId = :dogId ORDER BY active DESC, trackerCategory ASC, name ASC")
    fun observeForDog(dogId: Long): Flow<List<HealthTracker>>

    @Query("SELECT * FROM health_trackers WHERE dogId = :dogId AND trackerCategory = :category ORDER BY active DESC, name ASC")
    fun observeForDogByCategory(dogId: Long, category: String): Flow<List<HealthTracker>>

    @Query("SELECT * FROM health_trackers WHERE trackerCategory = :category ORDER BY createdAtEpochMs ASC, name ASC")
    fun observeAllByCategory(category: String): Flow<List<HealthTracker>>

    @Query("SELECT * FROM health_trackers WHERE active = 1 ORDER BY dogId ASC, name ASC")
    fun observeAllActive(): Flow<List<HealthTracker>>

    @Query("SELECT * FROM health_trackers WHERE id = :id")
    suspend fun getById(id: Long): HealthTracker?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(tracker: HealthTracker): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(trackers: List<HealthTracker>): List<Long>

    @Update
    suspend fun update(tracker: HealthTracker)

    @Delete
    suspend fun delete(tracker: HealthTracker)
}
