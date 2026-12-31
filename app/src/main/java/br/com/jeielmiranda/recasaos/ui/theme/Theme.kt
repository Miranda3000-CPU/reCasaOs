package br.com.jeielmiranda.recasaos.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ReCasaOsDarkColorScheme = darkColorScheme(
    primary = ElectricBlue,
    onPrimary = OnAccent,
    primaryContainer = ElectricBlueSoft,
    onPrimaryContainer = ElectricBlueGlow,
    secondary = CyanTelemetry,
    onSecondary = GraphiteBg,
    secondaryContainer = CyanTelemetrySoft,
    onSecondaryContainer = TextPrimary,
    tertiary = EmeraldOnline,
    onTertiary = GraphiteBg,
    tertiaryContainer = EmeraldSoft,
    onTertiaryContainer = EmeraldOnline,
    background = GraphiteBg,
    onBackground = TextPrimary,
    surface = GraphiteSurface,
    onSurface = TextPrimary,
    surfaceVariant = GraphiteCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = GraphiteBg,
    surfaceContainerLow = GraphiteSurface,
    surfaceContainer = GraphiteCard,
    surfaceContainerHigh = GraphiteCardElevated,
    surfaceContainerHighest = GraphiteCardPressed,
    outline = GraphiteBorder,
    outlineVariant = GraphiteBorderSubtle,
    error = RoseError,
    onError = OnAccent,
    errorContainer = RoseSoft,
    onErrorContainer = RoseError
)

private val ReCasaOsShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun ReCasaOsTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ReCasaOsDarkColorScheme,
        typography = ReCasaOsTypography,
        shapes = ReCasaOsShapes,
        content = content
    )
}
