package com.ori.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = OriDarkTeal,
    onPrimary = OriDarkTealOnPrimary,
    primaryContainer = OriDarkTealContainer,
    secondary = OriDarkSage,
    tertiary = OriDarkAmber
)

private val LightColorScheme = lightColorScheme(
    primary = OriTealPrimary,
    onPrimary = OriTealOnPrimary,
    primaryContainer = OriTealContainer,
    onPrimaryContainer = OriTealOnContainer,
    secondary = OriSageSecondary,
    secondaryContainer = OriSageContainer,
    tertiary = OriWarmAmber,
    tertiaryContainer = OriWarmAmberContainer
)

@Composable
fun OriTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
