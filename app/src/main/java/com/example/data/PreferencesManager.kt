package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.ashPrefsDataStore by preferencesDataStore(name = "ash_survival_prefs")

enum class CameraPerspective(val titleEn: String, val shortEn: String) {
    SIDE_2D("Side View (Terraria)", "2D"),
    TOP_DOWN("Top-Down (Tactical)", "TOP"),
    ACTION_ZOOM("Close Action Cam", "CAM");

    fun next(): CameraPerspective {
        val list = entries
        return list[(ordinal + 1) % list.size]
    }

    companion object {
        fun safeFrom(raw: String?): CameraPerspective =
            entries.firstOrNull { it.name == raw } ?: SIDE_2D
    }
}

data class LocalGamePrefs(
    val ageVerified: Boolean = false,
    val perspective: CameraPerspective = CameraPerspective.SIDE_2D,
    val autoAim: Boolean = true,
    val vibration: Boolean = true
)

class PreferencesManager(private val context: Context) {
    private object Keys {
        val AGE_VERIFIED = booleanPreferencesKey("age_verified_18_plus")
        val PERSPECTIVE = stringPreferencesKey("camera_perspective")
        val AUTO_AIM = booleanPreferencesKey("auto_aim_enabled")
        val VIBRATION = booleanPreferencesKey("vibration_enabled")
    }

    val prefsFlow: Flow<LocalGamePrefs> = context.ashPrefsDataStore.data.map { prefs ->
        LocalGamePrefs(
            ageVerified = prefs[Keys.AGE_VERIFIED] ?: false,
            perspective = CameraPerspective.safeFrom(prefs[Keys.PERSPECTIVE]),
            autoAim = prefs[Keys.AUTO_AIM] ?: true,
            vibration = prefs[Keys.VIBRATION] ?: true
        )
    }

    suspend fun setAgeVerified(verified: Boolean) {
        context.ashPrefsDataStore.edit { it[Keys.AGE_VERIFIED] = verified }
    }

    suspend fun setPerspective(perspective: CameraPerspective) {
        context.ashPrefsDataStore.edit { it[Keys.PERSPECTIVE] = perspective.name }
    }

    suspend fun setAutoAim(enabled: Boolean) {
        context.ashPrefsDataStore.edit { it[Keys.AUTO_AIM] = enabled }
    }

    suspend fun setVibration(enabled: Boolean) {
        context.ashPrefsDataStore.edit { it[Keys.VIBRATION] = enabled }
    }
}
