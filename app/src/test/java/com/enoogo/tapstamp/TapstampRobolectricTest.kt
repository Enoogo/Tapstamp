package com.enoogo.tapstamp

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.espresso.Espresso.pressBack
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class TapstampRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun settingsEnablesTextAndChartsShowTheNote() {
        composeRule.onNodeWithTag("settings_button").performClick()
        val toggle = composeRule.onNodeWithTag("settings_allow_text")
        toggle.assertIsOff().performClick()
        // DataStore commits on an IO dispatcher outside the Compose test clock.
        composeRule.waitUntil(5000) {
            composeRule.onAllNodes(hasTestTag("settings_allow_text") and isOn())
                .fetchSemanticsNodes().isNotEmpty()
        }
        pressBack()
        composeRule.waitForIdle()

        val input = composeRule.onNodeWithTag("numeric_entry_input")
        val note = "休息五分钟，回来后再测一次"
        input.performTextInput(note)
        input.performImeAction()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("values_line_canvas").fetchSemanticsNodes().isNotEmpty()
        }
        val list = composeRule.onNodeWithTag("dashboard_lazy_list")
        list.performScrollToNode(hasTestTag("values_line_canvas"))
        composeRule.onNode(hasTestTag("values_line_canvas") and hasContentDescription(note, substring = true))
            .assertIsDisplayed().performTouchInput { click() }
        list.performScrollToNode(hasTestTag("rate_line_canvas"))
        composeRule.onNode(hasTestTag("rate_line_canvas") and hasContentDescription(note, substring = true))
            .assertIsDisplayed()
        list.performScrollToNode(hasTestTag("entry_row_1"))
        composeRule.onNodeWithTag("entry_row_1").assertIsDisplayed()
    }

    @Test
    fun autoFocusesInput_supportsRepeatLastValue_categories_andSettingsMenu() {
        composeRule.waitForIdle()

        val input = composeRule.onNodeWithTag("numeric_entry_input")
        input.assertIsDisplayed()
        input.assertIsFocused()

        // Toolbar has New Category and Settings buttons
        composeRule.onNodeWithTag("new_category_button").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_button").assertIsDisplayed()

        // Type first entry and submit via IME Done
        input.performTextInput("42.5")
        composeRule.waitForIdle()
        input.performImeAction()
        composeRule.waitForIdle()
        input.assertIsFocused()

        // Repeat last value shortcut when submitting empty input
        input.performImeAction()
        composeRule.waitForIdle()
        input.assertIsFocused()

        val list = composeRule.onNodeWithTag("dashboard_lazy_list")
        list.performScrollToNode(hasTestTag("values_line_canvas"))
        composeRule.onNodeWithTag("values_line_canvas").assertIsDisplayed()

        list.performScrollToNode(hasTestTag("rate_chart_card"))
        composeRule.onNodeWithTag("rate_line_canvas").assertExists()

        // Create a new category via New Category button
        composeRule.onNodeWithTag("new_category_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("new_category_name_input").performTextInput("Heart Rate")
        composeRule.onNodeWithTag("create_category_button").performClick()
        composeRule.waitForIdle()

        // Newly created category shows empty state (filtered independently from General)
        list.performScrollToNode(hasTestTag("empty_state_card"))
        composeRule.onNodeWithTag("empty_state_card").assertIsDisplayed()

        // Open Settings and verify Export Data, Clear Category Data, Clear All Logged Entries
        composeRule.onNodeWithTag("settings_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_export_data_button").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_clear_category_button").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_clear_all_button").assertIsDisplayed()

        // Clear all logged entries via Settings
        composeRule.onNodeWithTag("settings_clear_all_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_clear_all_button").performClick()
        composeRule.waitForIdle()
        list.performScrollToNode(hasTestTag("category_selector_strip"))
        composeRule.onNodeWithText("General · 0").assertIsDisplayed()
    }
}
