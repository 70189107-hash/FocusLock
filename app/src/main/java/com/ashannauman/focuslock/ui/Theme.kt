package com.ashannauman.focuslock.ui

import android.app.UiModeManager
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import com.ashannauman.focuslock.App
import com.ashannauman.focuslock.util.prefs

val LightColors = lightColorScheme(
    primary = Color(0xFF0E5A66),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD0E4E7),
    onPrimaryContainer = Color(0xFF07363F),
    inversePrimary = Color(0xFF7CCBD2),
    secondary = Color(0xFF3F6169),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDFE9EA),
    onSecondaryContainer = Color(0xFF17353C),
    tertiary = Color(0xFFA34F1E),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF8E0D0),
    onTertiaryContainer = Color(0xFF5A2608),
    background = Color(0xFFF2F5F5),
    onBackground = Color(0xFF0F2229),
    surface = Color(0xFFF2F5F5),
    onSurface = Color(0xFF0F2229),
    surfaceVariant = Color(0xFFE1E8E9),
    onSurfaceVariant = Color(0xFF566A71),
    surfaceTint = Color(0xFF0E5A66),
    inverseSurface = Color(0xFF15272E),
    inverseOnSurface = Color(0xFFE6EFF0),
    error = Color(0xFFB3403A),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDB),
    onErrorContainer = Color(0xFF5F1814),
    outline = Color(0xFFA9B8BC),
    outlineVariant = Color(0xFFD8E0E1),
    scrim = Color.Black,
    surfaceBright = Color.White,
    surfaceDim = Color(0xFFDCE4E5),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFE6ECED),
    surfaceContainerHighest = Color(0xFFDDE5E6)
)

val DarkColors = darkColorScheme(
    primary = Color(0xFF7CCBD2),
    onPrimary = Color(0xFF04282E),
    primaryContainer = Color(0xFF123F48),
    onPrimaryContainer = Color(0xFFC4E9EC),
    inversePrimary = Color(0xFF0E5A66),
    secondary = Color(0xFFA6C3C8),
    onSecondary = Color(0xFF10282D),
    secondaryContainer = Color(0xFF1E3238),
    onSecondaryContainer = Color(0xFFCFE1E4),
    tertiary = Color(0xFFF2A774),
    onTertiary = Color(0xFF401C05),
    tertiaryContainer = Color(0xFF4F2C14),
    onTertiaryContainer = Color(0xFFFBDCC6),
    background = Color(0xFF0A1216),
    onBackground = Color(0xFFE6EFF0),
    surface = Color(0xFF0A1216),
    onSurface = Color(0xFFE6EFF0),
    surfaceVariant = Color(0xFF1F3037),
    onSurfaceVariant = Color(0xFF93A9AF),
    surfaceTint = Color(0xFF7CCBD2),
    inverseSurface = Color(0xFFE6EFF0),
    inverseOnSurface = Color(0xFF15272E),
    error = Color(0xFFF2938B),
    onError = Color(0xFF4A0F0B),
    errorContainer = Color(0xFF4C1F1C),
    onErrorContainer = Color(0xFFFBD5D1),
    outline = Color(0xFF4B636B),
    outlineVariant = Color(0xFF213138),
    scrim = Color.Black,
    surfaceBright = Color(0xFF35494F),
    surfaceDim = Color(0xFF0A1216),
    surfaceContainerLowest = Color(0xFF070D10),
    surfaceContainerLow = Color(0xFF121D22),
    surfaceContainer = Color(0xFF121D22),
    surfaceContainerHigh = Color(0xFF1B2A31),
    surfaceContainerHighest = Color(0xFF24363E)
)

/** Two liquids: [calm] whenever the phone is free, [warm] while a session holds the lock. */
@Immutable
data class Liquid(val top: Color, val deep: Color)

@Immutable
data class AppExtras(
    val calm: Liquid,
    val warm: Liquid,
    val glass: Color,
    val chart: Color,
    val isDark: Boolean
)

private val LightExtras = AppExtras(
    calm = Liquid(Color(0xFF2F929C), Color(0xFF08414C)),
    warm = Liquid(Color(0xFFD97B42), Color(0xFF97401A)),
    glass = Color(0xFFFFFFFF),
    chart = Color(0xFF0778A0),
    isDark = false
)

private val DarkExtras = AppExtras(
    calm = Liquid(Color(0xFF2B8791), Color(0xFF072F38)),
    warm = Liquid(Color(0xFFD0743C), Color(0xFF7A3112)),
    glass = Color(0xFF16262D),
    chart = Color(0xFF2C9FC2),
    isDark = true
)

val LocalAppExtras = staticCompositionLocalOf { LightExtras }

