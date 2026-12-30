package com.touchbridge.app.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.touchbridge.app.model.BackendType
import com.touchbridge.app.model.PlayMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "touchbridge_prefs")

data class UserPreferences(
    val selectedGamePackage: String = "",
    val selectedProfileId: String = "fc_mobile_classic_default",
    val activePlayMode: PlayMode = PlayMode.ATTACK,
    val preferredBackend: BackendType = BackendType.SHIZUKU_PRIVILEGED,
    val overlayEnabled: Boolean = true,
    val overlayAlpha: Float = 0.85f,
    val overlayXFraction: Float = 0.04f,
    val overlayYFraction: Float = 0.25f,
    val mappingPaused: Boolean = false,
    val autoSwitchHintShown: Boolean = false
)

class PreferencesManager(private val context: Context) {

    private object Keys {
        val SELECTED_GAME = stringPreferencesKey("selected_game_package")
        val SELECTED_PROFILE = stringPreferencesKey("selected_profile_id")
        val PLAY_MODE = stringPreferencesKey("active_play_mode")
        val PREFERRED_BACKEND = stringPreferencesKey("preferred_backend")
        val OVERLAY_ENABLED = booleanPreferencesKey("overlay_enabled")
        val OVERLAY_ALPHA = floatPreferencesKey("overlay_alpha")
        val OVERLAY_X = floatPreferencesKey("overlay_x_fraction")
        val OVERLAY_Y = floatPreferencesKey("overlay_y_fraction")
        val MAPPING_PAUSED = booleanPreferencesKey("mapping_paused")
        val AUTO_SWITCH_HINT = booleanPreferencesKey("auto_switch_hint_shown")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            selectedGamePackage = prefs[Keys.SELECTED_GAME] ?: "",
            selectedProfileId = prefs[Keys.SELECTED_PROFILE] ?: "fc_mobile_classic_default",
            activePlayMode = prefs[Keys.PLAY_MODE]?.let { runCatching { PlayMode.valueOf(it) }.getOrNull() }
                ?: PlayMode.ATTACK,
            preferredBackend = prefs[Keys.PREFERRED_BACKEND]?.let { runCatching { BackendType.valueOf(it) }.getOrNull() }
                ?: BackendType.SHIZUKU_PRIVILEGED,
            overlayEnabled = prefs[Keys.OVERLAY_ENABLED] ?: true,
            overlayAlpha = prefs[Keys.OVERLAY_ALPHA] ?: 0.85f,
            overlayXFraction = prefs[Keys.OVERLAY_X] ?: 0.04f,
            overlayYFraction = prefs[Keys.OVERLAY_Y] ?: 0.25f,
            mappingPaused = prefs[Keys.MAPPING_PAUSED] ?: false,
            autoSwitchHintShown = prefs[Keys.AUTO_SWITCH_HINT] ?: false
        )
    }

    suspend fun setSelectedGame(packageName: String) {
        context.dataStore.edit { it[Keys.SELECTED_GAME] = packageName }
    }

    suspend fun setSelectedProfile(profileId: String) {
        context.dataStore.edit { it[Keys.SELECTED_PROFILE] = profileId }
    }

    suspend fun setPlayMode(mode: PlayMode) {
        context.dataStore.edit { it[Keys.PLAY_MODE] = mode.name }
    }

    suspend fun setPreferredBackend(backend: BackendType) {
        context.dataStore.edit { it[Keys.PREFERRED_BACKEND] = backend.name }
    }

    suspend fun setOverlayEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.OVERLAY_ENABLED] = enabled }
    }

    suspend fun setOverlayAlpha(alpha: Float) {
        context.dataStore.edit { it[Keys.OVERLAY_ALPHA] = alpha.coerceIn(0.2f, 1f) }
    }

    suspend fun setOverlayPosition(xFraction: Float, yFraction: Float) {
        context.dataStore.edit {
            it[Keys.OVERLAY_X] = xFraction.coerceIn(0f, 0.95f)
            it[Keys.OVERLAY_Y] = yFraction.coerceIn(0f, 0.92f)
        }
    }

    suspend fun setMappingPaused(paused: Boolean) {
        context.dataStore.edit { it[Keys.MAPPING_PAUSED] = paused }
    }
}
