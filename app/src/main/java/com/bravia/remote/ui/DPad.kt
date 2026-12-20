package com.bravia.remote.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.onSizeChanged
import com.bravia.remote.model.Key
import kotlin.math.abs
import kotlin.math.hypot

/** Zones of the pad. */
private enum class Zone(val key: Key) { UP(Key.UP), RIGHT(Key.RIGHT), DOWN(Key.DOWN), LEFT(Key.LEFT), OK(Key.OK) }

private fun zoneAt(offset: Offset, size: IntSize): Zone? {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val dx = offset.x - cx
    val dy = offset.y - cy
    val radius = size.width / 2f
    val dist = hypot(dx, dy)
    if (dist > radius) return null
    if (dist < radius * 0.36f) return Zone.OK
    return if (abs(dx) > abs(dy)) {
        if (dx > 0) Zone.RIGHT else Zone.LEFT
    } else {
        if (dy > 0) Zone.DOWN else Zone.UP
    }
}

@Composable
fun DPad(
    size: Dp,
    enabled: (Key) -> Boolean,
    onKey: (Key) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rc = LocalRemote.current
    val ap = LocalAppearance.current
    val haptic = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf<Zone?>(null) }
    var box by remember { mutableStateOf(IntSize.Zero) }

    Box(
        modifier
            .size(size)
            .onSizeChanged { box = it }
            .remotePress(
                repeat = true,
                repeatAt = { off -> zoneAt(off, box).let { it != null && it != Zone.OK } },
                onPressState = { down, off -> pressed = if (down) zoneAt(off, box) else null },
            ) { off ->
                val zone = zoneAt(off, box)
                if (zone != null) {
                    if (ap.haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onKey(zone.key)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size)) {
            val r = this.size.width / 2f
            val center = Offset(r, r)
            drawCircle(rc.surface, radius = r, center = center)
            drawCircle(rc.outline, radius = r - 0.5f, center = center, style = Stroke(width = 2f))
            // Highlight the pressed wedge.
            val sweepStart = when (pressed) {
                Zone.UP -> -135f
                Zone.RIGHT -> -45f
                Zone.DOWN -> 45f
                Zone.LEFT -> 135f
                else -> null
            }
            if (sweepStart != null) {
                drawArc(
                    color = rc.surfacePressed,
                    startAngle = sweepStart,
                    sweepAngle = 90f,
                    useCenter = true,
                    topLeft = Offset.Zero,
                    size = Size(this.size.width, this.size.height),
                )
            }
            // Diagonal separators between the four wedges.
            val inner = r * 0.36f
            val dir = r * 0.7071f
            val sep = r * 0.2546f
            for ((sx, sy) in listOf(1f to 1f, 1f to -1f, -1f to 1f, -1f to -1f)) {
                drawLine(
                    color = rc.outline,
                    start = Offset(center.x + sx * sep, center.y + sy * sep),
                    end = Offset(center.x + sx * dir, center.y + sy * dir),
                    strokeWidth = 2f,
                )
            }
            // Centre button.
            val okColor = if (pressed == Zone.OK) rc.accent.copy(alpha = 0.75f) else rc.accent
            drawCircle(okColor, radius = inner, center = center)
        }

        val arrowSize = size * 0.15f
        val offsetFromEdge = size * 0.07f
        ArrowIcon(Zone.UP, enabled(Key.UP), arrowSize, Modifier.align(Alignment.TopCenter), offsetFromEdge)
        ArrowIcon(Zone.DOWN, enabled(Key.DOWN), arrowSize, Modifier.align(Alignment.BottomCenter), offsetFromEdge)
        ArrowIcon(Zone.LEFT, enabled(Key.LEFT), arrowSize, Modifier.align(Alignment.CenterStart), offsetFromEdge)
        ArrowIcon(Zone.RIGHT, enabled(Key.RIGHT), arrowSize, Modifier.align(Alignment.CenterEnd), offsetFromEdge)
        Text(
            "OK",
            color = rc.onAccent,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.alpha(if (enabled(Key.OK)) 1f else 0.4f),
        )
    }
}

@Composable
private fun ArrowIcon(zone: Zone, enabled: Boolean, iconSize: Dp, modifier: Modifier, edge: Dp) {
    val rc = LocalRemote.current
    val icon = when (zone) {
        Zone.UP -> Icons.Rounded.KeyboardArrowUp
        Zone.DOWN -> Icons.Rounded.KeyboardArrowDown
        Zone.LEFT -> Icons.Rounded.KeyboardArrowLeft
        else -> Icons.Rounded.KeyboardArrowRight
    }
    Box(modifier.padding(edge).alpha(if (enabled) 1f else 0.35f)) {
        KeyIcon(icon, rc.onSurface, iconSize)
    }
}
