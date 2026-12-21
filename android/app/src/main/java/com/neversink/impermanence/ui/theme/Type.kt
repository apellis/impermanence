package com.neversink.impermanence.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp

val Typography = Typography().let { base ->
    base.copy(
        headlineLarge = base.headlineLarge.copy(fontFamily = FontFamily.Serif, letterSpacing = (-1).sp),
        headlineSmall = base.headlineSmall.copy(fontFamily = FontFamily.Serif, letterSpacing = (-0.5).sp),
        displaySmall = base.displaySmall.copy(fontFamily = FontFamily.Serif, letterSpacing = (-1).sp),
        displayMedium = base.displayMedium.copy(fontFamily = FontFamily.Serif, letterSpacing = (-1).sp)
    )
}
