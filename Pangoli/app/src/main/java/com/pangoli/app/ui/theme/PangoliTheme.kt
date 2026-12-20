package com.pangoli.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.pangoli.app.R
import com.pangoli.app.data.ThemeAccents

val PlusJakartaSans = FontFamily(
    Font(R.font.plus_jakarta_sans_regular, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans_medium, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans_semibold, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans_bold, FontWeight.Bold)
)

data class PangoliColors(
    val canvas: Color,
    val surface: Color,
    val border: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val accent: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val success: Color,
    val glassFill: Color,
    val glassBorder: Color,
    val reflectionBorder: Brush,
    val isDark: Boolean
)

fun buildPangoliColors(darkMode: Boolean, accentId: String): PangoliColors {
    val accentOpt = ThemeAccents.byId(accentId)
    val accent = Color(accentOpt.hex)
    val onAccent = if (accentOpt.darkTextOnAccent) Color(0xFF0B0B0B) else Color(0xFFFFFFFF)

    return if (darkMode) {
        PangoliColors(
            canvas = Color(0xFF0B0B0B),
            surface = Color(0xFF151515),
            border = Color(0xFF282825),
            inkPrimary = Color(0xFFFFFFFF),
            inkSecondary = Color(0xFFA6A6A0),
            accent = accent,
            onAccent = onAccent,
            accentSoft = accent.copy(alpha = 0.16f),
            success = Color(0xFF39A96B),
            glassFill = Color(0xCC141414),
            glassBorder = Color(0xFF33332E),
            reflectionBorder = Brush.linearGradient(
                colors = listOf(
                    Color(0xB3FFFFFF),
                    accent.copy(alpha = 0.45f),
                    Color(0x33FFFFFF),
                    Color(0xFF242420)
                )
            ),
            isDark = true
        )
    } else {
        PangoliColors(
            canvas = Color(0xFFFFFFFF),
            surface = Color(0xFFF6F6F3),
            border = Color(0xFFE5E5E0),
            inkPrimary = Color(0xFF0B0B0B),
            inkSecondary = Color(0xFF555550),
            accent = accent,
            onAccent = onAccent,
            accentSoft = accent.copy(alpha = 0.18f),
            success = Color(0xFF1E7A4C),
            glassFill = Color(0xD9FFFFFF),
            glassBorder = Color(0xFFE0DFD8),
            reflectionBorder = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFFFFFFF),
                    accent.copy(alpha = 0.50f),
                    Color(0xFFE0DFD8),
                    Color(0xFFD0CFC8)
                )
            ),
            isDark = false
        )
    }
}

val LocalPangoliColors = staticCompositionLocalOf { buildPangoliColors(true, "yellow") }

private val PangoliTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.5).sp
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = PlusJakartaSans,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    )
)

@Composable
fun PangoliTheme(
    darkMode: Boolean,
    accentId: String = "yellow",
    content: @Composable () -> Unit
) {
    val palette = buildPangoliColors(darkMode, accentId)
    val m3Scheme = if (darkMode) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            background = palette.canvas,
            surface = palette.surface,
            onBackground = palette.inkPrimary,
            onSurface = palette.inkPrimary
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            background = palette.canvas,
            surface = palette.surface,
            onBackground = palette.inkPrimary,
            onSurface = palette.inkPrimary
        )
    }

    CompositionLocalProvider(LocalPangoliColors provides palette) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = PangoliTypography,
            content = content
        )
    }
}
