package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val MatjarHaribColorScheme =
  lightColorScheme(
    primary = DarkPetrolGreen,
    onPrimary = WhiteText,
    secondary = WhatsAppGreen,
    onSecondary = WhiteText,
    tertiary = SandGoldBackground,
    onTertiary = DarkTextOnGold,
    background = SandGoldBackground,
    onBackground = DarkTextOnGold,
    surface = PureWhite,
    onSurface = DarkTextOnGold,
    surfaceVariant = CreamGoldSelected,
    onSurfaceVariant = DarkPetrolGreen,
    outline = SkyBlueBorder,
  )

@Composable
fun MatjarHaribTheme(content: @Composable () -> Unit) {
  MaterialTheme(colorScheme = MatjarHaribColorScheme, typography = Typography, content = content)
}
