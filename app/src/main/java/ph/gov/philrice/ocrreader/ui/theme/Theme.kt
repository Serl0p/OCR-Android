package ph.gov.philrice.ocrreader.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = InkGreen,
    onPrimary = Color.White,
    primaryContainer = Foam,
    onPrimaryContainer = Color(0xFF002114),
    secondary = Grain,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF6E1A8),
    onSecondaryContainer = Color(0xFF241A00),
    background = Paper,
    onBackground = PaperInk,
    surface = Paper,
    onSurface = PaperInk,
    surfaceVariant = Color(0xFFE4E2D8),
    onSurfaceVariant = Color(0xFF44483F),
    outline = Color(0xFF74796E),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = MistGreen,
    onPrimary = InkGreenDark,
    primaryContainer = InkGreen,
    onPrimaryContainer = Foam,
    secondary = GrainLight,
    onSecondary = Color(0xFF3C2F04),
    secondaryContainer = Color(0xFF564519),
    onSecondaryContainer = Color(0xFFF6E1A8),
    background = Night,
    onBackground = NightInk,
    surface = Night,
    onSurface = NightInk,
    surfaceVariant = Color(0xFF44483F),
    onSurfaceVariant = Color(0xFFC4C8BE),
    outline = Color(0xFF8E9388),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
)

@Composable
fun OcrReaderTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = Typography,
        content = content,
    )
}
