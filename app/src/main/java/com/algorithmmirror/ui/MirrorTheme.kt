package com.algorithmmirror.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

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
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Mint,
            onPrimary = Ink,
            primaryContainer = MintPanel,
            onPrimaryContainer = Mint,
            secondary = Amber,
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

@Composable
internal fun WorkPanel(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Panel,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, Divider),
    ) {
        Column(Modifier.padding(16.dp), content = content)
    }
}
