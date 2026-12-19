package com.enoogo.tapstamp.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.enoogo.tapstamp.domain.NumberFormatter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class Option(keyName: String, val default: Boolean) {
    KEYBOARD_ON_RETURN("keyboard_on_return", false),
    CONFIRM_ENTRY_DELETE("confirm_entry_deletion", true),
    NUMBER_KEYBOARD("number_keyboard", true),
    CATEGORY_FOCUS("category_focus", false),
    SCIENTIFIC("scientific", true),
    WRAP("wrap_numbers", false),
    GROUPING("group_thousands", true),
    CONFIRM_DELETE("confirm_category_deletion", true);

    val key = booleanPreferencesKey(keyName)
}

data class DisplayOptions(
    val keyboardOnReturn: Boolean = false,
    val confirmEntryDelete: Boolean = true,
    val numberKeyboard: Boolean = true,
    val categoryFocus: Boolean = false,
    val confirmDelete: Boolean = true,
    val numbers: NumberFormatter = NumberFormatter(),
)

interface ActiveCategoryStore {
    val options: Flow<DisplayOptions>
    suspend fun setOption(option: Option, value: Boolean)

    val showKeyboard: Flow<Boolean>
    suspend fun setShowKeyboard(enabled: Boolean)
    val recordLocation: Flow<Boolean>
    suspend fun setRecordLocation(enabled: Boolean)

    val allowText: Flow<Boolean>
    suspend fun setAllowText(enabled: Boolean)

    // Selection order matters. The last selected category receives new entries.
    val selectedIds: Flow<List<Long>>
    suspend fun updateSelection(transform: (List<Long>) -> List<Long>)
    suspend fun setActiveCategoryId(categoryId: Long) = updateSelection { listOf(categoryId) }
}

private val Context.activeCategoryDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "tapstamp_preferences",
)

class DataStoreActiveCategoryStore(
    private val context: Context,
) : ActiveCategoryStore {
    private val keyboardKey = booleanPreferencesKey("keyboard_on_launch")
    private val locationKey = booleanPreferencesKey("record_location")
    override val showKeyboard = context.activeCategoryDataStore.data.map { it[keyboardKey] ?: true }
    override val recordLocation = context.activeCategoryDataStore.data.map { it[locationKey] ?: false }

    override suspend fun setShowKeyboard(enabled: Boolean) {
        context.activeCategoryDataStore.edit { it[keyboardKey] = enabled }
    }

    override suspend fun setRecordLocation(enabled: Boolean) {
        context.activeCategoryDataStore.edit { it[locationKey] = enabled }
    }

    private val allowTextKey = booleanPreferencesKey("allow_text")
    override val allowText = context.activeCategoryDataStore.data.map { it[allowTextKey] ?: false }

    override suspend fun setAllowText(enabled: Boolean) {
        context.activeCategoryDataStore.edit { it[allowTextKey] = enabled }
    }

    override val options = context.activeCategoryDataStore.data.map { prefs ->
        fun read(option: Option) = prefs[option.key] ?: option.default
        DisplayOptions(
            // Follow the previous text-mode behaviour until the user chooses a layout.
            numberKeyboard = prefs[Option.NUMBER_KEYBOARD.key] ?: (prefs[allowTextKey] != true),
            keyboardOnReturn = read(Option.KEYBOARD_ON_RETURN),
            confirmEntryDelete = read(Option.CONFIRM_ENTRY_DELETE),
            categoryFocus = read(Option.CATEGORY_FOCUS),
            confirmDelete = read(Option.CONFIRM_DELETE),
            numbers = NumberFormatter(
                scientific = read(Option.SCIENTIFIC),
                wrap = read(Option.WRAP),
                grouping = read(Option.GROUPING),
            ),
        )
    }

    override suspend fun setOption(option: Option, value: Boolean) {
        context.activeCategoryDataStore.edit { it[option.key] = value }
    }

    private val key = longPreferencesKey("last_active_category_id")

    private val selectionKey = stringPreferencesKey("selected_categories")

    private fun selection(prefs: Preferences): List<Long> =
        prefs[selectionKey]?.split(',')?.mapNotNull(String::toLongOrNull) ?: listOfNotNull(prefs[key])

    override val selectedIds = context.activeCategoryDataStore.data.map(::selection)

    override suspend fun updateSelection(transform: (List<Long>) -> List<Long>) {
        context.activeCategoryDataStore.edit { prefs ->
            val ids = transform(selection(prefs)).distinct()
            prefs[key] = ids.last()
            prefs[selectionKey] = ids.joinToString(",")
        }
    }
}
