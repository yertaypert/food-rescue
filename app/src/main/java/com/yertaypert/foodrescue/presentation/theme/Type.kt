package com.yertaypert.foodrescue.presentation.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private fun text(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontSize = size.sp, lineHeight = line.sp, fontWeight = weight)

val Typography = Typography(
    headlineLarge = text(32, 40, FontWeight.Bold),
    headlineMedium = text(26, 32, FontWeight.Bold),
    headlineSmall = text(24, 30, FontWeight.Bold),
    titleLarge = text(22, 28, FontWeight.SemiBold),
    titleMedium = text(16, 22, FontWeight.SemiBold),
    titleSmall = text(14, 20, FontWeight.SemiBold),
    bodyLarge = text(16, 24),
    bodyMedium = text(14, 20),
    bodySmall = text(12, 18),
    labelLarge = text(14, 20, FontWeight.SemiBold),
    labelMedium = text(12, 16, FontWeight.SemiBold),
    labelSmall = text(11, 16, FontWeight.Medium)
)
