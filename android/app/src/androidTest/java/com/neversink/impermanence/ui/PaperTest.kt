package com.neversink.impermanence.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.neversink.impermanence.ui.screens.quick.QuickSitScreen
import com.neversink.impermanence.ui.theme.ImpermanenceTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PaperTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun darkSetupKeepsStartReachableWhenEditingBells() {
        compose.setContent {
            ImpermanenceTheme(useDarkTheme = true) { QuickSitScreen(onClose = {}) }
        }
        compose.onNodeWithContentDescription("Set quick sit to 15 minutes").assertIsSelected()
        compose.onNodeWithText("Classic Bell").performClick()
        compose.onNodeWithContentDescription("Increase end chimes").performClick()
        compose.onNodeWithText("1 at start · 2 at end").assertIsDisplayed()
        compose.onNodeWithText("Start").assertIsDisplayed()
    }
}
