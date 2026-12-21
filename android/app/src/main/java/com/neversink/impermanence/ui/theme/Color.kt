package com.neversink.impermanence.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

internal val PaperLight = lightColorScheme(
    primary = Color(0xFF91441F), onPrimary = Color(0xFFFFF9F0),
    secondary = Color(0xFF716357), onSecondary = Color.White,
    primaryContainer = Color(0xFFF2E8D8), onPrimaryContainer = Color(0xFF713214),
    secondaryContainer = Color(0xFFF2E8D8), onSecondaryContainer = Color(0xFF302D29),
    background = Color(0xFFFFFCF6), onBackground = Color(0xFF302D29),
    surface = Color(0xFFFFFCF6), onSurface = Color(0xFF302D29),
    surfaceVariant = Color(0xFFF2E8D8), onSurfaceVariant = Color(0xFF716357),
    outline = Color(0xFF87796C), outlineVariant = Color(0xFFDFD9CD),
    surfaceTint = Color(0xFF91441F)
)

internal val PaperDark = darkColorScheme(
    primary = Color(0xFFF7B288), onPrimary = Color(0xFF23170F),
    secondary = Color(0xFFC1B8A9), onSecondary = Color(0xFF201E1B),
    primaryContainer = Color(0xFF49301F), onPrimaryContainer = Color(0xFFFFD4B9),
    secondaryContainer = Color(0xFF383028), onSecondaryContainer = Color(0xFFFAF2DF),
    background = Color(0xFF201E1B), onBackground = Color(0xFFFAF2DF),
    surface = Color(0xFF201E1B), onSurface = Color(0xFFFAF2DF),
    surfaceVariant = Color(0xFF383028), onSurfaceVariant = Color(0xFFC1B8A9),
    outline = Color(0xFFA79888), outlineVariant = Color(0xFF524B41),
    surfaceTint = Color(0xFFF7B288)
)
