package com.tapocdev.packpulse.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.tapocdev.packpulse.MainActivity
import com.tapocdev.packpulse.R
import com.tapocdev.packpulse.data.local.PackPulseDatabase
import com.tapocdev.packpulse.data.local.PackPulseSeedData
import com.tapocdev.packpulse.data.local.entity.BathroomLog
import com.tapocdev.packpulse.data.local.entity.CoughLog
import com.tapocdev.packpulse.data.local.entity.CustomTrackerEntry
import com.tapocdev.packpulse.data.local.entity.DogProfile
import com.tapocdev.packpulse.data.local.entity.HealthTracker
import com.tapocdev.packpulse.ui.CoughQuickLogActivity
import com.tapocdev.packpulse.ui.GrowthPhotoCaptureActivity
import com.tapocdev.packpulse.ui.WidgetCameraLogActivity
import com.tapocdev.packpulse.ui.WidgetNumericalLogActivity
import com.tapocdev.packpulse.ui.theme.PackPulseDarkColorScheme
import com.tapocdev.packpulse.ui.theme.PackPulseLightColorScheme
import kotlinx.coroutines.flow.first

private val PackPulseWidgetColors = ColorProviders(
    light = PackPulseLightColorScheme,
    dark = PackPulseDarkColorScheme
)

class PackPulseWidget : GlanceAppWidget() {

    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition

    override val sizeMode: SizeMode = SizeMode.Responsive(RESPONSIVE_BUCKETS)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appContext = context.applicationContext
        val database = PackPulseDatabase.getInstance(appContext)
        PackPulseSeedData.seedIfEmpty(database)
        val dataFlow = observePackPulseWidgetData(database)
        val initialData = dataFlow.first()

        provideContent {
            val prefs = currentState<Preferences>()
            val selectedDogId = prefs[KEY_SELECTED_DOG_ID]
            // Observing KEY_REVISION guarantees recomposition on explicit refresh pushes
            // even while a Glance session is still active.
            @Suppress("UNUSED_VARIABLE")
            val revision = prefs[KEY_REVISION] ?: 0L
            val lastFeedback = prefs[KEY_LAST_FEEDBACK]
            val lastFeedbackEpochMs = prefs[KEY_LAST_FEEDBACK_EPOCH_MS] ?: 0L

            val packData by dataFlow.collectAsState(initial = initialData)
            val nowMs = System.currentTimeMillis()
            val summary = packData.summaryFor(selectedDogId = selectedDogId, nowEpochMs = nowMs)
            val showFeedback = (!lastFeedback.isNullOrBlank()) &&
                ((nowMs - lastFeedbackEpochMs) in 0L..FEEDBACK_TTL_MS)

            GlanceTheme(colors = PackPulseWidgetColors) {
                PackPulseWidgetContent(
                    packData = packData,
                    summary = summary,
                    feedbackText = if (showFeedback) lastFeedback else null,
                    nowMs = nowMs
                )
            }
        }
    }

    override fun onCompositionError(
        context: Context,
        glanceId: GlanceId,
        appWidgetId: Int,
        throwable: Throwable
    ) {
        val fallback = RemoteViews(context.packageName, android.R.layout.simple_list_item_1).apply {
            setTextViewText(android.R.id.text1, "PackPulse widget unavailable — tap app to log")
        }
        AppWidgetManager.getInstance(context).updateAppWidget(appWidgetId, fallback)
    }

    companion object {
        val KEY_SELECTED_DOG_ID = longPreferencesKey("selected_dog_id")
        val KEY_REVISION = longPreferencesKey("widget_revision")
        val KEY_LAST_FEEDBACK = stringPreferencesKey("last_feedback")
        val KEY_LAST_FEEDBACK_EPOCH_MS = longPreferencesKey("last_feedback_epoch_ms")

        private const val FEEDBACK_TTL_MS = 15_000L

        private val COMPACT_SIZE = DpSize(180.dp, 110.dp)
        private val MEDIUM_SIZE = DpSize(270.dp, 150.dp)
        private val LARGE_SIZE = DpSize(320.dp, 220.dp)

        private val RESPONSIVE_BUCKETS = setOf(
            COMPACT_SIZE,
            MEDIUM_SIZE,
            LARGE_SIZE
        )
    }
}

