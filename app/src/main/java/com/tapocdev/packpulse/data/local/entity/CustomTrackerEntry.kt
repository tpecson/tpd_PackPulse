package com.tapocdev.packpulse.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "custom_tracker_entries",
    foreignKeys = [
        ForeignKey(
            entity = HealthTracker::class,
            parentColumns = ["id"],
            childColumns = ["trackerId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = DogProfile::class,
            parentColumns = ["id"],
            childColumns = ["dogId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["trackerId"]),
        Index(value = ["dogId"]),
        Index(value = ["timestampEpochMs"])
    ]
)
data class CustomTrackerEntry(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val trackerId: Long,
    val dogId: Long,
    val timestampEpochMs: Long,
    val valueText: String,
    val unit: String = "",
    val notes: String = ""
)
