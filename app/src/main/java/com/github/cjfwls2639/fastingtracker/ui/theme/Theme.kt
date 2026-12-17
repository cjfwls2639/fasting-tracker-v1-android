package com.github.cjfwls2639.fastingtracker.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

internal val Forest = Color(0xFF113E36)
internal val Pine = Color(0xFF125948)
private val cream = Color(0xFFFFFEFA)
private val mint = Color(0xFFE6F3EB)
private val night = Color(0xFF10231F)
private val moss = Color(0xFF24473D)

private val light = lightColorScheme(
    primary = Pine, onPrimary = Color.White,
    secondary = Pine, onSecondary = Color.White,
    primaryContainer = mint, onPrimaryContainer = Forest,
    secondaryContainer = mint, onSecondaryContainer = Pine,
    tertiaryContainer = Color(0xFFFFEFDA), onTertiaryContainer = Color(0xFF984615),
    background = cream, onBackground = Forest,
    surface = cream, onSurface = Forest, surfaceTint = Pine,
    surfaceVariant = Color(0xFFEEF4EE), onSurfaceVariant = Color(0xFF566B68),
    outline = Color(0xFF778E85), outlineVariant = Color(0xFFD8E3DC)
)

private val dark = darkColorScheme(
    primary = Color(0xFF94DABC), onPrimary = night,
    secondary = Color(0xFFA4D6C5), onSecondary = night,
    primaryContainer = moss, onPrimaryContainer = mint,
    secondaryContainer = moss, onSecondaryContainer = mint,
    tertiaryContainer = Color(0xFF573516), onTertiaryContainer = Color(0xFFFFDCB0),
    background = night, onBackground = mint,
    surface = night, onSurface = mint, surfaceTint = Color(0xFF94DABC),
    surfaceVariant = Color(0xFF203932), onSurfaceVariant = Color(0xFFBED2C8),
    outline = Color(0xFF8CA89A), outlineVariant = Color(0xFF355249)
)

@Composable
fun FastingTrackerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colors = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> dark
        else -> light
    }
    MaterialTheme(
        colorScheme = colors,
        typography = Typography,
        shapes = Shapes(small = RoundedCornerShape(14.dp), medium = RoundedCornerShape(16.dp)),
        content = content
    )
}
