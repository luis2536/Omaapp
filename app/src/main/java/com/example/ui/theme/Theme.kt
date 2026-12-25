package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ClinicalLightColorScheme = lightColorScheme(
    primary = MedicalBlue,
    onPrimary = Color.White,
    primaryContainer = MedicalBlueLight,
    onPrimaryContainer = MedicalBlueDark,
    secondary = ConfirmGreen,
    onSecondary = Color.White,
    secondaryContainer = ConfirmGreenLight,
    onSecondaryContainer = ConfirmGreenDark,
    tertiary = WarningAmber,
    onTertiary = Color.White,
    tertiaryContainer = WarningAmberLight,
    onTertiaryContainer = WarningAmberDark,
    error = CriticalRed,
    onError = Color.White,
    errorContainer = CriticalRedLight,
    onErrorContainer = CriticalRedDark,
    background = ClinicalCanvas,
    onBackground = InkPrimary,
    surface = ClinicalSurface,
    onSurface = InkPrimary,
    surfaceVariant = ClinicalSurfaceVariant,
    onSurfaceVariant = InkSecondary,
    outline = ClinicalOutline,
    outlineVariant = ClinicalOutlineStrong
)

val ClinicalShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CuidoOmaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ClinicalLightColorScheme,
        typography = CuidoOmaTypography,
        shapes = ClinicalShapes,
        content = content
    )
}
