package com.tapocdev.packpulse.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

data class ClothingAndBootMeasurements(
    val backLengthCm: Double? = null,
    val chestGirthCm: Double? = null,
    val neckCircumferenceCm: Double? = null,
    val bellyWaistGirthCm: Double? = null,
    val frontLegLengthCm: Double? = null,
    val frontPawWidthCm: Double? = null,
    val frontPawLengthCm: Double? = null,
    val rearPawWidthCm: Double? = null,
    val rearPawLengthCm: Double? = null,
    val ankleCircumferenceCm: Double? = null
) {
    fun filledCount(): Int = listOf(
        backLengthCm,
        chestGirthCm,
        neckCircumferenceCm,
        bellyWaistGirthCm,
        frontLegLengthCm,
        frontPawWidthCm,
        frontPawLengthCm,
        rearPawWidthCm,
        rearPawLengthCm,
        ankleCircumferenceCm
    ).count { it != null }

    companion object {
        const val TOTAL_FIELD_COUNT = 10
    }
}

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
    val archived: Boolean = false,
    val backLengthCm: Double? = null,
    val chestGirthCm: Double? = null,
    val neckCircumferenceCm: Double? = null,
    val bellyWaistGirthCm: Double? = null,
    val frontLegLengthCm: Double? = null,
    val frontPawWidthCm: Double? = null,
    val frontPawLengthCm: Double? = null,
    val rearPawWidthCm: Double? = null,
    val rearPawLengthCm: Double? = null,
    val ankleCircumferenceCm: Double? = null
) {
    fun clothingAndBootMeasurements(): ClothingAndBootMeasurements = ClothingAndBootMeasurements(
        backLengthCm = backLengthCm,
        chestGirthCm = chestGirthCm,
        neckCircumferenceCm = neckCircumferenceCm,
        bellyWaistGirthCm = bellyWaistGirthCm,
        frontLegLengthCm = frontLegLengthCm,
        frontPawWidthCm = frontPawWidthCm,
        frontPawLengthCm = frontPawLengthCm,
        rearPawWidthCm = rearPawWidthCm,
        rearPawLengthCm = rearPawLengthCm,
        ankleCircumferenceCm = ankleCircumferenceCm
    )

    fun withClothingAndBootMeasurements(sizes: ClothingAndBootMeasurements): DogProfile = copy(
        backLengthCm = sizes.backLengthCm,
        chestGirthCm = sizes.chestGirthCm,
        neckCircumferenceCm = sizes.neckCircumferenceCm,
        bellyWaistGirthCm = sizes.bellyWaistGirthCm,
        frontLegLengthCm = sizes.frontLegLengthCm,
        frontPawWidthCm = sizes.frontPawWidthCm,
        frontPawLengthCm = sizes.frontPawLengthCm,
        rearPawWidthCm = sizes.rearPawWidthCm,
        rearPawLengthCm = sizes.rearPawLengthCm,
        ankleCircumferenceCm = sizes.ankleCircumferenceCm
    )

    fun clothingAndBootMeasurementCount(): Int = clothingAndBootMeasurements().filledCount()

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