private fun ColorScheme.towards(to: ColorScheme, t: Float) = copy(
    primary = lerp(primary, to.primary, t),
    onPrimary = lerp(onPrimary, to.onPrimary, t),
    primaryContainer = lerp(primaryContainer, to.primaryContainer, t),
    onPrimaryContainer = lerp(onPrimaryContainer, to.onPrimaryContainer, t),
    inversePrimary = lerp(inversePrimary, to.inversePrimary, t),
    secondary = lerp(secondary, to.secondary, t),
    onSecondary = lerp(onSecondary, to.onSecondary, t),
    secondaryContainer = lerp(secondaryContainer, to.secondaryContainer, t),
    onSecondaryContainer = lerp(onSecondaryContainer, to.onSecondaryContainer, t),
    tertiary = lerp(tertiary, to.tertiary, t),
    onTertiary = lerp(onTertiary, to.onTertiary, t),
    tertiaryContainer = lerp(tertiaryContainer, to.tertiaryContainer, t),
    onTertiaryContainer = lerp(onTertiaryContainer, to.onTertiaryContainer, t),
    background = lerp(background, to.background, t),
    onBackground = lerp(onBackground, to.onBackground, t),
    surface = lerp(surface, to.surface, t),
    onSurface = lerp(onSurface, to.onSurface, t),
    surfaceVariant = lerp(surfaceVariant, to.surfaceVariant, t),
    onSurfaceVariant = lerp(onSurfaceVariant, to.onSurfaceVariant, t),
    surfaceTint = lerp(surfaceTint, to.surfaceTint, t),
    inverseSurface = lerp(inverseSurface, to.inverseSurface, t),
    inverseOnSurface = lerp(inverseOnSurface, to.inverseOnSurface, t),
    error = lerp(error, to.error, t),
    onError = lerp(onError, to.onError, t),
    errorContainer = lerp(errorContainer, to.errorContainer, t),
    onErrorContainer = lerp(onErrorContainer, to.onErrorContainer, t),
    outline = lerp(outline, to.outline, t),
    outlineVariant = lerp(outlineVariant, to.outlineVariant, t),
    scrim = lerp(scrim, to.scrim, t),
    surfaceBright = lerp(surfaceBright, to.surfaceBright, t),
    surfaceDim = lerp(surfaceDim, to.surfaceDim, t),
    surfaceContainerLowest = lerp(surfaceContainerLowest, to.surfaceContainerLowest, t),
    surfaceContainerLow = lerp(surfaceContainerLow, to.surfaceContainerLow, t),
    surfaceContainer = lerp(surfaceContainer, to.surfaceContainer, t),
    surfaceContainerHigh = lerp(surfaceContainerHigh, to.surfaceContainerHigh, t),
    surfaceContainerHighest = lerp(surfaceContainerHighest, to.surfaceContainerHighest, t)
)

/** The person's choice of appearance. Android keeps it and applies it to the whole app. */
enum class Appearance(val nightMode: Int) {
    SYSTEM(UiModeManager.MODE_NIGHT_AUTO),
    LIGHT(UiModeManager.MODE_NIGHT_NO),
    DARK(UiModeManager.MODE_NIGHT_YES);

    fun apply(context: Context) {
        prefs.edit { putString(KEY, name) }
        context.getSystemService(UiModeManager::class.java).setApplicationNightMode(nightMode)
    }

    companion object {
        private const val KEY = "appearance"
        val current: Appearance
            get() = entries.firstOrNull { it.name == prefs.getString(KEY, null) } ?: SYSTEM
    }
}

/** Draws behind the system bars, with no strip of its own behind the navigation buttons. */
fun ComponentActivity.drawEdgeToEdge() {
    enableEdgeToEdge()
    window.isNavigationBarContrastEnforced = false
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    App.colorScheme = if (darkTheme) DarkColors else LightColors

    // Changing between light and dark is a short fade rather than a cut.
    val dark by animateFloatAsState(if (darkTheme) 1f else 0f, tween(450), label = "dark")
    val colorScheme = when (dark) {
        0f -> LightColors
        1f -> DarkColors
        else -> LightColors.towards(DarkColors, dark)
    }

    val activity = LocalActivity.current as? ComponentActivity
    LaunchedEffect(darkTheme) { activity?.drawEdgeToEdge() }

    CompositionLocalProvider(LocalAppExtras provides if (darkTheme) DarkExtras else LightExtras) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            motionScheme = MotionScheme.expressive(),
            shapes = Shapes(
                extraSmall = RoundedCornerShape(8.dp),
                small = RoundedCornerShape(12.dp),
                medium = RoundedCornerShape(18.dp),
                large = RoundedCornerShape(24.dp),
                extraLarge = RoundedCornerShape(32.dp),
                largeIncreased = RoundedCornerShape(36.dp)
            ),
            content = {
                // Screens draw on a plain background, with no Surface to set the text colour.
                CompositionLocalProvider(LocalContentColor provides colorScheme.onBackground, content = content)
            }
        )
    }
}
