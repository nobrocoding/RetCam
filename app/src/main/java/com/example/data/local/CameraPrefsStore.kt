package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AspectFormat
import com.example.data.model.FilmPack
import com.example.data.model.FlashMode
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.cameraPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "retcam_camera_prefs"
)

data class CameraPrefs(
    val remainingShots: Int = MAX_SHOTS_PER_PACK,
    val selectedFilmPackId: String = "",
    val flashMode: FlashMode = FlashMode.AUTO,
    val aspectFormat: AspectFormat = AspectFormat.SQUARE_1_1,
    val soundMuted: Boolean = false,
    val actionPopupsEnabled: Boolean = true,
    val recycleBinEnabled: Boolean = true,
    val recycleBinRetentionDays: Int = DEFAULT_RECYCLE_BIN_RETENTION_DAYS,
    val hiddenFilmPackIds: Set<String> = emptySet(),
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val proModeEnabled: Boolean = false,
    val proPresetC1Json: String? = null,
    val proPresetC2Json: String? = null,
    val photoBoothAutoMode: Boolean = false,
    val showGrid: Boolean = false,
    val showSpiritLevel: Boolean = false,
    val inverseLightLiquidGlass: Boolean = false
) {
    companion object {
        const val MAX_SHOTS_PER_PACK = FilmPack.STANDARD_SHOTS_PER_PACK
        const val DEFAULT_RECYCLE_BIN_RETENTION_DAYS = 10
        val VALID_RETENTION_DAYS = listOf(10, 30, 90)
    }
}

class CameraPrefsStore(private val context: Context) {
    private object Keys {
        val REMAINING_SHOTS = intPreferencesKey("remaining_shots")
        val SELECTED_PACK_ID = stringPreferencesKey("selected_pack_id")
        val FLASH_MODE = stringPreferencesKey("flash_mode")
        val ASPECT_FORMAT = stringPreferencesKey("aspect_format")
        val SOUND_MUTED = booleanPreferencesKey("sound_muted")
        val ACTION_POPUPS_ENABLED = booleanPreferencesKey("action_popups_enabled")
        val RECYCLE_BIN_ENABLED = booleanPreferencesKey("recycle_bin_enabled")
        val RECYCLE_BIN_RETENTION_DAYS = intPreferencesKey("recycle_bin_retention_days")
        val HIDDEN_FILM_PACK_IDS = stringSetPreferencesKey("hidden_film_pack_ids")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val PRO_MODE_ENABLED = booleanPreferencesKey("pro_mode_enabled")
        val PRO_PRESET_C1 = stringPreferencesKey("pro_preset_c1")
        val PRO_PRESET_C2 = stringPreferencesKey("pro_preset_c2")
        val PHOTO_BOOTH_AUTO_MODE = booleanPreferencesKey("photo_booth_auto_mode")
        val SHOW_GRID = booleanPreferencesKey("show_grid")
        val SHOW_SPIRIT_LEVEL = booleanPreferencesKey("show_spirit_level")
        val INVERSE_LIGHT_LIQUID_GLASS = booleanPreferencesKey("inverse_light_liquid_glass")
    }

    val prefsFlow: Flow<CameraPrefs> = context.cameraPrefsDataStore.data.map { prefs ->
        val packId = prefs[Keys.SELECTED_PACK_ID].orEmpty()
        val packMaxShots = FilmPack.shotCountForPackId(packId)
        val rawRetention = prefs[Keys.RECYCLE_BIN_RETENTION_DAYS] ?: CameraPrefs.DEFAULT_RECYCLE_BIN_RETENTION_DAYS
        val safeRetention = if (rawRetention in CameraPrefs.VALID_RETENTION_DAYS) {
            rawRetention
        } else {
            CameraPrefs.DEFAULT_RECYCLE_BIN_RETENTION_DAYS
        }
        CameraPrefs(
            remainingShots = (prefs[Keys.REMAINING_SHOTS] ?: packMaxShots)
                .coerceIn(0, packMaxShots),
            selectedFilmPackId = packId,
            flashMode = FlashMode.fromName(prefs[Keys.FLASH_MODE]),
            aspectFormat = AspectFormat.fromName(prefs[Keys.ASPECT_FORMAT]),
            soundMuted = prefs[Keys.SOUND_MUTED] ?: false,
            actionPopupsEnabled = prefs[Keys.ACTION_POPUPS_ENABLED] ?: true,
            recycleBinEnabled = prefs[Keys.RECYCLE_BIN_ENABLED] ?: true,
            recycleBinRetentionDays = safeRetention,
            hiddenFilmPackIds = prefs[Keys.HIDDEN_FILM_PACK_IDS] ?: emptySet(),
            themeMode = ThemeMode.fromName(prefs[Keys.THEME_MODE]),
            proModeEnabled = prefs[Keys.PRO_MODE_ENABLED] ?: false,
            proPresetC1Json = prefs[Keys.PRO_PRESET_C1],
            proPresetC2Json = prefs[Keys.PRO_PRESET_C2],
            photoBoothAutoMode = prefs[Keys.PHOTO_BOOTH_AUTO_MODE] ?: false,
            showGrid = prefs[Keys.SHOW_GRID] ?: false,
            showSpiritLevel = prefs[Keys.SHOW_SPIRIT_LEVEL] ?: false,
            inverseLightLiquidGlass = prefs[Keys.INVERSE_LIGHT_LIQUID_GLASS] ?: false
        )
    }

