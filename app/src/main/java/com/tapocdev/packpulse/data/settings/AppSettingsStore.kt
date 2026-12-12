package com.tapocdev.packpulse.data.settings

import android.content.Context
import androidx.core.content.edit
import com.tapocdev.packpulse.data.local.entity.HealthTracker
import com.tapocdev.packpulse.data.local.entity.MedicationIntervalUnit
import com.tapocdev.packpulse.data.local.entity.MedicationSchedule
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
data class QuickChooseMedicationPreset(
    val medicationName: String,
    val dosage: String,
    val timesPerDay: Int = 1,
    val intervalValue: Int = 1,
    val intervalUnit: String = MedicationSchedule.INTERVAL_DAY,
    val scheduleNotes: String = ""
) {
    fun chipLabel(): String {
        val scheduleText = MedicationSchedule.formatScheduleSummary(
            doseCount = timesPerDay.coerceAtLeast(1),
            intervalValue = intervalValue.coerceAtLeast(1),
            intervalUnit = MedicationIntervalUnit.fromKey(intervalUnit)
        )
        val cleanName = medicationName.trim()
        val shortName = cleanName.substringBefore("(").trim().ifBlank { cleanName }
        val cleanDosage = dosage.trim()
        val dosageHint = cleanDosage.takeIf {
            it.isNotEmpty() && it.length <= 12 && !shortName.contains(it, ignoreCase = true)
        }
        return if (dosageHint != null) {
            "$shortName $dosageHint ($scheduleText)"
        } else {
            "$shortName ($scheduleText)"
        }
    }
}

@Serializable
data class AppSettingsState(
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    val globalSymptomTrackers: List<GlobalSymptomTrackerDefinition> = defaultGlobalSymptomTrackers(),
    val removedGlobalTrackerNames: Set<String> = emptySet(),
    val measurementTypes: List<String> = defaultMeasurementTypes(),
    val medicationQuickPresets: List<QuickChooseMedicationPreset> = defaultMedicationQuickPresets(),
    val firstLaunchDisclaimerAccepted: Boolean = false,
    val firstLaunchDisclaimerAcceptedAtEpochMs: Long? = null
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

        fun defaultMedicationQuickPresets(): List<QuickChooseMedicationPreset> = listOf(
            QuickChooseMedicationPreset(
                medicationName = "Proin (Phenylpropanolamine)",
                dosage = "25 mg chewable",
                timesPerDay = 2,
                intervalValue = 1,
                intervalUnit = MedicationSchedule.INTERVAL_DAY,
                scheduleNotes = "Give with morning and evening meals."
            ),
            QuickChooseMedicationPreset(
                medicationName = "Simparica Trio",
                dosage = "1 chewable",
                timesPerDay = 1,
                intervalValue = 1,
                intervalUnit = MedicationSchedule.INTERVAL_MONTH,
                scheduleNotes = "Give once monthly with or without food."
            )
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

    fun lengthCmToDisplay(lengthCm: Double, unitSystem: UnitSystem): Double =
        heightCmToDisplay(lengthCm, unitSystem)

    fun displayLengthToCm(displayLength: Double, unitSystem: UnitSystem): Double =
        displayHeightToCm(displayLength, unitSystem)

    fun formatWeight(weightKg: Double, unitSystem: UnitSystem): String {
        val value = weightKgToDisplay(weightKg, unitSystem)
        return "${formatNumber(value)} ${weightUnitLabel(unitSystem)}"
    }

    fun formatHeight(heightCm: Double, unitSystem: UnitSystem): String {
        val value = heightCmToDisplay(heightCm, unitSystem)
        return "${formatNumber(value)} ${lengthUnitLabel(unitSystem)}"
    }

    fun formatFineLength(lengthCm: Double, unitSystem: UnitSystem): String {
        val value = lengthCmToDisplay(lengthCm, unitSystem)
        return "${formatFineNumber(value)} ${lengthUnitLabel(unitSystem)}"
    }

    fun formatEditableFineLength(lengthCm: Double?, unitSystem: UnitSystem): String {
        if (lengthCm == null) return ""
        return formatFineNumber(lengthCmToDisplay(lengthCm, unitSystem))
    }

    fun formatNumber(value: Double): String {
        val roundedTenths = (value * 10.0).roundToInt() / 10.0
        return if (roundedTenths == roundedTenths.toLong().toDouble()) {
            roundedTenths.toLong().toString()
        } else {
            String.format(Locale.US, "%.1f", roundedTenths)
        }
    }

    fun formatFineNumber(value: Double): String {
        val roundedHundredths = (value * 100.0).roundToInt() / 100.0
        return if (roundedHundredths == roundedHundredths.toLong().toDouble()) {
            roundedHundredths.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", roundedHundredths).trimEnd('0').trimEnd('.')
        }
    }

    fun parseLengthCmFromText(
        raw: String,
        fallbackUnitSystem: UnitSystem = UnitSystem.METRIC
    ): Double? {
        val trimmed = raw.trim().lowercase(Locale.US)
        if (trimmed.isEmpty()) return null
        val match = Regex("""^(\d+(?:\.\d+)?)\s*(in|inch|inches|"|cm|centimeter|centimeters|mm)?$""")
            .matchEntire(trimmed)
            ?: return null
        val value = match.groupValues[1].toDoubleOrNull() ?: return null
        return when (match.groupValues[2]) {
            "in", "inch", "inches", "\"" -> displayLengthToCm(value, UnitSystem.IMPERIAL)
            "cm", "centimeter", "centimeters" -> value
            "mm" -> value / 10.0
            else -> displayLengthToCm(value, fallbackUnitSystem)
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
    fun acceptFirstLaunchDisclaimer(acceptedAtEpochMs: Long = System.currentTimeMillis()) {
        updateState { state ->
            state.copy(
                firstLaunchDisclaimerAccepted = true,
                firstLaunchDisclaimerAcceptedAtEpochMs = state.firstLaunchDisclaimerAcceptedAtEpochMs ?: acceptedAtEpochMs
            )
        }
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

    @Synchronized
    fun addMedicationQuickPreset(preset: QuickChooseMedicationPreset): Boolean {
        val trimmedName = preset.medicationName.trim()
        if (trimmedName.isEmpty()) return false
        val normalized = preset.copy(
            medicationName = trimmedName,
            dosage = preset.dosage.trim(),
            timesPerDay = preset.timesPerDay.coerceAtLeast(1),
            intervalValue = preset.intervalValue.coerceAtLeast(1),
            intervalUnit = MedicationIntervalUnit.fromKey(preset.intervalUnit).storageKey,
            scheduleNotes = preset.scheduleNotes.trim()
        )
        updateState { state ->
            val existingIndex = state.medicationQuickPresets.indexOfFirst {
                it.medicationName.trim().equals(trimmedName, ignoreCase = true)
            }
            val updatedList = if (existingIndex >= 0) {
                state.medicationQuickPresets.toMutableList().apply {
                    this[existingIndex] = normalized
                }
            } else {
                state.medicationQuickPresets + normalized
            }
            state.copy(medicationQuickPresets = updatedList)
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
