package com.tapocdev.packpulse.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.json.Json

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
    val sourceUriOrPath: String = "",
    @ColumnInfo(defaultValue = "''")
    val diagnosesText: String = "",
    @ColumnInfo(defaultValue = "''")
    val vaccinesText: String = "",
    @ColumnInfo(defaultValue = "''")
    val extractedRawText: String = "",
    @ColumnInfo(defaultValue = "''")
    val originalFileName: String = "",
    @ColumnInfo(defaultValue = "''")
    val originalMimeType: String = "",
    @ColumnInfo(defaultValue = "''")
    val originalSourceUri: String = "",
    @ColumnInfo(defaultValue = "'[]'")
    val xrayImagePathsJson: String = "[]"
) {
    fun xrayImagePaths(): List<String> = decodeXrayImagePaths(xrayImagePathsJson)

    fun withXrayImagePaths(paths: List<String>): MedicalRecord =
        copy(xrayImagePathsJson = encodeXrayImagePaths(paths))

    companion object {
        const val SOURCE_BANFIELD_PDF = "BANFIELD_PDF"
        const val SOURCE_BANFIELD_TEXT = "BANFIELD_TEXT"
        const val SOURCE_XRAY_IMAGE = "XRAY_IMAGE"
        const val SOURCE_VET_SUMMARY = "VET_SUMMARY"
        const val SOURCE_MANUAL = "MANUAL"

        private val json = Json { ignoreUnknownKeys = true }

        fun decodeXrayImagePaths(rawJson: String): List<String> {
            if (rawJson.isBlank() || rawJson == "[]") return emptyList()
            return runCatching {
                json.decodeFromString<List<String>>(rawJson)
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
            }.getOrDefault(emptyList())
        }

        fun encodeXrayImagePaths(paths: List<String>): String {
            val cleaned = paths.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            return json.encodeToString(cleaned)
        }
    }
}
