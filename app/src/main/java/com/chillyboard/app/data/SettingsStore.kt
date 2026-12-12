package com.chillyboard.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AppSettings(
    val masterVolume: Float = 0.8f,
    val defaultVolume: Float = 0.8f,
    val gridColumns: Int = 3,
    val lowLatency: Boolean = true,
    val stopWhenPaused: Boolean = true,
)

class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences("chilly_settings", Context.MODE_PRIVATE)
    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    var micPrompted: Boolean
        get() = prefs.getBoolean("mic_prompted", false)
        set(value) {
            prefs.edit().putBoolean("mic_prompted", value).apply()
        }

    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        _settings.value = next
        prefs.edit()
            .putFloat("master", next.masterVolume)
            .putFloat("default_volume", next.defaultVolume)
            .putInt("columns", next.gridColumns)
            .putBoolean("low_latency", next.lowLatency)
            .putBoolean("stop_when_paused", next.stopWhenPaused)
            .apply()
    }

    private fun read(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            masterVolume = prefs.getFloat("master", d.masterVolume),
            defaultVolume = prefs.getFloat("default_volume", d.defaultVolume),
            gridColumns = prefs.getInt("columns", d.gridColumns).coerceIn(2, 5),
            lowLatency = prefs.getBoolean("low_latency", d.lowLatency),
            stopWhenPaused = prefs.getBoolean("stop_when_paused", d.stopWhenPaused),
        )
    }
}
