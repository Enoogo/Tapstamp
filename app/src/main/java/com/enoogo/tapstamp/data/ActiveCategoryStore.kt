package com.enoogo.tapstamp.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface ActiveCategoryStore {
    val allowText: Flow<Boolean>
    suspend fun setAllowText(enabled: Boolean)

    val activeCategoryId: Flow<Long?>
    suspend fun setActiveCategoryId(categoryId: Long)
}

private val Context.activeCategoryDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "tapstamp_preferences",
)

class DataStoreActiveCategoryStore(
    private val context: Context,
) : ActiveCategoryStore {
    private val allowTextKey = booleanPreferencesKey("allow_text")
    override val allowText = context.activeCategoryDataStore.data.map { it[allowTextKey] ?: false }

    override suspend fun setAllowText(enabled: Boolean) {
        context.activeCategoryDataStore.edit { it[allowTextKey] = enabled }
    }

    private val key = longPreferencesKey("last_active_category_id")

    override val activeCategoryId: Flow<Long?> = context.activeCategoryDataStore.data.map { prefs ->
        prefs[key]
    }

    override suspend fun setActiveCategoryId(categoryId: Long) {
        context.activeCategoryDataStore.edit { prefs ->
            prefs[key] = categoryId
        }
    }
}
