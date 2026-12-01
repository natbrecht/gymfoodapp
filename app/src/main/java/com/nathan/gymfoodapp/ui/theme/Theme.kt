package com.nathan.gymfoodapp.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val ObsidianAtelierColorScheme = darkColorScheme(
    primary = GoldLuminous,
    onPrimary = InkOnGold,
    primaryContainer = GoldAura,
    onPrimaryContainer = ChampagneHighlight,
    secondary = GoldSatin,
    onSecondary = InkOnGold,
    secondaryContainer = ObsidianSurfaceHigh,
    onSecondaryContainer = InkGold,
    tertiary = StatusEmerald,
    onTertiary = InkOnGold,
    background = ObsidianVoid,
    onBackground = InkPrimary,
    surface = ObsidianSurface,
    onSurface = InkPrimary,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = InkSecondary,
    outline = ObsidianHairline,
    outlineVariant = ObsidianHairlineSoft,
    error = StatusCrimson,
    onError = InkPrimary
)

@Composable
fun GymFoodAppTheme(
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = false
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = ObsidianAtelierColorScheme,
        typography = Typography,
        content = content
    )
}
