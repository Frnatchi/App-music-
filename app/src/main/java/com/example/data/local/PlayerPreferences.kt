package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.EqPreset
import com.example.model.SortOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.playerDataStore: DataStore<Preferences> by preferencesDataStore(name = "sawt_music_prefs")

data class SavedPreferences(
    val isDarkTheme: Boolean = true,
    val sortOption: SortOption = SortOption.TITLE,
    val eqPresetId: String = EqPreset.NORMAL.id,
    val bassBoost: Float = 0f,
    val eqBands: List<Float> = listOf(0f, 0f, 0f, 0f, 0f),
)

class PlayerPreferences(private val context: Context) {

    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val SORT_OPTION = stringPreferencesKey("sort_option")
        val EQ_PRESET_ID = stringPreferencesKey("eq_preset_id")
        val BASS_BOOST = floatPreferencesKey("bass_boost")
        val EQ_BANDS = stringPreferencesKey("eq_bands")
    }

    val preferencesFlow: Flow<SavedPreferences> = context.playerDataStore.data.map { prefs ->
        val sortName = prefs[Keys.SORT_OPTION] ?: SortOption.TITLE.name
        val sortOption = runCatching { SortOption.valueOf(sortName) }.getOrDefault(SortOption.TITLE)
        val rawBands = prefs[Keys.EQ_BANDS]
        val bands = rawBands?.split(",")
            ?.mapNotNull { it.toFloatOrNull()?.coerceIn(-1f, 1f) }
            ?.takeIf { it.size == 5 }
            ?: listOf(0f, 0f, 0f, 0f, 0f)

        SavedPreferences(
            isDarkTheme = prefs[Keys.DARK_THEME] ?: true,
            sortOption = sortOption,
            eqPresetId = prefs[Keys.EQ_PRESET_ID] ?: EqPreset.NORMAL.id,
            bassBoost = (prefs[Keys.BASS_BOOST] ?: 0f).coerceIn(0f, 1f),
            eqBands = bands,
        )
    }

    suspend fun setDarkTheme(darkTheme: Boolean) {
        context.playerDataStore.edit { it[Keys.DARK_THEME] = darkTheme }
    }

    suspend fun setSortOption(sortOption: SortOption) {
        context.playerDataStore.edit { it[Keys.SORT_OPTION] = sortOption.name }
    }

    suspend fun saveEqualizer(presetId: String, bands: List<Float>, bassBoost: Float) {
        context.playerDataStore.edit { prefs ->
            prefs[Keys.EQ_PRESET_ID] = presetId
            prefs[Keys.EQ_BANDS] = bands.joinToString(",")
            prefs[Keys.BASS_BOOST] = bassBoost.coerceIn(0f, 1f)
        }
    }
}
