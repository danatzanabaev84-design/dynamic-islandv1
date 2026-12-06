package com.islandone.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.islandDataStore: DataStore<Preferences> by preferencesDataStore(name = "island_settings")

class SettingsRepository(context: Context) {

    private val store: DataStore<Preferences> = context.applicationContext.islandDataStore

    private object Keys {
        val ENABLED = booleanPreferencesKey("enabled")
        val AUTO_START = booleanPreferencesKey("auto_start_on_boot")
        val AUTO_CUTOUT = booleanPreferencesKey("auto_cutout")
        val WIDTH = intPreferencesKey("compact_width_dp")
        val HEIGHT = intPreferencesKey("compact_height_dp")
        val OFFSET_Y = intPreferencesKey("offset_y_dp")
        val CORNER = intPreferencesKey("corner_radius_dp")
        val COLOR = intPreferencesKey("color_argb")
        val COLLAPSE = intPreferencesKey("auto_collapse_seconds")
    }

    val settings: Flow<IslandSettings> = store.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { p ->
            val d = IslandSettings()
            IslandSettings(
                enabled = p[Keys.ENABLED] ?: d.enabled,
                autoStartOnBoot = p[Keys.AUTO_START] ?: d.autoStartOnBoot,
                autoCutout = p[Keys.AUTO_CUTOUT] ?: d.autoCutout,
                compactWidthDp = (p[Keys.WIDTH] ?: d.compactWidthDp).coerceIn(IslandSettings.WIDTH_RANGE),
                compactHeightDp = (p[Keys.HEIGHT] ?: d.compactHeightDp).coerceIn(IslandSettings.HEIGHT_RANGE),
                offsetYDp = (p[Keys.OFFSET_Y] ?: d.offsetYDp).coerceIn(IslandSettings.OFFSET_RANGE),
                cornerRadiusDp = (p[Keys.CORNER] ?: d.cornerRadiusDp).coerceIn(IslandSettings.CORNER_RANGE),
                colorArgb = p[Keys.COLOR] ?: d.colorArgb,
                autoCollapseSeconds = (p[Keys.COLLAPSE] ?: d.autoCollapseSeconds).coerceIn(IslandSettings.COLLAPSE_RANGE),
            )
        }

    suspend fun setEnabled(value: Boolean) { store.edit { it[Keys.ENABLED] = value } }
    suspend fun setAutoStartOnBoot(value: Boolean) { store.edit { it[Keys.AUTO_START] = value } }
    suspend fun setAutoCutout(value: Boolean) { store.edit { it[Keys.AUTO_CUTOUT] = value } }
    suspend fun setCompactWidth(value: Int) { store.edit { it[Keys.WIDTH] = value } }
    suspend fun setCompactHeight(value: Int) { store.edit { it[Keys.HEIGHT] = value } }
    suspend fun setOffsetY(value: Int) { store.edit { it[Keys.OFFSET_Y] = value } }
    suspend fun setCornerRadius(value: Int) { store.edit { it[Keys.CORNER] = value } }
    suspend fun setColor(value: Int) { store.edit { it[Keys.COLOR] = value } }
    suspend fun setAutoCollapseSeconds(value: Int) { store.edit { it[Keys.COLLAPSE] = value } }
}
