package com.tapocdev.packpulse.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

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
    val ankleCircumferenceCm: Double? = null,
    @ColumnInfo(defaultValue = "''")
    val gender: String = "",
    val birthDateEpochMs: Long? = null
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

    fun birthLocalDate(): LocalDate? = birthDateEpochMs?.let {
        Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()
    }

    fun ageYears(today: LocalDate = LocalDate.now()): Int? {
        val birthDate = birthLocalDate() ?: return null
        if (birthDate.isAfter(today)) return 0
        return Period.between(birthDate, today).years
    }

    fun formattedAge(today: LocalDate = LocalDate.now()): String? {
        val birthDate = birthLocalDate() ?: return null
        if (birthDate.isAfter(today)) return "0 yr old"
        val period = Period.between(birthDate, today)
        return when {
            period.years >= 1 -> "${period.years} yr old"
            period.months >= 1 -> "${period.months} mo old"
            else -> "<1 mo old"
        }
    }

    fun formattedProfileSubtitle(today: LocalDate = LocalDate.now()): String {
        val parts = listOfNotNull(
            formattedAge(today),
            gender.trim().takeIf { it.isNotEmpty() },
            breed.trim().takeIf { it.isNotEmpty() }
        )
        return parts.joinToString(" ").ifBlank { "Breed not set" }
    }

    companion object {
        const val GENDER_FEMALE = "Female"
        const val GENDER_MALE = "Male"

        val genderOptions: List<String> = listOf(
            GENDER_FEMALE,
            GENDER_MALE
        )

        private val birthDateFormatter: DateTimeFormatter =
            DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

        fun formatBirthDate(birthDateEpochMs: Long): String {
            val date = Instant.ofEpochMilli(birthDateEpochMs).atZone(ZoneOffset.UTC).toLocalDate()
            return date.format(birthDateFormatter)
        }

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
