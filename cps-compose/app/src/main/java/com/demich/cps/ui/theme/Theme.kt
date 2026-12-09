package com.demich.cps.ui.theme

import android.content.Context
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.LocalContentAlpha
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.demich.cps.ui.CPSColorsSpecs
import com.demich.cps.utils.context


enum class DarkLightMode {
    DARK, LIGHT, SYSTEM
}

@Composable
@ReadOnlyComposable
private fun DarkLightMode.isDarkMode(): Boolean =
    if (this == SYSTEM) isSystemInDarkTheme() else this == DARK

private fun setSystemBarsStyle(context: Context, isDarkMode: Boolean) {
    if (context is ComponentActivity) {
        val style = if (isDarkMode) SystemBarStyle.dark(Color.TRANSPARENT)
            else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        context.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
}

@Composable
private fun ProvideCPSColors(
    specs: CPSColorsSpecs,
    content: @Composable () -> Unit
) {
    val isDarkMode = specs.darkLightMode.isDarkMode()
    setSystemBarsStyle(context, isDarkMode)

    val colors = if (isDarkMode) darkCPSColors(specs.usePlatformColors) else lightCPSColors(specs.usePlatformColors)

    CompositionLocalProvider(
        LocalCPSColors provides colors,
        content = content
    )
}

@Composable
fun CPSTheme(
    specs: CPSColorsSpecs,
    content: @Composable () -> Unit
) {
    ProvideCPSColors(specs = specs) {
        MaterialTheme(
            colors = cpsColors.materialColors(),
            typography = Typography(
                body1 = TextStyle(
                    fontFamily = FontFamily.Default,
                    fontWeight = FontWeight.Normal,
                    fontSize = 16.sp,
                    letterSpacing = 0.3.sp
                )
            )
        ) {
            CompositionLocalProvider(
                value = LocalContentAlpha provides 1f, //because MaterialTheme override
                content = content
            )
        }
    }
}

@Composable
fun CPSThemePreview(content: @Composable () -> Unit) {
    CPSTheme(
        specs = CPSColorsSpecs(
            darkLightMode = DARK,
            usePlatformColors = false
        ),
        content = content
    )
}