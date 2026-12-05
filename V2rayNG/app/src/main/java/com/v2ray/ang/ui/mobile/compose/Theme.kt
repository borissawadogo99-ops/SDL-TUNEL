package com.v2ray.ang.ui.mobile.compose

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.v2ray.ang.AppConfig
import com.v2ray.ang.handler.AppNotificationManager
import com.v2ray.ang.handler.MmkvManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private val LightColor = lightColorScheme(
    primary = Color(0xFF000000), // Black
    onPrimary = Color(0xFFFFFFFF), // White
    primaryContainer = Color(0xFFE0E0E0), // Light Gray
    onPrimaryContainer = Color(0xFF000000), // Black
    secondary = Color(0xFFf97910), // Orange
    onSecondary = Color(0xFFFFFFFF), // White
    secondaryContainer = Color(0xFFFFE8D6), // Pale Orange
    onSecondaryContainer = Color(0xFF2B1700), // Dark Brown
    tertiary = Color(0xFF009966), // Green
    onTertiary = Color(0xFFFFFFFF), // White
    tertiaryContainer = Color(0xFFA0F2D0), // Light Green
    onTertiaryContainer = Color(0xFF00201A), // Dark Teal
    error = Color(0xFFBA1A1A), // Red
    errorContainer = Color(0xFFFFDAD6), // Light Red
    onError = Color(0xFFFFFFFF), // White
    onErrorContainer = Color(0xFF410002), // Dark Red
    background = Color(0xFFFFFFFF), // White
    onBackground = Color(0xFF1C1B1F), // Near Black
    surface = Color(0xFFFFFFFF), // White
    onSurface = Color(0xFF1C1B1F), // Near Black
    surfaceVariant = Color(0xFFE7E0EC), // Light Purple Gray
    onSurfaceVariant = Color(0xFF49454F), // Dark Gray
    outline = Color(0xFF79747E), // Medium Gray
    outlineVariant = Color(0xFFCAC4D0), // Light Gray
    inverseSurface = Color(0xFF313033), // Dark Gray
    inverseOnSurface = Color(0xFFF4EFF4), // Very Light Gray
    inversePrimary = Color(0xFFC0C0C0), // Silver Gray
    scrim = Color(0xFF000000), // Black
    surfaceTint = Color(0xFF000000), // Black
    surfaceContainerLowest = Color(0xFFFFFFFF), // White
    surfaceContainerLow = Color(0xFFF7F7F7), // Very Light Gray
    surfaceContainer = Color(0xFFF1F1F1), // Light Gray
    surfaceContainerHigh = Color(0xFFEBEBEB), // Light Gray
    surfaceContainerHighest = Color(0xFFE5E5E5), // Light Gray
)

private val DarkColor = darkColorScheme(
    primary = Color(0xFF1EA7FF), // Cyan blue
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF0B1A33),
    onPrimaryContainer = Color(0xFFCDEBFF),
    secondary = Color(0xFFFFC93C), // Gold
    onSecondary = Color(0xFF2B2000),
    secondaryContainer = Color(0xFF4A3A0A),
    onSecondaryContainer = Color(0xFFFFE9A6),
    tertiary = Color(0xFF2BD9A0),
    onTertiary = Color(0xFF00210C),
    tertiaryContainer = Color(0xFF0B4A3A),
    onTertiaryContainer = Color(0xFFCDEBFF),
    error = Color(0xFFFF6B6B), // Light red (disconnected)
    errorContainer = Color(0xFF7A1F1F),
    onError = Color(0xFF3A0000),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF050B1A),
    onBackground = Color(0xFFE6EEF9),
    surface = Color(0xFF050B1A),
    onSurface = Color(0xFFE6EEF9),
    surfaceVariant = Color(0xFF0B1A33),
    onSurfaceVariant = Color(0xFFA9BBD6),
    outline = Color(0xFF3E5E8C),
    outlineVariant = Color(0xFF16305A),
    inverseSurface = Color(0xFFE6EEF9),
    inverseOnSurface = Color(0xFF050B1A),
    inversePrimary = Color(0xFF1EA7FF),
    scrim = Color(0xFF000000),
    surfaceTint = Color(0xFF1EA7FF),
    surfaceContainerLowest = Color(0xFF030812),
    surfaceContainerLow = Color(0xFF08142A),
    surfaceContainer = Color(0xFF0B1B38),
    surfaceContainerHigh = Color(0xFF102446),
    surfaceContainerHighest = Color(0xFF152D57),
)

