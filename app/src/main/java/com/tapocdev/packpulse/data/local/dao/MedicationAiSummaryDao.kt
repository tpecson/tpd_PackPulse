package com.tapocdev.packpulse.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.tapocdev.packpulse.data.local.entity.MedicationAiSummary
import kotlinx.coroutines.flow.Flow

@Dao
interface MedicationAiSummaryDao {
    @Query("SELECT * FROM medication_ai_summaries WHERE medicationKey = :medicationKey LIMIT 1")
    suspend fun getByKey(medicationKey: String): MedicationAiSummary?

    @Query("SELECT * FROM medication_ai_summaries WHERE medicationKey = :medicationKey LIMIT 1")
    fun observeByKey(medicationKey: String): Flow<MedicationAiSummary?>

    @Query("SELECT * FROM medication_ai_summaries ORDER BY updatedAtEpochMs DESC")
    fun observeAll(): Flow<List<MedicationAiSummary>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(summary: MedicationAiSummary)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(summaries: List<MedicationAiSummary>)

    @Query("DELETE FROM medication_ai_summaries WHERE medicationKey = :medicationKey")
    suspend fun deleteByKey(medicationKey: String)
}
