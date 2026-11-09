package com.farmatrack.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.farmatrack.app.data.prefs.ThemeMode

private val LightColors =
    lightColorScheme(
        primary = Color(0xFF0B6E5F),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFA4F2DF),
        onPrimaryContainer = Color(0xFF00201B),
        secondary = Color(0xFF4A635E),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFCCE8E1),
        onSecondaryContainer = Color(0xFF06201B),
        tertiary = Color(0xFF3F6278),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFC6E7FF),
        onTertiaryContainer = Color(0xFF001E2E),
        error = Color(0xFFBA1A1A),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
        background = Color(0xFFF4FBF8),
        onBackground = Color(0xFF171D1B),
        surface = Color(0xFFF4FBF8),
        onSurface = Color(0xFF171D1B),
        surfaceVariant = Color(0xFFDAE5E1),
        onSurfaceVariant = Color(0xFF3F4946),
        outline = Color(0xFF6F7976),
        outlineVariant = Color(0xFFBEC9C5),
        inverseSurface = Color(0xFF2B3230),
        inverseOnSurface = Color(0xFFECF2EF),
        inversePrimary = Color(0xFF84D6C3),
        surfaceTint = Color(0xFF0B6E5F),
        surfaceDim = Color(0xFFD5DBD9),
        surfaceBright = Color(0xFFF4FBF8),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFEEF5F2),
        surfaceContainer = Color(0xFFE8EFEC),
        surfaceContainerHigh = Color(0xFFE3EAE7),
        surfaceContainerHighest = Color(0xFFDDE4E1),
    )

private val DarkColors =
    darkColorScheme(
        primary = Color(0xFF84D6C3),
        onPrimary = Color(0xFF00382F),
        primaryContainer = Color(0xFF005046),
        onPrimaryContainer = Color(0xFFA4F2DF),
        secondary = Color(0xFFB1CCC5),
        onSecondary = Color(0xFF1C3530),
        secondaryContainer = Color(0xFF334B46),
        onSecondaryContainer = Color(0xFFCCE8E1),
        tertiary = Color(0xFFA7CBE4),
        onTertiary = Color(0xFF0B3447),
        tertiaryContainer = Color(0xFF264A5F),
        onTertiaryContainer = Color(0xFFC6E7FF),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        background = Color(0xFF0E1513),
        onBackground = Color(0xFFDDE4E1),
        surface = Color(0xFF0E1513),
        onSurface = Color(0xFFDDE4E1),
        surfaceVariant = Color(0xFF3F4946),
        onSurfaceVariant = Color(0xFFBEC9C5),
        outline = Color(0xFF899390),
        outlineVariant = Color(0xFF3F4946),
        inverseSurface = Color(0xFFDDE4E1),
        inverseOnSurface = Color(0xFF2B3230),
        inversePrimary = Color(0xFF0B6E5F),
        surfaceTint = Color(0xFF84D6C3),
        surfaceDim = Color(0xFF0E1513),
        surfaceBright = Color(0xFF343B39),
        surfaceContainerLowest = Color(0xFF090F0E),
        surfaceContainerLow = Color(0xFF171D1B),
        surfaceContainer = Color(0xFF1B211F),
        surfaceContainerHigh = Color(0xFF252B2A),
        surfaceContainerHighest = Color(0xFF303634),
    )

/** Colores de estado que Material 3 no trae: advertencia (stock bajo, moderado) y éxito. */
@Immutable
data class StatusColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val pillColors: List<Color>,
)

private val LightStatus =
    StatusColors(
        success = Color(0xFF2E6B30),
        onSuccess = Color.White,
        successContainer = Color(0xFFC5EFBF),
        onSuccessContainer = Color(0xFF002204),
        warning = Color(0xFF855400),
        onWarning = Color.White,
        warningContainer = Color(0xFFFFDDB4),
        onWarningContainer = Color(0xFF2A1800),
        pillColors =
            listOf(
                Color(0xFF14A38B), Color(0xFF3D7BE0), Color(0xFF8E5BD8), Color(0xFFE0559A),
                Color(0xFFF08A24), Color(0xFF4FA845), Color(0xFFD9473F), Color(0xFF607D8B),
            ),
    )

private val DarkStatus =
    StatusColors(
        success = Color(0xFFA9D3A4),
        onSuccess = Color(0xFF0B390F),
        successContainer = Color(0xFF235024),
        onSuccessContainer = Color(0xFFC5EFBF),
        warning = Color(0xFFFFB95A),
        onWarning = Color(0xFF462A00),
        warningContainer = Color(0xFF653E00),
        onWarningContainer = Color(0xFFFFDDB4),
        pillColors =
            listOf(
                Color(0xFF4FD1B7), Color(0xFF7DA8F2), Color(0xFFB892F0), Color(0xFFF28DBE),
                Color(0xFFF7AE63), Color(0xFF86CF7C), Color(0xFFF08079), Color(0xFF9FB3BD),
            ),
    )

val LocalStatusColors = staticCompositionLocalOf { LightStatus }

private val AppTypography =
    Typography().run {
        copy(
            displaySmall = displaySmall.copy(fontWeight = FontWeight.SemiBold),
            headlineLarge = headlineLarge.copy(fontWeight = FontWeight.SemiBold),
            headlineMedium = headlineMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.25).sp),
            headlineSmall = headlineSmall.copy(fontWeight = FontWeight.SemiBold),
            titleLarge = titleLarge.copy(fontWeight = FontWeight.SemiBold),
            titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
            titleSmall = titleSmall.copy(fontWeight = FontWeight.SemiBold),
            labelLarge = labelLarge.copy(fontWeight = FontWeight.SemiBold),
        )
    }

/** Número grande del porcentaje de adherencia. */
val PercentStyle = TextStyle(fontSize = 44.sp, lineHeight = 48.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp)

private val AppShapes =
    Shapes(
        extraSmall = RoundedCornerShape(6.dp),
        small = RoundedCornerShape(10.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(24.dp),
        extraLarge = RoundedCornerShape(32.dp),
    )

@Composable
fun FarmaTrackTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark =
        when (themeMode) {
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
    val context = LocalContext.current
    val colors: ColorScheme =
        when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            dark -> DarkColors
            else -> LightColors
        }
    CompositionLocalProvider(LocalStatusColors provides if (dark) DarkStatus else LightStatus) {
        MaterialTheme(colorScheme = colors, typography = AppTypography, shapes = AppShapes, content = content)
    }
}

object AppTheme {
    val status: StatusColors
        @Composable get() = LocalStatusColors.current
}
