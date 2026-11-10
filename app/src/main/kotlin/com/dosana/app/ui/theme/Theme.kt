package com.dosana.app.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dosana.app.R
import com.dosana.app.data.prefs.AppPalette
import com.dosana.app.data.prefs.ThemeMode
import com.dosana.app.ui.components.pillColor
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme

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

/** Color de un medicamento fuera de la UI (notificaciones, widget). */
fun pillColorOf(index: Int, dark: Boolean = false): Color = pillColor((if (dark) DarkStatus else LightStatus).pillColors, index)

/**
 * Figtree (OFL, incluida en res/font como un archivo por peso: algunos teléfonos no aplican los
 * pesos de la fuente variable) para títulos y números: da personalidad sin perder legibilidad.
 * El cuerpo y las etiquetas siguen con la fuente del sistema, más angosta, para que nada se parta.
 */
val Figtree =
    FontFamily(
        Font(R.font.figtree_regular, FontWeight.Normal),
        Font(R.font.figtree_medium, FontWeight.Medium),
        Font(R.font.figtree_semibold, FontWeight.SemiBold),
        Font(R.font.figtree_bold, FontWeight.Bold),
        Font(R.font.figtree_extrabold, FontWeight.ExtraBold),
    )

private val AppTypography =
    Typography().run {
        fun TextStyle.brand(weight: FontWeight = FontWeight.SemiBold) = copy(fontFamily = Figtree, fontWeight = weight)
        copy(
            displayLarge = displayLarge.brand(FontWeight.Bold),
            displayMedium = displayMedium.brand(FontWeight.Bold),
            displaySmall = displaySmall.brand(FontWeight.Bold),
            headlineLarge = headlineLarge.brand(FontWeight.Bold),
            headlineMedium = headlineMedium.brand(FontWeight.Bold).copy(letterSpacing = (-0.25).sp),
            headlineSmall = headlineSmall.brand(FontWeight.Bold),
            titleLarge = titleLarge.brand(FontWeight.Bold),
            titleMedium = titleMedium.brand(),
            titleSmall = titleSmall.brand(),
            labelLarge = labelLarge.copy(fontWeight = FontWeight.SemiBold),
        )
    }

/** Número grande del porcentaje de adherencia: cifras de ancho fijo para que no salte al contar. */
val PercentStyle =
    TextStyle(
        fontFamily = Figtree,
        fontSize = 48.sp,
        lineHeight = 52.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-1.5).sp,
        fontFeatureSettings = "tnum",
    )

private val AppShapes =
    Shapes(
        extraSmall = RoundedCornerShape(6.dp),
        small = RoundedCornerShape(10.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(24.dp),
        extraLarge = RoundedCornerShape(32.dp),
    )

/** Indica si el tema efectivo es oscuro (según el modo elegido en Ajustes). */
@Composable
fun isAppInDarkTheme(themeMode: ThemeMode): Boolean =
    when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

/** Esquema de colores de una paleta, sin animar. También lo usa la vista previa de Ajustes. */
@Composable
fun colorSchemeFor(palette: AppPalette, dark: Boolean, amoled: Boolean = false): ColorScheme {
    val context = LocalContext.current
    val base =
        when {
            palette == AppPalette.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
                if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            palette == AppPalette.DOSANA || palette == AppPalette.DYNAMIC -> if (dark) DarkColors else LightColors
            else -> remember(palette, dark) { dynamicColorScheme(seedColor = Color(palette.seed), isDark = dark, style = PaletteStyle.TonalSpot) }
        }
    return if (dark && amoled) base.pureBlack() else base
}

/** Superficies negras y grises neutros para pantallas OLED. */
private fun ColorScheme.pureBlack(): ColorScheme =
    copy(
        background = Color.Black,
        surface = Color.Black,
        surfaceDim = Color.Black,
        surfaceBright = Color(0xFF242424),
        surfaceContainerLowest = Color.Black,
        surfaceContainerLow = Color(0xFF0D0D0D),
        surfaceContainer = Color(0xFF141414),
        surfaceContainerHigh = Color(0xFF1C1C1C),
        surfaceContainerHighest = Color(0xFF262626),
        surfaceVariant = Color(0xFF262626),
        inverseOnSurface = Color.Black,
    )

@Composable
fun DosanaTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    palette: AppPalette = AppPalette.DOSANA,
    amoled: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dark = isAppInDarkTheme(themeMode)
    val colors = animateColorScheme(colorSchemeFor(palette, dark, amoled))
    CompositionLocalProvider(
        LocalStatusColors provides if (dark) DarkStatus else LightStatus,
        LocalReduceMotion provides rememberReduceMotion(),
    ) {
        MaterialTheme(colorScheme = colors, typography = AppTypography, shapes = AppShapes, content = content)
    }
}

/** Cambia de tema con una transición suave en vez de un salto de color. */
@Composable
private fun animateColorScheme(target: ColorScheme): ColorScheme =
    target.copy(
        primary = animated(target.primary),
        onPrimary = animated(target.onPrimary),
        primaryContainer = animated(target.primaryContainer),
        onPrimaryContainer = animated(target.onPrimaryContainer),
        inversePrimary = animated(target.inversePrimary),
        secondary = animated(target.secondary),
        onSecondary = animated(target.onSecondary),
        secondaryContainer = animated(target.secondaryContainer),
        onSecondaryContainer = animated(target.onSecondaryContainer),
        tertiary = animated(target.tertiary),
        onTertiary = animated(target.onTertiary),
        tertiaryContainer = animated(target.tertiaryContainer),
        onTertiaryContainer = animated(target.onTertiaryContainer),
        background = animated(target.background),
        onBackground = animated(target.onBackground),
        surface = animated(target.surface),
        onSurface = animated(target.onSurface),
        surfaceVariant = animated(target.surfaceVariant),
        onSurfaceVariant = animated(target.onSurfaceVariant),
        surfaceTint = animated(target.surfaceTint),
        inverseSurface = animated(target.inverseSurface),
        inverseOnSurface = animated(target.inverseOnSurface),
        error = animated(target.error),
        onError = animated(target.onError),
        errorContainer = animated(target.errorContainer),
        onErrorContainer = animated(target.onErrorContainer),
        outline = animated(target.outline),
        outlineVariant = animated(target.outlineVariant),
        surfaceBright = animated(target.surfaceBright),
        surfaceDim = animated(target.surfaceDim),
        surfaceContainer = animated(target.surfaceContainer),
        surfaceContainerHigh = animated(target.surfaceContainerHigh),
        surfaceContainerHighest = animated(target.surfaceContainerHighest),
        surfaceContainerLow = animated(target.surfaceContainerLow),
        surfaceContainerLowest = animated(target.surfaceContainerLowest),
    )

@Composable
private fun animated(color: Color): Color = animateColorAsState(color, tween(durationMillis = 450), label = "scheme").value

object AppTheme {
    val status: StatusColors
        @Composable get() = LocalStatusColors.current

    /** true si el usuario activó "Quitar animaciones" en Android: sin movimiento decorativo. */
    val reduceMotion: Boolean
        @Composable get() = LocalReduceMotion.current
}
