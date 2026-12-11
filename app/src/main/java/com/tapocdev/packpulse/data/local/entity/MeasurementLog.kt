package com.tapocdev.packpulse.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.Locale

enum class TrackedMeasurementCategory(val label: String) {
    CORE_VITALS("Weight & Height"),
    CLOTHING_FIT("Clothing & Harness"),
    PAW_AND_BOOT("Paw & Boot")
}

enum class TrackedMeasurementMetric(
    val key: String,
    val label: String,
    val category: TrackedMeasurementCategory,
    val isWeight: Boolean = false
) {
    WEIGHT("weight", "Weight", TrackedMeasurementCategory.CORE_VITALS, isWeight = true),
    HEIGHT("height", "Height", TrackedMeasurementCategory.CORE_VITALS),
    BACK_LENGTH("back_length", "Back Length", TrackedMeasurementCategory.CLOTHING_FIT),
    CHEST_GIRTH("chest_girth", "Chest Girth", TrackedMeasurementCategory.CLOTHING_FIT),
    NECK_CIRCUMFERENCE("neck_circumference", "Neck Circumference", TrackedMeasurementCategory.CLOTHING_FIT),
    BELLY_WAIST_GIRTH("belly_waist_girth", "Belly / Waist Girth", TrackedMeasurementCategory.CLOTHING_FIT),
    FRONT_LEG_LENGTH("front_leg_length", "Front Leg Length", TrackedMeasurementCategory.CLOTHING_FIT),
    FRONT_PAW_WIDTH("front_paw_width", "Front Paw Width", TrackedMeasurementCategory.PAW_AND_BOOT),
    FRONT_PAW_LENGTH("front_paw_length", "Front Paw Length", TrackedMeasurementCategory.PAW_AND_BOOT),
    REAR_PAW_WIDTH("rear_paw_width", "Rear Paw Width", TrackedMeasurementCategory.PAW_AND_BOOT),
    REAR_PAW_LENGTH("rear_paw_length", "Rear Paw Length", TrackedMeasurementCategory.PAW_AND_BOOT),
    ANKLE_CIRCUMFERENCE("ankle_circumference", "Ankle Circumference", TrackedMeasurementCategory.PAW_AND_BOOT);

    fun readCanonicalFrom(dog: DogProfile): Double? = when (this) {
        WEIGHT -> dog.weightKg
        HEIGHT -> dog.heightCm
        BACK_LENGTH -> dog.backLengthCm
        CHEST_GIRTH -> dog.chestGirthCm
        NECK_CIRCUMFERENCE -> dog.neckCircumferenceCm
        BELLY_WAIST_GIRTH -> dog.bellyWaistGirthCm
        FRONT_LEG_LENGTH -> dog.frontLegLengthCm
        FRONT_PAW_WIDTH -> dog.frontPawWidthCm
        FRONT_PAW_LENGTH -> dog.frontPawLengthCm
        REAR_PAW_WIDTH -> dog.rearPawWidthCm
        REAR_PAW_LENGTH -> dog.rearPawLengthCm
        ANKLE_CIRCUMFERENCE -> dog.ankleCircumferenceCm
    }

    fun applyCanonicalTo(dog: DogProfile, canonicalValue: Double): DogProfile = when (this) {
        WEIGHT -> dog.copy(weightKg = canonicalValue)
        HEIGHT -> dog.copy(heightCm = canonicalValue)
        BACK_LENGTH -> dog.copy(backLengthCm = canonicalValue)
        CHEST_GIRTH -> dog.copy(chestGirthCm = canonicalValue)
        NECK_CIRCUMFERENCE -> dog.copy(neckCircumferenceCm = canonicalValue)
        BELLY_WAIST_GIRTH -> dog.copy(bellyWaistGirthCm = canonicalValue)
        FRONT_LEG_LENGTH -> dog.copy(frontLegLengthCm = canonicalValue)
        FRONT_PAW_WIDTH -> dog.copy(frontPawWidthCm = canonicalValue)
        FRONT_PAW_LENGTH -> dog.copy(frontPawLengthCm = canonicalValue)
        REAR_PAW_WIDTH -> dog.copy(rearPawWidthCm = canonicalValue)
        REAR_PAW_LENGTH -> dog.copy(rearPawLengthCm = canonicalValue)
        ANKLE_CIRCUMFERENCE -> dog.copy(ankleCircumferenceCm = canonicalValue)
    }

    companion object {
        val clothingAndBootMetrics: List<TrackedMeasurementMetric> = entries.filter {
            it.category != TrackedMeasurementCategory.CORE_VITALS
        }

        fun fromKey(key: String?): TrackedMeasurementMetric? {
            if (key.isNullOrBlank()) return null
            return entries.find { it.key.equals(key.trim(), ignoreCase = true) }
        }

        fun fromLabel(label: String): TrackedMeasurementMetric? {
            val normalized = label.trim().lowercase(Locale.US)
            if (normalized.isEmpty()) return null
            entries.find { it.label.equals(normalized, ignoreCase = true) }?.let { return it }
            return when (normalized) {
                "weight" -> WEIGHT
                "height" -> HEIGHT
                "back", "back length" -> BACK_LENGTH
                "chest", "chest girth", "ribcage" -> CHEST_GIRTH
                "neck", "neck circumference", "collar" -> NECK_CIRCUMFERENCE
                "belly", "waist", "belly girth", "waist girth", "belly / waist", "belly / waist girth", "belly/waist girth" -> BELLY_WAIST_GIRTH
                "front leg", "front leg length", "leg length" -> FRONT_LEG_LENGTH
                "front paw width" -> FRONT_PAW_WIDTH
                "front paw length" -> FRONT_PAW_LENGTH
                "rear paw width", "back paw width" -> REAR_PAW_WIDTH
                "rear paw length", "back paw length" -> REAR_PAW_LENGTH
                "ankle", "ankle circumference" -> ANKLE_CIRCUMFERENCE
                else -> null
            }
        }
    }
}

@Entity(
    tableName = "measurement_logs",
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
data class MeasurementLog(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val dogId: Long,
    val timestampEpochMs: Long,
    val weightKg: Double? = null,
    val heightCm: Double? = null,
    val measurementLabel: String = "",
    val measurementValue: String = "",
    val notes: String = "",
    val measurementKey: String? = null,
    val canonicalLengthCm: Double? = null
)
