package com.tapocdev.packpulse.data.settings

import android.content.Context
import androidx.core.content.edit
import com.tapocdev.packpulse.data.local.entity.HealthTracker
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
enum class UnitSystem(val displayLabel: String) {
    METRIC("Metric"),
    IMPERIAL("Imperial")
}

@Serializable
data class GlobalSymptomTrackerDefinition(
    val name: String,
    val trackerType: String,
    val builtInKey: String? = null,
    val unit: String = "",
    val notes: String = ""
)

@Serializable
data class AppSettingsState(
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    val globalSymptomTrackers: List<GlobalSymptomTrackerDefinition> = defaultGlobalSymptomTrackers(),
    val removedGlobalTrackerNames: Set<String> = emptySet(),
    val measurementTypes: List<String> = defaultMeasurementTypes()
) {
    companion object {
        fun defaultGlobalSymptomTrackers(): List<GlobalSymptomTrackerDefinition> = listOf(
            GlobalSymptomTrackerDefinition(
                name = "Urination Tracker",
                trackerType = HealthTracker.TYPE_COUNTER,
                builtInKey = HealthTracker.BUILTIN_URINATION,
                notes = "Track Proin efficacy, frequency, and accidents."
            ),
            GlobalSymptomTrackerDefinition(
                name = "Cough Tracker",
                trackerType = HealthTracker.TYPE_COUNTER,
                builtInKey = HealthTracker.BUILTIN_COUGH,
                notes = "Log intermittent cough episodes and post-episode fatigue."
            ),
            GlobalSymptomTrackerDefinition(
                name = "Facial Growth Tracker",
                trackerType = HealthTracker.TYPE_IMAGE_MEDIA,
                builtInKey = HealthTracker.BUILTIN_FACIAL_GROWTH,
                notes = "Scheduled photo/video log to compare facial growth over time."
            )
        )

        fun defaultMeasurementTypes(): List<String> = listOf(
            "Back",
            "Chest",
            "Waist circumference",
            "Facial growth diameter",
            "Resting respiratory rate"
        )
    }
}

object MeasurementUnitConverter {
    private const val KG_TO_LB = 2.20462262185
    private const val CM_TO_IN = 0.3937007874

    fun weightUnitLabel(unitSystem: UnitSystem): String = when (unitSystem) {
        UnitSystem.METRIC -> "kg"
        UnitSystem.IMPERIAL -> "lb"
    }

    fun lengthUnitLabel(unitSystem: UnitSystem): String = when (unitSystem) {
        UnitSystem.METRIC -> "cm"
        UnitSystem.IMPERIAL -> "in"
    }

    fun weightKgToDisplay(weightKg: Double, unitSystem: UnitSystem): Double = when (unitSystem) {
        UnitSystem.METRIC -> weightKg
        UnitSystem.IMPERIAL -> weightKg * KG_TO_LB
    }

    fun displayWeightToKg(displayWeight: Double, unitSystem: UnitSystem): Double = when (unitSystem) {
        UnitSystem.METRIC -> displayWeight
        UnitSystem.IMPERIAL -> displayWeight / KG_TO_LB
    }

    fun heightCmToDisplay(heightCm: Double, unitSystem: UnitSystem): Double = when (unitSystem) {
        UnitSystem.METRIC -> heightCm
        UnitSystem.IMPERIAL -> heightCm * CM_TO_IN
    }

    fun displayHeightToCm(displayHeight: Double, unitSystem: UnitSystem): Double = when (unitSystem) {
        UnitSystem.METRIC -> displayHeight
        UnitSystem.IMPERIAL -> displayHeight / CM_TO_IN
    }

    fun formatWeight(weightKg: Double, unitSystem: UnitSystem): String {
        val value = weightKgToDisplay(weightKg, unitSystem)
        return "${formatNumber(value)} ${weightUnitLabel(unitSystem)}"
    }

