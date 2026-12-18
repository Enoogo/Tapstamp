package com.enoogo.tapstamp.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.enoogo.tapstamp.data.ActiveCategoryStore
import com.enoogo.tapstamp.data.CategoryEntity
import com.enoogo.tapstamp.data.LogEntryEntity
import com.enoogo.tapstamp.data.LogEntryRepository
import com.enoogo.tapstamp.domain.BucketAggregation
import com.enoogo.tapstamp.domain.ExportSerializer
import com.enoogo.tapstamp.domain.LogAnalyticsEngine
import com.enoogo.tapstamp.domain.NumberInputParser
import com.enoogo.tapstamp.domain.PeriodAnalytics
import com.enoogo.tapstamp.domain.TimePeriodHelper
import com.enoogo.tapstamp.domain.Timeframe
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.TimeZone

data class TapstampUiState(
    val allowText: Boolean = false,
    val inputText: String = "",
    val pendingStartTimestampMillis: Long? = null,
    val inputError: Boolean = false,
    val timeframe: Timeframe = Timeframe.DAY,
    val anchorMillis: Long = System.currentTimeMillis(),
    val aggregation: BucketAggregation = BucketAggregation.AVG,
    val categories: List<CategoryEntity> = emptyList(),
    val activeCategory: CategoryEntity? = null,
    val categoryEntryCounts: Map<Long, Int> = emptyMap(),
    val lastCategoryValue: Double? = null,
    val analytics: PeriodAnalytics = LogAnalyticsEngine.compute(
        allEntries = emptyList(),
        timeframe = Timeframe.DAY,
        anchorMillis = System.currentTimeMillis(),
        aggregation = BucketAggregation.AVG,
    ),
    val allEntries: List<LogEntryEntity> = emptyList(),
)

private data class FilterControls(
    val timeframe: Timeframe,
    val anchorMillis: Long,
    val aggregation: BucketAggregation,
)

private data class InputDraftState(
    val inputText: String = "",
    val pendingStartTimestampMillis: Long? = null,
    val inputError: Boolean = false,
)

