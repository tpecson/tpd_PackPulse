package com.tapocdev.packpulse.data.local.entity

import androidx.room.ColumnInfo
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
    val notes: String = "",
    val avatarPath: String? = null,
    @ColumnInfo(defaultValue = "'PAW'")
    val avatarPreset: String = AVATAR_PAW,
    @ColumnInfo(defaultValue = "0")
    val archived: Boolean = false
) {
    companion object {
        const val AVATAR_PAW = "PAW"
        const val AVATAR_HEART = "HEART"
        const val AVATAR_STAR = "STAR"
        const val AVATAR_SUN = "SUN"
        const val AVATAR_SHIELD = "SHIELD"
        const val AVATAR_LEAF = "LEAF"

        val defaultPresets: List<String> = listOf(
            AVATAR_PAW,
            AVATAR_HEART,
            AVATAR_STAR,
            AVATAR_SUN,
            AVATAR_SHIELD,
            AVATAR_LEAF
        )
    }
}
