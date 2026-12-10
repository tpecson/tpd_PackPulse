package com.tapocdev.packpulse.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "dog_profiles")
data class DogProfile(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    val breed: String,
    val heightCm: Double? = null,
    val weightKg: Double? = null,
    val notes: String = ""
)
