package com.tapocdev.packpulse.data.ai

import android.content.Context
import androidx.core.content.edit
import com.tapocdev.packpulse.BuildConfig

class AiApiConfigStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getApiKey(): String {
        val stored = prefs.getString(KEY_API_KEY, "").orEmpty().trim()
        return stored.ifBlank { BuildConfig.GEMINI_API_KEY.trim() }
    }

    fun saveApiKey(apiKey: String) {
        prefs.edit { putString(KEY_API_KEY, apiKey.trim()) }
    }

    fun getModelName(): String {
        return prefs.getString(KEY_MODEL_NAME, DEFAULT_MODEL).orEmpty().trim()
            .ifBlank { DEFAULT_MODEL }
    }

    fun saveModelName(modelName: String) {
        prefs.edit {
            putString(KEY_MODEL_NAME, modelName.trim().ifBlank { DEFAULT_MODEL })
        }
    }

    fun hasApiKey(): Boolean = getApiKey().isNotBlank()

    companion object {
        private const val PREFS_NAME = "packpulse_ai_prefs"
        private const val KEY_API_KEY = "gemini_api_key"
        private const val KEY_MODEL_NAME = "gemini_model_name"
        const val DEFAULT_MODEL = "gemini-2.5-flash"
    }
}
