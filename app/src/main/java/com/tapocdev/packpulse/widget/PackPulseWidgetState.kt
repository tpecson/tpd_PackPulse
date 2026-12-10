package com.tapocdev.packpulse.widget

import com.tapocdev.packpulse.data.local.PackPulseDatabase
import com.tapocdev.packpulse.data.local.entity.BathroomLog
import com.tapocdev.packpulse.data.local.entity.CoughLog
import com.tapocdev.packpulse.data.local.entity.CustomTrackerEntry
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.GrowthPhotoLog
import com.tapocdev.packpulse.data.local.entity.HealthTracker
import com.tapocdev.packpulse.ui.components.dayEndEpochMs
import com.tapocdev.packpulse.ui.components.dayStartEpochMs
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class PackPulseWidgetData(
    val dogs: List<DogProfile> = emptyList(),
    val symptomTrackers: List<HealthTracker> = emptyList(),
    val recentBathroomLogs: List<BathroomLog> = emptyList(),
    val recentCoughLogs: List<CoughLog> = emptyList(),
    val recentGrowthPhotos: List<GrowthPhotoLog> = emptyList(),
    val recentCustomEntries: List<CustomTrackerEntry> = emptyList()
) {
    fun resolveSelectedDog(selectedDogId: Long?): DogProfile? {
        if (dogs.isEmpty()) return null
        return selectedDogId?.let { id -> dogs.firstOrNull { it.id == id } } ?: dogs.first()
    }

    fun activeSymptomTrackersFor(dogId: Long): List<HealthTracker> {
        return symptomTrackers
            .filter { it.dogId == dogId && it.active }
            .sortedWith(
                compareBy<HealthTracker>(
                    { builtInSortOrder(it.builtInKey) },
                    { it.name.lowercase(Locale.getDefault()) }
                )
            )
    }

    fun isNumericalTracker(tracker: HealthTracker): Boolean {
        if (tracker.builtInKey != null) return false
        return when (tracker.trackerType) {
            HealthTracker.TYPE_NUMERICAL_INPUT,
            HealthTracker.TYPE_NUMERIC,
            HealthTracker.TYPE_LAB_INPUT -> true
            else -> false
        }
    }

    fun isCoughPrimaryDog(dogId: Long): Boolean {
        val active = activeSymptomTrackersFor(dogId)
        val hasCough = active.any { it.builtInKey == HealthTracker.BUILTIN_COUGH }
        if (!hasCough) return false
        val hasUrination = active.any { it.builtInKey == HealthTracker.BUILTIN_URINATION }
        val hasImage = active.any {
            HealthTracker.normalizeSymptomType(it.trackerType) == HealthTracker.TYPE_IMAGE_MEDIA ||
                it.builtInKey == HealthTracker.BUILTIN_FACIAL_GROWTH
        }
        val hasNumerical = active.any { isNumericalTracker(it) }
        return !hasUrination && !hasImage && !hasNumerical
    }

    fun summaryFor(selectedDogId: Long?, nowEpochMs: Long = System.currentTimeMillis()): DogWidgetSummary? {
        val dog = resolveSelectedDog(selectedDogId) ?: return null
        val active = activeSymptomTrackersFor(dog.id)
        val dayStart = dayStartEpochMs(nowEpochMs)
        val dayEnd = dayEndEpochMs(nowEpochMs)

        val dogBathroomLogs = recentBathroomLogs.filter { it.dogId == dog.id }
        val dogCoughLogs = recentCoughLogs.filter { it.dogId == dog.id }
        val dogGrowthPhotos = recentGrowthPhotos.filter { it.dogId == dog.id }
        val dogCustomEntries = recentCustomEntries.filter { it.dogId == dog.id }

        val hasUrination = active.any { it.builtInKey == HealthTracker.BUILTIN_URINATION }
        val hasCough = active.any { it.builtInKey == HealthTracker.BUILTIN_COUGH }
        val imageTrackers = active.filter {
            it.builtInKey == HealthTracker.BUILTIN_FACIAL_GROWTH ||
                (it.trackerCategory == HealthTracker.CATEGORY_SYMPTOM &&
                    HealthTracker.normalizeSymptomType(it.trackerType) == HealthTracker.TYPE_IMAGE_MEDIA)
        }
        val numericalTrackers = active.filter { isNumericalTracker(it) }
        val customCounterTrackers = active.filter {
            it.builtInKey == null &&
                it.trackerCategory == HealthTracker.CATEGORY_SYMPTOM &&
                HealthTracker.normalizeSymptomType(it.trackerType) == HealthTracker.TYPE_COUNTER
        }

        val latestCustomByTracker = dogCustomEntries
            .groupBy { it.trackerId }
            .mapValues { (_, entries) -> entries.maxBy { it.timestampEpochMs } }

        val todayCustomCountByTracker = dogCustomEntries
            .filter { it.timestampEpochMs in dayStart until dayEnd }
            .groupBy { it.trackerId }
            .mapValues { (_, entries) -> entries.size }

        val latestPackBathroom = recentBathroomLogs.maxByOrNull { it.timestampEpochMs }
        val latestPackBathroomDogName = latestPackBathroom?.let { log ->
            dogs.firstOrNull { it.id == log.dogId }?.name
        }

        return DogWidgetSummary(
            dog = dog,
            activeTrackers = active,
            hasActiveUrinationTracker = hasUrination,
            hasActiveCoughTracker = hasCough,
            isCoughPrimaryDog = isCoughPrimaryDog(dog.id),
            activeImageTrackers = imageTrackers,
            activeNumericalTrackers = numericalTrackers,
            activeCustomCounterTrackers = customCounterTrackers,
            latestBathroomLog = dogBathroomLogs.maxByOrNull { it.timestampEpochMs },
            latestPackBathroomLog = latestPackBathroom,
            latestPackBathroomDogName = latestPackBathroomDogName,
            latestCoughLog = dogCoughLogs.maxByOrNull { it.timestampEpochMs },
            latestGrowthPhoto = dogGrowthPhotos.maxByOrNull { it.timestampEpochMs },
            latestCustomEntryByTrackerId = latestCustomByTracker,
            todayCountByTrackerId = todayCustomCountByTracker,
            todayBathroomCount = dogBathroomLogs.count { it.timestampEpochMs in dayStart until dayEnd },
            todayCoughCount = dogCoughLogs.count { it.timestampEpochMs in dayStart until dayEnd }
        )
    }

    private fun builtInSortOrder(builtInKey: String?): Int = when (builtInKey) {
        HealthTracker.BUILTIN_URINATION -> 0
        HealthTracker.BUILTIN_COUGH -> 1
        HealthTracker.BUILTIN_FACIAL_GROWTH -> 2
        else -> 3
    }
}

