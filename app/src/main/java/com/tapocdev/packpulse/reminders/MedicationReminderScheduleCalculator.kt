package com.tapocdev.packpulse.reminders

import com.tapocdev.packpulse.data.local.entity.MedicationReminderRuleType
import com.tapocdev.packpulse.data.local.entity.MedicationSchedule
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters

object MedicationReminderScheduleCalculator {

    fun computeNextTriggerEpochMs(
        schedule: MedicationSchedule,
        nowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long? {
        if (!schedule.hasActiveReminderSchedule()) return null
        return computeNextTriggerEpochMs(
            ruleType = schedule.resolvedReminderRuleType(),
            daysOfWeek = schedule.parsedReminderDaysOfWeek(),
            dayOfMonth = schedule.reminderDayOfMonth,
            ordinalWeek = schedule.reminderOrdinalWeek,
            ordinalDayOfWeek = DayOfWeek.of(schedule.reminderOrdinalDayOfWeek.coerceIn(1, 7)),
            hour = schedule.reminderHour,
            minute = schedule.reminderMinute,
            nowEpochMs = nowEpochMs,
            zoneId = zoneId
        )
    }

    fun computeNextTriggerEpochMs(
        ruleType: MedicationReminderRuleType,
        daysOfWeek: Set<DayOfWeek>,
        dayOfMonth: Int,
        ordinalWeek: Int,
        ordinalDayOfWeek: DayOfWeek,
        hour: Int,
        minute: Int,
        nowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long? {
        val now = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId)
        val targetTime = LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))

        return when (ruleType) {
            MedicationReminderRuleType.NONE -> null

            MedicationReminderRuleType.DAILY -> {
                val todayCandidate = ZonedDateTime.of(now.toLocalDate(), targetTime, zoneId)
                val next = if (todayCandidate.isAfter(now)) {
                    todayCandidate
                } else {
                    ZonedDateTime.of(now.toLocalDate().plusDays(1), targetTime, zoneId)
                }
                next.toInstant().toEpochMilli()
            }

            MedicationReminderRuleType.WEEKLY_DAYS -> {
                if (daysOfWeek.isEmpty()) return null
                for (offset in 0L..7L) {
                    val date = now.toLocalDate().plusDays(offset)
                    if (date.dayOfWeek in daysOfWeek) {
                        val candidate = ZonedDateTime.of(date, targetTime, zoneId)
                        if (candidate.isAfter(now)) {
                            return candidate.toInstant().toEpochMilli()
                        }
                    }
                }
                null
            }

            MedicationReminderRuleType.MONTHLY_DAY -> {
                val safeDay = dayOfMonth.coerceIn(1, 31)
                val baseMonth = YearMonth.from(now)
                for (monthOffset in 0L..3L) {
                    val ym = baseMonth.plusMonths(monthOffset)
                    val clampedDay = safeDay.coerceAtMost(ym.lengthOfMonth())
                    val candidate = ZonedDateTime.of(ym.atDay(clampedDay), targetTime, zoneId)
                    if (candidate.isAfter(now)) {
                        return candidate.toInstant().toEpochMilli()
                    }
                }
                null
            }

            MedicationReminderRuleType.MONTHLY_ORDINAL_WEEKDAY -> {
                val baseMonth = YearMonth.from(now)
                for (monthOffset in 0L..3L) {
                    val ym = baseMonth.plusMonths(monthOffset)
                    val targetDate = resolveOrdinalWeekdayDate(
                        yearMonth = ym,
                        ordinalWeek = ordinalWeek,
                        dayOfWeek = ordinalDayOfWeek
                    ) ?: continue
                    val candidate = ZonedDateTime.of(targetDate, targetTime, zoneId)
                    if (candidate.isAfter(now)) {
                        return candidate.toInstant().toEpochMilli()
                    }
                }
                null
            }
        }
    }

    private fun resolveOrdinalWeekdayDate(
        yearMonth: YearMonth,
        ordinalWeek: Int,
        dayOfWeek: DayOfWeek
    ): LocalDate? {
        val firstOfMonth = yearMonth.atDay(1)
        return if (ordinalWeek < 0) {
            firstOfMonth.with(TemporalAdjusters.lastInMonth(dayOfWeek))
        } else {
            val safeOrdinal = ordinalWeek.coerceIn(1, 5)
            val candidate = firstOfMonth.with(TemporalAdjusters.dayOfWeekInMonth(safeOrdinal, dayOfWeek))
            if (YearMonth.from(candidate) == yearMonth) {
                candidate
            } else {
                firstOfMonth.with(TemporalAdjusters.lastInMonth(dayOfWeek))
            }
        }
    }
}
