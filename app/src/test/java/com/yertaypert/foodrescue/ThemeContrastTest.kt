package com.yertaypert.foodrescue

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.yertaypert.foodrescue.presentation.theme.DarkColorScheme
import com.yertaypert.foodrescue.presentation.theme.LightColorScheme
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {
    private fun check(foreground: Color, background: Color, minimum: Float = 4.5f) {
        val a = foreground.luminance()
        val b = background.luminance()
        val ratio = (maxOf(a, b) + 0.05f) / (minOf(a, b) + 0.05f)
        assertTrue("$foreground on $background has contrast $ratio", ratio >= minimum)
    }

    @Test fun textIconsAndBadgesInBothThemes() {
        for (scheme in listOf(LightColorScheme, DarkColorScheme)) with(scheme) {
            check(onPrimary, primary)
            check(onPrimaryContainer, primaryContainer)
            check(onSecondaryContainer, secondaryContainer)
            check(onTertiaryContainer, tertiaryContainer)
            check(onError, error)
            check(onErrorContainer, errorContainer)
            check(inverseOnSurface, inverseSurface)
            for (base in listOf(background, surface, surfaceContainer, surfaceContainerHigh)) {
                check(onSurface, base)
                check(onSurfaceVariant, base)
                check(primary, base)
                check(error, base)
                check(outline, base, 3f)
            }
            for (accent in listOf(primary, secondary, tertiary, error, outline)) {
                val badge = accent.copy(alpha = .18f).compositeOver(surface)
                check(onSurface, badge)
                check(accent, badge, 3f)
            }
        }
    }
}
