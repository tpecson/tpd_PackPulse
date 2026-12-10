package com.tapocdev.packpulse.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "health_trackers",
    foreignKeys = [
        ForeignKey(
            entity = DogProfile::class,
            parentColumns = ["id"],
            childColumns = ["dogId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["dogId"]), Index(value = ["trackerCategory"])]
)
data class HealthTracker(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val dogId: Long,
    val name: String,
    val trackerCategory: String,
    val trackerType: String,
    val builtInKey: String? = null,
    val unit: String = "",
    val referenceRange: String = "",
    val notes: String = "",
    val active: Boolean = true,
    val createdAtEpochMs: Long = 0L
) {
    companion object {
        // Categories
        const val CATEGORY_SYMPTOM = "SYMPTOM"
        const val CATEGORY_CUSTOM = "CUSTOM"

        // Built-in symptom tracker keys
        const val BUILTIN_URINATION = "URINATION"
        const val BUILTIN_COUGH = "COUGH"
        const val BUILTIN_FACIAL_GROWTH = "FACIAL_GROWTH"

        // Symptom input types (3 canonical types)
        const val TYPE_COUNTER = "COUNTER"
        const val TYPE_NUMERICAL_INPUT = "NUMERICAL_INPUT"
        const val TYPE_IMAGE_MEDIA = "IMAGE_MEDIA"

        // Legacy symptom type constants retained for backwards compatibility with existing v2 rows
        const val TYPE_URINATION_TRACKER = "URINATION_TRACKER"
        const val TYPE_COUGH_TRACKER = "COUGH_TRACKER"
        const val TYPE_SYMPTOM_EVENT = "SYMPTOM_EVENT"

        // Custom future tracker types
        const val TYPE_LAB_INPUT = "LAB_INPUT"
        const val TYPE_NUMERIC = "NUMERIC"
        const val TYPE_RATING = "RATING"
        const val TYPE_TEXT_NOTE = "TEXT_NOTE"

        val symptomInputTypes: List<String> = listOf(
            TYPE_COUNTER,
            TYPE_NUMERICAL_INPUT,
            TYPE_IMAGE_MEDIA
        )

        fun normalizeSymptomType(trackerType: String): String = when (trackerType) {
            TYPE_COUNTER,
            TYPE_URINATION_TRACKER,
            TYPE_COUGH_TRACKER,
            TYPE_SYMPTOM_EVENT -> TYPE_COUNTER
            TYPE_NUMERICAL_INPUT,
            TYPE_NUMERIC -> TYPE_NUMERICAL_INPUT
            TYPE_IMAGE_MEDIA -> TYPE_IMAGE_MEDIA
            else -> TYPE_COUNTER
        }

        fun displayTypeLabel(trackerType: String): String = when (trackerType) {
            TYPE_COUNTER,
            TYPE_URINATION_TRACKER,
            TYPE_COUGH_TRACKER,
            TYPE_SYMPTOM_EVENT -> "Counter"
            TYPE_NUMERICAL_INPUT -> "Numerical Input"
            TYPE_IMAGE_MEDIA -> "Image (Photo or Video)"
            TYPE_LAB_INPUT -> "Lab Input"
            TYPE_NUMERIC -> "Numeric / Vital"
            TYPE_RATING -> "Scale / Rating (1-5)"
            TYPE_TEXT_NOTE -> "Observation / Note"
            else -> trackerType
        }
    }
}
