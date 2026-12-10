package com.tapocdev.packpulse.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.tapocdev.packpulse.data.local.entity.MedicationDoseLog
import kotlinx.coroutines.flow.Flow

@Dao
interface MedicationDoseLogDao {
    @Query("SELECT * FROM medication_dose_logs WHERE dogId = :dogId ORDER BY timestampEpochMs DESC")
    fun observeForDog(dogId: Long): Flow<List<MedicationDoseLog>>

    @Query(
        """
        SELECT * FROM medication_dose_logs
        WHERE dogId = :dogId
          AND timestampEpochMs >= :startEpochMs
          AND timestampEpochMs < :endEpochMs
        ORDER BY timestampEpochMs DESC
        """
    )
    fun observeForDogInRange(
        dogId: Long,
        startEpochMs: Long,
        endEpochMs: Long
    ): Flow<List<MedicationDoseLog>>

    @Query(
        """
        SELECT * FROM medication_dose_logs
        WHERE medicationId = :medicationId
          AND timestampEpochMs >= :startEpochMs
          AND timestampEpochMs < :endEpochMs
        ORDER BY timestampEpochMs DESC
        LIMIT 1
        """
    )
    suspend fun getLatestForMedicationInRange(
        medicationId: Long,
        startEpochMs: Long,
        endEpochMs: Long
    ): MedicationDoseLog?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: MedicationDoseLog): Long

    @Delete
    suspend fun delete(log: MedicationDoseLog)
}