class TapstampViewModel(
    private val repository: LogEntryRepository,
    private val activeCategoryStore: ActiveCategoryStore,
    private val clockMillis: () -> Long = { System.currentTimeMillis() },
    private val timeZone: TimeZone = TimeZone.getDefault(),
) : ViewModel() {

    private val inputDraft = MutableStateFlow(InputDraftState())
    private val controls = MutableStateFlow(
        FilterControls(
            timeframe = Timeframe.DAY,
            anchorMillis = clockMillis(),
            aggregation = BucketAggregation.AVG,
        ),
    )

    private var lastDeletedEntry: LogEntryEntity? = null

    init {
        viewModelScope.launch {
            repository.ensureDefaultCategory()
        }
    }

    private val dashboard = combine(
        repository.entries,
        repository.categories,
        activeCategoryStore.activeCategoryId,
        controls,
    ) { entries, categories, storedActiveId, ctrl ->
        val activeCategory = categories.firstOrNull { it.id == storedActiveId } ?: categories.firstOrNull()
        val categoryEntries = if (activeCategory != null) {
            entries.filter { it.categoryId == activeCategory.id }
        } else {
            emptyList()
        }
        val countsByCategory = entries.groupingBy { it.categoryId }.eachCount()
        val analytics = LogAnalyticsEngine.compute(
            allEntries = categoryEntries,
            timeframe = ctrl.timeframe,
            anchorMillis = ctrl.anchorMillis,
            aggregation = ctrl.aggregation,
            nowMillis = clockMillis(),
            timeZone = timeZone,
        )
        TapstampUiState(
            timeframe = ctrl.timeframe,
            anchorMillis = ctrl.anchorMillis,
            aggregation = ctrl.aggregation,
            categories = categories,
            activeCategory = activeCategory,
            categoryEntryCounts = countsByCategory,
            lastCategoryValue = categoryEntries.lastOrNull { it.value != null }?.value,
            analytics = analytics,
            allEntries = entries,
        )
    }

    val uiState = combine(dashboard, inputDraft, activeCategoryStore.allowText) { data, draft, allowText ->
        data.copy(
            inputText = draft.inputText,
            pendingStartTimestampMillis = draft.pendingStartTimestampMillis,
            inputError = draft.inputError,
            allowText = allowText,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = TapstampUiState(anchorMillis = clockMillis()),
    )

    fun setAllowText(enabled: Boolean) {
        viewModelScope.launch { activeCategoryStore.setAllowText(enabled) }
    }

    fun onInputChanged(rawText: String) {
        val allowText = uiState.value.allowText
        val sanitized = if (allowText) rawText else NumberInputParser.sanitizeNumericInput(rawText)
        val started = if (allowText) sanitized.isNotBlank() else NumberInputParser.containsDigit(sanitized)
        inputDraft.update { current ->
            val nextTimestamp = when {
                !started -> null
                current.pendingStartTimestampMillis == null -> clockMillis()
                else -> current.pendingStartTimestampMillis
            }
            current.copy(
                inputText = sanitized,
                pendingStartTimestampMillis = nextTimestamp,
                inputError = false,
            )
        }
    }

    fun clearInput() {
        inputDraft.value = InputDraftState()
    }

    fun submitEntry(): Boolean {
        val state = uiState.value
        val activeCategoryId = state.activeCategory?.id ?: 1L
        val draft = inputDraft.value

        val content = draft.inputText.trim()
        val repeat = draft.inputText.isEmpty()
        val number = if (repeat) state.lastCategoryValue else NumberInputParser.parseOrNull(content)
        val text = content.takeIf { state.allowText && number == null && it.isNotEmpty() }
        if (number == null && text == null) {
            inputDraft.update { it.copy(inputError = true) }
            return false
        }
        val capturedTimestamp = draft.pendingStartTimestampMillis ?: clockMillis()

        inputDraft.value = InputDraftState()
        controls.update { current ->
            val currentBounds = TimePeriodHelper.boundsFor(
                timeframe = current.timeframe,
                anchorMillis = current.anchorMillis,
                nowMillis = clockMillis(),
                timeZone = timeZone,
            )
            if (capturedTimestamp in currentBounds.startMillis until currentBounds.endMillis) {
                current
            } else {
                current.copy(anchorMillis = capturedTimestamp)
            }
        }
        viewModelScope.launch {
            val ensuredCategoryId = if (state.activeCategory == null) {
                repository.ensureDefaultCategory()
            } else {
                activeCategoryId
            }
            repository.insert(
                LogEntryEntity(
                    value = number,
                    text = text,
                    startTimestampMillis = capturedTimestamp,
                    categoryId = ensuredCategoryId,
                ),
            )
        }
        return true
    }

    fun selectCategory(categoryId: Long) {
        viewModelScope.launch {
            activeCategoryStore.setActiveCategoryId(categoryId)
        }
    }

    fun createCategory(rawName: String): Boolean {
        val trimmed = rawName.trim()
        if (trimmed.isEmpty()) return false
        val duplicate = uiState.value.categories.any { it.name.equals(trimmed, ignoreCase = true) }
        if (duplicate) return false
        viewModelScope.launch {
            val newId = repository.createCategory(trimmed)
            activeCategoryStore.setActiveCategoryId(newId)
        }
        return true
    }

    fun deleteCategory(categoryId: Long): Boolean {
        val currentCategories = uiState.value.categories
        if (currentCategories.size <= 1) return false
        val remaining = currentCategories.filterNot { it.id == categoryId }
        val wasActive = uiState.value.activeCategory?.id == categoryId
        viewModelScope.launch {
            repository.deleteCategory(categoryId)
            if (wasActive) {
                remaining.firstOrNull()?.let { activeCategoryStore.setActiveCategoryId(it.id) }
            }
        }
        return true
    }

    fun clearCategoryData(categoryId: Long) {
        if (lastDeletedEntry?.categoryId == categoryId) {
            lastDeletedEntry = null
        }
        viewModelScope.launch {
            repository.deleteByCategoryId(categoryId)
        }
    }

    fun selectTimeframe(timeframe: Timeframe) {
        controls.update { it.copy(timeframe = timeframe) }
    }

    fun stepPeriod(delta: Int) {
        controls.update { current ->
            current.copy(
                anchorMillis = TimePeriodHelper.stepAnchor(
                    timeframe = current.timeframe,
                    anchorMillis = current.anchorMillis,
                    delta = delta,
                    timeZone = timeZone,
                ),
            )
        }
    }

    fun jumpToCurrentPeriod() {
        controls.update { it.copy(anchorMillis = clockMillis()) }
    }

    fun selectAggregation(aggregation: BucketAggregation) {
        controls.update { it.copy(aggregation = aggregation) }
    }

    fun deleteEntry(entry: LogEntryEntity) {
        lastDeletedEntry = entry
        viewModelScope.launch {
            repository.deleteById(entry.id)
        }
    }

    fun undoLastDelete() {
        val entry = lastDeletedEntry ?: return
        lastDeletedEntry = null
        viewModelScope.launch {
            repository.insert(entry)
        }
    }

    fun clearAllEntries() {
        lastDeletedEntry = null
        viewModelScope.launch {
            repository.deleteAll()
        }
    }

    fun buildCsvExport(currentPeriodOnly: Boolean): String {
        val state = uiState.value
        val source = if (currentPeriodOnly) {
            state.analytics.enrichedEntries.map { it.entry }
        } else {
            state.allEntries
        }
        val namesById = state.categories.associate { it.id to it.name }
        return ExportSerializer.toCsv(source, namesById, timeZone)
    }

    fun buildJsonExport(currentPeriodOnly: Boolean): String {
        val state = uiState.value
        val source = if (currentPeriodOnly) {
            state.analytics.enrichedEntries.map { it.entry }
        } else {
            state.allEntries
        }
        val catName = state.activeCategory?.name ?: "General"
        val scope = if (currentPeriodOnly) {
            "$catName/${state.timeframe.name.lowercase()}:${state.analytics.bounds.label}"
        } else {
            "all"
        }
        val namesById = state.categories.associate { it.id to it.name }
        return ExportSerializer.toJson(source, scopeLabel = scope, categoryNamesById = namesById, timeZone = timeZone)
    }

    class Factory(
        private val repository: LogEntryRepository,
        private val activeCategoryStore: ActiveCategoryStore,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TapstampViewModel(
                repository = repository,
                activeCategoryStore = activeCategoryStore,
            ) as T
        }
    }
}
