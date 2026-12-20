package com.bravia.remote.model

private const val BASIC = "AAAAAQAAAAEAAAA"

/** Fallback IRCC code for the digit keys (Num1 = index 0 ... Num9 = 8, Num0 = 9). */
internal fun numCode(digit: Int): String {
    val index = if (digit == 0) 9 else digit - 1
    return BASIC + "ABCDEFGHIJ"[index] + "Aw=="
}

/**
 * A remote key. [aliases] are the names the TV may use for the key in its own remote-controller
 * code list (getRemoteControllerInfo). [fallback] is the widely documented Sony IRCC code, only used
 * when the TV does not provide its own list - such keys are shown as "unverified".
 */
enum class Key(val label: String, val aliases: List<String>, val fallback: String?) {
    POWER("Power", listOf("TvPower", "Power"), "AAAAAQAAAAEAAAAVAw=="),
    POWER_OFF("Power off", listOf("PowerOff"), "AAAAAQAAAAEAAAAvAw=="),
    POWER_ON("Power on", listOf("WakeUp", "PowerOn"), "AAAAAQAAAAEAAAAuAw=="),

    VOL_UP("Volume +", listOf("VolumeUp"), "AAAAAQAAAAEAAAASAw=="),
    VOL_DOWN("Volume -", listOf("VolumeDown"), "AAAAAQAAAAEAAAATAw=="),
    MUTE("Mute", listOf("Mute"), "AAAAAQAAAAEAAAAUAw=="),
    CH_UP("Channel +", listOf("ChannelUp"), "AAAAAQAAAAEAAAAQAw=="),
    CH_DOWN("Channel -", listOf("ChannelDown"), "AAAAAQAAAAEAAAARAw=="),

    NUM0("0", listOf("Num0"), numCode(0)),
    NUM1("1", listOf("Num1"), numCode(1)),
    NUM2("2", listOf("Num2"), numCode(2)),
    NUM3("3", listOf("Num3"), numCode(3)),
    NUM4("4", listOf("Num4"), numCode(4)),
    NUM5("5", listOf("Num5"), numCode(5)),
    NUM6("6", listOf("Num6"), numCode(6)),
    NUM7("7", listOf("Num7"), numCode(7)),
    NUM8("8", listOf("Num8"), numCode(8)),
    NUM9("9", listOf("Num9"), numCode(9)),

    UP("Up", listOf("Up"), "AAAAAQAAAAEAAAB0Aw=="),
    DOWN("Down", listOf("Down"), "AAAAAQAAAAEAAAB1Aw=="),
    LEFT("Left", listOf("Left"), "AAAAAQAAAAEAAAA0Aw=="),
    RIGHT("Right", listOf("Right"), "AAAAAQAAAAEAAAAzAw=="),
    OK("OK", listOf("Confirm"), "AAAAAQAAAAEAAABlAw=="),

    BACK("Back / Return", listOf("Return"), "AAAAAgAAAJcAAAAjAw=="),
    HOME("Home", listOf("Home"), "AAAAAQAAAAEAAABgAw=="),
    MENU("Menu", listOf("Menu", "Options"), "AAAAAgAAAJcAAAA2Aw=="),
    EXIT("Exit", listOf("Exit"), "AAAAAQAAAAEAAABjAw=="),
    INPUT("Input", listOf("Input"), "AAAAAQAAAAEAAAAlAw=="),
    SETTINGS("Settings", listOf("Settings"), null),
    INFO("Info", listOf("Display"), "AAAAAQAAAAEAAAA6Aw=="),
    GUIDE("Guide", listOf("EPG"), "AAAAAgAAAKQAAABbAw=="),

