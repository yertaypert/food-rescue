package com.yertaypert.foodrescue

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import com.yertaypert.foodrescue.presentation.components.*
import com.yertaypert.foodrescue.presentation.theme.FoodRescueTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class PolishScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun accountChoicesScrollAndDismissWithoutSelecting() {
        var open by mutableStateOf(true)
        var choice = ""
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 1.6f)) {
                FoodRescueTheme(darkTheme = true) {
                    if (open) AuthChoiceSheet({ open = false }, { choice = "user" },
                        { choice = "business" }, { choice = "login" })
                }
            }
        }
        compose.onNodeWithContentDescription("Close").performClick()
        compose.runOnIdle { assertEquals("", choice); open = true }
        compose.onNodeWithText("I have food to give").performScrollTo().performClick()
        compose.runOnIdle { assertEquals("business", choice) }
    }

    @Test fun illustrationsKeepActionsAccessibleAtLargeText() {
        var art by mutableStateOf(EmptyArt.Bag)
        var taps = 0
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                FoodRescueTheme(darkTheme = art.ordinal % 2 == 0) {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        EmptyState("No listings right now", "Check back soon for new pickups in Almaty.", art) {
                            PrimaryButton(onClick = { taps++ }) { androidx.compose.material3.Text("Refresh") }
                        }
                    }
                }
            }
        }
        for (variant in EmptyArt.entries) {
            compose.runOnIdle { art = variant }
            compose.onNodeWithText("Refresh").performScrollTo().assertIsDisplayed().performClick()
        }
        compose.runOnIdle { assertEquals(EmptyArt.entries.size, taps) }
    }

    @Test fun discardChangesDialogKeepsEditingOrDiscards() {
        var discarded = 0
        var kept = 0
        compose.setContent {
            FoodRescueTheme {
                DiscardChangesDialog(
                    onDiscard = { discarded++ },
                    onKeepEditing = { kept++ }
                )
            }
        }
        compose.onNodeWithText("Discard changes?").assertIsDisplayed()
        compose.onNodeWithText("Keep editing").performClick()
        compose.runOnIdle {
            assertEquals(1, kept)
            assertEquals(0, discarded)
        }
        compose.onNodeWithText("Discard").performClick()
        compose.runOnIdle { assertEquals(1, discarded) }
    }
}
