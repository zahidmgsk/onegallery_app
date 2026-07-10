package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// 1. Oxygen Dark Scheme (Signature Red & Deep Slate Black)
val OxygenDarkColorScheme = darkColorScheme(
    primary = Color(0xFFEF4444), // Signature OnePlus Red
    secondary = Color(0xFFEF4444),
    tertiary = Color(0xFF94A3B8), // Muted grey
    background = Color(0xFF040405), // Pure pitch deep space dark
    surface = Color(0xFF111214), // Dark slate-black
    secondaryContainer = Color(0xFF1E2024), // Elegant card grey
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = Color(0xFFE2E8F0),
    onSurface = Color(0xFFFFFFFF),
    primaryContainer = Color(0x33EF4444)
)

// 2. Carbon Slate Scheme (Ice Blue & Carbon Slate Navy)
val CarbonSlateColorScheme = darkColorScheme(
    primary = Color(0xFF60A5FA), // Accent Ice Blue
    secondary = Color(0xFF3B82F6),
    tertiary = Color(0xFF64748B),
    background = Color(0xFF090D16), // Deep rich Navy Slate background
    surface = Color(0xFF111827), // Slate-900 surface
    secondaryContainer = Color(0xFF1F2937), // Slate-800 card surface
    onPrimary = Color.Black,
    onSecondary = Color.White,
    onBackground = Color(0xFFF1F5F9),
    onSurface = Color(0xFFFFFFFF),
    primaryContainer = Color(0x2260A5FA)
)

// 3. Sunset Emerald Scheme (Forest Dark Green & Gold/Amber Accent)
val SunsetEmeraldColorScheme = darkColorScheme(
    primary = Color(0xFFF59E0B), // Radiant Amber
    secondary = Color(0xFFD97706),
    tertiary = Color(0xFF9CA3AF),
    background = Color(0xFF02170D), // Ultra dark forest background
    surface = Color(0xFF052416), // Emerald forest surface
    secondaryContainer = Color(0xFF063A23), // Forest card green
    onPrimary = Color.Black,
    onSecondary = Color.White,
    onBackground = Color(0xFFFEF3C7),
    onSurface = Color(0xFFFFFFFF),
    primaryContainer = Color(0x22F59E0B)
)

// 4. Cyber Vibe Scheme (Electric Purple & Neon Pink Highlight)
val CyberVibeColorScheme = darkColorScheme(
    primary = Color(0xFFEC4899), // Neon Hot Pink
    secondary = Color(0xFFD946EF), // Neon Magenta
    tertiary = Color(0xFFA78BFA), // Pastel Violet
    background = Color(0xFF0F0826), // Deep cosmic purple
    surface = Color(0xFF1D1145), // Cosmic surface
    secondaryContainer = Color(0xFF2E1065), // Rich neon card purple
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = Color(0xFFFAE8FF),
    onSurface = Color(0xFFFFFFFF),
    primaryContainer = Color(0x22EC4899)
)

// 5. Nordic Mint Scheme (Mint Teal & Clean Nordic White Light Theme)
val NordicMintColorScheme = lightColorScheme(
    primary = Color(0xFF0D9488), // Arctic Teal
    secondary = Color(0xFF14B8A6),
    tertiary = Color(0xFF64748B), // Slate-500
    background = Color(0xFFF1F5F9), // Pure Arctic White background
    surface = Color(0xFFFFFFFF), // Brilliant white
    secondaryContainer = Color(0xFFE2E8F0), // Cool blueish light grey card
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = Color(0xFF0F172A),
    onSurface = Color(0xFF0F172A),
    primaryContainer = Color(0xFFCCFBF1)
)

@Composable
fun MyApplicationTheme(
    themeId: String = "oxygen_dark",
    content: @Composable () -> Unit,
) {
    val colorScheme = when (themeId) {
        "carbon_slate" -> CarbonSlateColorScheme
        "nordic_mint" -> NordicMintColorScheme
        "sunset_emerald" -> SunsetEmeraldColorScheme
        "cyber_vibe" -> CyberVibeColorScheme
        else -> OxygenDarkColorScheme // oxygen_dark / default
    }
    MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}
