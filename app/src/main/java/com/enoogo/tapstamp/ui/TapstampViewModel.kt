package com.enoogo.tapstamp.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.enoogo.tapstamp.data.ActiveCategoryStore
import com.enoogo.tapstamp.data.CategoryEntity
import com.enoogo.tapstamp.data.DisplayOptions
import com.enoogo.tapstamp.data.EntryLocator
import com.enoogo.tapstamp.data.LogEntryEntity
import com.enoogo.tapstamp.data.LogEntryRepository
import com.enoogo.tapstamp.data.Option
import com.enoogo.tapstamp.domain.BucketAggregation
import com.enoogo.tapstamp.domain.ExportSerializer
import com.enoogo.tapstamp.domain.ImportRow
import com.enoogo.tapstamp.domain.LogAnalyticsEngine
import com.enoogo.tapstamp.domain.NumberInputParser
import com.enoogo.tapstamp.domain.PeriodAnalytics
import com.enoogo.tapstamp.domain.TimePeriodHelper
import com.enoogo.tapstamp.domain.Timeframe
import java.util.TimeZone
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TapstampUiState(
    val options: DisplayOptions = DisplayOptions(),
    val showKeyboard: Boolean? = null,
    val recordLocation: Boolean = false,
    val allowText: Boolean = false,
    val inputText: String = "",
    val pendingStartTimestampMillis: Long? = null,
    val pendingNote: String = "",
    val inputError: Boolean = false,
    val timeframe: Timeframe = Timeframe.DAY,
    val anchorMillis: Long = System.currentTimeMillis(),
    val aggregation: BucketAggregation = BucketAggregation.AVG,
    val categories: List<CategoryEntity> = emptyList(),
    val selectedCategories: List<CategoryEntity> = emptyList(),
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
    val pendingNote: String = "",
    val inputError: Boolean = false,
)

