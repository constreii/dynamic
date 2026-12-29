package com.dynamic.island

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "island_settings")

class SettingsStore(private val context: Context) {
    private val offsetX = intPreferencesKey("offset_x")
    private val offsetY = intPreferencesKey("offset_y")
    private val widthDp = intPreferencesKey("width_dp")
    private val heightDp = intPreferencesKey("height_dp")

    private val notch = booleanPreferencesKey("notch")

    val layout: Flow<OverlayLayout> = context.dataStore.data.map { pref ->
        OverlayLayout(
            offsetX = pref[offsetX] ?: 0,
            offsetY = pref[offsetY] ?: 12,
            widthDp = (pref[widthDp] ?: 220).coerceIn(140, 360),
            heightDp = (pref[heightDp] ?: 36).coerceIn(28, 72),
            notch = pref[notch] ?: false
        )
    }

    suspend fun update(transform: (OverlayLayout) -> OverlayLayout) {
        context.dataStore.edit { pref ->
            val current = OverlayLayout(
                offsetX = pref[offsetX] ?: 0,
                offsetY = pref[offsetY] ?: 12,
                widthDp = pref[widthDp] ?: 220,
                heightDp = pref[heightDp] ?: 36,
                notch = pref[notch] ?: false
            )
            val next = transform(current)
            pref[notch] = next.notch
            pref[offsetX] = next.offsetX.coerceIn(-200, 200)
            pref[offsetY] = next.offsetY.coerceIn(0, 200)
            pref[widthDp] = next.widthDp.coerceIn(140, 360)
            pref[heightDp] = next.heightDp.coerceIn(28, 72)
        }
    }
}
