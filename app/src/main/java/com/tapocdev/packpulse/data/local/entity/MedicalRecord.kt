package com.tapocdev.packpulse.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "medical_records",
    foreignKeys = [
        ForeignKey(
            entity = DogProfile::class,
            parentColumns = ["id"],
            childColumns = ["dogId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["dogId"]), Index(value = ["visitDateEpochMs"])]
)
data class MedicalRecord(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val dogId: Long,
    val sourceType: String,
    val visitDateEpochMs: Long,
    val title: String,
    val summary: String = "",
    val medicationsText: String = "",
    val sourceUriOrPath: String = ""
) {
    companion object {
        const val SOURCE_BANFIELD_PDF = "BANFIELD_PDF"
        const val SOURCE_VET_SUMMARY = "VET_SUMMARY"
        const val SOURCE_MANUAL = "MANUAL"
    }
}
