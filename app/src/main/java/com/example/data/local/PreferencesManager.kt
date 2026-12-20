package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppPreferences
import com.example.domain.model.EqPreset
import com.example.domain.model.ShakeSensitivity
import com.example.domain.model.SortOrder
import com.example.domain.model.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.sonoraDataStore: DataStore<Preferences> by preferencesDataStore(name = "sonora_prefs")

@Singleton
class PreferencesManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_ALBUM_COLORS = booleanPreferencesKey("dynamic_album_colors")
        val MIN_DURATION_SEC = intPreferencesKey("min_duration_sec")
        val CROSSFADE_SEC = intPreferencesKey("crossfade_sec")
        val SHAKE_TO_SKIP = booleanPreferencesKey("shake_to_skip")
        val SHAKE_SENSITIVITY = stringPreferencesKey("shake_sensitivity")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET = stringPreferencesKey("eq_preset")
        val EQ_BANDS_CSV = stringPreferencesKey("eq_bands_csv")
        val BASS_BOOST = intPreferencesKey("bass_boost")
        val VIRTUALIZER = intPreferencesKey("virtualizer")
    }

    val preferencesFlow: Flow<AppPreferences> = context.sonoraDataStore.data
        .catch { e ->
            if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw e
        }
        .map { prefs ->
            val bands = prefs[Keys.EQ_BANDS_CSV]
                ?.split(",")
                ?.mapNotNull { it.trim().toIntOrNull() }
                ?.takeIf { it.isNotEmpty() }
                ?: EqPreset.NORMAL.bandLevelsMb

            AppPreferences(
                themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                    ?: ThemeMode.AMOLED,
                dynamicAlbumColors = prefs[Keys.DYNAMIC_ALBUM_COLORS] ?: true,
                minDurationSec = prefs[Keys.MIN_DURATION_SEC] ?: 30,
                crossfadeSec = (prefs[Keys.CROSSFADE_SEC] ?: 0).coerceIn(0, 10),
                shakeToSkip = prefs[Keys.SHAKE_TO_SKIP] ?: false,
                shakeSensitivity = prefs[Keys.SHAKE_SENSITIVITY]?.let { runCatching { ShakeSensitivity.valueOf(it) }.getOrNull() }
                    ?: ShakeSensitivity.MEDIUM,
                sortOrder = prefs[Keys.SORT_ORDER]?.let { runCatching { SortOrder.valueOf(it) }.getOrNull() }
                    ?: SortOrder.TITLE_ASC,
                eqEnabled = prefs[Keys.EQ_ENABLED] ?: false,
                eqPreset = prefs[Keys.EQ_PRESET] ?: EqPreset.NORMAL.label,
                eqBandLevelsMb = bands,
                bassBoostStrength = (prefs[Keys.BASS_BOOST] ?: 0).coerceIn(0, 1000),
                virtualizerStrength = (prefs[Keys.VIRTUALIZER] ?: 0).coerceIn(0, 1000)
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.sonoraDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicAlbumColors(enabled: Boolean) {
        context.sonoraDataStore.edit { it[Keys.DYNAMIC_ALBUM_COLORS] = enabled }
    }

    suspend fun setMinDurationSec(seconds: Int) {
        context.sonoraDataStore.edit { it[Keys.MIN_DURATION_SEC] = seconds }
    }

    suspend fun setCrossfadeSec(seconds: Int) {
        context.sonoraDataStore.edit { it[Keys.CROSSFADE_SEC] = seconds.coerceIn(0, 10) }
    }

    suspend fun setShakeToSkip(enabled: Boolean) {
        context.sonoraDataStore.edit { it[Keys.SHAKE_TO_SKIP] = enabled }
    }

    suspend fun setShakeSensitivity(sensitivity: ShakeSensitivity) {
        context.sonoraDataStore.edit { it[Keys.SHAKE_SENSITIVITY] = sensitivity.name }
    }

    suspend fun setSortOrder(order: SortOrder) {
        context.sonoraDataStore.edit { it[Keys.SORT_ORDER] = order.name }
    }

    suspend fun setEqEnabled(enabled: Boolean) {
        context.sonoraDataStore.edit { it[Keys.EQ_ENABLED] = enabled }
    }

    suspend fun setEqPresetAndBands(preset: String, bandsMb: List<Int>) {
        context.sonoraDataStore.edit {
            it[Keys.EQ_PRESET] = preset
            it[Keys.EQ_BANDS_CSV] = bandsMb.joinToString(",")
        }
    }

    suspend fun setBassBoost(strength: Int) {
        context.sonoraDataStore.edit { it[Keys.BASS_BOOST] = strength.coerceIn(0, 1000) }
    }

    suspend fun setVirtualizer(strength: Int) {
        context.sonoraDataStore.edit { it[Keys.VIRTUALIZER] = strength.coerceIn(0, 1000) }
    }
}
