package io.github.kubaidk.myglyphs.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

// The app is always dark: it mirrors the black back of the phone with its white LEDs, and a
// light theme would make the matrix previews look washed out.
private val ColorScheme = darkColorScheme(
    primary = AccentRed,
    onPrimary = TextPrimary,
    primaryContainer = AccentRedDim,
    onPrimaryContainer = TextPrimary,
    secondary = TextPrimary,
    onSecondary = Black,
    secondaryContainer = Surface2,
    onSecondaryContainer = TextPrimary,
    tertiary = TextSecondary,
    background = Black,
    onBackground = TextPrimary,
    surface = Black,
    onSurface = TextPrimary,
    surfaceVariant = Surface2,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = Black,
    surfaceContainerLow = Surface1,
    surfaceContainer = Surface1,
    surfaceContainerHigh = Surface2,
    surfaceContainerHighest = Surface2,
    surfaceBright = Surface2,
    outline = Outline,
    outlineVariant = Outline,
    error = ErrorRed,
    errorContainer = AccentRedDim,
    onErrorContainer = TextPrimary,
)

@Composable
fun MyGlyphsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ColorScheme,
        typography = Typography,
        shapes = Shapes,
        content = content,
    )
}
