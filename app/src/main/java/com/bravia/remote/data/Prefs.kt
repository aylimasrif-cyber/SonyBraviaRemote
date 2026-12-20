package com.bravia.remote.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.bravia.remote.model.Appearance
import com.bravia.remote.model.BgStyle
import com.bravia.remote.model.LayoutConfig
import com.bravia.remote.model.NamedLayout
import com.bravia.remote.model.ThemePreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore(name = "bravia_remote")

data class SavedTv(
    val ip: String = "",
    val psk: String = "",
    val mac: String = "",
    val model: String = "",
)

class Prefs(context: Context) {
    private val ds = context.applicationContext.store

    private object K {
        val ip = stringPreferencesKey("tv_ip")
        val psk = stringPreferencesKey("tv_psk")
        val mac = stringPreferencesKey("tv_mac")
        val model = stringPreferencesKey("tv_model")
        val preset = stringPreferencesKey("ap_preset")
        val accent = intPreferencesKey("ap_accent")
        val rounded = booleanPreferencesKey("ap_rounded")
        val bg = stringPreferencesKey("ap_bg")
        val scale = floatPreferencesKey("ap_scale")
        val spacing = floatPreferencesKey("ap_spacing")
        val haptics = booleanPreferencesKey("ap_haptics")
        val layout = stringPreferencesKey("layout_current")
        val named = stringPreferencesKey("layout_named")
    }

    val tv: Flow<SavedTv> = ds.data.map {
        SavedTv(it[K.ip] ?: "", it[K.psk] ?: "", it[K.mac] ?: "", it[K.model] ?: "")
    }

    val appearance: Flow<Appearance> = ds.data.map { p ->
        Appearance(
            preset = ThemePreset.from(p[K.preset]),
            accent = p[K.accent] ?: 0,
            rounded = p[K.rounded] ?: true,
            background = BgStyle.from(p[K.bg]),
            buttonScale = p[K.scale] ?: 1f,
            spacing = p[K.spacing] ?: 10f,
            haptics = p[K.haptics] ?: true,
        )
    }

    val layout: Flow<LayoutConfig> = ds.data.map { LayoutConfig.fromJson(it[K.layout]) }
    val namedLayouts: Flow<List<NamedLayout>> = ds.data.map { NamedLayout.listFromJson(it[K.named]) }

    suspend fun saveTv(tv: SavedTv) {
        ds.edit {
            it[K.ip] = tv.ip
            it[K.psk] = tv.psk
            it[K.mac] = tv.mac
            it[K.model] = tv.model
        }
    }

    suspend fun clearTv() {
        ds.edit {
            it.remove(K.ip)
            it.remove(K.psk)
            it.remove(K.mac)
            it.remove(K.model)
        }
    }

    suspend fun saveAppearance(a: Appearance) {
        ds.edit {
            it[K.preset] = a.preset.name
            it[K.accent] = a.accent
            it[K.rounded] = a.rounded
            it[K.bg] = a.background.name
            it[K.scale] = a.buttonScale
            it[K.spacing] = a.spacing
            it[K.haptics] = a.haptics
        }
    }

    suspend fun saveLayout(l: LayoutConfig) {
        ds.edit { it[K.layout] = l.toJson() }
    }

    suspend fun saveNamed(list: List<NamedLayout>) {
        ds.edit { it[K.named] = NamedLayout.listToJson(list) }
    }
}
