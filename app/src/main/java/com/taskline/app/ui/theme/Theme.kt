package com.taskline.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val GoogleBlue = Color(0xFF1A73E8)
private val GoogleBlueDark = Color(0xFFA8C7FA)
private val GoogleBlueContainerLight = Color(0xFFD3E3FD)
private val GoogleBlueContainerDark = Color(0xFF0842A0)

private val LightColorScheme = lightColorScheme(
    primary = GoogleBlue,
    onPrimary = Color.White,
    primaryContainer = GoogleBlueContainerLight,
    onPrimaryContainer = Color(0xFF041E49),
    secondary = Color(0xFF444746),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8F0FE),
    onSecondaryContainer = Color(0xFF1A73E8),
    background = Color(0xFFF8F9FA),
    onBackground = Color(0xFF1F1F1F),
    surface = Color.White,
    onSurface = Color(0xFF1F1F1F),
    surfaceVariant = Color(0xFFF1F3F4),
    onSurfaceVariant = Color(0xFF5F6368),
    outline = Color(0xFFDADCE0),
    outlineVariant = Color(0xFFE8EAED),
    error = Color(0xFFD93025),
    errorContainer = Color(0xFFFCE8E6),
    onErrorContainer = Color(0xFFA50E0E)
)

private val DarkColorScheme = darkColorScheme(
    primary = GoogleBlueDark,
    onPrimary = Color(0xFF062E6F),
    primaryContainer = GoogleBlueContainerDark,
    onPrimaryContainer = Color(0xFFD3E3FD),
    secondary = Color(0xFFC4C7C5),
    onSecondary = Color(0xFF2D312F),
    secondaryContainer = Color(0xFF1E2A3A),
    onSecondaryContainer = Color(0xFFA8C7FA),
    background = Color(0xFF131314),
    onBackground = Color(0xFFE3E3E3),
    surface = Color(0xFF1E1F20),
    onSurface = Color(0xFFE3E3E3),
    surfaceVariant = Color(0xFF282A2C),
    onSurfaceVariant = Color(0xFF9AA0A6),
    outline = Color(0xFF444746),
    outlineVariant = Color(0xFF2D2F31),
    error = Color(0xFFF28B82),
    errorContainer = Color(0xFF5C1916),
    onErrorContainer = Color(0xFFFAD2CF)
)

@Composable
fun TaskLineTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
