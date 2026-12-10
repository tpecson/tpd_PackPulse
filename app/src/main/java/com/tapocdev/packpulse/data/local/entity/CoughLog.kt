package com.tapocdev.packpulse.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "cough_logs",
    foreignKeys = [
        ForeignKey(
            entity = DogProfile::class,
            parentColumns = ["id"],
            childColumns = ["dogId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["dogId"]), Index(value = ["timestampEpochMs"])]
)
data class CoughLog(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val dogId: Long,
    val timestampEpochMs: Long,
    val fatigueLevel: String,
    val episodeTag: String = "",
    val notes: String = ""
) {
    companion object {
        const val FATIGUE_NONE = "NONE"
        const val FATIGUE_MILD = "MILD"
        const val FATIGUE_MODERATE = "MODERATE"
        const val FATIGUE_SEVERE = "SEVERE"
    }
}