data class DogWidgetSummary(
    val dog: DogProfile,
    val activeTrackers: List<HealthTracker>,
    val hasActiveUrinationTracker: Boolean,
    val hasActiveCoughTracker: Boolean,
    val isCoughPrimaryDog: Boolean,
    val activeImageTrackers: List<HealthTracker>,
    val activeNumericalTrackers: List<HealthTracker>,
    val activeCustomCounterTrackers: List<HealthTracker>,
    val latestBathroomLog: BathroomLog?,
    val latestPackBathroomLog: BathroomLog?,
    val latestPackBathroomDogName: String?,
    val latestCoughLog: CoughLog?,
    val latestGrowthPhoto: GrowthPhotoLog?,
    val latestCustomEntryByTrackerId: Map<Long, CustomTrackerEntry>,
    val todayCountByTrackerId: Map<Long, Int>,
    val todayBathroomCount: Int,
    val todayCoughCount: Int
) {
    fun latestPhotoTimestampFor(tracker: HealthTracker): Long? {
        return if (tracker.builtInKey == HealthTracker.BUILTIN_FACIAL_GROWTH) {
            latestGrowthPhoto?.timestampEpochMs
        } else {
            latestCustomEntryByTrackerId[tracker.id]?.timestampEpochMs
        }
    }

    fun latestEntryFor(tracker: HealthTracker): CustomTrackerEntry? {
        return latestCustomEntryByTrackerId[tracker.id]
    }
}

fun observePackPulseWidgetData(database: PackPulseDatabase): Flow<PackPulseWidgetData> {
    return combine(
        database.dogProfileDao().observeAll(),
        database.healthTrackerDao().observeAllActive(),
        database.bathroomLogDao().observeRecent(100),
        database.coughLogDao().observeRecent(100),
        database.growthPhotoLogDao().observeRecent(100),
        database.customTrackerEntryDao().observeRecent(100)
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        PackPulseWidgetData(
            dogs = values[0] as List<DogProfile>,
            symptomTrackers = values[1] as List<HealthTracker>,
            recentBathroomLogs = values[2] as List<BathroomLog>,
            recentCoughLogs = values[3] as List<CoughLog>,
            recentGrowthPhotos = values[4] as List<GrowthPhotoLog>,
            recentCustomEntries = values[5] as List<CustomTrackerEntry>
        )
    }
}

fun formatWidgetBathroomType(type: String): String = when (type) {
    BathroomLog.TYPE_NORMAL_URINATION -> "Normal Urine"
    BathroomLog.TYPE_FREQUENT_SMALL_VOLUME -> "Frequent/Small"
    BathroomLog.TYPE_ACCIDENT -> "Accident"
    BathroomLog.TYPE_BOWEL_MOVEMENT -> "Bowel"
    else -> type
}

fun formatWidgetFatigueLevel(level: String): String = when (level) {
    CoughLog.FATIGUE_NONE -> "None"
    CoughLog.FATIGUE_MILD -> "Mild"
    CoughLog.FATIGUE_MODERATE -> "Moderate"
    CoughLog.FATIGUE_SEVERE -> "Severe"
    else -> level
}

fun formatNumericalReading(valueText: String, unit: String): String {
    val cleanValue = valueText.trim()
    val cleanUnit = unit.trim()
    return if (cleanUnit.isNotEmpty()) "$cleanValue $cleanUnit" else cleanValue
}

fun sanitizeNumericalInput(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) return ""
    val sb = StringBuilder()
    var hasDecimal = false
    for ((index, ch) in trimmed.withIndex()) {
        when {
            ch.isDigit() -> sb.append(ch)
            ch == '.' && !hasDecimal -> {
                hasDecimal = true
                sb.append(ch)
            }
            ch == '-' && index == 0 -> sb.append(ch)
        }
    }
    return sb.toString()
}

fun isValidNumericalInput(input: String): Boolean {
    val trimmed = input.trim()
    return trimmed.isNotEmpty() && trimmed.toDoubleOrNull() != null
}

fun formatWidgetTimestamp(
    timestampEpochMs: Long,
    nowEpochMs: Long = System.currentTimeMillis()
): String {
    val timeText = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(timestampEpochMs))
    val targetDayStart = dayStartEpochMs(timestampEpochMs)
    val todayStart = dayStartEpochMs(nowEpochMs)
    if (targetDayStart == todayStart) {
        return timeText
    }
    val yesterdayStart = Calendar.getInstance().apply {
        timeInMillis = todayStart
        add(Calendar.DAY_OF_YEAR, -1)
    }.timeInMillis
    if (targetDayStart == yesterdayStart) {
        return "Yesterday $timeText"
    }
    val dateShort = SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestampEpochMs))
    return "$dateShort, $timeText"
}
