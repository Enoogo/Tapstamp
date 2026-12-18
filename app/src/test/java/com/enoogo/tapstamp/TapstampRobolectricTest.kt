package com.enoogo.tapstamp

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.pressBack
import com.enoogo.tapstamp.data.DataStoreActiveCategoryStore
import com.enoogo.tapstamp.data.TapstampDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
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

    @After
    fun resetApplicationState() = runBlocking {
        // The Preferences DataStore delegate can outlive the individual Robolectric activity.
        val store = DataStoreActiveCategoryStore(ApplicationProvider.getApplicationContext())
        store.setShowKeyboard(true)
        store.setAllowText(false)
        store.setActiveCategoryId(1L)
        val db = TapstampDatabase.getInstance(ApplicationProvider.getApplicationContext())
        db.logEntryDao().deleteAll()
        db.categoryDao().observeAll().first().filter { it.id != 1L }.forEach { db.categoryDao().deleteById(it.id) }
    }

    private fun savedId() = runBlocking {
        TapstampDatabase.getInstance(ApplicationProvider.getApplicationContext())
            .logEntryDao().observeAllOrdered().first().single().id
    }

    private fun waitForLaunchFocus() {
        composeRule.waitUntil(5000) {
            composeRule.onAllNodes(hasTestTag("numeric_entry_input") and isFocused()).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun scrollingAndSettingsDoNotReopenTheKeyboardOrDiscardTheDraft() {
        val input = composeRule.onNodeWithTag("numeric_entry_input")
        waitForLaunchFocus()
        input.performTextInput("123.5")
        composeRule.onNodeWithTag("start_timestamp_badge").performTouchInput { click() }
        input.assertIsNotFocused()
        val list = composeRule.onNodeWithTag("dashboard_lazy_list")
        list.performScrollToIndex(4)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quick_log_card").assertDoesNotExist()
        list.performScrollToIndex(0)
        input.assertIsDisplayed().assertIsNotFocused()
        composeRule.onNodeWithText("123.5").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_button").performClick()
        composeRule.onNodeWithTag("settings_location").assertIsOff()
        composeRule.onNodeWithTag("settings_import_button").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_keyboard").assertIsOn().performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodes(hasTestTag("settings_keyboard") and isOn()).fetchSemanticsNodes().isEmpty()
        }
        pressBack()
        input.assertIsNotFocused()
    }

    @Test
    fun editingAnEntryUpdatesTheDashboardAndKeepsTheOldValue() {
        val input = composeRule.onNodeWithTag("numeric_entry_input")
        waitForLaunchFocus()
        input.performTextInput("7.25")
        input.performImeAction()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("values_line_canvas").fetchSemanticsNodes().isNotEmpty()
        }
        val list = composeRule.onNodeWithTag("dashboard_lazy_list")
        val id = savedId()
        list.performScrollToIndex(5)
        composeRule.waitForIdle()
        list.performScrollToNode(hasTestTag("edit_entry_$id"))
        composeRule.onNodeWithTag("edit_entry_$id").performClick()
        composeRule.onNodeWithTag("edit_value").performTextReplacement("8.75")
        composeRule.onNodeWithTag("edit_time").performTextReplacement("01:23:45.678")
        composeRule.onNodeWithTag("save_entry").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("info_entry_$id").performClick()
        composeRule.onNodeWithTag("entry_details").assertIsDisplayed()
        composeRule.onNodeWithText("Previous value").assertIsDisplayed()
        composeRule.onNodeWithText("7.25").assertIsDisplayed()
        val inDetails = hasAnyAncestor(hasTestTag("entry_details"))
        composeRule.onNode(inDetails and hasText("8.75")).assertIsDisplayed()
        composeRule.onNode(inDetails and hasText("01:23:45.678", substring = true)).assertIsDisplayed()
    }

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
        val id = savedId()
        list.performScrollToNode(hasTestTag("entry_row_$id"))
        composeRule.onNodeWithTag("entry_row_$id").assertIsDisplayed()
    }

    @Test
    fun autoFocusesInput_supportsRepeatLastValue_categories_andSettingsMenu() {
        composeRule.waitForIdle()

        val input = composeRule.onNodeWithTag("numeric_entry_input")
        waitForLaunchFocus()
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
