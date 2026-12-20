package com.bravia.remote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bravia.remote.model.Appearance
import com.bravia.remote.model.BgStyle
import com.bravia.remote.model.LayoutConfig
import com.bravia.remote.model.NamedLayout
import com.bravia.remote.model.Sections
import com.bravia.remote.model.ThemePreset

private val swatches = listOf(
    0 to Color(0xFF9E9E9E), // 0 = the theme's own accent
    0xFF8C9EFF.toInt() to Color(0xFF8C9EFF),
    0xFF4DD0FF.toInt() to Color(0xFF4DD0FF),
    0xFF3DDC84.toInt() to Color(0xFF3DDC84),
    0xFFFFB300.toInt() to Color(0xFFFFB300),
    0xFFFF7043.toInt() to Color(0xFFFF7043),
    0xFFFF5252.toInt() to Color(0xFFFF5252),
    0xFFE040FB.toInt() to Color(0xFFE040FB),
)

@Composable
fun CustomizeScreen(
    appearance: Appearance,
    layout: LayoutConfig,
    named: List<NamedLayout>,
    onAppearance: (Appearance) -> Unit,
    onLayout: (LayoutConfig) -> Unit,
    onRestoreDefault: () -> Unit,
    onSaveNamed: (String) -> Unit,
    onApplyNamed: (NamedLayout) -> Unit,
    onDeleteNamed: (NamedLayout) -> Unit,
) {
    val rc = LocalRemote.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            "Style",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = rc.onSurface,
            modifier = Modifier.padding(top = 12.dp),
        )

        Panel(Modifier.fillMaxWidth(), title = "Theme") {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemePreset.entries.forEach { p ->
                    FilterChip(
                        selected = appearance.preset == p,
                        onClick = { onAppearance(appearance.copy(preset = p)) },
                        label = { Text(p.label) },
                    )
                }
            }
            Label("Accent colour")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                swatches.forEach { (value, color) ->
                    val selected = appearance.accent == value
                    Box(
                        Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(if (selected) 3.dp else 1.dp, if (selected) rc.onSurface else rc.outline, CircleShape)
                            .clickable { onAppearance(appearance.copy(accent = value)) },
                    )
                }
            }
            Text("The grey swatch uses the theme's own accent.", color = rc.muted, style = MaterialTheme.typography.bodySmall)
        }

        Panel(Modifier.fillMaxWidth(), title = "Buttons & background") {
            Label("Button shape", first = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(appearance.rounded, { onAppearance(appearance.copy(rounded = true)) }, { Text("Rounded") })
                FilterChip(!appearance.rounded, { onAppearance(appearance.copy(rounded = false)) }, { Text("Square") })
            }
            Label("Background")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BgStyle.entries.forEach { b ->
                    FilterChip(appearance.background == b, { onAppearance(appearance.copy(background = b)) }, { Text(b.label) })
                }
            }
            Label("Button size")
            var scale by remember(appearance.buttonScale) { mutableFloatStateOf(appearance.buttonScale) }
            Slider(
                value = scale,
                onValueChange = { scale = it },
                onValueChangeFinished = { onAppearance(appearance.copy(buttonScale = scale)) },
                valueRange = 0.8f..1.25f,
            )
            Label("Spacing")
            var gap by remember(appearance.spacing) { mutableFloatStateOf(appearance.spacing) }
            Slider(
                value = gap,
                onValueChange = { gap = it },
                onValueChangeFinished = { onAppearance(appearance.copy(spacing = gap)) },
                valueRange = 4f..20f,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Haptic feedback", color = rc.onSurface, modifier = Modifier.weight(1f))
                Switch(appearance.haptics, { onAppearance(appearance.copy(haptics = it)) })
            }
        }

        Panel(Modifier.fillMaxWidth(), title = "Layout") {
            Text(
                "Reorder or hide sections. Tap a section's name to hide single buttons inside it. " +
                    "Hiding only changes how the remote looks, never what the buttons do.",
                color = rc.muted,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(bottom = 6.dp),
            )
            layout.order.forEachIndexed { index, section ->
                SectionRow(
                    section = section,
                    index = index,
                    count = layout.order.size,
                    layout = layout,
                    onLayout = onLayout,
                )
            }
            Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onRestoreDefault) { Text("Restore default layout") }
            }
        }

        Panel(Modifier.fillMaxWidth(), title = "Saved layouts") {
            var name by rememberSaveable { mutableStateOf("") }
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name for the current layout") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = {
                    onSaveNamed(name)
                    name = ""
                },
                modifier = Modifier.padding(top = 8.dp),
            ) { Text("Save current layout") }
            named.forEach { n ->
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(n.name, color = rc.onSurface, modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                    TextButton(onClick = { onApplyNamed(n) }) { Text("Apply") }
                    IconButton(onClick = { onDeleteNamed(n) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete layout", tint = rc.muted)
                    }
                }
            }
            if (named.isEmpty()) {
                Text(
                    "No saved layouts yet.",
                    color = rc.muted,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
        Spacer(Modifier.size(8.dp))
    }
}

@Composable
private fun Label(text: String, first: Boolean = false) {
    Text(
        text,
        color = LocalRemote.current.muted,
        style = MaterialTheme.typography.labelLarge,
        modifier = Modifier.padding(top = if (first) 0.dp else 14.dp, bottom = 6.dp),
    )
}

@Composable
private fun SectionRow(
    section: String,
    index: Int,
    count: Int,
    layout: LayoutConfig,
    onLayout: (LayoutConfig) -> Unit,
) {
    val rc = LocalRemote.current
    var expanded by rememberSaveable(section) { mutableStateOf(false) }
    val buttons = Sections.buttons[section].orEmpty()
    val visible = layout.sectionVisible(section)

    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                Sections.titles[section] ?: section,
                color = if (visible) rc.onSurface else rc.muted,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .weight(1f)
                    .clickable(enabled = buttons.isNotEmpty()) { expanded = !expanded }
                    .padding(vertical = 10.dp),
            )
            IconButton(
                enabled = index > 0,
                onClick = { onLayout(layout.copy(order = layout.order.swap(index, index - 1))) },
            ) { Icon(Icons.Rounded.ArrowUpward, "Move up", tint = rc.muted) }
            IconButton(
                enabled = index < count - 1,
                onClick = { onLayout(layout.copy(order = layout.order.swap(index, index + 1))) },
            ) { Icon(Icons.Rounded.ArrowDownward, "Move down", tint = rc.muted) }
            Switch(
                checked = visible,
                onCheckedChange = {
                    onLayout(
                        layout.copy(
                            hiddenSections = if (it) layout.hiddenSections - section else layout.hiddenSections + section,
                        ),
                    )
                },
            )
        }
        if (expanded && buttons.isNotEmpty()) {
            Column(Modifier.padding(start = 12.dp, bottom = 6.dp)) {
                buttons.forEach { (id, label) ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(label, color = rc.onSurface, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(
                            checked = layout.buttonVisible(id),
                            onCheckedChange = {
                                onLayout(
                                    layout.copy(hiddenButtons = if (it) layout.hiddenButtons - id else layout.hiddenButtons + id),
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

private fun <T> List<T>.swap(a: Int, b: Int): List<T> {
    val m = toMutableList()
    val t = m[a]
    m[a] = m[b]
    m[b] = t
    return m
}
