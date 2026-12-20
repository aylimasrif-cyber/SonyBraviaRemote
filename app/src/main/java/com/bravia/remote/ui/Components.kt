package com.bravia.remote.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Press handling for remote keys. A normal tap fires on release (so scrolling the screen never
 * presses keys by accident). With [repeat], holding the key fires it repeatedly.
 */
fun Modifier.remotePress(
    repeat: Boolean = false,
    repeatAt: (Offset) -> Boolean = { true },
    onPressState: (Boolean, Offset) -> Unit = { _, _ -> },
    onFire: (Offset) -> Unit,
): Modifier = composed {
    val fire by rememberUpdatedState(onFire)
    val state by rememberUpdatedState(onPressState)
    val scope = rememberCoroutineScope()
    pointerInput(repeat) {
        var repeating = false
        detectTapGestures(
            onPress = { off ->
                repeating = false
                state(true, off)
                val job = if (repeat && repeatAt(off)) {
                    scope.launch {
                        delay(450)
                        repeating = true
                        while (isActive) {
                            fire(off)
                            delay(110)
                        }
                    }
                } else {
                    null
                }
                try {
                    tryAwaitRelease()
                } finally {
                    job?.cancel()
                    state(false, off)
                }
            },
            onTap = { off -> if (!repeating) fire(off) },
        )
    }
}

@Composable
fun RemoteButton(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    repeat: Boolean = false,
    accent: Boolean = false,
    shape: Shape? = null,
    onClick: () -> Unit,
    content: @Composable BoxScope.(Color) -> Unit,
) {
    val rc = LocalRemote.current
    val ap = LocalAppearance.current
    val haptic = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }
    val sh = shape ?: cornerShape(ap)
    val base = if (accent) rc.accent else rc.surface
    val target = if (pressed) (if (accent) rc.accent.copy(alpha = 0.75f) else rc.surfacePressed) else base
    val fill by animateColorAsState(target, tween(90), label = "fill")
    val scale by animateFloatAsState(
        if (pressed) 0.95f else 1f,
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "scale",
    )
    val contentColor = if (accent) rc.onAccent else rc.onSurface
    Box(
        modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.38f
            }
            .clip(sh)
            .background(fill)
            .border(1.dp, rc.outline, sh)
            .remotePress(repeat = repeat, onPressState = { p, _ -> pressed = p }) {
                if (ap.haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        content(contentColor)
    }
}

@Composable
fun KeyIcon(icon: ImageVector, color: Color, size: Dp = 24.dp) {
    Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(size))
}

@Composable
fun KeyText(text: String, color: Color) {
    Text(text, color = color, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
}

@Composable
fun StatusDot(color: Color, size: Dp = 10.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(color))
}

/** A themed card used by the settings-style screens. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val rc = LocalRemote.current
    val ap = LocalAppearance.current
    val shape = cornerShape(ap, 20.dp)
    Column(
        modifier
            .clip(shape)
            .background(rc.surface)
            .border(1.dp, rc.outline, shape)
            .padding(16.dp),
    ) {
        if (title != null) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = rc.onSurface,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }
        content()
    }
}
