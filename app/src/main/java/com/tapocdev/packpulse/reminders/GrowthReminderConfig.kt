package com.tapocdev.packpulse.reminders

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.serialization.Serializable

@Serializable
data class GrowthReminderConfig(
    val dogId: Long,
    val enabled: Boolean = false,
    val intervalDays: Int = DEFAULT_INTERVAL_DAYS,
    val hourOfDay: Int = DEFAULT_HOUR_OF_DAY,
    val minute: Int = DEFAULT_MINUTE,
    val nextTriggerEpochMs: Long? = null,
    val lastNotifiedEpochMs: Long? = null,
    val lastPhotoLoggedEpochMs: Long? = null
) {
    fun normalized(): GrowthReminderConfig = copy(
        intervalDays = intervalDays.coerceIn(MIN_INTERVAL_DAYS, MAX_INTERVAL_DAYS),
        hourOfDay = hourOfDay.coerceIn(0, 23),
        minute = minute.coerceIn(0, 59)
    )

    companion object {
        const val MIN_INTERVAL_DAYS = 1
        const val MAX_INTERVAL_DAYS = 90
        const val DEFAULT_INTERVAL_DAYS = 7
        const val DEFAULT_HOUR_OF_DAY = 9
        const val DEFAULT_MINUTE = 0

        val presetIntervalDays: List<Int> = listOf(3, 7, 14)

        fun defaultForDog(dogId: Long): GrowthReminderConfig = GrowthReminderConfig(dogId = dogId)
    }
}

object GrowthReminderScheduleCalculator {
    private const val MIN_FUTURE_LEAD_MS = 60_000L

    /**
     * Computes the next reminder trigger time in epoch milliseconds.
     *
     * When [anchorEpochMs] is supplied (e.g., last captured photo or previous trigger),
     * the next date advances by [intervalDays] from the anchor's local date at [hourOfDay]:[minute],
     * stepping forward in [intervalDays] increments until strictly after [nowEpochMs].
     *
     * When [anchorEpochMs] is null (fresh schedule), schedules [intervalDays] days from today's
     * local date at [hourOfDay]:[minute] so changing intervals (3, 7, 14 days) produces an
     * immediately predictable next date.
     */
    fun computeNextTriggerEpochMs(
        nowEpochMs: Long,
        intervalDays: Int,
        hourOfDay: Int,
        minute: Int,
        anchorEpochMs: Long? = null,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long {
        val safeInterval = intervalDays.coerceIn(
            GrowthReminderConfig.MIN_INTERVAL_DAYS,
            GrowthReminderConfig.MAX_INTERVAL_DAYS
        ).toLong()
        val safeTime = LocalTime.of(hourOfDay.coerceIn(0, 23), minute.coerceIn(0, 59))
        val nowZdt = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId)
        val anchorDate = if (anchorEpochMs != null) {
            Instant.ofEpochMilli(anchorEpochMs).atZone(zoneId).toLocalDate()
        } else {
            nowZdt.toLocalDate()
        }

        var candidate = anchorDate
            .plusDays(safeInterval)
            .atTime(safeTime)
            .atZone(zoneId)

        val minimumTriggerMs = nowEpochMs + MIN_FUTURE_LEAD_MS
        while (candidate.toInstant().toEpochMilli() < minimumTriggerMs) {
            candidate = candidate.plusDays(safeInterval)
        }
        return candidate.toInstant().toEpochMilli()
    }

    fun computeSnoozeTriggerEpochMs(
        nowEpochMs: Long,
        snoozeHours: Long = 24L
    ): Long = nowEpochMs + snoozeHours.coerceAtLeast(1L) * 3_600_000L
}
