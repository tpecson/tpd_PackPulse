package com.tapocdev.packpulse.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.tapocdev.packpulse.data.local.entity.DogProfile
import kotlinx.coroutines.flow.Flow

@Dao
interface DogProfileDao {
    @Query("SELECT * FROM dog_profiles WHERE archived = 0 ORDER BY id ASC")
    fun observeAll(): Flow<List<DogProfile>>

    @Query("SELECT * FROM dog_profiles ORDER BY archived ASC, id ASC")
    fun observeAllIncludingArchived(): Flow<List<DogProfile>>

    @Query("SELECT * FROM dog_profiles WHERE id = :dogId")
    fun observeById(dogId: Long): Flow<DogProfile?>

    @Query("SELECT * FROM dog_profiles WHERE id = :dogId")
    suspend fun getById(dogId: Long): DogProfile?

    @Query("SELECT COUNT(*) FROM dog_profiles")
    suspend fun count(): Int

    @Query("UPDATE dog_profiles SET archived = :archived WHERE id = :dogId")
    suspend fun setArchived(dogId: Long, archived: Boolean)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(dog: DogProfile): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(dogs: List<DogProfile>): List<Long>

    @Update
    suspend fun update(dog: DogProfile)

    @Delete
    suspend fun delete(dog: DogProfile)
}
