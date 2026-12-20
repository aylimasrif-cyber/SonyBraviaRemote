package com.bravia.remote.ui

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.bravia.remote.model.Appearance
import com.bravia.remote.model.BgStyle
import com.bravia.remote.model.ThemePreset

@Immutable
data class RemoteColors(
    val bg: Color,
    val bgTop: Color,
    val surface: Color,
    val surfacePressed: Color,
    val onSurface: Color,
    val muted: Color,
    val outline: Color,
    val accent: Color,
    val onAccent: Color,
    val light: Boolean,
)

val LocalRemote = staticCompositionLocalOf<RemoteColors> { error("RemoteColors not provided") }
val LocalAppearance = staticCompositionLocalOf { Appearance() }

fun remoteColors(a: Appearance): RemoteColors {
    val defaultAccent = when (a.preset) {
        ThemePreset.DARK -> Color(0xFF8C9EFF)
        ThemePreset.LIGHT -> Color(0xFF3F51B5)
        ThemePreset.MINIMAL -> Color(0xFF222222)
        ThemePreset.FUTURISTIC -> Color(0xFF4DD0FF)
    }
    val accent = if (a.accent != 0) Color(a.accent) else defaultAccent
    val onAccent = if (accent.luminance() > 0.5f) Color.Black else Color.White
    return when (a.preset) {
        ThemePreset.DARK -> RemoteColors(
            bg = Color(0xFF0D0E11), bgTop = Color(0xFF1B1D26),
            surface = Color(0xFF1B1D22), surfacePressed = Color(0xFF2B2E37),
            onSurface = Color(0xFFEDEEF2), muted = Color(0xFF8B8F9A), outline = Color(0xFF2C2F37),
            accent = accent, onAccent = onAccent, light = false,
        )
        ThemePreset.LIGHT -> RemoteColors(
            bg = Color(0xFFF2F0EB), bgTop = Color(0xFFFFFFFF),
            surface = Color(0xFFFFFFFF), surfacePressed = Color(0xFFE6E3DC),
            onSurface = Color(0xFF1B1C1F), muted = Color(0xFF6F7280), outline = Color(0xFFDAD7CF),
            accent = accent, onAccent = onAccent, light = true,
        )
        ThemePreset.MINIMAL -> RemoteColors(
            bg = Color(0xFFFAFAFA), bgTop = Color(0xFFFFFFFF),
            surface = Color.Transparent, surfacePressed = Color(0x14000000),
            onSurface = Color(0xFF111111), muted = Color(0xFF777777), outline = Color(0xFFCFCFCF),
            accent = accent, onAccent = onAccent, light = true,
        )
        ThemePreset.FUTURISTIC -> RemoteColors(
            bg = Color(0xFF04060E), bgTop = Color(0xFF0B1431),
            surface = Color(0x331C2A55), surfacePressed = Color(0x553A5BC0),
            onSurface = Color(0xFFE8F1FF), muted = Color(0xFF7F93B8), outline = accent.copy(alpha = 0.35f),
            accent = accent, onAccent = onAccent, light = false,
        )
    }
}

fun RemoteColors.backgroundBrush(style: BgStyle): Brush = when (style) {
    BgStyle.SOLID -> SolidColor(bg)
    BgStyle.GRADIENT -> Brush.verticalGradient(listOf(bgTop, bg))
    BgStyle.GLOW -> Brush.radialGradient(
        colors = listOf(accent.copy(alpha = 0.30f), bg),
        center = Offset(540f, 120f),
        radius = 1500f,
    )
}

fun cornerShape(a: Appearance, radius: Dp = 18.dp): Shape =
    if (a.rounded) RoundedCornerShape(radius) else RoundedCornerShape(3.dp)

@Composable
fun BraviaTheme(a: Appearance, content: @Composable () -> Unit) {
    val rc = remember(a.preset, a.accent) { remoteColors(a) }
    val scheme = if (rc.light) {
        lightColorScheme(
            primary = rc.accent, onPrimary = rc.onAccent,
            background = rc.bg, onBackground = rc.onSurface,
            surface = rc.bg, onSurface = rc.onSurface,
            surfaceVariant = rc.surface, onSurfaceVariant = rc.muted,
            outline = rc.outline,
            secondaryContainer = rc.accent.copy(alpha = 0.2f), onSecondaryContainer = rc.onSurface,
        )
    } else {
        darkColorScheme(
            primary = rc.accent, onPrimary = rc.onAccent,
            background = rc.bg, onBackground = rc.onSurface,
            surface = rc.bg, onSurface = rc.onSurface,
            surfaceVariant = rc.surface, onSurfaceVariant = rc.muted,
            outline = rc.outline,
            secondaryContainer = rc.accent.copy(alpha = 0.2f), onSecondaryContainer = rc.onSurface,
        )
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = rc.light
            controller.isAppearanceLightNavigationBars = rc.light
        }
    }
    CompositionLocalProvider(LocalRemote provides rc, LocalAppearance provides a) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
