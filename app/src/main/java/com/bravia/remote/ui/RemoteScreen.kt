package com.bravia.remote.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Input
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bravia.remote.Link
import com.bravia.remote.TvState
import com.bravia.remote.model.APPS_MENU_ID
import com.bravia.remote.model.AppShortcut
import com.bravia.remote.model.Appearance
import com.bravia.remote.model.Key
import com.bravia.remote.model.LayoutConfig
import com.bravia.remote.model.Sections
import com.bravia.remote.model.appId
import com.bravia.remote.model.keyId

/** One button of a grid-style section. */
private class Btn(
    val id: String,
    val icon: ImageVector? = null,
    val text: String? = null,
    val enabled: Boolean,
    val onClick: () -> Unit,
)

fun linkColor(link: Link): Color = when (link) {
    Link.ONLINE -> Color(0xFF3DDC84)
    Link.STANDBY -> Color(0xFFFFB300)
    Link.CONNECTING -> Color(0xFF64B5F6)
    Link.AUTH_ERROR, Link.UNREACHABLE -> Color(0xFFFF5252)
    Link.NONE -> Color(0xFF8B8F9A)
}

fun linkText(link: Link): String = when (link) {
    Link.NONE -> "No TV set up"
    Link.CONNECTING -> "Connecting..."
    Link.ONLINE -> "Connected"
    Link.STANDBY -> "Standby"
    Link.AUTH_ERROR -> "Key rejected"
    Link.UNREACHABLE -> "Not reachable"
}

