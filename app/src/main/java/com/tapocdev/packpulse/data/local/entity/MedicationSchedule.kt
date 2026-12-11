package com.tapocdev.packpulse.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.Locale

enum class MedicationIntervalUnit(
    val storageKey: String,
    val dropdownLabel: String,
    val singularLabel: String,
    val pluralLabel: String
) {
    HOURS("HOURS", "hrs", "hr", "hrs"),
    DAY("DAY", "day", "day", "days"),
    WEEK("WEEK", "week", "week", "weeks"),
    MONTH("MONTH", "month", "month", "months");

    companion object {
        fun fromKey(raw: String?): MedicationIntervalUnit {
            val normalized = raw?.trim()?.uppercase(Locale.US).orEmpty()
            return when (normalized) {
                "HOURS", "HOUR", "HR", "HRS" -> HOURS
                "WEEK", "WEEKS", "WEEKLY", "WK", "WKS" -> WEEK
                "MONTH", "MONTHS", "MONTHLY", "MO", "MOS" -> MONTH
                else -> DAY
            }
        }
    }
}

@Entity(
    tableName = "medication_schedules",
    foreignKeys = [
        ForeignKey(
            entity = DogProfile::class,
            parentColumns = ["id"],
            childColumns = ["dogId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["dogId"])]
)
data class MedicationSchedule(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val dogId: Long,
    val medicationName: String,
    val dosage: String,
    val timesPerDay: Int,
    val scheduleNotes: String = "",
    val active: Boolean = true,
    val prescriptionPhotoPath: String? = null,
    val prescriptionTranscript: String = "",
    @ColumnInfo(defaultValue = "1")
    val intervalValue: Int = 1,
    @ColumnInfo(defaultValue = "'DAY'")
    val intervalUnit: String = INTERVAL_DAY
) {
    val doseCount: Int
        get() = timesPerDay.coerceAtLeast(1)

    fun resolvedIntervalUnit(): MedicationIntervalUnit =
        MedicationIntervalUnit.fromKey(intervalUnit)

    fun normalizedIntervalValue(): Int = intervalValue.coerceAtLeast(1)

    fun formattedScheduleSummary(): String = formatScheduleSummary(
        doseCount = doseCount,
        intervalValue = normalizedIntervalValue(),
        intervalUnit = resolvedIntervalUnit()
    )

    fun periodWindowLabel(): String {
        val every = normalizedIntervalValue()
        return when (resolvedIntervalUnit()) {
            MedicationIntervalUnit.HOURS -> "today"
            MedicationIntervalUnit.DAY -> if (every == 1) "today" else "in ${every}d"
            MedicationIntervalUnit.WEEK -> if (every == 1) "this week" else "in ${every}w"
            MedicationIntervalUnit.MONTH -> if (every == 1) "this month" else "in ${every}mo"
        }
    }

    fun periodDurationMillis(): Long {
        val every = normalizedIntervalValue().toLong()
        return when (resolvedIntervalUnit()) {
            MedicationIntervalUnit.HOURS -> DAY_MS
            MedicationIntervalUnit.DAY -> every * DAY_MS
            MedicationIntervalUnit.WEEK -> every * 7L * DAY_MS
            MedicationIntervalUnit.MONTH -> every * 30L * DAY_MS
        }
    }

    companion object {
        const val INTERVAL_HOURS = "HOURS"
        const val INTERVAL_DAY = "DAY"
        const val INTERVAL_WEEK = "WEEK"
        const val INTERVAL_MONTH = "MONTH"
        private const val DAY_MS = 24L * 60L * 60L * 1000L

        fun formatScheduleSummary(
            doseCount: Int,
            intervalValue: Int,
            intervalUnit: MedicationIntervalUnit
        ): String {
            val safeCount = doseCount.coerceAtLeast(1)
            val safeEvery = intervalValue.coerceAtLeast(1)
            return when (intervalUnit) {
                MedicationIntervalUnit.HOURS -> {
                    val unitWord = if (safeEvery == 1) intervalUnit.singularLabel else intervalUnit.pluralLabel
                    if (safeEvery == 1) "$safeCount every $unitWord" else "$safeCount every $safeEvery $unitWord"
                }

                MedicationIntervalUnit.DAY,
                MedicationIntervalUnit.WEEK,
                MedicationIntervalUnit.MONTH -> {
                    if (safeEvery == 1) {
                        "${safeCount}x / ${intervalUnit.singularLabel}"
                    } else {
                        "$safeCount every $safeEvery ${intervalUnit.pluralLabel}"
                    }
                }
            }
        }
    }
}
