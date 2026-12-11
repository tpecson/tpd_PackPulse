package com.tapocdev.packpulse.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "medical_lab_values",
    foreignKeys = [
        ForeignKey(
            entity = DogProfile::class,
            parentColumns = ["id"],
            childColumns = ["dogId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = MedicalRecord::class,
            parentColumns = ["id"],
            childColumns = ["medicalRecordId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["dogId"]),
        Index(value = ["medicalRecordId"]),
        Index(value = ["metricName"]),
        Index(value = ["measuredAtEpochMs"])
    ]
)
data class MedicalLabValue(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val dogId: Long,
    val medicalRecordId: Long? = null,
    val metricName: String,
    val numericValue: Double,
    val unit: String = "",
    val referenceMin: Double? = null,
    val referenceMax: Double? = null,
    val referenceRangeText: String = "",
    val measuredAtEpochMs: Long,
    val notes: String = ""
) {
    fun isOutOfRange(): Boolean {
        if (referenceMin != null && numericValue < referenceMin) return true
        if (referenceMax != null && numericValue > referenceMax) return true
        return false
    }

    fun formattedValue(): String {
        val numberStr = if (numericValue == numericValue.toLong().toDouble()) {
            numericValue.toLong().toString()
        } else {
            String.format(java.util.Locale.US, "%.2f", numericValue).trimEnd('0').trimEnd('.')
        }
        return if (unit.isNotBlank()) "$numberStr $unit" else numberStr
    }
}
