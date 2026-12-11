package com.tapocdev.packpulse.reminders

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

class GrowthReminderSettingsStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _configs = MutableStateFlow(loadAllFromPrefs())
    val configs: StateFlow<Map<Long, GrowthReminderConfig>> = _configs.asStateFlow()

    fun getConfig(dogId: Long): GrowthReminderConfig {
        return _configs.value[dogId] ?: GrowthReminderConfig.defaultForDog(dogId)
    }

    fun getAllConfigs(): List<GrowthReminderConfig> = _configs.value.values.toList()

    fun getEnabledConfigs(): List<GrowthReminderConfig> = _configs.value.values.filter { it.enabled }

    fun observeConfig(dogId: Long): Flow<GrowthReminderConfig> = configs
        .map { map -> map[dogId] ?: GrowthReminderConfig.defaultForDog(dogId) }
        .distinctUntilChanged()

    @Synchronized
    fun saveConfig(config: GrowthReminderConfig): GrowthReminderConfig {
        val normalized = config.normalized()
        val updated = _configs.value.toMutableMap().apply {
            put(normalized.dogId, normalized)
        }
        persistMap(updated)
        _configs.value = updated
        return normalized
    }

    @Synchronized
    fun updateConfig(
        dogId: Long,
        transform: (GrowthReminderConfig) -> GrowthReminderConfig
    ): GrowthReminderConfig {
        val current = getConfig(dogId)
        return saveConfig(transform(current))
    }

    @Synchronized
    fun clearDog(dogId: Long) {
        val updated = _configs.value.toMutableMap().apply {
            remove(dogId)
        }
        persistMap(updated)
        _configs.value = updated
    }

    private fun loadAllFromPrefs(): Map<Long, GrowthReminderConfig> {
        val raw = prefs.getString(KEY_CONFIGS_JSON, null).orEmpty()
        if (raw.isBlank()) return emptyMap()
        return try {
            json.decodeFromString<List<GrowthReminderConfig>>(raw)
                .map { it.normalized() }
                .associateBy { it.dogId }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun persistMap(map: Map<Long, GrowthReminderConfig>) {
        val serialized = json.encodeToString(map.values.sortedBy { it.dogId })
        prefs.edit {
            putString(KEY_CONFIGS_JSON, serialized)
        }
    }

    companion object {
        private const val PREFS_NAME = "packpulse_growth_reminders"
        private const val KEY_CONFIGS_JSON = "growth_reminder_configs_v1"
    }
}