    PLAY("Play", listOf("Play"), "AAAAAgAAAJcAAAAaAw=="),
    PAUSE("Pause", listOf("Pause"), "AAAAAgAAAJcAAAAZAw=="),
    STOP("Stop", listOf("Stop"), "AAAAAgAAAJcAAAAYAw=="),
    FFWD("Fast forward", listOf("Forward"), "AAAAAgAAAJcAAAAcAw=="),
    REWIND("Rewind", listOf("Rewind"), "AAAAAgAAAJcAAAAbAw=="),
    NEXT("Next", listOf("Next"), "AAAAAgAAAJcAAAAdAw=="),
    PREV("Previous", listOf("Prev"), "AAAAAgAAAJcAAAAeAw=="),
    SUBTITLE("Subtitle", listOf("SubTitle"), "AAAAAgAAAJcAAAAoAw=="),
    AUDIO("Audio", listOf("Audio"), "AAAAAQAAAAEAAAAXAw=="),

    NETFLIX("Netflix", listOf("Netflix"), "AAAAAgAAABoAAAB8Aw==");

    companion object {
        val digits: List<Key> = listOf(NUM0, NUM1, NUM2, NUM3, NUM4, NUM5, NUM6, NUM7, NUM8, NUM9)
    }
}

enum class KeyStatus {
    /** The TV's own code list contains this key. */
    SUPPORTED,

    /** The TV gave no code list; Sony's documented code is used but not confirmed. */
    UNVERIFIED,

    /** The TV's code list lacks this key, or no known code exists. */
    UNSUPPORTED,
}

data class TvApp(val title: String, val uri: String)

/** A launcher tile. [titles] are matched against the TV's application list. */
enum class AppShortcut(val label: String, val titles: List<String>, val fallbackKey: Key?) {
    YOUTUBE("YouTube", listOf("YouTube"), null),
    NETFLIX("Netflix", listOf("Netflix"), Key.NETFLIX),
    PRIME("Prime Video", listOf("Prime Video", "Amazon Prime Video", "Amazon Video", "Amazon"), null),
    DISNEY("Disney+", listOf("Disney+", "Disney Plus"), null),
}

data class Capabilities(
    val codes: Map<Key, String> = emptyMap(),
    val statuses: Map<Key, KeyStatus> = emptyMap(),
    /** true when the code list came from the TV itself. */
    val listFromTv: Boolean = false,
    val listSize: Int = 0,
    val apps: List<TvApp> = emptyList(),
    /** null = not checked yet. */
    val appsSupported: Boolean? = null,
    val appsNote: String = "",
) {
    fun keyEnabled(key: Key): Boolean = (statuses[key] ?: KeyStatus.UNSUPPORTED) != KeyStatus.UNSUPPORTED

    fun appFor(shortcut: AppShortcut): TvApp? = AppMatcher.find(apps, shortcut.titles)

    fun shortcutEnabled(shortcut: AppShortcut): Boolean =
        appFor(shortcut) != null || (shortcut.fallbackKey?.let { keyEnabled(it) } ?: false)
}

object AppMatcher {
    fun find(apps: List<TvApp>, titles: List<String>): TvApp? {
        for (t in titles) apps.firstOrNull { it.title.equals(t, ignoreCase = true) }?.let { return it }
        for (t in titles) apps.firstOrNull { it.title.contains(t, ignoreCase = true) }?.let { return it }
        return null
    }
}

object CapabilityResolver {
    /**
     * @param tvList name -> IRCC code as reported by the TV, or null when the TV could not provide it.
     */
    fun resolve(tvList: Map<String, String>?): Pair<Map<Key, String>, Map<Key, KeyStatus>> {
        val codes = LinkedHashMap<Key, String>()
        val statuses = LinkedHashMap<Key, KeyStatus>()
        val lower = tvList?.mapKeys { it.key.lowercase() }
        for (key in Key.entries) {
            if (lower != null) {
                val hit = key.aliases.firstNotNullOfOrNull { lower[it.lowercase()] }
                if (hit != null) {
                    codes[key] = hit
                    statuses[key] = KeyStatus.SUPPORTED
                } else {
                    statuses[key] = KeyStatus.UNSUPPORTED
                }
            } else {
                val fb = key.fallback
                if (fb != null) {
                    codes[key] = fb
                    statuses[key] = KeyStatus.UNVERIFIED
                } else {
                    statuses[key] = KeyStatus.UNSUPPORTED
                }
            }
        }
        return codes to statuses
    }
}