@Composable
private fun PackPulseWidgetContent(
    packData: PackPulseWidgetData,
    summary: DogWidgetSummary?,
    feedbackText: String?,
    nowMs: Long
) {
    val context = LocalContext.current
    val size = LocalSize.current
    val isCompact = size.width < 250.dp || size.height < 140.dp
    val isLarge = size.height >= 200.dp

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.widgetBackground)
            .cornerRadius(20.dp)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        // Header row: Brand + quick open app
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier
                    .clickable(
                        actionStartActivity(
                            MainActivity.createIntent(context, summary?.dog?.id)
                        )
                    )
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = GlanceModifier
                        .size(20.dp)
                        .background(GlanceTheme.colors.primary)
                        .cornerRadius(10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_paw),
                        contentDescription = "PackPulse",
                        colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimary),
                        modifier = GlanceModifier.size(13.dp)
                    )
                }
                Spacer(modifier = GlanceModifier.width(6.dp))
                Text(
                    text = "PackPulse",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }

            Spacer(modifier = GlanceModifier.defaultWeight())

            if (!feedbackText.isNullOrBlank()) {
                Box(
                    modifier = GlanceModifier
                        .background(GlanceTheme.colors.primaryContainer)
                        .cornerRadius(8.dp)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = feedbackText,
                        style = TextStyle(
                            color = GlanceTheme.colors.onPrimaryContainer,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                }
            } else if (summary != null) {
                val badgeText = when {
                    summary.hasActiveUrinationTracker -> "${summary.todayBathroomCount} today"
                    summary.hasActiveCoughTracker -> "${summary.todayCoughCount} today"
                    summary.activeNumericalTrackers.isNotEmpty() -> {
                        val firstNum = summary.activeNumericalTrackers.first()
                        val latest = summary.latestEntryFor(firstNum)
                        if (latest != null) {
                            formatNumericalReading(latest.valueText, firstNum.unit)
                        } else {
                            "Numeric"
                        }
                    }
                    summary.activeImageTrackers.isNotEmpty() -> "Photo log"
                    else -> "Ready"
                }
                Text(
                    text = badgeText,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1
                )
            }
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        if (summary == null) {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .clickable(actionStartActivity(MainActivity.createIntent(context, null))),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Tap to set up your pack in PackPulse",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 12.sp
                    )
                )
            }
            return@Column
        }

        // Dog selector row
        DogSelectorRow(
            dogs = packData.dogs,
            selectedDogId = summary.dog.id,
            packData = packData
        )

        Spacer(modifier = GlanceModifier.height(6.dp))

        // Live status summary line
        StatusSummaryStrip(
            summary = summary,
            nowMs = nowMs
        )

        Spacer(modifier = GlanceModifier.height(6.dp))

        // Active tracker quick actions
        val showUrinationGrid = summary.hasActiveUrinationTracker ||
            (!summary.hasActiveCoughTracker &&
                summary.activeImageTrackers.isEmpty() &&
                summary.activeNumericalTrackers.isEmpty() &&
                summary.activeCustomCounterTrackers.isEmpty())

        var renderedAnySection = false

        if (showUrinationGrid) {
            BathroomQuickButtons(
                dogId = summary.dog.id,
                isCompact = isCompact
            )
            renderedAnySection = true
        }

        if (summary.hasActiveCoughTracker) {
            if (renderedAnySection) Spacer(modifier = GlanceModifier.height(6.dp))
            CoughQuickActions(
                dog = summary.dog,
                showFatiguePresets = !isCompact && !renderedAnySection
            )
            renderedAnySection = true
        }

        val visibleNumericalTrackers = if (isLarge) {
            summary.activeNumericalTrackers.take(2)
        } else if (!renderedAnySection) {
            summary.activeNumericalTrackers.take(2)
        } else if (!isCompact) {
            summary.activeNumericalTrackers.take(1)
        } else {
            emptyList()
        }
        visibleNumericalTrackers.forEach { tracker ->
            if (renderedAnySection) Spacer(modifier = GlanceModifier.height(6.dp))
            NumericalTrackerInputBoxAction(
                dogId = summary.dog.id,
                tracker = tracker,
                latestEntry = summary.latestEntryFor(tracker)
            )
            renderedAnySection = true
        }

        val visibleImageTrackers = if (isLarge) {
            summary.activeImageTrackers.take(2)
        } else {
            summary.activeImageTrackers.take(1)
        }
        visibleImageTrackers.forEach { tracker ->
            if (renderedAnySection) Spacer(modifier = GlanceModifier.height(6.dp))
            ImageTrackerQuickAction(
                dogId = summary.dog.id,
                tracker = tracker,
                lastPhotoMs = summary.latestPhotoTimestampFor(tracker)
            )
            renderedAnySection = true
        }

        val visibleCustomCounters = if (isLarge) {
            summary.activeCustomCounterTrackers.take(2)
        } else if (!renderedAnySection) {
            summary.activeCustomCounterTrackers.take(2)
        } else if (!isCompact && !showUrinationGrid) {
            summary.activeCustomCounterTrackers.take(1)
        } else {
            emptyList()
        }
        visibleCustomCounters.forEach { tracker ->
            if (renderedAnySection) Spacer(modifier = GlanceModifier.height(6.dp))
            CustomCounterQuickAction(
                dogId = summary.dog.id,
                tracker = tracker,
                todayCount = summary.todayCountByTrackerId[tracker.id] ?: 0
            )
            renderedAnySection = true
        }
    }
}

