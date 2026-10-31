package com.translator.realtime.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.translator.realtime.R

@OptIn(ExperimentalTextApi::class)
private val Vollkorn = FontFamily(
    Font(
        resId = R.font.vollkorn,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600))
    )
)

@OptIn(ExperimentalTextApi::class)
private val HankenGrotesk = FontFamily(
    Font(
        resId = R.font.hanken_grotesk,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400))
    ),
    Font(
        resId = R.font.hanken_grotesk,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500))
    )
)

@Immutable
data class GardenPalette(
    val paper: Color,
    val paper2: Color,
    val paper3: Color,
    val ink: Color,
    val ink2: Color,
    val muted: Color,
    val rule: Color,
    val rule2: Color,
    val accent: Color,
    val accent2: Color,
    val onAccent: Color,
    val clay: Color,
    val tintMoss: Color,
    val tintClay: Color,
    val danger: Color,
    val onDanger: Color
)

private val LightPalette = GardenPalette(
    paper = Color(0xFFF7F1DF),
    paper2 = Color(0xFFEEE6D1),
    paper3 = Color(0xFFE3DAC2),
    ink = Color(0xFF072311),
    ink2 = Color(0xFF223C28),
    muted = Color(0xFF4D5D4C),
    rule = Color(0xFFC7C9B8),
    rule2 = Color(0xFF8C9F86),
    accent = Color(0xFF1F6A19),
    accent2 = Color(0xFFC3DBA6),
    onAccent = Color(0xFFF8F5EA),
    clay = Color(0xFFAE4F17),
    tintMoss = Color(0x1C1F6A19),
    tintClay = Color(0x1AAE4F17),
    danger = Color(0xFF8E2A1C),
    onDanger = Color(0xFFF8F5EA)
)

private val DarkPalette = GardenPalette(
    paper = Color(0xFF0B110A),
    paper2 = Color(0xFF121B12),
    paper3 = Color(0xFF1A251B),
    ink = Color(0xFFE7E5D6),
    ink2 = Color(0xFFCBCCBF),
    muted = Color(0xFF939B8D),
    rule = Color(0xFF2E352C),
    rule2 = Color(0xFF485846),
    accent = Color(0xFF8ACB83),
    accent2 = Color(0xFF394F2D),
    onAccent = Color(0xFF0D1A0D),
    clay = Color(0xFFD98A55),
    tintMoss = Color(0x2E8ACB83),
    tintClay = Color(0x24D98A55),
    danger = Color(0xFFF0A08F),
    onDanger = Color(0xFF2B0A06)
)

private val LocalGardenPalette = staticCompositionLocalOf { LightPalette }

object GardenTheme {
    val palette: GardenPalette
        @Composable get() = LocalGardenPalette.current
}

private fun gardenScheme(p: GardenPalette, dark: Boolean) = if (dark) {
    darkColorScheme(
        primary = p.accent,
        onPrimary = p.onAccent,
        primaryContainer = p.accent2,
        onPrimaryContainer = p.ink,
        secondary = p.ink2,
        onSecondary = p.paper,
        secondaryContainer = p.paper2,
        onSecondaryContainer = p.ink,
        tertiary = p.clay,
        onTertiary = p.onAccent,
        background = p.paper,
        onBackground = p.ink,
        surface = p.paper,
        onSurface = p.ink,
        surfaceVariant = p.paper2,
        onSurfaceVariant = p.ink2,
        outline = p.rule2,
        outlineVariant = p.rule,
        error = p.danger,
        onError = p.onDanger,
        errorContainer = p.paper2,
        onErrorContainer = p.danger,
        scrim = p.ink.copy(alpha = 0.6f)
    )
} else {
    lightColorScheme(
        primary = p.accent,
        onPrimary = p.onAccent,
        primaryContainer = p.accent2,
        onPrimaryContainer = p.ink,
        secondary = p.ink2,
        onSecondary = p.paper,
        secondaryContainer = p.paper2,
        onSecondaryContainer = p.ink,
        tertiary = p.clay,
        onTertiary = p.onAccent,
        background = p.paper,
        onBackground = p.ink,
        surface = p.paper,
        onSurface = p.ink,
        surfaceVariant = p.paper2,
        onSurfaceVariant = p.ink2,
        outline = p.rule2,
        outlineVariant = p.rule,
        error = p.danger,
        onError = p.onDanger,
        errorContainer = p.paper2,
        onErrorContainer = p.danger,
        scrim = p.ink.copy(alpha = 0.6f)
    )
}

private val GardenShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(4.dp),
    large = RoundedCornerShape(4.dp),
    extraLarge = RoundedCornerShape(12.dp)
)

private val GardenTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = Vollkorn,
        fontWeight = FontWeight.SemiBold,
        fontSize = 44.sp,
        lineHeight = 46.sp,
        letterSpacing = (-0.5).sp
    ),
    displayMedium = TextStyle(
        fontFamily = Vollkorn,
        fontWeight = FontWeight.SemiBold,
        fontSize = 36.sp,
        lineHeight = 39.sp,
        letterSpacing = (-0.4).sp
    ),
    displaySmall = TextStyle(
        fontFamily = Vollkorn,
        fontWeight = FontWeight.SemiBold,
        fontSize = 30.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = Vollkorn,
        fontWeight = FontWeight.SemiBold,
        fontSize = 27.sp,
        lineHeight = 31.sp,
        letterSpacing = (-0.2).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = Vollkorn,
        fontWeight = FontWeight.SemiBold,
        fontSize = 23.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.1).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = Vollkorn,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 25.sp
    ),
    titleLarge = TextStyle(
        fontFamily = Vollkorn,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = HankenGrotesk,
        fontWeight = FontWeight.Medium,
        fontSize = 17.sp,
        lineHeight = 24.sp
    ),
    titleSmall = TextStyle(
        fontFamily = HankenGrotesk,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = HankenGrotesk,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 25.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = HankenGrotesk,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 23.sp
    ),
    bodySmall = TextStyle(
        fontFamily = HankenGrotesk,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    labelLarge = TextStyle(
        fontFamily = HankenGrotesk,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp
    ),
    labelMedium = TextStyle(
        fontFamily = HankenGrotesk,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp
    ),
    labelSmall = TextStyle(
        fontFamily = HankenGrotesk,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.sp
    )
)

@Composable
fun RealtimeTranslateTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkPalette else LightPalette
    CompositionLocalProvider(LocalGardenPalette provides palette) {
        MaterialTheme(
            colorScheme = gardenScheme(palette, darkTheme),
            typography = GardenTypography,
            shapes = GardenShapes,
            content = content
        )
    }
}