    fun formatHeight(heightCm: Double, unitSystem: UnitSystem): String {
        val value = heightCmToDisplay(heightCm, unitSystem)
        return "${formatNumber(value)} ${lengthUnitLabel(unitSystem)}"
    }

    fun formatNumber(value: Double): String {
        val roundedTenths = (value * 10.0).roundToInt() / 10.0
        return if (roundedTenths == roundedTenths.toLong().toDouble()) {
            roundedTenths.toLong().toString()
        } else {
            String.format(Locale.US, "%.1f", roundedTenths)
        }
    }
}

class AppSettingsStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _settings = MutableStateFlow(loadFromPrefs())
    val settings: StateFlow<AppSettingsState> = _settings.asStateFlow()

    val current: AppSettingsState
        get() = _settings.value

    @Synchronized
    fun setUnitSystem(unitSystem: UnitSystem) {
        updateState { it.copy(unitSystem = unitSystem) }
    }

    @Synchronized
    fun addGlobalSymptomTracker(
        name: String,
        trackerType: String,
        unit: String = "",
        notes: String = "",
        builtInKey: String? = null
    ): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return false
        val normalizedKey = trimmed.lowercase()
        val normalizedType = HealthTracker.normalizeSymptomType(trackerType)
        val definition = GlobalSymptomTrackerDefinition(
            name = trimmed,
            trackerType = normalizedType,
            builtInKey = builtInKey,
            unit = if (normalizedType == HealthTracker.TYPE_NUMERICAL_INPUT) unit.trim() else "",
            notes = notes.trim()
        )
        updateState { state ->
            val filtered = state.globalSymptomTrackers.filterNot {
                it.name.trim().equals(trimmed, ignoreCase = true)
            }
            state.copy(
                globalSymptomTrackers = filtered + definition,
                removedGlobalTrackerNames = state.removedGlobalTrackerNames - normalizedKey
            )
        }
        return true
    }

    @Synchronized
    fun removeGlobalSymptomTracker(name: String): Boolean {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return false
        val normalizedKey = trimmed.lowercase()
        updateState { state ->
            state.copy(
                globalSymptomTrackers = state.globalSymptomTrackers.filterNot {
                    it.name.trim().equals(trimmed, ignoreCase = true)
                },
                removedGlobalTrackerNames = state.removedGlobalTrackerNames + normalizedKey
            )
        }
        return true
    }

    @Synchronized
    fun addMeasurementType(label: String): Boolean {
        val trimmed = label.trim()
        if (trimmed.isEmpty()) return false
        updateState { state ->
            if (state.measurementTypes.any { it.equals(trimmed, ignoreCase = true) }) {
                state
            } else {
                state.copy(measurementTypes = state.measurementTypes + trimmed)
            }
        }
        return true
    }

    @Synchronized
    fun removeMeasurementType(label: String): Boolean {
        val trimmed = label.trim()
        if (trimmed.isEmpty()) return false
        updateState { state ->
            state.copy(
                measurementTypes = state.measurementTypes.filterNot {
                    it.equals(trimmed, ignoreCase = true)
                }
            )
        }
        return true
    }

    private fun updateState(transform: (AppSettingsState) -> AppSettingsState) {
        val updated = transform(_settings.value)
        persistToPrefs(updated)
        _settings.value = updated
    }

    private fun loadFromPrefs(): AppSettingsState {
        val raw = prefs.getString(KEY_SETTINGS_JSON, null).orEmpty()
        if (raw.isBlank()) return AppSettingsState()
        return try {
            json.decodeFromString<AppSettingsState>(raw)
        } catch (_: Exception) {
            AppSettingsState()
        }
    }

    private fun persistToPrefs(state: AppSettingsState) {
        val encoded = json.encodeToString(state)
        prefs.edit {
            putString(KEY_SETTINGS_JSON, encoded)
        }
    }

    companion object {
        private const val PREFS_NAME = "packpulse_app_settings"
        private const val KEY_SETTINGS_JSON = "app_settings_state_v1"
    }
}
