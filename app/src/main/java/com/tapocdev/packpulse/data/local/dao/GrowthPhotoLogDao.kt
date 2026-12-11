package com.tapocdev.packpulse.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.tapocdev.packpulse.data.local.entity.GrowthPhotoLog
import kotlinx.coroutines.flow.Flow

@Dao
interface GrowthPhotoLogDao {
    @Query("SELECT * FROM growth_photo_logs WHERE dogId = :dogId ORDER BY timestampEpochMs DESC")
    fun observeForDog(dogId: Long): Flow<List<GrowthPhotoLog>>

    @Query("SELECT * FROM growth_photo_logs ORDER BY timestampEpochMs DESC LIMIT :limit")
    fun observeRecent(limit: Int = 50): Flow<List<GrowthPhotoLog>>

    @Query("SELECT * FROM growth_photo_logs WHERE dogId = :dogId ORDER BY timestampEpochMs DESC LIMIT 1")
    fun observeLatestForDog(dogId: Long): Flow<GrowthPhotoLog?>

    @Query("SELECT * FROM growth_photo_logs WHERE dogId = :dogId ORDER BY timestampEpochMs DESC LIMIT 1")
    suspend fun getLatestForDog(dogId: Long): GrowthPhotoLog?

    @Query("SELECT * FROM growth_photo_logs WHERE id = :id")
    suspend fun getById(id: Long): GrowthPhotoLog?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: GrowthPhotoLog): Long

    @Update
    suspend fun update(log: GrowthPhotoLog)

    @Delete
    suspend fun delete(log: GrowthPhotoLog)
}