@Composable
private fun DogSelectorRow(
    dogs: List<DogProfile>,
    selectedDogId: Long,
    packData: PackPulseWidgetData
) {
    val context = LocalContext.current
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        dogs.take(4).forEachIndexed { index, dog ->
            if (index > 0) {
                Spacer(modifier = GlanceModifier.width(4.dp))
            }
            val isSelected = dog.id == selectedDogId
            val isCoughDog = packData.isCoughPrimaryDog(dog.id)
            val clickAction = if (isCoughDog) {
                // Directly opens the fast Cough & Fatigue logger pre-filtered to the coughing dog
                // (BAL-safe PendingIntent.getActivity); CoughQuickLogActivity also switches widget context.
                actionStartActivity(
                    CoughQuickLogActivity.createIntent(
                        context = context,
                        dogId = dog.id
                    )
                )
            } else {
                actionRunCallback<SelectDogAction>(
                    actionParametersOf(SelectDogAction.KEY_DOG_ID to dog.id)
                )
            }

            Box(
                modifier = GlanceModifier
                    .defaultWeight()
                    .background(
                        if (isSelected) {
                            GlanceTheme.colors.primary
                        } else {
                            GlanceTheme.colors.secondaryContainer
                        }
                    )
                    .cornerRadius(12.dp)
                    .clickable(clickAction)
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = dog.name,
                    style = TextStyle(
                        color = if (isSelected) {
                            GlanceTheme.colors.onPrimary
                        } else {
                            GlanceTheme.colors.onSecondaryContainer
                        },
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun StatusSummaryStrip(
    summary: DogWidgetSummary,
    nowMs: Long
) {
    val primaryStatus = when {
        summary.hasActiveUrinationTracker -> {
            val last = summary.latestBathroomLog
            if (last != null) {
                "Last bathroom: ${formatWidgetTimestamp(last.timestampEpochMs, nowMs)} • ${formatWidgetBathroomType(last.bathroomType)}"
            } else {
                "Last bathroom: No logs yet"
            }
        }

        summary.hasActiveCoughTracker -> {
            val lastCough = summary.latestCoughLog
            val coughPart = if (lastCough != null) {
                "Last cough: ${formatWidgetTimestamp(lastCough.timestampEpochMs, nowMs)} • ${formatWidgetFatigueLevel(lastCough.fatigueLevel)}"
            } else {
                "Last cough: None logged"
            }
            val lastBathroom = summary.latestBathroomLog
            if (lastBathroom != null) {
                "$coughPart | Bath: ${formatWidgetTimestamp(lastBathroom.timestampEpochMs, nowMs)}"
            } else {
                coughPart
            }
        }

        summary.activeImageTrackers.isNotEmpty() -> {
            val firstTracker = summary.activeImageTrackers.first()
            val lastPhotoMs = summary.latestPhotoTimestampFor(firstTracker)
            val photoPart = if (lastPhotoMs != null) {
                "Last photo: ${formatWidgetTimestamp(lastPhotoMs, nowMs)}"
            } else {
                "${firstTracker.name}: No photo yet"
            }
            val packBath = summary.latestBathroomLog ?: summary.latestPackBathroomLog
            if (packBath != null) {
                val ownerPrefix = if (summary.latestBathroomLog != null) {
                    "Bath"
                } else {
                    "${summary.latestPackBathroomDogName ?: "Pack"} bath"
                }
                "$photoPart • $ownerPrefix: ${formatWidgetTimestamp(packBath.timestampEpochMs, nowMs)}"
            } else {
                photoPart
            }
        }

        summary.activeNumericalTrackers.isNotEmpty() -> {
            val firstNum = summary.activeNumericalTrackers.first()
            val latest = summary.latestEntryFor(firstNum)
            if (latest != null) {
                val reading = formatNumericalReading(latest.valueText, firstNum.unit)
                "Last ${firstNum.name}: $reading • ${formatWidgetTimestamp(latest.timestampEpochMs, nowMs)}"
            } else {
                "${firstNum.name}: No readings yet"
            }
        }

        else -> {
            val last = summary.latestBathroomLog
            if (last != null) {
                "Last bathroom: ${formatWidgetTimestamp(last.timestampEpochMs, nowMs)} • ${formatWidgetBathroomType(last.bathroomType)}"
            } else {
                "Last bathroom: No logs yet"
            }
        }
    }

    Text(
        text = primaryStatus,
        style = TextStyle(
            color = GlanceTheme.colors.onSurfaceVariant,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        ),
        maxLines = 1
    )
}

@Composable
private fun BathroomQuickButtons(
    dogId: Long,
    isCompact: Boolean
) {
    Column(modifier = GlanceModifier.fillMaxWidth()) {
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            WidgetPillAction(
                label = "Normal Urine",
                modifier = GlanceModifier.defaultWeight(),
                highlighted = true,
                onClick = actionRunCallback<LogBathroomAction>(
                    actionParametersOf(
                        LogBathroomAction.KEY_DOG_ID to dogId,
                        LogBathroomAction.KEY_BATHROOM_TYPE to BathroomLog.TYPE_NORMAL_URINATION
                    )
                )
            )
            Spacer(modifier = GlanceModifier.width(4.dp))
            WidgetPillAction(
                label = "Frequent/Small",
                modifier = GlanceModifier.defaultWeight(),
                highlighted = false,
                onClick = actionRunCallback<LogBathroomAction>(
                    actionParametersOf(
                        LogBathroomAction.KEY_DOG_ID to dogId,
                        LogBathroomAction.KEY_BATHROOM_TYPE to BathroomLog.TYPE_FREQUENT_SMALL_VOLUME
                    )
                )
            )
        }
        Spacer(modifier = GlanceModifier.height(if (isCompact) 4.dp else 6.dp))
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            WidgetPillAction(
                label = "Accident",
                modifier = GlanceModifier.defaultWeight(),
                highlighted = false,
                useTertiary = true,
                onClick = actionRunCallback<LogBathroomAction>(
                    actionParametersOf(
                        LogBathroomAction.KEY_DOG_ID to dogId,
                        LogBathroomAction.KEY_BATHROOM_TYPE to BathroomLog.TYPE_ACCIDENT
                    )
                )
            )
            Spacer(modifier = GlanceModifier.width(4.dp))
            WidgetPillAction(
                label = "Bowel",
                modifier = GlanceModifier.defaultWeight(),
                highlighted = false,
                onClick = actionRunCallback<LogBathroomAction>(
                    actionParametersOf(
                        LogBathroomAction.KEY_DOG_ID to dogId,
                        LogBathroomAction.KEY_BATHROOM_TYPE to BathroomLog.TYPE_BOWEL_MOVEMENT
                    )
                )
            )
        }
    }
}

@Composable
private fun CoughQuickActions(
    dog: DogProfile,
    showFatiguePresets: Boolean
) {
    val context = LocalContext.current
    Column(modifier = GlanceModifier.fillMaxWidth()) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .background(GlanceTheme.colors.primary)
                .cornerRadius(12.dp)
                .clickable(
                    actionStartActivity(
                        CoughQuickLogActivity.createIntent(
                            context = context,
                            dogId = dog.id
                        )
                    )
                )
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_cough),
                contentDescription = "Log Cough",
                colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimary),
                modifier = GlanceModifier.size(16.dp)
            )
            Spacer(modifier = GlanceModifier.width(6.dp))
            Text(
                text = "Log Cough & Fatigue • ${dog.name}",
                style = TextStyle(
                    color = GlanceTheme.colors.onPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
        }

        if (showFatiguePresets) {
            Spacer(modifier = GlanceModifier.height(5.dp))
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                val presets = listOf(
                    CoughLog.FATIGUE_MILD to "Mild",
                    CoughLog.FATIGUE_MODERATE to "Moderate",
                    CoughLog.FATIGUE_SEVERE to "Severe"
                )
                presets.forEachIndexed { index, (level, label) ->
                    if (index > 0) Spacer(modifier = GlanceModifier.width(4.dp))
                    WidgetPillAction(
                        label = label,
                        modifier = GlanceModifier.defaultWeight(),
                        highlighted = false,
                        useTertiary = level == CoughLog.FATIGUE_SEVERE,
                        onClick = actionStartActivity(
                            CoughQuickLogActivity.createIntent(
                                context = context,
                                dogId = dog.id,
                                initialFatigueLevel = level
                            )
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun NumericalTrackerInputBoxAction(
    dogId: Long,
    tracker: HealthTracker,
    latestEntry: CustomTrackerEntry?
) {
    val context = LocalContext.current
    val openInputAction = actionStartActivity(
        WidgetNumericalLogActivity.createIntent(
            context = context,
            dogId = dogId,
            trackerId = tracker.id
        )
    )
    val unitSuffix = if (tracker.unit.isNotBlank()) " (${tracker.unit})" else ""
    val hintOrLast = if (latestEntry != null) {
        "Last: ${formatNumericalReading(latestEntry.valueText, tracker.unit)}"
    } else {
        "Enter value$unitSuffix..."
    }

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(GlanceTheme.colors.surfaceVariant)
            .cornerRadius(12.dp)
            .clickable(openInputAction)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = "${tracker.name}$unitSuffix",
                style = TextStyle(
                    color = GlanceTheme.colors.onSurface,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
            Spacer(modifier = GlanceModifier.height(2.dp))
            Box(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .background(GlanceTheme.colors.surface)
                    .cornerRadius(8.dp)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = hintOrLast,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 11.sp
                    ),
                    maxLines = 1
                )
            }
        }
        Spacer(modifier = GlanceModifier.width(6.dp))
        Row(
            modifier = GlanceModifier
                .background(GlanceTheme.colors.primary)
                .cornerRadius(10.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_dialpad),
                contentDescription = "Enter number",
                colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimary),
                modifier = GlanceModifier.size(14.dp)
            )
            Spacer(modifier = GlanceModifier.width(4.dp))
            Text(
                text = "Input",
                style = TextStyle(
                    color = GlanceTheme.colors.onPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ImageTrackerQuickAction(
    dogId: Long,
    tracker: HealthTracker,
    lastPhotoMs: Long?
) {
    val context = LocalContext.current
    val launchIntent = if (tracker.builtInKey == HealthTracker.BUILTIN_FACIAL_GROWTH) {
        GrowthPhotoCaptureActivity.createIntent(
            context = context,
            dogId = dogId
        )
    } else {
        WidgetCameraLogActivity.createIntent(
            context = context,
            dogId = dogId,
            trackerId = tracker.id
        )
    }
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(GlanceTheme.colors.primary)
            .cornerRadius(12.dp)
            .clickable(actionStartActivity(launchIntent))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            provider = ImageProvider(R.drawable.ic_widget_camera),
            contentDescription = "Camera Log",
            colorFilter = ColorFilter.tint(GlanceTheme.colors.onPrimary),
            modifier = GlanceModifier.size(16.dp)
        )
        Spacer(modifier = GlanceModifier.width(6.dp))
        val subtitle = if (lastPhotoMs != null) {
            "Camera • ${tracker.name}"
        } else {
            "Take Photo • ${tracker.name}"
        }
        Text(
            text = subtitle,
            style = TextStyle(
                color = GlanceTheme.colors.onPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun CustomCounterQuickAction(
    dogId: Long,
    tracker: HealthTracker,
    todayCount: Int
) {
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(GlanceTheme.colors.secondaryContainer)
            .cornerRadius(12.dp)
            .clickable(
                actionRunCallback<LogCustomCounterAction>(
                    actionParametersOf(
                        LogCustomCounterAction.KEY_DOG_ID to dogId,
                        LogCustomCounterAction.KEY_TRACKER_ID to tracker.id,
                        LogCustomCounterAction.KEY_TRACKER_NAME to tracker.name,
                        LogCustomCounterAction.KEY_TRACKER_UNIT to tracker.unit
                    )
                )
            )
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "${tracker.name} ($todayCount today)",
            style = TextStyle(
                color = GlanceTheme.colors.onSecondaryContainer,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            ),
            maxLines = 1,
            modifier = GlanceModifier.defaultWeight()
        )
        Spacer(modifier = GlanceModifier.width(6.dp))
        Box(
            modifier = GlanceModifier
                .background(GlanceTheme.colors.primary)
                .cornerRadius(8.dp)
                .padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Text(
                text = "+1 Log",
                style = TextStyle(
                    color = GlanceTheme.colors.onPrimary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun WidgetPillAction(
    label: String,
    modifier: GlanceModifier,
    highlighted: Boolean,
    useTertiary: Boolean = false,
    onClick: androidx.glance.action.Action
) {
    val bgColor = when {
        highlighted -> GlanceTheme.colors.primaryContainer
        useTertiary -> GlanceTheme.colors.tertiaryContainer
        else -> GlanceTheme.colors.secondaryContainer
    }
    val textColor = when {
        highlighted -> GlanceTheme.colors.onPrimaryContainer
        useTertiary -> GlanceTheme.colors.onTertiaryContainer
        else -> GlanceTheme.colors.onSecondaryContainer
    }
    Box(
        modifier = modifier
            .background(bgColor)
            .cornerRadius(12.dp)
            .clickable(onClick)
            .padding(horizontal = 6.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = textColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
    }
}
