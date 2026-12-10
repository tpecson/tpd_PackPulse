package com.tapocdev.packpulse.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "growth_photo_logs",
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
data class GrowthPhotoLog(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val dogId: Long,
    val timestampEpochMs: Long,
    val photoPath: String,
    val notes: String = ""
)
