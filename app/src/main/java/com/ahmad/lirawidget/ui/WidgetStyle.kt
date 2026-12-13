package com.ahmad.lirawidget.ui

import android.content.Context
import android.content.res.Configuration
import com.ahmad.lirawidget.R
import com.ahmad.lirawidget.data.AccentColor
import com.ahmad.lirawidget.data.WidgetTheme

data class WidgetPalette(
    val rootBackground: Int,
    val selectedBackground: Int,
    val surfaceBackground: Int,
    val refreshIcon: Int,
    val settingsIcon: Int,
    val primary: Int,
    val secondary: Int,
    val accent: Int,
    val onAccent: Int,
    val positive: Int,
    val negative: Int,
    val neutral: Int,
    val warning: Int,
    val dark: Boolean,
)

object WidgetStyle {
    fun isDark(context: Context, theme: WidgetTheme): Boolean = when (theme) {
        WidgetTheme.DARK -> true
        WidgetTheme.TRANSPARENT -> true
        WidgetTheme.LIGHT -> false
        WidgetTheme.SYSTEM ->
            (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
    }

    fun palette(context: Context, theme: WidgetTheme, accent: AccentColor): WidgetPalette {
        val dark = isDark(context, theme)
        return WidgetPalette(
            rootBackground = when {
                theme == WidgetTheme.TRANSPARENT -> R.drawable.bg_widget_transparent
                dark -> R.drawable.bg_widget_dark
                else -> R.drawable.bg_widget_light
            },
            selectedBackground = selectedBackground(accent),
            surfaceBackground = when {
                theme == WidgetTheme.TRANSPARENT -> R.drawable.bg_surface_transparent
                dark -> R.drawable.bg_surface_dark
                else -> R.drawable.bg_surface_light
            },
            refreshIcon = if (dark) R.drawable.ic_refresh_dark else R.drawable.ic_refresh_light,
            settingsIcon = if (dark) R.drawable.ic_settings_dark else R.drawable.ic_settings_light,
            primary = if (dark) 0xFFF6EFF8.toInt() else 0xFF201A23.toInt(),
            secondary = if (dark) 0xFFC5B9CC.toInt() else 0xFF6D6572.toInt(),
            accent = accentColor(accent, dark),
            onAccent = 0xFF201A29.toInt(),
            positive = if (dark) 0xFF8FE3A6.toInt() else 0xFF1B6B3A.toInt(),
            negative = if (dark) 0xFFFFB4AB.toInt() else 0xFFA3231B.toInt(),
            neutral = if (dark) 0xFFCFC3D6.toInt() else 0xFF6D6572.toInt(),
            warning = if (dark) 0xFFFFD48A.toInt() else 0xFF7D5A00.toInt(),
            dark = dark,
        )
    }

    fun selectedBackground(accent: AccentColor): Int = when (accent) {
        AccentColor.LAVENDER -> R.drawable.bg_selected_lavender
        AccentColor.GOLD -> R.drawable.bg_selected_gold
        AccentColor.SKY -> R.drawable.bg_selected_sky
    }

    fun accentColor(accent: AccentColor, dark: Boolean): Int = when (accent) {
        AccentColor.LAVENDER -> if (dark) 0xFFD0BCFF.toInt() else 0xFF6750A4.toInt()
        AccentColor.GOLD -> if (dark) 0xFFF2C96D.toInt() else 0xFF7A5600.toInt()
        AccentColor.SKY -> if (dark) 0xFFA8D5FF.toInt() else 0xFF00639B.toInt()
    }
}