class TapstampViewModel(
    private val repository: LogEntryRepository,
    private val activeCategoryStore: ActiveCategoryStore,
    private val clockMillis: () -> Long = { System.currentTimeMillis() },
    private val timeZone: TimeZone = TimeZone.getDefault(),
    private val locator: EntryLocator? = null,
) : ViewModel() {

    private val pendingLocations = mutableSetOf<Job>()
    private val locationMisses = Channel<Unit>(Channel.CONFLATED)
    val locationUnavailable = locationMisses.receiveAsFlow()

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
        activeCategoryStore.selectedIds,
        controls,
        activeCategoryStore.options,
    ) { entries, categories, storedIds, ctrl, options ->
        val byId = categories.associateBy { it.id }
        val selected = storedIds.mapNotNull(byId::get).ifEmpty { categories.take(1) }
        val activeCategory = selected.lastOrNull()
        val ids = selected.mapTo(mutableSetOf()) { it.id }
        val categoryEntries = entries.filter { it.categoryId in ids }
        val countsByCategory = entries.groupingBy { it.categoryId }.eachCount()
        val analytics = LogAnalyticsEngine.compute(
            allEntries = categoryEntries,
            timeframe = ctrl.timeframe,
            anchorMillis = ctrl.anchorMillis,
            aggregation = ctrl.aggregation,
            nowMillis = clockMillis(),
            timeZone = timeZone,
            numbers = options.numbers,
        )
        TapstampUiState(
            options = options,
            timeframe = ctrl.timeframe,
            anchorMillis = ctrl.anchorMillis,
            aggregation = ctrl.aggregation,
            categories = categories,
            selectedCategories = selected,
            activeCategory = activeCategory,
            categoryEntryCounts = countsByCategory,
            lastCategoryValue = categoryEntries.lastOrNull { it.categoryId == activeCategory?.id && it.value != null }?.value,
            analytics = analytics,
            allEntries = entries,
        )
    }

    val uiState = combine(
        dashboard, inputDraft, activeCategoryStore.allowText,
        activeCategoryStore.showKeyboard, activeCategoryStore.recordLocation,
    ) { data, draft, allowText, keyboard, location ->
        data.copy(
            inputText = draft.inputText,
            pendingStartTimestampMillis = draft.pendingStartTimestampMillis,
            pendingNote = draft.pendingNote,
            inputError = draft.inputError,
            allowText = allowText,
            showKeyboard = keyboard,
            recordLocation = location,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = TapstampUiState(anchorMillis = clockMillis()),
    )

    fun setOption(option: Option, value: Boolean) {
        viewModelScope.launch { activeCategoryStore.setOption(option, value) }
    }

    fun setShowKeyboard(enabled: Boolean) {
        viewModelScope.launch { activeCategoryStore.setShowKeyboard(enabled) }
    }

    fun setRecordLocation(enabled: Boolean) {
        if (!enabled) cancelLocations()
        viewModelScope.launch { activeCategoryStore.setRecordLocation(enabled) }
    }

    fun cancelLocations() {
        pendingLocations.toList().forEach { it.cancel() }
    }

    private fun captureLocation(id: Long, created: Long) {
        val job = viewModelScope.launch {
            val point = try {
                locator?.current()
            } catch (e: CancellationException) {
                throw e
            } catch (_: RuntimeException) {
                null
            }
            if (point == null) locationMisses.trySend(Unit)
            else repository.attachLocation(id, created, point)
        }
        pendingLocations.add(job)
        job.invokeOnCompletion { pendingLocations.remove(job) }
    }

    suspend fun importRows(rows: List<ImportRow>): Int {
        lastDeletedEntry = null
        return repository.merge(rows)
    }

    fun editEntry(id: Long, value: Double?, text: String?, timestamp: Long) {
        viewModelScope.launch {
            repository.edit(id, value, text, timestamp, clockMillis())
        }
    }

    fun setEntryNote(id: Long, note: String?) {
        val normalized = note?.trim()?.takeIf { it.isNotEmpty() }
        viewModelScope.launch { repository.setNote(id, normalized) }
    }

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
        inputDraft.update { it.copy(inputText = "", pendingStartTimestampMillis = null, inputError = false) }
    }

    fun setPendingNote(note: String?) {
        inputDraft.update { it.copy(pendingNote = note?.trim().orEmpty()) }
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
        val note = draft.pendingNote.trim().takeIf { it.isNotEmpty() }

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
            val entry = LogEntryEntity(
                value = number,
                text = text,
                startTimestampMillis = capturedTimestamp,
                createdAtMillis = clockMillis(),
                categoryId = ensuredCategoryId,
                note = note,
            )
            val id = repository.insert(entry)
            if (state.recordLocation && uiState.value.recordLocation) captureLocation(id, entry.createdAtMillis)
        }
        return true
    }

    fun toggleCategory(categoryId: Long) {
        val available = uiState.value.categories.map { it.id }
        if (categoryId !in available) return
        viewModelScope.launch {
            // Read and write atomically so quick successive taps do not lose a selection.
            activeCategoryStore.updateSelection { stored ->
                val ids = stored.filter { it in available }.ifEmpty { available.take(1) }
                when {
                    categoryId !in ids -> ids + categoryId
                    ids.size > 1 -> ids - categoryId
                    else -> ids
                }
            }
        }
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

    fun renameCategory(id: Long, rawName: String): Boolean {
        val name = rawName.trim()
        val categories = uiState.value.categories
        if (name.isEmpty() || categories.none { it.id == id } ||
            categories.any { it.id != id && it.name.equals(name, ignoreCase = true) }
        ) return false
        viewModelScope.launch { repository.renameCategory(id, name) }
        return true
    }

    fun reorderCategories(ids: List<Long>) {
        val active = uiState.value.activeCategory ?: return
        viewModelScope.launch {
            // When the app first runs, the selection is implicit and follows the first row.
            activeCategoryStore.updateSelection { it.ifEmpty { listOf(active.id) } }
            repository.reorderCategories(ids)
        }
    }

    fun deleteCategory(categoryId: Long): Boolean {
        val currentCategories = uiState.value.categories
        if (currentCategories.size <= 1) return false
        val remaining = currentCategories.filterNot { it.id == categoryId }
        if (lastDeletedEntry?.categoryId == categoryId) lastDeletedEntry = null
        viewModelScope.launch {
            repository.deleteCategory(categoryId)
            activeCategoryStore.updateSelection { ids ->
                (ids - categoryId).ifEmpty { listOf(remaining.first().id) }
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
        return ExportSerializer.toCsv(source, namesById, timeZone, state.categories.associate { it.id to it.createdAtMillis })
    }

    fun buildJsonExport(currentPeriodOnly: Boolean): String {
        val state = uiState.value
        val source = if (currentPeriodOnly) {
            state.analytics.enrichedEntries.map { it.entry }
        } else {
            state.allEntries
        }
        val catName = state.selectedCategories.joinToString { it.name }
        val scope = if (currentPeriodOnly) {
            "$catName/${state.timeframe.name.lowercase()}:${state.analytics.bounds.label}"
        } else {
            "all"
        }
        val namesById = state.categories.associate { it.id to it.name }
        return ExportSerializer.toJson(
            source, scope, namesById, timeZone, state.categories.associate { it.id to it.createdAtMillis },
        )
    }

    class Factory(
        private val repository: LogEntryRepository,
        private val activeCategoryStore: ActiveCategoryStore,
        private val locator: EntryLocator,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TapstampViewModel(
                repository = repository,
                activeCategoryStore = activeCategoryStore,
                locator = locator,
            ) as T
        }
    }
}