// Semantic Colors
val colorPing = Color(0xFF2BD9A0) // Green
val colorPingRed = Color(0xFFFF0099) // Pink Red
val colorConfigType = Color(0xFFFFC93C) // Orange
val colorFabActive = Color(0xFF1EA7FF) // Orange
val colorFabInactiveLight = Color(0xFF9C9C9C) // Gray
val colorFabInactiveDark = Color(0xFF646464) // Dark Gray
val dividerColorLight = Color(0xFFE0E0E0) // Light Gray
val dividerColorDark = Color(0xFF424242) // Dark Gray

class SdlPalette(
    val name: String,
    val primary: Color,
    val container: Color,
    val tertiary: Color,
    val secondary: Color,
)

val SdlPalettes = listOf(
    SdlPalette("Bleu", Color(0xFF1EA7FF), Color(0xFF0B1A33), Color(0xFF2BD9A0), Color(0xFFFFC93C)),
    SdlPalette("Vert", Color(0xFF1B8A3E), Color(0xFF10301B), Color(0xFF3DDC6E), Color(0xFFD4AF37)),
    SdlPalette("Violet", Color(0xFF8B5CF6), Color(0xFF241A45), Color(0xFFC084FC), Color(0xFFFFC93C)),
    SdlPalette("Orange", Color(0xFFF97910), Color(0xFF3A2008), Color(0xFFFFB366), Color(0xFF2BD9A0)),
)

private fun ColorScheme.withPalette(index: Int): ColorScheme {
    val p = SdlPalettes.getOrElse(index) { SdlPalettes[0] }
    return copy(
        primary = p.primary,
        primaryContainer = p.container,
        tertiary = p.tertiary,
        secondary = p.secondary,
        surfaceTint = p.primary,
        inversePrimary = p.primary,
    )
}

object ThemeManager {
    private val _palette = MutableStateFlow(MmkvManager.decodeSettingsInt("sdl_palette", 0))
    val palette: StateFlow<Int> = _palette.asStateFlow()

    fun setPalette(index: Int) {
        MmkvManager.encodeSettings("sdl_palette", index)
        _palette.value = index
    }

    private val _themeMode = MutableStateFlow(
        MmkvManager.decodeSettingsString(AppConfig.PREF_UI_MODE_NIGHT, "2") ?: "2"
    )
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _dynamicColorEnabled = MutableStateFlow(
        MmkvManager.decodeSettingsBool(AppConfig.PREF_DYNAMIC_COLOR, false)
    )
    val dynamicColorEnabled: StateFlow<Boolean> = _dynamicColorEnabled.asStateFlow()

    fun setThemeMode(mode: String) {
        MmkvManager.encodeSettings(AppConfig.PREF_UI_MODE_NIGHT, mode)
        _themeMode.value = mode
    }

    fun setDynamicColorEnabled(enabled: Boolean) {
        MmkvManager.encodeSettings(AppConfig.PREF_DYNAMIC_COLOR, enabled)
        _dynamicColorEnabled.value = enabled
    }

    fun refresh() {
        _themeMode.value =
            MmkvManager.decodeSettingsString(AppConfig.PREF_UI_MODE_NIGHT, "2") ?: "2"
        _dynamicColorEnabled.value =
            MmkvManager.decodeSettingsBool(AppConfig.PREF_DYNAMIC_COLOR, false)
    }
}

@Composable
fun resolveDarkTheme(): Boolean {
    val mode by ThemeManager.themeMode.collectAsState()
    return when (mode) {
        "1" -> false
        "2" -> true
        else -> isSystemInDarkTheme()
    }
}

val LocalDarkTheme = compositionLocalOf { false }

@Composable
fun AppTheme(
    darkTheme: Boolean = resolveDarkTheme(),
    content: @Composable () -> Unit
) {
    val dynamicColor by ThemeManager.dynamicColorEnabled.collectAsState()
    val paletteIndex by ThemeManager.palette.collectAsState()
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColor.withPalette(paletteIndex)
        else -> LightColor
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity ?: return@SideEffect
            val window = activity.window
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalDarkTheme provides darkTheme,
        LocalAppNotification provides AppNotificationManager
    ) {
        MaterialTheme(
            colorScheme = colorScheme
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AppNotificationBridge()
                content()
            }
        }
    }
}
