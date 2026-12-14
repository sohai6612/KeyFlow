package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val StudioDarkColorScheme = darkColorScheme(
    primary = StageAmber,
    onPrimary = StudioStageCharcoal,
    primaryContainer = StageAmberContainer,
    onPrimaryContainer = StageAmberOnContainer,
    secondary = StageAmberGlow,
    onSecondary = StudioStageCharcoal,
    secondaryContainer = StudioWalnutElevated,
    onSecondaryContainer = WarmIvory,
    tertiary = NoteEmerald,
    onTertiary = StudioStageCharcoal,
    tertiaryContainer = NoteEmeraldContainer,
    onTertiaryContainer = NoteEmerald,
    background = StudioStageCharcoal,
    onBackground = WarmIvory,
    surface = StudioWalnutSurface,
    onSurface = WarmIvory,
    surfaceVariant = StudioWalnutElevated,
    onSurfaceVariant = WarmIvoryMuted,
    surfaceContainerLow = StudioWalnutSurface,
    surfaceContainer = StudioWalnutElevated,
    surfaceContainerHigh = StudioWalnutHighest,
    outline = StudioBorderSubtle,
    outlineVariant = StudioBorderSubtle,
    error = NoteCoral,
    onError = StudioStageCharcoal,
    errorContainer = NoteCoralContainer,
    onErrorContainer = NoteCoral
)

val StudioShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun IvoryCueTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = StudioDarkColorScheme,
        typography = AppTypography,
        shapes = StudioShapes,
        content = content
    )
}