@Composable
fun RemoteScreen(
    tv: TvState,
    layout: LayoutConfig,
    appearance: Appearance,
    onKey: (Key) -> Unit,
    onPower: () -> Unit,
    onShortcut: (AppShortcut) -> Unit,
    onOpenApps: () -> Unit,
    onOpenTv: () -> Unit,
) {
    val spacing = appearance.spacing.dp
    val unit = 56.dp * appearance.buttonScale
    val caps = tv.caps
    val configured = tv.ip.isNotBlank()

    fun keyBtn(key: Key, icon: ImageVector? = null, text: String? = null) =
        Btn(keyId(key), icon, text ?: if (icon == null) key.label else null, configured && caps.keyEnabled(key)) { onKey(key) }

    Column(Modifier.fillMaxSize()) {
        TopBar(tv, onPower, onOpenTv)
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(spacing * 1.4f),
        ) {
            for (section in layout.order) {
                if (!layout.sectionVisible(section)) continue
                when (section) {
                    Sections.APPS -> {
                        val items = AppShortcut.entries.map { sc ->
                            Btn(appId(sc), text = sc.label, enabled = configured && caps.shortcutEnabled(sc)) { onShortcut(sc) }
                        } + Btn(APPS_MENU_ID, icon = Icons.Rounded.Apps, enabled = true) { onOpenApps() }
                        ButtonGrid(items, layout, perRow = 5, height = unit, spacing = spacing, compactText = true)
                    }
                    Sections.NAV -> ButtonGrid(
                        listOf(
                            keyBtn(Key.BACK, Icons.AutoMirrored.Rounded.ArrowBack),
                            keyBtn(Key.HOME, Icons.Rounded.Home),
                            keyBtn(Key.MENU, Icons.Rounded.Menu),
                            keyBtn(Key.EXIT, Icons.Rounded.Close),
                        ),
                        layout, perRow = 4, height = unit, spacing = spacing,
                    )
                    Sections.DPAD -> Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        DPad(
                            size = 250.dp * appearance.buttonScale.coerceIn(0.85f, 1.2f),
                            enabled = { configured && caps.keyEnabled(it) },
                            onKey = onKey,
                        )
                    }
                    Sections.CHVOL -> ChannelVolume(tv, layout, unit, spacing, onKey)
                    Sections.MEDIA -> ButtonGrid(
                        listOf(
                            keyBtn(Key.REWIND, Icons.Rounded.FastRewind),
                            keyBtn(Key.PLAY, Icons.Rounded.PlayArrow),
                            keyBtn(Key.PAUSE, Icons.Rounded.Pause),
                            keyBtn(Key.FFWD, Icons.Rounded.FastForward),
                            keyBtn(Key.PREV, Icons.Rounded.SkipPrevious),
                            keyBtn(Key.STOP, Icons.Rounded.Stop),
                            keyBtn(Key.NEXT, Icons.Rounded.SkipNext),
                        ),
                        layout, perRow = 4, height = unit, spacing = spacing,
                    )
                    Sections.EXTRAS -> ButtonGrid(
                        listOf(
                            keyBtn(Key.INPUT, Icons.Rounded.Input),
                            keyBtn(Key.INFO, Icons.Rounded.Info),
                            keyBtn(Key.GUIDE, Icons.Rounded.GridView),
                            keyBtn(Key.SETTINGS, Icons.Rounded.Settings),
                            keyBtn(Key.SUBTITLE, Icons.Rounded.Subtitles),
                            keyBtn(Key.AUDIO, Icons.Rounded.Audiotrack),
                        ),
                        layout, perRow = 3, height = unit, spacing = spacing,
                    )
                    Sections.NUMBERS -> NumberPad(tv, unit, spacing, onKey)
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun TopBar(tv: TvState, onPower: () -> Unit, onOpenTv: () -> Unit) {
    val rc = LocalRemote.current
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClick = onOpenTv)
                .padding(vertical = 6.dp, horizontal = 4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusDot(linkColor(tv.link))
                Spacer(Modifier.size(8.dp))
                Text(
                    if (tv.ip.isBlank()) "Set up your TV" else tv.model.ifBlank { "Sony Bravia" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = rc.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                if (tv.ip.isBlank()) "Tap to connect" else "${linkText(tv.link)}  -  ${tv.ip}",
                style = MaterialTheme.typography.bodySmall,
                color = rc.muted,
                maxLines = 1,
            )
        }
        RemoteButton(
            Modifier.size(52.dp),
            accent = tv.link == Link.ONLINE,
            shape = androidx.compose.foundation.shape.CircleShape,
            onClick = onPower,
        ) { c -> KeyIcon(Icons.Rounded.PowerSettingsNew, c) }
    }
}

@Composable
private fun ButtonGrid(
    items: List<Btn>,
    layout: LayoutConfig,
    perRow: Int,
    height: Dp,
    spacing: Dp,
    compactText: Boolean = false,
) {
    val visible = items.filter { layout.buttonVisible(it.id) }
    if (visible.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
        for (row in visible.chunked(perRow)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                for (b in row) {
                    RemoteButton(Modifier.weight(1f).height(height), enabled = b.enabled, onClick = b.onClick) { c ->
                        if (b.icon != null) KeyIcon(b.icon, c) else
                            Text(
                                b.text ?: "",
                                color = c,
                                fontSize = if (compactText) 11.sp else 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                    }
                }
                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ChannelVolume(
    tv: TvState,
    layout: LayoutConfig,
    unit: Dp,
    spacing: Dp,
    onKey: (Key) -> Unit,
) {
    val rc = LocalRemote.current
    val caps = tv.caps
    val configured = tv.ip.isNotBlank()
    fun on(k: Key) = configured && caps.keyEnabled(k)

    val showCh = layout.buttonVisible(keyId(Key.CH_UP)) || layout.buttonVisible(keyId(Key.CH_DOWN))
    val showVol = layout.buttonVisible(keyId(Key.VOL_UP)) || layout.buttonVisible(keyId(Key.VOL_DOWN))
    val showMute = layout.buttonVisible(keyId(Key.MUTE))
    if (!showCh && !showVol && !showMute) return

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
        if (showCh) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing), horizontalAlignment = Alignment.CenterHorizontally) {
                if (layout.buttonVisible(keyId(Key.CH_UP))) {
                    RemoteButton(Modifier.fillMaxWidth().height(unit * 1.15f), enabled = on(Key.CH_UP), repeat = true, onClick = { onKey(Key.CH_UP) }) { c ->
                        KeyIcon(Icons.Rounded.KeyboardArrowUp, c, 30.dp)
                    }
                }
                Text("CH", color = rc.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                if (layout.buttonVisible(keyId(Key.CH_DOWN))) {
                    RemoteButton(Modifier.fillMaxWidth().height(unit * 1.15f), enabled = on(Key.CH_DOWN), repeat = true, onClick = { onKey(Key.CH_DOWN) }) { c ->
                        KeyIcon(Icons.Rounded.KeyboardArrowDown, c, 30.dp)
                    }
                }
            }
        }
        if (showMute) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                RemoteButton(Modifier.fillMaxWidth().height(unit), enabled = on(Key.MUTE), onClick = { onKey(Key.MUTE) }) { c ->
                    KeyIcon(Icons.Rounded.VolumeOff, c)
                }
            }
        }
        if (showVol) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing), horizontalAlignment = Alignment.CenterHorizontally) {
                if (layout.buttonVisible(keyId(Key.VOL_UP))) {
                    RemoteButton(Modifier.fillMaxWidth().height(unit * 1.15f), enabled = on(Key.VOL_UP), repeat = true, onClick = { onKey(Key.VOL_UP) }) { c ->
                        KeyIcon(Icons.Rounded.KeyboardArrowUp, c, 30.dp)
                    }
                }
                Text("VOL", color = rc.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                if (layout.buttonVisible(keyId(Key.VOL_DOWN))) {
                    RemoteButton(Modifier.fillMaxWidth().height(unit * 1.15f), enabled = on(Key.VOL_DOWN), repeat = true, onClick = { onKey(Key.VOL_DOWN) }) { c ->
                        KeyIcon(Icons.Rounded.KeyboardArrowDown, c, 30.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun NumberPad(tv: TvState, unit: Dp, spacing: Dp, onKey: (Key) -> Unit) {
    val configured = tv.ip.isNotBlank()
    val rows = listOf(
        listOf(Key.NUM1, Key.NUM2, Key.NUM3),
        listOf(Key.NUM4, Key.NUM5, Key.NUM6),
        listOf(Key.NUM7, Key.NUM8, Key.NUM9),
    )
    Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
        for (r in rows) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                for (k in r) NumberKey(k, configured && tv.caps.keyEnabled(k), unit, onKey)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing)) {
            Spacer(Modifier.weight(1f))
            NumberKey(Key.NUM0, configured && tv.caps.keyEnabled(Key.NUM0), unit, onKey)
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.NumberKey(key: Key, enabled: Boolean, unit: Dp, onKey: (Key) -> Unit) {
    RemoteButton(Modifier.weight(1f).height(unit), enabled = enabled, onClick = { onKey(key) }) { c ->
        Text(key.label, color = c, fontSize = 20.sp, fontWeight = FontWeight.Medium)
    }
}
