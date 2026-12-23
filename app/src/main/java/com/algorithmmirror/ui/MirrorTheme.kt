package com.algorithmmirror.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import android.provider.Settings

internal object StudyStyle {
    val inset = 14.dp
    val gap = 8.dp
    val panel = RoundedCornerShape(16.dp)
    val touch = 48.dp
    const val quickMs = 180
    val heading @Composable get() = MaterialTheme.typography.titleMedium
    val caption @Composable get() = MaterialTheme.typography.bodyMedium
    val active @Composable get() = MaterialTheme.colorScheme.primary
    val warning @Composable get() = MaterialTheme.colorScheme.secondary
}

/** 系统开启「移除动画」时，所有结构状态切换改为瞬时，避免眩晕。 */
internal val LocalReduceMotion = staticCompositionLocalOf { false }

@Composable
private fun systemReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
}

@Composable
internal fun motionColor(target: Color): Color {
    val reduce = LocalReduceMotion.current
    return animateColorAsState(target, tween(if (reduce) 0 else StudyStyle.quickMs), label = "cell").value
}

internal val Ink = Color(0xFF0B111A)
internal val Panel = Color(0xFF131D2A)
internal val Divider = Color(0xFF2C3A4D)
internal val PrimaryText = Color(0xFFF0F5FB)
internal val SecondaryText = Color(0xFFABBBD0)
internal val Mint = Color(0xFF6BE6C4)
internal val MintPanel = Color(0xFF193A37)
internal val Amber = Color(0xFFFFCA79)
internal val Coral = Color(0xFFFFA8A8)

@Composable
internal fun MirrorTheme(content: @Composable () -> Unit) {
    val reduceMotion = systemReduceMotion()
    CompositionLocalProvider(LocalReduceMotion provides reduceMotion) {
        MaterialTheme(
            colorScheme = darkColorScheme(
                primary = Mint,
                onPrimary = Ink,
                primaryContainer = MintPanel,
                onPrimaryContainer = Mint,
                secondary = Amber,
                secondaryContainer = MintPanel,
                onSecondaryContainer = Mint,
                background = Ink,
                onBackground = PrimaryText,
                surface = Panel,
                onSurface = PrimaryText,
                onSurfaceVariant = SecondaryText,
                outline = Divider,
                error = Coral,
            ),
            content = content,
        )
    }
}

@Composable
internal fun WorkPanel(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Panel,
        shape = StudyStyle.panel,
    ) {
        Column(Modifier.padding(StudyStyle.inset), content = content)
    }
}