    suspend fun setRemainingShots(shots: Int) {
        context.cameraPrefsDataStore.edit { prefs ->
            val packId = prefs[Keys.SELECTED_PACK_ID].orEmpty()
            val packMaxShots = FilmPack.shotCountForPackId(packId)
            prefs[Keys.REMAINING_SHOTS] = shots.coerceIn(0, packMaxShots)
        }
    }

    suspend fun decrementShot() {
        context.cameraPrefsDataStore.edit { prefs ->
            val packId = prefs[Keys.SELECTED_PACK_ID].orEmpty()
            val packMaxShots = FilmPack.shotCountForPackId(packId)
            val current = prefs[Keys.REMAINING_SHOTS] ?: packMaxShots
            prefs[Keys.REMAINING_SHOTS] = (current - 1).coerceAtLeast(0)
        }
    }

    suspend fun reloadPack(shots: Int? = null) {
        context.cameraPrefsDataStore.edit { prefs ->
            val packId = prefs[Keys.SELECTED_PACK_ID].orEmpty()
            val packMaxShots = FilmPack.shotCountForPackId(packId)
            prefs[Keys.REMAINING_SHOTS] = (shots ?: packMaxShots).coerceIn(0, packMaxShots)
        }
    }

    /**
     * Atomically persists the newly loaded film pack ID and resets its remaining shots
     * (8 for standard packs, 4 for photo_booth_strip).
     */
    suspend fun loadFilmPack(packId: String, initialShots: Int = FilmPack.shotCountForPackId(packId)) {
        val packMaxShots = FilmPack.shotCountForPackId(packId)
        context.cameraPrefsDataStore.edit { prefs ->
            prefs[Keys.SELECTED_PACK_ID] = packId
            prefs[Keys.REMAINING_SHOTS] = initialShots.coerceIn(0, packMaxShots)
        }
    }

    suspend fun setSelectedFilmPackId(packId: String) {
        context.cameraPrefsDataStore.edit { prefs ->
            prefs[Keys.SELECTED_PACK_ID] = packId
        }
    }

    suspend fun setFlashMode(mode: FlashMode) {
        context.cameraPrefsDataStore.edit { prefs ->
            prefs[Keys.FLASH_MODE] = mode.name
        }
    }

    suspend fun setAspectFormat(format: AspectFormat) {
        context.cameraPrefsDataStore.edit { prefs ->
            prefs[Keys.ASPECT_FORMAT] = format.name
        }
    }

    suspend fun setSoundMuted(muted: Boolean) {
        context.cameraPrefsDataStore.edit { prefs ->
            prefs[Keys.SOUND_MUTED] = muted
        }
    }

    suspend fun setActionPopupsEnabled(enabled: Boolean) {
        context.cameraPrefsDataStore.edit { prefs ->
            prefs[Keys.ACTION_POPUPS_ENABLED] = enabled
        }
    }

    suspend fun setRecycleBinEnabled(enabled: Boolean) {
        context.cameraPrefsDataStore.edit { prefs ->
            prefs[Keys.RECYCLE_BIN_ENABLED] = enabled
        }
    }

    suspend fun setRecycleBinRetentionDays(days: Int) {
        val safeDays = if (days in CameraPrefs.VALID_RETENTION_DAYS) {
            days
        } else {
            CameraPrefs.DEFAULT_RECYCLE_BIN_RETENTION_DAYS
        }
        context.cameraPrefsDataStore.edit { prefs ->
            prefs[Keys.RECYCLE_BIN_RETENTION_DAYS] = safeDays
        }
    }

    suspend fun setHiddenFilmPackIds(hiddenIds: Set<String>) {
        context.cameraPrefsDataStore.edit { prefs ->
            prefs[Keys.HIDDEN_FILM_PACK_IDS] = hiddenIds
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.cameraPrefsDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setProModeEnabled(enabled: Boolean) {
        context.cameraPrefsDataStore.edit { prefs ->
            prefs[Keys.PRO_MODE_ENABLED] = enabled
        }
    }

    suspend fun saveProPreset(slot: Int, json: String) {
        context.cameraPrefsDataStore.edit { prefs ->
            if (slot == 1) {
                prefs[Keys.PRO_PRESET_C1] = json
            } else {
                prefs[Keys.PRO_PRESET_C2] = json
            }
        }
    }

    suspend fun setPhotoBoothAutoMode(auto: Boolean) {
        context.cameraPrefsDataStore.edit { prefs ->
            prefs[Keys.PHOTO_BOOTH_AUTO_MODE] = auto
        }
    }

    suspend fun setShowGrid(enabled: Boolean) {
        context.cameraPrefsDataStore.edit { prefs ->
            prefs[Keys.SHOW_GRID] = enabled
        }
    }

    suspend fun setShowSpiritLevel(enabled: Boolean) {
        context.cameraPrefsDataStore.edit { prefs ->
            prefs[Keys.SHOW_SPIRIT_LEVEL] = enabled
        }
    }

    suspend fun setInverseLightLiquidGlass(enabled: Boolean) {
        context.cameraPrefsDataStore.edit { prefs ->
            prefs[Keys.INVERSE_LIGHT_LIQUID_GLASS] = enabled
        }
    }
}
