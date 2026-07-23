package pro.kudadengi.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LightColors = lightColorScheme(
    primary = GreenInkLight,
    onPrimary = Color.White,
    secondary = GreenBrandLight,
    onSecondary = Color.White,
    background = BgLight,
    onBackground = InkLight,
    surface = SurfaceLight,
    onSurface = InkLight,
    surfaceVariant = Color(0xFFF3F0EB),
    onSurfaceVariant = InkSoftLight,
    outline = LineLight,
    error = Color(0xFFC23A2B),
    onError = Color.White
)

private val DarkColors = darkColorScheme(
    primary = GreenInkDark,
    onPrimary = Color(0xFF06251A),
    secondary = GreenBrandDark,
    onSecondary = Color(0xFF06251A),
    background = BgDark,
    onBackground = InkDark,
    surface = SurfaceDark,
    onSurface = InkDark,
    surfaceVariant = Color(0xFF2C2C27),
    onSurfaceVariant = InkSoftDark,
    outline = LineDark,
    error = Color(0xFFF06A5A),
    onError = Color(0xFF3A0E0A)
)

@Composable
fun KudaDengiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    // dynamicColor выключен — бренд фиксированный.
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val brand = if (darkTheme) DarkBrand else LightBrand

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalBrand provides brand) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = KdTypography,
            content = content
        )
    }
}
