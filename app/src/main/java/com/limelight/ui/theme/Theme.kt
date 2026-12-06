package com.limelight.ui.theme

import android.app.WallpaperManager
import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.limelight.R
import java.util.Locale

private val LightColors = lightColorScheme(
    primary = Color(0xFF415F91),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD6E3FF),
    onPrimaryContainer = Color(0xFF001B3E),
    secondary = Color(0xFF565F71),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDAE2F9),
    onSecondaryContainer = Color(0xFF131C2B),
    tertiary = Color(0xFF705575),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFAD8FD),
    onTertiaryContainer = Color(0xFF29132D),
    background = Color(0xFFF9F9FF),
    onBackground = Color(0xFF191C20),
    surface = Color(0xFFF9F9FF),
    onSurface = Color(0xFF191C20),
    surfaceVariant = Color(0xFFE0E2EC),
    onSurfaceVariant = Color(0xFF44474E),
    outline = Color(0xFF74777F),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFAAC7FF),
    onPrimary = Color(0xFF0A305F),
    primaryContainer = Color(0xFF284777),
    onPrimaryContainer = Color(0xFFD6E3FF),
    secondary = Color(0xFFBEC6DC),
    onSecondary = Color(0xFF283141),
    secondaryContainer = Color(0xFF3E4759),
    onSecondaryContainer = Color(0xFFDAE2F9),
    tertiary = Color(0xFFDDBCE0),
    onTertiary = Color(0xFF3F2844),
    tertiaryContainer = Color(0xFF573E5C),
    onTertiaryContainer = Color(0xFFFAD8FD),
    background = Color(0xFF111318),
    onBackground = Color(0xFFE2E2E9),
    surface = Color(0xFF111318),
    onSurface = Color(0xFFE2E2E9),
    surfaceVariant = Color(0xFF44474E),
    onSurfaceVariant = Color(0xFFC4C6D0),
    outline = Color(0xFF8E9099),
)

// Round dot-matrix face used for in-app titles (Latin glyphs; CJK falls back to the system font).
private val DotMatrixFont = FontFamily(
    Font(R.font.dotgothic16, FontWeight.Normal),
)

private val BaseTypography = Typography()

private fun TextStyle.withDotMatrixFont() = copy(fontFamily = DotMatrixFont)

private val MoonlightTypography = Typography(
    displayLarge = BaseTypography.displayLarge.withDotMatrixFont(),
    displayMedium = BaseTypography.displayMedium.withDotMatrixFont(),
    displaySmall = BaseTypography.displaySmall.withDotMatrixFont(),
    headlineLarge = BaseTypography.headlineLarge.withDotMatrixFont(),
    headlineMedium = BaseTypography.headlineMedium.withDotMatrixFont(),
    headlineSmall = BaseTypography.headlineSmall.withDotMatrixFont(),
    titleLarge = BaseTypography.titleLarge.withDotMatrixFont(),
    titleMedium = BaseTypography.titleMedium.withDotMatrixFont(),
    titleSmall = BaseTypography.titleSmall.withDotMatrixFont(),
    labelLarge = BaseTypography.labelLarge.withDotMatrixFont(),
    labelMedium = BaseTypography.labelMedium.withDotMatrixFont(),
)

private val DomesticBrands = listOf(
    "xiaomi", "redmi", "poco", "huawei", "honor", "oppo", "realme", "oneplus",
    "vivo", "iqoo", "meizu", "lenovo", "zte", "nubia", "smartisan", "coolpad",
)

/**
 * Detects whether the current device is running a domestic (Chinese OEM) ROM.
 * Used to force wallpaper-based Monet colors even when a screen opts out of dynamic color.
 */
fun isDomesticUi(): Boolean {
    val identifier = listOf(Build.MANUFACTURER, Build.BRAND, Build.PRODUCT)
        .joinToString(" ")
        .lowercase(Locale.ROOT)
    return DomesticBrands.any { identifier.contains(it) }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MoonlightTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val domesticUi = remember { isDomesticUi() }
    val wallpaperScheme = remember(domesticUi, darkTheme) {
        if (domesticUi && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            wallpaperColorScheme(context, darkTheme)
        } else {
            null
        }
    }

    val colorScheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && (dynamicColor || domesticUi) -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        wallpaperScheme != null -> wallpaperScheme
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        typography = MoonlightTypography,
        content = content,
    )
}

/**
 * Fallback Monet palette for domestic ROMs below Android 12: sample the system
 * wallpaper colors and derive a small tonal palette from them.
 */
private fun wallpaperColorScheme(context: Context, dark: Boolean): ColorScheme? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) {
        return null
    }
    val colors = runCatching {
        (context.getSystemService(Context.WALLPAPER_SERVICE) as? WallpaperManager)
            ?.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
    }.getOrNull() ?: return null

    val primary = Color(colors.primaryColor.toArgb())
    val secondary = colors.secondaryColor?.toArgb()?.let { Color(it) } ?: primary
    val tertiary = colors.tertiaryColor?.toArgb()?.let { Color(it) } ?: primary
    return buildSchemeFromWallpaper(primary, secondary, tertiary, dark)
}

private fun buildSchemeFromWallpaper(
    primary: Color,
    secondary: Color,
    tertiary: Color,
    dark: Boolean,
): ColorScheme {
    val surface = if (dark) Color(0xFF111318) else Color(0xFFF9F9FF)
    val onSurface = if (dark) Color(0xFFE2E2E9) else Color(0xFF191C20)

    val p = if (dark) lerp(primary, Color.White, 0.45f) else lerp(primary, Color.Black, 0.28f)
    val s = if (dark) lerp(secondary, Color.White, 0.40f) else lerp(secondary, Color.Black, 0.20f)
    val t = if (dark) lerp(tertiary, Color.White, 0.40f) else lerp(tertiary, Color.Black, 0.20f)

    fun onColor(color: Color) = if (color.luminance() > 0.5f) Color(0xFF0A305F) else Color.White

    return if (dark) {
        darkColorScheme(
            primary = p,
            onPrimary = onColor(p),
            primaryContainer = lerp(p, surface, 0.62f),
            onPrimaryContainer = lerp(p, Color.White, 0.78f),
            secondary = s,
            onSecondary = onColor(s),
            secondaryContainer = lerp(s, surface, 0.62f),
            onSecondaryContainer = lerp(s, Color.White, 0.78f),
            tertiary = t,
            onTertiary = onColor(t),
            tertiaryContainer = lerp(t, surface, 0.62f),
            onTertiaryContainer = lerp(t, Color.White, 0.78f),
            background = surface,
            onBackground = onSurface,
            surface = surface,
            onSurface = onSurface,
        )
    } else {
        lightColorScheme(
            primary = p,
            onPrimary = onColor(p),
            primaryContainer = lerp(p, Color.White, 0.82f),
            onPrimaryContainer = lerp(p, Color.Black, 0.55f),
            secondary = s,
            onSecondary = onColor(s),
            secondaryContainer = lerp(s, Color.White, 0.82f),
            onSecondaryContainer = lerp(s, Color.Black, 0.55f),
            tertiary = t,
            onTertiary = onColor(t),
            tertiaryContainer = lerp(t, Color.White, 0.82f),
            onTertiaryContainer = lerp(t, Color.Black, 0.55f),
            background = surface,
            onBackground = onSurface,
            surface = surface,
            onSurface = onSurface,
        )
    }
}
