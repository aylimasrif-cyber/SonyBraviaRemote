package com.bravia.remote.model

import org.json.JSONArray
import org.json.JSONObject

enum class ThemePreset(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    MINIMAL("Minimal"),
    FUTURISTIC("Futuristic");

    companion object {
        fun from(name: String?): ThemePreset = entries.firstOrNull { it.name == name } ?: DARK
    }
}

enum class BgStyle(val label: String) {
    SOLID("Solid"),
    GRADIENT("Gradient"),
    GLOW("Glow");

    companion object {
        fun from(name: String?): BgStyle = entries.firstOrNull { it.name == name } ?: GRADIENT
    }
}

data class Appearance(
    val preset: ThemePreset = ThemePreset.DARK,
    /** ARGB colour, 0 = use the preset's own accent. */
    val accent: Int = 0,
    val rounded: Boolean = true,
    val background: BgStyle = BgStyle.GRADIENT,
    val buttonScale: Float = 1f,
    val spacing: Float = 10f,
    val haptics: Boolean = true,
)

fun keyId(key: Key) = "k_${key.name}"
fun appId(shortcut: AppShortcut) = "a_${shortcut.name}"
const val APPS_MENU_ID = "a_APPS_MENU"

object Sections {
    const val APPS = "apps"
    const val NAV = "nav"
    const val DPAD = "dpad"
    const val CHVOL = "chvol"
    const val MEDIA = "media"
    const val EXTRAS = "extras"
    const val NUMBERS = "numbers"

    val defaultOrder = listOf(APPS, NAV, DPAD, CHVOL, MEDIA, EXTRAS, NUMBERS)

    val titles = mapOf(
        APPS to "App shortcuts",
        NAV to "Back, Home, Menu, Exit",
        DPAD to "Navigation pad",
        CHVOL to "Channel, mute & volume",
        MEDIA to "Media controls",
        EXTRAS to "Input, info, guide & more",
        NUMBERS to "Number pad",
    )

    /** Buttons that can be hidden individually: id to label. */
    val buttons: Map<String, List<Pair<String, String>>> = mapOf(
        APPS to (AppShortcut.entries.map { appId(it) to it.label } + (APPS_MENU_ID to "Apps menu")),
        NAV to listOf(Key.BACK, Key.HOME, Key.MENU, Key.EXIT).map { keyId(it) to it.label },
        DPAD to emptyList(),
        CHVOL to listOf(Key.CH_UP, Key.CH_DOWN, Key.MUTE, Key.VOL_UP, Key.VOL_DOWN).map { keyId(it) to it.label },
        MEDIA to listOf(Key.REWIND, Key.PLAY, Key.PAUSE, Key.FFWD, Key.PREV, Key.STOP, Key.NEXT)
            .map { keyId(it) to it.label },
        EXTRAS to listOf(Key.INPUT, Key.INFO, Key.GUIDE, Key.SETTINGS, Key.SUBTITLE, Key.AUDIO)
            .map { keyId(it) to it.label },
        NUMBERS to emptyList(),
    )
}

data class LayoutConfig(
    val order: List<String> = Sections.defaultOrder,
    val hiddenSections: Set<String> = emptySet(),
    val hiddenButtons: Set<String> = emptySet(),
) {
    fun sectionVisible(id: String) = id !in hiddenSections
    fun buttonVisible(id: String) = id !in hiddenButtons

    fun toJsonObject(): JSONObject = JSONObject()
        .put("order", JSONArray(order))
        .put("hs", JSONArray(hiddenSections.toList()))
        .put("hb", JSONArray(hiddenButtons.toList()))

    fun toJson(): String = toJsonObject().toString()

    companion object {
        private fun JSONArray?.strings(): List<String> =
            if (this == null) emptyList() else (0 until length()).map { getString(it) }

        fun fromJsonObject(o: JSONObject): LayoutConfig {
            val stored = o.optJSONArray("order").strings().filter { it in Sections.defaultOrder }.distinct()
            val order = stored + Sections.defaultOrder.filter { it !in stored }
            return LayoutConfig(
                order = order,
                hiddenSections = o.optJSONArray("hs").strings().toSet(),
                hiddenButtons = o.optJSONArray("hb").strings().toSet(),
            )
        }

        fun fromJson(json: String?): LayoutConfig {
            if (json.isNullOrBlank()) return LayoutConfig()
            return try {
                fromJsonObject(JSONObject(json))
            } catch (e: Exception) {
                LayoutConfig()
            }
        }
    }
}

data class NamedLayout(val name: String, val layout: LayoutConfig) {
    companion object {
        fun listToJson(list: List<NamedLayout>): String {
            val arr = JSONArray()
            list.forEach { arr.put(JSONObject().put("name", it.name).put("layout", it.layout.toJsonObject())) }
            return arr.toString()
        }

        fun listFromJson(json: String?): List<NamedLayout> {
            if (json.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(json)
                (0 until arr.length()).map {
                    val o = arr.getJSONObject(it)
                    NamedLayout(o.getString("name"), LayoutConfig.fromJsonObject(o.getJSONObject("layout")))
                }
            } catch (e: Exception) {
                emptyList()
            }
        }
    }
}
