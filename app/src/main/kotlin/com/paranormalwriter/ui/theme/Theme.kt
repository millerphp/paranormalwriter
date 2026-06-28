package com.paranormalwriter.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Dark Material 3 color scheme wired from the suite tokens. The app is always
 * dark to match the investigation suite; there is no light variant by design.
 */
private val SuiteDarkColors = darkColorScheme(
    primary = SuiteColors.Mint,
    onPrimary = SuiteColors.OnMint,
    primaryContainer = SuiteColors.MintShade,
    onPrimaryContainer = SuiteColors.OnMint,
    secondary = SuiteColors.SoftBlue,
    onSecondary = SuiteColors.OnSoftBlue,
    tertiary = SuiteColors.MintTint,
    onTertiary = SuiteColors.OnMint,
    background = SuiteColors.BgMid,
    onBackground = SuiteColors.Text,
    surface = SuiteColors.BgTop,
    onSurface = SuiteColors.Text,
    surfaceVariant = SuiteColors.Surface,
    onSurfaceVariant = SuiteColors.TextMuted,
    error = SuiteColors.Danger,
    onError = SuiteColors.OnSoftBlue,
    outline = SuiteColors.CardBorder,
)

/**
 * Wraps [MaterialTheme] with the suite dark scheme, typography and shapes, and
 * draws system bars transparent so the gradient background runs edge to edge
 * (the Activity also calls `enableEdgeToEdge`).
 */
@Composable
fun ParanormalWriterTheme(content: @Composable () -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = Color.Transparent.toArgb()
            window.navigationBarColor = Color.Transparent.toArgb()
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = false
            controller.isAppearanceLightNavigationBars = false
        }
    }
    MaterialTheme(
        colorScheme = SuiteDarkColors,
        typography = SuiteTypography,
        shapes = SuiteShapes,
        content = content,
    )
}
