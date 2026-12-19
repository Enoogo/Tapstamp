package com.enoogo.tapstamp

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasStateDescription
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
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.pressBack
import com.enoogo.tapstamp.data.CategoryEntity
import com.enoogo.tapstamp.data.DataStoreActiveCategoryStore
import com.enoogo.tapstamp.data.LogEntryEntity
import com.enoogo.tapstamp.data.Option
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
        store.setOption(Option.CONFIRM_ENTRY_DELETE, true)
        store.setOption(Option.KEYBOARD_ON_RETURN, false)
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
    fun aboutChartHelpAndFullValuesOpenOnTap() {
        waitForLaunchFocus()
        composeRule.onNodeWithTag("about_button").performClick()
        composeRule.onNodeWithText("time stamped log").assertIsDisplayed()
        composeRule.onNodeWithTag("repository_link").assertIsDisplayed()
        pressBack()
        val input = composeRule.onNodeWithTag("numeric_entry_input")
        input.performTextInput("1234567890123.75")
        input.performImeAction()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("values_line_canvas").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("metric_Mean").performClick()
        composeRule.onNode(hasTestTag("metric_full") and hasText("1,234,567,890,123.75")).assertIsDisplayed()
        composeRule.onNodeWithText("Close").performClick()
        composeRule.onNodeWithText("Chronological readings").assertDoesNotExist()
        composeRule.onNodeWithTag("values_info").performClick()
        composeRule.onNodeWithText("Chronological readings").assertIsDisplayed()
        composeRule.onNodeWithText("Close").performClick()
        composeRule.onNodeWithTag("dashboard_lazy_list").performScrollToNode(hasTestTag("rate_info"))
        composeRule.onNodeWithTag("rate_info").performClick()
        composeRule.onNodeWithText("Δvalue / Δminutes", substring = true).assertIsDisplayed()
    }

    @Test
    fun categoriesCanBeRenamedAndSearchedAndEmptyOnesRequireConfirmation() {
        waitForLaunchFocus()
        val manage = composeRule.onNodeWithTag("manage_categories_icon_button")
        manage.performClick()
        composeRule.onNodeWithTag("new_category_name_input").performTextInput("Steps")
        composeRule.onNodeWithTag("create_category_button").performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodes(hasText("Steps · 0")).fetchSemanticsNodes().isNotEmpty()
        }
        val id = runBlocking {
            TapstampDatabase.getInstance(ApplicationProvider.getApplicationContext())
                .categoryDao().observeAll().first().single { it.name == "Steps" }.id
        }
        manage.performClick()
        composeRule.onNodeWithTag("rename_$id").performClick()
        composeRule.onNodeWithTag("rename_input").performTextReplacement("General")
        composeRule.onNodeWithTag("rename_save").performClick()
        composeRule.onNodeWithText("Enter a unique, non-empty category name").assertIsDisplayed()
        composeRule.onNodeWithTag("rename_input").performTextReplacement("Walking")
        composeRule.onNodeWithTag("rename_save").performClick()
        composeRule.onNodeWithTag("category_search").performClick()
        composeRule.onNodeWithTag("category_query").performTextInput("WAL")
        composeRule.onNodeWithTag("manage_category_row_1").assertDoesNotExist()
        composeRule.onNodeWithTag("delete_category_$id").performClick()
        composeRule.onNodeWithTag("confirm_delete_category_button").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithTag("category_settings").performClick()
        composeRule.onNodeWithTag("confirm_deletion").assertIsOn()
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
        composeRule.onNodeWithTag("settings_import_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_keyboard").performScrollTo().assertIsOn().performClick()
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

        composeRule.onNodeWithTag("new_category_button").assertDoesNotExist()
        composeRule.onNodeWithTag("about_button").assertIsDisplayed()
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

        list.performScrollToIndex(0)
        composeRule.onNodeWithTag("manage_categories_icon_button").performClick()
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
        composeRule.onNodeWithTag("settings_export_data_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_clear_category_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_clear_all_button").performScrollTo().assertIsDisplayed()

        // Clear all logged entries via Settings
        composeRule.onNodeWithTag("settings_clear_all_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_clear_all_button").performClick()
        composeRule.waitForIdle()
        list.performScrollToNode(hasTestTag("category_selector_strip"))
        composeRule.onNodeWithText("General · 0").assertIsDisplayed()
    }

    @Test
    fun chartPinchScrubPanAndJumpFollowTheSelectedEntry() {
        waitForLaunchFocus()
        val db = TapstampDatabase.getInstance(ApplicationProvider.getApplicationContext())
        val now = System.currentTimeMillis()
        val ids = runBlocking {
            (1..5).map { i ->
                db.logEntryDao().insert(LogEntryEntity(value = i.toDouble(), startTimestampMillis = now + i))
            }
        }
        val list = composeRule.onNodeWithTag("dashboard_lazy_list")
        composeRule.waitUntil(7000) {
            composeRule.onAllNodes(hasContentDescription("5 points", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        list.performScrollToIndex(4)
        val chart = composeRule.onNodeWithTag("values_line_canvas")
        chart.performTouchInput {
            val start = 56.dp.toPx()
            val plot = width - start - 14.dp.toPx()
            fun at(x: Float) = Offset(start + x * plot, centerY - 6.dp.toPx())
            down(0, at(0.4f))
            down(1, at(0.6f))
            moveTo(1, at(0.8f))
            up(1)
            up(0)
        }
        chart.assert(hasStateDescription("Zoom 200%"))
        chart.performTouchInput {
            val mid = Offset(centerX + 21.dp.toPx(), centerY - 6.dp.toPx())
            click(mid)
        }
        chart.assert(hasContentDescription("Selected: 3", substring = true))
        chart.performTouchInput {
            down(Offset(centerX + 21.dp.toPx(), centerY - 6.dp.toPx()))
            moveTo(Offset(width - 16.dp.toPx(), centerY))
            up()
        }
        chart.assert(hasContentDescription("Selected: 4", substring = true))
        chart.performTouchInput {
            down(Offset(centerX, height * 0.8f))
            moveTo(Offset(width * 0.8f, height * 0.8f))
            up()
        }
        chart.assert(hasContentDescription("Selected: 4", substring = true))
        composeRule.onNodeWithTag("jump_to_entry").performClick()
        composeRule.onNodeWithTag("entry_row_${ids[3]}").assertIsDisplayed()
    }

    @Test
    fun searchesRespectScopeAndCategoryChipsCanBeCombined() {
        waitForLaunchFocus()
        val db = TapstampDatabase.getInstance(ApplicationProvider.getApplicationContext())
        val now = System.currentTimeMillis()
        val other = runBlocking { db.categoryDao().insert(CategoryEntity(name = "Walking")) }
        val (number, note, old) = runBlocking {
            val dao = db.logEntryDao()
            Triple(
                dao.insert(LogEntryEntity(value = 12345.0, startTimestampMillis = now)),
                dao.insert(LogEntryEntity(value = null, text = "Coffee 休息", categoryId = other, startTimestampMillis = now)),
                dao.insert(LogEntryEntity(value = null, text = "Coffee yesterday", categoryId = other, startTimestampMillis = now - 172800000L)),
            )
        }
        composeRule.waitUntil(5000) {
            composeRule.onAllNodes(hasText("Walking · 2")).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("category_chip_$other").assertIsNotSelected().performClick()
        composeRule.waitUntil(5000) {
            composeRule.onAllNodes(hasContentDescription("2 points", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("category_chip_1").assertIsSelected()
        composeRule.onNodeWithTag("category_chip_$other").assertIsSelected()
        val list = composeRule.onNodeWithTag("dashboard_lazy_list")
        list.performScrollToNode(hasTestTag("entries_search"))
        composeRule.onNodeWithTag("entries_search").performClick()
        val query = composeRule.onNodeWithTag("entries_query")
        query.assertIsFocused().performTextInput("coffee")
        composeRule.onNodeWithTag("entry_row_$note").assertIsDisplayed()
        composeRule.onNodeWithTag("entry_row_$number").assertDoesNotExist()
        composeRule.onNodeWithTag("entry_row_$old").assertDoesNotExist()
        query.performTextReplacement("12,345")
        composeRule.onNodeWithTag("entry_row_$number").assertIsDisplayed()
        composeRule.onNodeWithTag("entry_row_$note").assertDoesNotExist()
        composeRule.onNodeWithTag("global_search").performClick()
        composeRule.onNodeWithTag("global_query").assertIsFocused().performTextInput("yesterday")
        composeRule.waitUntil(5000) {
            composeRule.onAllNodesWithTag("entry_row_$old").fetchSemanticsNodes().isNotEmpty() &&
                composeRule.onAllNodesWithTag("entry_row_$note").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithTag("delete_entry_$old").performClick()
        composeRule.onNodeWithTag("confirm_delete_entry").assertIsDisplayed()
        composeRule.onNodeWithText("Cancel").performClick()
        composeRule.onNodeWithTag("entry_row_$old").assertIsDisplayed()
    }
}
