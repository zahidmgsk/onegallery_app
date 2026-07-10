package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Default colors preserved for backup/static reference
val DefaultOnePlusRed = Color(0xFFEF4444)            // Modern red
val DefaultOnePlusDarkGrey = Color(0xFF121314)          // Soft dark navigation backing
val DefaultOnePlusBackgroundBlack = Color(0xFF000000)   // Absolute deep pure dark slate background
val DefaultOnePlusCardDark = Color(0xFF0F172A)         // Elegant rich slate-900 surface wrapper
val DefaultOnePlusWhite = Color(0xFFFFFFFF)
val DefaultOnePlusLightGrey = Color(0xFFE2E8F0)         // Clean light gray
val DefaultOnePlusAccentGrey = Color(0xFF64748B)        // Cool muted slate-500

// Dynamic theme properties - they are @Composable and automatically reactive!
val OnePlusRed: Color
    @Composable
    get() = MaterialTheme.colorScheme.primary

val OnePlusDarkGrey: Color
    @Composable
    get() = MaterialTheme.colorScheme.surface

val OnePlusBackgroundBlack: Color
    @Composable
    get() = MaterialTheme.colorScheme.background

val OnePlusCardDark: Color
    @Composable
    get() = MaterialTheme.colorScheme.secondaryContainer

val OnePlusWhite: Color
    @Composable
    get() = MaterialTheme.colorScheme.onSurface

val OnePlusLightGrey: Color
    @Composable
    get() = MaterialTheme.colorScheme.onBackground

val OnePlusAccentGrey: Color
    @Composable
    get() = MaterialTheme.colorScheme.tertiary

val OneGalleryBorder: Color
    @Composable
    get() = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)

// Original placeholders preserved for compatibility
val Purple80 = Color(0xFF60A5FA)
val PurpleGrey80 = Color(0xFF94A3B8)
val Pink80 = Color(0xFFCBD5E1)
val Purple40 = Color(0xFF1E293B)
val PurpleGrey40 = Color(0xFF0F172A)
val Pink40 = Color(0xFF020617)
