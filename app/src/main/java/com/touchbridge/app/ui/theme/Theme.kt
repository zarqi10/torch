package com.touchbridge.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val TbBg = Color(0xFF0B0F14)
val TbSurface = Color(0xFF121821)
val TbSurfaceVariant = Color(0xFF1A222E)
val TbAccent = Color(0xFF00E5A0)
val TbSecondary = Color(0xFF38BDF8)
val TbWarning = Color(0xFFFFB020)
val TbDanger = Color(0xFFFF5252)
val TbTextPrimary = Color(0xFFF1F5F9)
val TbTextSecondary = Color(0xFF94A3B8)

private val DarkPalette = darkColorScheme(
    primary = TbAccent,
    onPrimary = Color(0xFF062318),
    secondary = TbSecondary,
    onSecondary = Color(0xFF061E2C),
    background = TbBg,
    onBackground = TbTextPrimary,
    surface = TbSurface,
    onSurface = TbTextPrimary,
    surfaceVariant = TbSurfaceVariant,
    onSurfaceVariant = TbTextSecondary,
    error = TbDanger,
    onError = Color.White
)

private val TbTypography = Typography(
    headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TbTextPrimary),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = TbTextPrimary),
    bodyMedium = TextStyle(fontSize = 14.sp, color = TbTextPrimary),
    bodySmall = TextStyle(fontSize = 12.sp, color = TbTextSecondary),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun TouchBridgeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkPalette,
        typography = TbTypography,
        content = content
    )
}
