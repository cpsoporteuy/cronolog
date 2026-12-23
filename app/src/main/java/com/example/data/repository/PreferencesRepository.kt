package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.CronoLogPrefs
import com.example.data.model.DigitFontOption
import com.example.data.model.SaveMode
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.cronoLogDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cronolog_prefs"
)

data class PersistedTimerAnchor(
    val accumulatedMs: Long = 0L,
    val startRealtimeMs: Long = 0L,
    val isRunning: Boolean = false
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val OPACITY = intPreferencesKey("opacity")
        val BLUR_ENABLED = booleanPreferencesKey("blurEnabled")
        val IS_COMPACT = booleanPreferencesKey("isCompact")
        val SYNC_RECORD_WITH_TIMER = booleanPreferencesKey("syncRecordWithTimer")
        val THEME_MODE = stringPreferencesKey("themeMode")
        val SAVE_MODE = stringPreferencesKey("saveMode")
        val SAVE_FOLDER_URI = stringPreferencesKey("saveFolderUri")
        val DIGIT_FONT = stringPreferencesKey("digitFont")
        val DIGIT_WEIGHT = intPreferencesKey("digitWeight")
        val DIGIT_COLOR = stringPreferencesKey("digitColor")
        val SURFACE_COLOR = stringPreferencesKey("surfaceColor")
        val SHOW_UNIT_LABELS = booleanPreferencesKey("showUnitLabels")
        val OVERLAY_POS_X = intPreferencesKey("overlayPosX")
        val OVERLAY_POS_Y = intPreferencesKey("overlayPosY")

        // Timer durability anchor so stopwatch state survives background process recreation
        val TIMER_ACCUMULATED_MS = longPreferencesKey("timerAccumulatedMs")
        val TIMER_START_REALTIME_MS = longPreferencesKey("timerStartRealtimeMs")
        val TIMER_IS_RUNNING = booleanPreferencesKey("timerIsRunning")
    }

    val prefsFlow: Flow<CronoLogPrefs> = context.cronoLogDataStore.data.map { prefs ->
        CronoLogPrefs(
            opacity = (prefs[Keys.OPACITY] ?: 55).coerceIn(5, 100),
            blurEnabled = prefs[Keys.BLUR_ENABLED] ?: true,
            isCompact = prefs[Keys.IS_COMPACT] ?: false,
            syncRecordWithTimer = prefs[Keys.SYNC_RECORD_WITH_TIMER] ?: true,
            themeMode = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.key,
            saveMode = prefs[Keys.SAVE_MODE] ?: SaveMode.APP.key,
            saveFolderUri = prefs[Keys.SAVE_FOLDER_URI],
            digitFont = prefs[Keys.DIGIT_FONT] ?: DigitFontOption.OUTFIT.key,
            digitWeight = prefs[Keys.DIGIT_WEIGHT] ?: 700,
            digitColor = prefs[Keys.DIGIT_COLOR] ?: "auto",
            surfaceColor = prefs[Keys.SURFACE_COLOR] ?: "auto",
            showUnitLabels = prefs[Keys.SHOW_UNIT_LABELS] ?: true,
            overlayPosX = prefs[Keys.OVERLAY_POS_X] ?: 40,
            overlayPosY = prefs[Keys.OVERLAY_POS_Y] ?: 180
        )
    }

    suspend fun setOpacity(value: Int) {
        context.cronoLogDataStore.edit { it[Keys.OPACITY] = value.coerceIn(5, 100) }
    }

    suspend fun setBlurEnabled(enabled: Boolean) {
        context.cronoLogDataStore.edit { it[Keys.BLUR_ENABLED] = enabled }
    }

    suspend fun setCompact(compact: Boolean) {
        context.cronoLogDataStore.edit { it[Keys.IS_COMPACT] = compact }
    }

    suspend fun setSyncRecordWithTimer(sync: Boolean) {
        context.cronoLogDataStore.edit { it[Keys.SYNC_RECORD_WITH_TIMER] = sync }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.cronoLogDataStore.edit { it[Keys.THEME_MODE] = mode.key }
    }

    suspend fun setSaveMode(mode: SaveMode) {
        context.cronoLogDataStore.edit { it[Keys.SAVE_MODE] = mode.key }
    }

    suspend fun setSaveFolderUri(uri: String?) {
        context.cronoLogDataStore.edit { prefs ->
            if (uri.isNullOrBlank()) {
                prefs.remove(Keys.SAVE_FOLDER_URI)
                if (prefs[Keys.SAVE_MODE] == SaveMode.FOLDER.key) {
                    prefs[Keys.SAVE_MODE] = SaveMode.APP.key
                }
            } else {
                prefs[Keys.SAVE_FOLDER_URI] = uri
                prefs[Keys.SAVE_MODE] = SaveMode.FOLDER.key
            }
        }
    }

    suspend fun setDigitFont(font: DigitFontOption) {
        context.cronoLogDataStore.edit { it[Keys.DIGIT_FONT] = font.key }
    }

    suspend fun setDigitWeight(weight: Int) {
        context.cronoLogDataStore.edit { it[Keys.DIGIT_WEIGHT] = weight }
    }

    suspend fun setDigitColor(colorHexOrAuto: String) {
        context.cronoLogDataStore.edit { it[Keys.DIGIT_COLOR] = colorHexOrAuto }
    }

    suspend fun setSurfaceColor(colorHexOrAuto: String) {
        context.cronoLogDataStore.edit { it[Keys.SURFACE_COLOR] = colorHexOrAuto }
    }

    suspend fun setShowUnitLabels(show: Boolean) {
        context.cronoLogDataStore.edit { it[Keys.SHOW_UNIT_LABELS] = show }
    }

    suspend fun resetStyleDefaults() {
        context.cronoLogDataStore.edit {
            it[Keys.DIGIT_FONT] = DigitFontOption.OUTFIT.key
            it[Keys.DIGIT_WEIGHT] = 700
            it[Keys.DIGIT_COLOR] = "auto"
            it[Keys.SURFACE_COLOR] = "auto"
            it[Keys.SHOW_UNIT_LABELS] = true
        }
    }

    suspend fun setOverlayPosition(x: Int, y: Int) {
        context.cronoLogDataStore.edit {
            it[Keys.OVERLAY_POS_X] = x
            it[Keys.OVERLAY_POS_Y] = y
        }
    }

    suspend fun saveTimerAnchor(accumulatedMs: Long, startRealtimeMs: Long, isRunning: Boolean) {
        context.cronoLogDataStore.edit {
            it[Keys.TIMER_ACCUMULATED_MS] = accumulatedMs
            it[Keys.TIMER_START_REALTIME_MS] = startRealtimeMs
            it[Keys.TIMER_IS_RUNNING] = isRunning
        }
    }

    suspend fun loadTimerAnchor(): PersistedTimerAnchor {
        val prefs = context.cronoLogDataStore.data.first()
        return PersistedTimerAnchor(
            accumulatedMs = prefs[Keys.TIMER_ACCUMULATED_MS] ?: 0L,
            startRealtimeMs = prefs[Keys.TIMER_START_REALTIME_MS] ?: 0L,
            isRunning = prefs[Keys.TIMER_IS_RUNNING] ?: false
        )
    }
}
