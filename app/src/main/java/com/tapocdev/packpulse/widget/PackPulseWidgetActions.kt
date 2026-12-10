package com.tapocdev.packpulse.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.state.updateAppWidgetState
import com.tapocdev.packpulse.data.local.PackPulseDatabase
import com.tapocdev.packpulse.data.local.entity.BathroomLog
import com.tapocdev.packpulse.data.local.entity.CustomTrackerEntry
import com.tapocdev.packpulse.data.repository.PackPulseRepository

object PackPulseWidgetUpdater {
    suspend fun refreshAll(context: Context) {
        val appContext = context.applicationContext
        runCatching {
            val widget = PackPulseWidget()
            val manager = GlanceAppWidgetManager(appContext)
            val glanceIds = manager.getGlanceIds(PackPulseWidget::class.java)
            for (glanceId in glanceIds) {
                updateAppWidgetState(appContext, glanceId) { prefs ->
                    val nextRevision = (prefs[PackPulseWidget.KEY_REVISION] ?: 0L) + 1L
                    prefs[PackPulseWidget.KEY_REVISION] = nextRevision
                }
                widget.update(appContext, glanceId)
            }
        }
    }

    suspend fun selectDogAndRefresh(
        context: Context,
        dogId: Long,
        feedback: String? = null,
        nowEpochMs: Long = System.currentTimeMillis()
    ) {
        val appContext = context.applicationContext
        runCatching {
            val widget = PackPulseWidget()
            val manager = GlanceAppWidgetManager(appContext)
            val glanceIds = manager.getGlanceIds(PackPulseWidget::class.java)
            for (glanceId in glanceIds) {
                updateAppWidgetState(appContext, glanceId) { prefs ->
                    prefs[PackPulseWidget.KEY_SELECTED_DOG_ID] = dogId
                    if (feedback != null) {
                        prefs[PackPulseWidget.KEY_LAST_FEEDBACK] = feedback
                        prefs[PackPulseWidget.KEY_LAST_FEEDBACK_EPOCH_MS] = nowEpochMs
                    } else {
                        prefs.remove(PackPulseWidget.KEY_LAST_FEEDBACK)
                        prefs.remove(PackPulseWidget.KEY_LAST_FEEDBACK_EPOCH_MS)
                    }
                    prefs[PackPulseWidget.KEY_REVISION] = (prefs[PackPulseWidget.KEY_REVISION] ?: 0L) + 1L
                }
                widget.update(appContext, glanceId)
            }
        }
    }
}

class SelectDogAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val dogId = parameters[KEY_DOG_ID] ?: return
        val appContext = context.applicationContext
        updateAppWidgetState(appContext, glanceId) { prefs ->
            prefs[PackPulseWidget.KEY_SELECTED_DOG_ID] = dogId
            prefs.remove(PackPulseWidget.KEY_LAST_FEEDBACK)
            prefs.remove(PackPulseWidget.KEY_LAST_FEEDBACK_EPOCH_MS)
            prefs[PackPulseWidget.KEY_REVISION] = (prefs[PackPulseWidget.KEY_REVISION] ?: 0L) + 1L
        }
        PackPulseWidget().update(appContext, glanceId)
    }

    companion object {
        val KEY_DOG_ID = ActionParameters.Key<Long>("dog_id")
    }
}

class LogBathroomAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val dogId = parameters[KEY_DOG_ID] ?: return
        val bathroomType = parameters[KEY_BATHROOM_TYPE] ?: BathroomLog.TYPE_NORMAL_URINATION
        val appContext = context.applicationContext
        val now = System.currentTimeMillis()
        val repository = PackPulseRepository(PackPulseDatabase.getInstance(appContext))
        repository.addBathroomLog(
            BathroomLog(
                dogId = dogId,
                timestampEpochMs = now,
                bathroomType = bathroomType,
                notes = "Logged from widget"
            )
        )
        val feedback = "Logged ${formatWidgetBathroomType(bathroomType)} • ${formatWidgetTimestamp(now, now)}"
        PackPulseWidgetUpdater.selectDogAndRefresh(
            context = appContext,
            dogId = dogId,
            feedback = feedback,
            nowEpochMs = now
        )
    }

    companion object {
        val KEY_DOG_ID = ActionParameters.Key<Long>("dog_id")
        val KEY_BATHROOM_TYPE = ActionParameters.Key<String>("bathroom_type")
    }
}

class LogCustomCounterAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val dogId = parameters[KEY_DOG_ID] ?: return
        val trackerId = parameters[KEY_TRACKER_ID] ?: return
        val trackerName = parameters[KEY_TRACKER_NAME] ?: "Tracker"
        val trackerUnit = parameters[KEY_TRACKER_UNIT] ?: ""
        val appContext = context.applicationContext
        val now = System.currentTimeMillis()
        val repository = PackPulseRepository(PackPulseDatabase.getInstance(appContext))
        repository.addCustomTrackerEntry(
            CustomTrackerEntry(
                trackerId = trackerId,
                dogId = dogId,
                timestampEpochMs = now,
                valueText = "1",
                unit = trackerUnit,
                notes = "Logged from widget"
            )
        )
        val feedback = "Logged $trackerName (+1) • ${formatWidgetTimestamp(now, now)}"
        PackPulseWidgetUpdater.selectDogAndRefresh(
            context = appContext,
            dogId = dogId,
            feedback = feedback,
            nowEpochMs = now
        )
    }

    companion object {
        val KEY_DOG_ID = ActionParameters.Key<Long>("dog_id")
        val KEY_TRACKER_ID = ActionParameters.Key<Long>("tracker_id")
        val KEY_TRACKER_NAME = ActionParameters.Key<String>("tracker_name")
        val KEY_TRACKER_UNIT = ActionParameters.Key<String>("tracker_unit")
    }
}
