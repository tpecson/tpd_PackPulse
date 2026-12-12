package com.tapocdev.packpulse.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.DayOfWeek
import java.time.format.TextStyle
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

enum class MedicationReminderRuleType(
    val storageKey: String,
    val displayLabel: String
) {
    NONE("NONE", "None"),
    DAILY("DAILY", "Daily"),
    WEEKLY_DAYS("WEEKLY_DAYS", "Days of Week"),
    MONTHLY_DAY("MONTHLY_DAY", "Day of Month"),
    MONTHLY_ORDINAL_WEEKDAY("MONTHLY_ORDINAL_WEEKDAY", "Weekday of Month");

    companion object {
        fun fromKey(raw: String?): MedicationReminderRuleType {
            val normalized = raw?.trim()?.uppercase(Locale.US).orEmpty()
            return entries.firstOrNull { it.storageKey == normalized } ?: NONE
        }

        val selectableRules: List<MedicationReminderRuleType> = listOf(
            DAILY,
            WEEKLY_DAYS,
            MONTHLY_DAY,
            MONTHLY_ORDINAL_WEEKDAY
        )
    }
}

enum class MedicationReminderOrdinal(
    val value: Int,
    val displayLabel: String
) {
    FIRST(1, "1st"),
    SECOND(2, "2nd"),
    THIRD(3, "3rd"),
    FOURTH(4, "4th"),
    LAST(-1, "last");

    companion object {
        fun fromValue(value: Int): MedicationReminderOrdinal =
            entries.firstOrNull { it.value == value } ?: LAST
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
    val intervalUnit: String = INTERVAL_DAY,
    @ColumnInfo(defaultValue = "0")
    val reminderEnabled: Boolean = false,
    @ColumnInfo(defaultValue = "0")
    val reminderAlarmEnabled: Boolean = false,
    @ColumnInfo(defaultValue = "'NONE'")
    val reminderRuleType: String = REMINDER_RULE_NONE,
    @ColumnInfo(defaultValue = "''")
    val reminderDaysOfWeek: String = "",
    @ColumnInfo(defaultValue = "1")
    val reminderDayOfMonth: Int = 1,
    @ColumnInfo(defaultValue = "-1")
    val reminderOrdinalWeek: Int = -1,
    @ColumnInfo(defaultValue = "4")
    val reminderOrdinalDayOfWeek: Int = 4,
    @ColumnInfo(defaultValue = "8")
    val reminderHour: Int = 8,
    @ColumnInfo(defaultValue = "0")
    val reminderMinute: Int = 0
) {
    val doseCount: Int
        get() = timesPerDay.coerceAtLeast(1)

    fun hasPrescriptionPhoto(): Boolean = !prescriptionPhotoPath.isNullOrBlank()

    fun resolvedIntervalUnit(): MedicationIntervalUnit =
        MedicationIntervalUnit.fromKey(intervalUnit)

    fun normalizedIntervalValue(): Int = intervalValue.coerceAtLeast(1)

    fun resolvedReminderRuleType(): MedicationReminderRuleType =
        MedicationReminderRuleType.fromKey(reminderRuleType)

    fun parsedReminderDaysOfWeek(): Set<DayOfWeek> = decodeDaysOfWeek(reminderDaysOfWeek)

    fun hasActiveReminderSchedule(): Boolean {
        if (!active || !reminderEnabled) return false
        return when (resolvedReminderRuleType()) {
            MedicationReminderRuleType.NONE -> false
            MedicationReminderRuleType.DAILY -> true
            MedicationReminderRuleType.WEEKLY_DAYS -> parsedReminderDaysOfWeek().isNotEmpty()
            MedicationReminderRuleType.MONTHLY_DAY -> reminderDayOfMonth in 1..31
            MedicationReminderRuleType.MONTHLY_ORDINAL_WEEKDAY -> reminderOrdinalDayOfWeek in 1..7
        }
    }

    fun formattedReminderSummary(includeDeliveryType: Boolean = true): String? {
        if (!reminderEnabled) return null
        val rule = resolvedReminderRuleType()
        if (rule == MedicationReminderRuleType.NONE) return null
        return formatReminderSummary(
            ruleType = rule,
            daysOfWeek = parsedReminderDaysOfWeek(),
            dayOfMonth = reminderDayOfMonth,
            ordinalWeek = reminderOrdinalWeek,
            ordinalDayOfWeek = DayOfWeek.of(reminderOrdinalDayOfWeek.coerceIn(1, 7)),
            hour = reminderHour,
            minute = reminderMinute,
            alarmEnabled = reminderAlarmEnabled,
            includeDeliveryType = includeDeliveryType
        )
    }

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

        const val REMINDER_RULE_NONE = "NONE"
        const val REMINDER_RULE_DAILY = "DAILY"
        const val REMINDER_RULE_WEEKLY_DAYS = "WEEKLY_DAYS"
        const val REMINDER_RULE_MONTHLY_DAY = "MONTHLY_DAY"
        const val REMINDER_RULE_MONTHLY_ORDINAL_WEEKDAY = "MONTHLY_ORDINAL_WEEKDAY"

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

        fun encodeDaysOfWeek(days: Set<DayOfWeek>): String =
            days.map { it.value }.sorted().joinToString(",")

        fun decodeDaysOfWeek(raw: String): Set<DayOfWeek> {
            if (raw.isBlank()) return emptySet()
            return raw.split(",")
                .mapNotNull { token -> token.trim().toIntOrNull()?.takeIf { it in 1..7 } }
                .map { DayOfWeek.of(it) }
                .toSet()
        }

        fun formatOrdinalDay(day: Int): String {
            val clamped = day.coerceIn(1, 31)
            val suffix = when {
                clamped in 11..13 -> "th"
                clamped % 10 == 1 -> "st"
                clamped % 10 == 2 -> "nd"
                clamped % 10 == 3 -> "rd"
                else -> "th"
            }
            return "$clamped$suffix"
        }

        fun formatTime12Hour(hour: Int, minute: Int): String {
            val safeHour = hour.coerceIn(0, 23)
            val safeMinute = minute.coerceIn(0, 59)
            val period = if (safeHour < 12) "AM" else "PM"
            val hour12 = when {
                safeHour == 0 -> 12
                safeHour > 12 -> safeHour - 12
                else -> safeHour
            }
            return String.format(Locale.US, "%d:%02d %s", hour12, safeMinute, period)
        }

        fun formatReminderSummary(
            ruleType: MedicationReminderRuleType,
            daysOfWeek: Set<DayOfWeek>,
            dayOfMonth: Int,
            ordinalWeek: Int,
            ordinalDayOfWeek: DayOfWeek,
            hour: Int,
            minute: Int,
            alarmEnabled: Boolean = false,
            includeDeliveryType: Boolean = true
        ): String {
            val cadence = when (ruleType) {
                MedicationReminderRuleType.NONE -> "No schedule notification"
                MedicationReminderRuleType.DAILY -> "Every day"
                MedicationReminderRuleType.WEEKLY_DAYS -> {
                    val ordered = daysOfWeek.sortedBy { it.value }
                    if (ordered.isEmpty()) {
                        "Select days of week"
                    } else {
                        val names = ordered.map { it.getDisplayName(TextStyle.FULL, Locale.US) }
                        val joined = when (names.size) {
                            1 -> names[0]
                            2 -> "${names[0]} & ${names[1]}"
                            else -> "${names.dropLast(1).joinToString(", ")} & ${names.last()}"
                        }
                        "Every $joined"
                    }
                }

                MedicationReminderRuleType.MONTHLY_DAY ->
                    "Every ${formatOrdinalDay(dayOfMonth)} of the Month"

                MedicationReminderRuleType.MONTHLY_ORDINAL_WEEKDAY -> {
                    val ordinalLabel = MedicationReminderOrdinal.fromValue(ordinalWeek).displayLabel
                    val dayName = ordinalDayOfWeek.getDisplayName(TextStyle.FULL, Locale.US)
                    "Every $ordinalLabel $dayName of the month"
                }
            }
            if (ruleType == MedicationReminderRuleType.NONE) return cadence
            val timeText = formatTime12Hour(hour, minute)
            val suffix = if (includeDeliveryType) {
                if (alarmEnabled) " • Alarm" else " • Notification"
            } else {
                ""
            }
            return "$cadence at $timeText$suffix"
        }
    }
}
