package com.tapocdev.packpulse.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "bathroom_logs",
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
data class BathroomLog(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val dogId: Long,
    val timestampEpochMs: Long,
    val bathroomType: String,
    val notes: String = ""
) {
    companion object {
        const val TYPE_NORMAL_URINATION = "NORMAL_URINATION"
        const val TYPE_FREQUENT_SMALL_VOLUME = "FREQUENT_SMALL_VOLUME"
        const val TYPE_ACCIDENT = "ACCIDENT"
        const val TYPE_BOWEL_MOVEMENT = "BOWEL_MOVEMENT"
    }
}
