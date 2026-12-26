package com.enoogo.tapstamp.ui

import android.Manifest
import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.enoogo.tapstamp.R
import com.enoogo.tapstamp.data.CategoryEntity
import com.enoogo.tapstamp.data.DisplayOptions
import com.enoogo.tapstamp.data.LogEntryEntity
import com.enoogo.tapstamp.data.Option
import com.enoogo.tapstamp.data.locationGranted
import com.enoogo.tapstamp.domain.EnrichedLogEntry
import com.enoogo.tapstamp.domain.EntrySearch
import com.enoogo.tapstamp.domain.LogAnalyticsEngine
import com.enoogo.tapstamp.domain.PeriodSummary
import com.enoogo.tapstamp.domain.RateStatus
import com.enoogo.tapstamp.domain.Timeframe
import com.enoogo.tapstamp.ui.components.RateOfChangeChartCard
import com.enoogo.tapstamp.ui.components.ValuesLineChartCard
import com.enoogo.tapstamp.ui.theme.LocalPulseChartColors
import com.enoogo.tapstamp.ui.theme.NumericCaptionStyle
import com.enoogo.tapstamp.ui.theme.NumericHeroStyle
import com.enoogo.tapstamp.ui.theme.NumericReadoutStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ExportFormat { CSV, JSON }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TapstampScreen(
    viewModel: TapstampViewModel,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    CompositionLocalProvider(LocalNumbers provides uiState.options.numbers) {
        Dashboard(viewModel, uiState, modifier)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Dashboard(viewModel: TapstampViewModel, uiState: TapstampUiState, modifier: Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    val inputFocus = rememberInputFocus()
    val listState = rememberLazyListState()
    val chartState = rememberLazyListState()
    var launchPending by rememberSaveable { mutableStateOf(true) }
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var infoId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    var showCategories by rememberSaveable { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showClearAllDialog by remember { mutableStateOf(false) }
    var showClearCategoryDialog by remember { mutableStateOf(false) }
    var categoryPendingDelete by remember { mutableStateOf<CategoryEntity?>(null) }
    var noteEntryId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showPendingNote by rememberSaveable { mutableStateOf(false) }
    var exportPeriodOnly by rememberSaveable { mutableStateOf(false) }

    var pendingDeleteId by rememberSaveable { mutableStateOf<Long?>(null) }
    var globalQuery by rememberSaveable { mutableStateOf<String?>(null) }
    var localQuery by rememberSaveable { mutableStateOf<String?>(null) }
    var focusSearch by remember { mutableStateOf(false) }
    var returning by remember { mutableStateOf(false) }
    var resumeKeyboard by remember { mutableStateOf(false) }
    var jumpTarget by remember { mutableStateOf<Long?>(null) }
    var highlightedId by remember { mutableStateOf<Long?>(null) }
    val highlight = remember { Animatable(0f) }
    val selected = uiState.selectedCategories
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val chartCategories = remember(selected, dark) { buildChartCategories(selected, dark) }
    val categoryNames = remember(uiState.categories) { uiState.categories.associate { it.id to it.name } }
    val global = globalQuery != null
    val periodEntries = uiState.analytics.enrichedEntries
    val numbers = uiState.options.numbers

    fun closeSearch() {
        inputFocus.dismiss()
        focusSearch = false
        if (global) globalQuery = null else localQuery = null
    }

    val requestLocation = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val granted = result.values.any { it }
        viewModel.setRecordLocation(granted)
        if (!granted) {
            showSettingsSheet = false
            scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.location_denied)) }
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        returning = true
        viewModel.cancelLocations()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (returning && uiState.options.keyboardOnReturn && !showSettingsSheet && !showExportSheet &&
            !showClearAllDialog && !showClearCategoryDialog && !showCategories && !showAbout &&
            pendingDeleteId == null && editingId == null && infoId == null
        ) {
            resumeKeyboard = true
        }
        returning = false
        if (uiState.recordLocation && !context.locationGranted()) viewModel.setRecordLocation(false)
    }
    LaunchedEffect(uiState.recordLocation) {
        if (uiState.recordLocation && !context.locationGranted()) viewModel.setRecordLocation(false)
    }
    LaunchedEffect(viewModel) {
        viewModel.locationUnavailable.collect {
            snackbarHostState.showSnackbar(context.getString(R.string.location_unavailable))
        }
    }
    val openImport = rememberImportLauncher(viewModel, snackbarHostState)

    fun finishExport(uri: Uri?, format: ExportFormat) {
        if (uri == null) return
        val currentPeriodOnly = exportPeriodOnly
        val count = if (currentPeriodOnly) uiState.analytics.enrichedEntries.size else uiState.allEntries.size
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                val content = when (format) {
                    ExportFormat.CSV -> viewModel.buildCsvExport(currentPeriodOnly)
                    ExportFormat.JSON -> viewModel.buildJsonExport(currentPeriodOnly)
                }
                writeTextToUri(context, uri, content)
            }
            snackbarHostState.showSnackbar(
                if (ok) context.getString(R.string.export_success, count) else context.getString(R.string.export_error),
            )
        }
    }

    val createCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv"),
    ) { finishExport(it, ExportFormat.CSV) }
    val createJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { finishExport(it, ExportFormat.JSON) }

    val handleSubmit: () -> Unit = { viewModel.submitEntry() }

    val handleDeleteEntry: (LogEntryEntity) -> Unit = { entry ->
        viewModel.deleteEntry(entry)
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = context.getString(R.string.entry_deleted_snackbar, entry.text?.take(40) ?: uiState.options.numbers.formatValue(requireNotNull(entry.value))),
                actionLabel = context.getString(R.string.action_undo),
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.undoLastDelete()
            }
        }
    }

    if (showAbout) {
        AboutScreen { showAbout = false }
        return
    }

    if (showCategories) {
        Surface(Modifier.fillMaxSize().testTag("categories_screen")) {
            CategoryManager(
                onBack = { showCategories = false },
                autoFocus = uiState.options.categoryFocus,
                confirmDelete = uiState.options.confirmDelete,
                onConfirmDeleteChange = { viewModel.setOption(Option.CONFIRM_DELETE, it) },
                onRename = viewModel::renameCategory,
                onReorder = viewModel::reorderCategories,
                categories = uiState.categories,
                activeCategoryId = uiState.activeCategory?.id,
                countsByCategory = uiState.categoryEntryCounts,
                onCreateCategory = { name ->
                    val created = viewModel.createCategory(name)
                    if (created) {
                        showCategories = false
                    }
                    created
                },
                onSelectCategory = { cat ->
                    viewModel.selectCategory(cat.id)
                    showCategories = false
                },
                onRequestDeleteCategory = { cat ->
                    if (uiState.options.confirmDelete) categoryPendingDelete = cat
                    else viewModel.deleteCategory(cat.id)
                },
            )
        }
        categoryPendingDelete?.let { cat ->
            val entryCount = uiState.categoryEntryCounts[cat.id] ?: 0
            AlertDialog(
                onDismissRequest = { categoryPendingDelete = null },
                title = { Text(stringResource(R.string.confirm_delete_category_title, cat.name)) },
                text = { Text(stringResource(R.string.confirm_delete_category_body, entryCount)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            categoryPendingDelete = null
                            viewModel.deleteCategory(cat.id)
                        },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                        modifier = Modifier.testTag("confirm_delete_category_button"),
                    ) {
                        Text(stringResource(R.string.confirm_delete_category_action))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { categoryPendingDelete = null }) {
                        Text(stringResource(R.string.cancel))
                    }
                },
            )
        }
        return
    }

    BackHandler(enabled = global || localQuery != null, onBack = ::closeSearch)
    fun requestDelete(entry: LogEntryEntity) {
        if (uiState.options.confirmEntryDelete) pendingDeleteId = entry.id else handleDeleteEntry(entry)
    }

    Scaffold(
        modifier = modifier.fillMaxSize().imePadding().then(inputFocus.container),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState, modifier = Modifier.navigationBarsPadding()) },
        topBar = {
            if (global) {
                TopAppBar(
                    title = {
                        Box(Modifier.padding(end = 16.dp)) {
                            EntrySearchField(globalQuery.orEmpty(), { globalQuery = it }, true, inputFocus,
                                focusSearch, { focusSearch = false }, ::closeSearch)
                        }
                    },
                )
            } else TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                navigationIcon = {
                    IconButton(
                        onClick = { inputFocus.dismiss(); showAbout = true },
                        modifier = Modifier.padding(start = 8.dp).testTag("about_button"),
                    ) {
                        TapstampMark(Modifier.size(34.dp), "About Tapstamp")
                    }
                },
                title = { Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge) },
                actions = {
                    IconButton(
                        onClick = { inputFocus.dismiss(); globalQuery = ""; focusSearch = true },
                        modifier = Modifier.testTag("global_search"),
                    ) {
                        Icon(painterResource(R.drawable.ic_search), "Search all entries")
                    }
                    IconButton(
                        onClick = { inputFocus.dismiss(); showSettingsSheet = true },
                        modifier = Modifier.testTag("settings_button"),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_settings),
                            contentDescription = stringResource(R.string.action_settings),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
        ) {
            val isExpanded = maxWidth >= 840.dp
            // Three controls, followed by three chart items on compact screens.
            val headerIndex = if (isExpanded) 3 else 6
            val windowFocused = LocalWindowInfo.current.isWindowFocused
            LaunchedEffect(resumeKeyboard, windowFocused) {
                if (!resumeKeyboard || !windowFocused) return@LaunchedEffect
                if (!global) listState.scrollToItem(if (localQuery == null) 0 else headerIndex)
                withFrameNanos { }
                if (global || localQuery != null) focusSearch = true
                else {
                    focusRequester.requestFocus()
                    keyboardController?.show()
                }
                resumeKeyboard = false
            }
            if (global) {
                val globalList = rememberLazyListState()
                val all = uiState.allEntries
                val enriched by produceState(emptyList<EnrichedLogEntry>(), all) {
                    value = withContext(Dispatchers.Default) { LogAnalyticsEngine.enrichEntries(all).asReversed() }
                }
                val query = globalQuery.orEmpty()
                val matches by produceState(emptyList<EnrichedLogEntry>(), enriched, query, numbers) {
                    val search = EntrySearch(query, numbers)
                    value = if (query.isBlank()) enriched else withContext(Dispatchers.Default) {
                        enriched.filter { search.matches(it.entry) }
                    }
                }
                LaunchedEffect(query) { globalList.scrollToItem(0) }
                LazyColumn(
                    state = globalList,
                    modifier = Modifier.fillMaxSize().testTag("global_results"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Text("All categories · All dates · ${numbers.group(matches.size.toString())}",
                            style = MaterialTheme.typography.titleSmall)
                    }
                    if (matches.isEmpty()) item { Text("No matching entries") }
                    items(matches, key = { it.entry.id }) { item ->
                        LoggedEntryRowCard(
                            item, uiState.timeframe,
                            categoryName = categoryNames[item.entry.categoryId],
                            global = true,
                            onInfo = { infoId = item.entry.id },
                            onEdit = { editingId = item.entry.id },
                            onNote = { noteEntryId = item.entry.id },
                            onDelete = { requestDelete(item.entry) },
                        )
                    }
                }
                return@BoxWithConstraints
            }

            val visibleEntries = remember(periodEntries, localQuery, numbers) {
                val search = EntrySearch(localQuery.orEmpty(), numbers)
                if (localQuery.isNullOrBlank()) periodEntries.asReversed()
                else periodEntries.asReversed().filter { search.matches(it.entry) }
            }
            LaunchedEffect(jumpTarget, visibleEntries, headerIndex) {
                val target = jumpTarget ?: return@LaunchedEffect
                try {
                    val index = visibleEntries.indexOfFirst { it.entry.id == target }
                    if (index < 0) return@LaunchedEffect
                    listState.scrollToItem(headerIndex + 1 + index, -listState.layoutInfo.viewportSize.height / 4)
                    withFrameNanos { }
                    highlightedId = target
                    highlight.snapTo(0f)
                    highlight.animateTo(1f, tween(160))
                    highlight.animateTo(0f, tween(850))
                } finally {
                    if (jumpTarget == target) {
                        jumpTarget = null
                        highlightedId = null
                    }
                }
            }
            // The IME may scroll a focused search field into view. Only dismiss for user drags.
            val listDragged by listState.interactionSource.collectIsDraggedAsState()
            val chartDragged by chartState.interactionSource.collectIsDraggedAsState()
            LaunchedEffect(listDragged, chartDragged) {
                if (listDragged || chartDragged) inputFocus.dismiss()
            }
            val gutter = if (isExpanded) 0.dp else 16.dp
            fun LazyListScope.charts() {
                item(key = "kpi_summary") {
                    PeriodSummaryStrip(summary = uiState.analytics.summary)
                }
                item(key = "values_chart") {
                    ValuesLineChartCard(
                        categories = chartCategories,
                        onJump = { id ->
                            inputFocus.dismiss()
                            localQuery = null
                            focusSearch = false
                            jumpTarget = id
                        },
                        points = uiState.analytics.valueSeries,
                        xTicks = uiState.analytics.valueAxisTicks,
                        timeframe = uiState.timeframe,
                        aggregation = uiState.aggregation,
                        onAggregationChange = viewModel::selectAggregation,
                    )
                }
                item(key = "rate_chart") {
                    RateOfChangeChartCard(
                        categories = chartCategories,
                        points = uiState.analytics.rateSeries,
                        xTicks = uiState.analytics.rateAxisTicks,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxSize().padding(if (isExpanded) 16.dp else 0.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Column(Modifier.weight(if (isExpanded) 0.44f else 1f)) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("dashboard_lazy_list"),
                        contentPadding = PaddingValues(horizontal = gutter, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        item(key = "quick_log") {
                            LaunchedEffect(uiState.showKeyboard) {
                                val enabled = uiState.showKeyboard ?: return@LaunchedEffect
                                if (launchPending) {
                                    launchPending = false
                                    if (enabled && !listState.canScrollBackward && !showSettingsSheet && localQuery == null) {
                                        focusRequester.requestFocus()
                                        keyboardController?.show()
                                    }
                                }
                            }
                            QuickLogInputCard(
                                numberKeyboard = uiState.options.numberKeyboard,
                                allowText = uiState.allowText,
                                inputText = uiState.inputText,
                                pendingTimestampMillis = uiState.pendingStartTimestampMillis,
                                pendingNote = uiState.pendingNote,
                                inputError = uiState.inputError,
                                activeCategoryName = uiState.activeCategory?.name ?: "General",
                                lastCategoryValue = uiState.lastCategoryValue,
                                focusRequester = focusRequester,
                                onInputChanged = viewModel::onInputChanged,
                                onClearInput = viewModel::clearInput,
                                onEditPendingNote = { inputFocus.dismiss(); showPendingNote = true },
                                onSubmit = handleSubmit,
                                inputFocus = inputFocus,
                            )
                        }
                        item(key = "category_strip") {
                            CategorySelectorStrip(
                                categories = uiState.categories,
                                selected = chartCategories,
                                countsByCategory = uiState.categoryEntryCounts,
                                onSelectCategory = viewModel::toggleCategory,
                                onOpenManager = { inputFocus.dismiss(); showCategories = true },
                            )
                        }
                        item(key = "period_controls") {
                            TimeframeAndPeriodCard(
                                timeframe = uiState.timeframe,
                                periodLabel = uiState.analytics.bounds.label,
                                isCurrentPeriod = uiState.analytics.bounds.isCurrentPeriod,
                                onSelectTimeframe = viewModel::selectTimeframe,
                                onStepPeriod = viewModel::stepPeriod,
                                onJumpCurrent = viewModel::jumpToCurrentPeriod,
                            )
                        }
                        if (!isExpanded) charts()
                        item(key = "entries_header") {
                            EntriesSectionHeader(
                                categoryName = selected.joinToString { it.name },
                                count = visibleEntries.size,
                                onSearch = {
                                    inputFocus.dismiss()
                                    scope.launch {
                                        listState.scrollToItem(headerIndex)
                                        localQuery = ""
                                        focusSearch = true
                                    }
                                },
                                searchField = if (localQuery == null) null else {
                                    {
                                        EntrySearchField(localQuery.orEmpty(), { localQuery = it }, false,
                                            inputFocus, focusSearch, { focusSearch = false }, ::closeSearch)
                                    }
                                },
                            )
                        }
                        if (visibleEntries.isEmpty()) {
                            item(key = "empty_entries") {
                                if (!localQuery.isNullOrBlank()) Text("No matching entries")
                                else EmptyEntriesCard(hasAnyData = selected.any { (uiState.categoryEntryCounts[it.id] ?: 0) > 0 })
                            }
                        } else {
                            items(visibleEntries, key = { it.entry.id }) { enriched ->
                                val category = chartCategories[enriched.entry.categoryId]?.takeIf { selected.size > 1 }
                                LoggedEntryRowCard(
                                    item = enriched,
                                    timeframe = uiState.timeframe,
                                    categoryName = category?.name,
                                    categoryColor = category?.color,
                                    emphasis = if (highlightedId == enriched.entry.id) highlight.value else 0f,
                                    onInfo = { infoId = enriched.entry.id },
                                    onEdit = { editingId = enriched.entry.id },
                                    onNote = { noteEntryId = enriched.entry.id },
                                    onDelete = { requestDelete(enriched.entry) },
                                )
                            }
                        }
                        item(key = "bottom_spacer") {
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    }
                }
                if (isExpanded) {
                    LazyColumn(
                        state = chartState,
                        modifier = Modifier.weight(0.56f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) { charts() }
                }
            }
        }
    }

    pendingDeleteId?.let { id ->
        uiState.allEntries.find { it.id == id }?.let { entry ->
            AlertDialog(
                onDismissRequest = { pendingDeleteId = null },
                title = { Text("Delete entry?") },
                text = {
                    val content = entry.text ?: numbers.full(requireNotNull(entry.value))
                    Text("${categoryNames[entry.categoryId]} · $content", maxLines = 5, overflow = TextOverflow.Ellipsis)
                },
                confirmButton = {
                    TextButton(
                        onClick = { pendingDeleteId = null; handleDeleteEntry(entry) },
                        modifier = Modifier.testTag("confirm_delete_entry"),
                    ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = {
                    TextButton(onClick = { pendingDeleteId = null }) { Text(stringResource(R.string.cancel)) }
                },
            )
        }
    }

    editingId?.let { id ->
        uiState.allEntries.find { it.id == id }?.let { entry ->
            EditEntrySheet(entry, uiState.allowText, onDismiss = { editingId = null }) { value, text, timestamp, note ->
                viewModel.editEntry(id, value, text, timestamp)
                viewModel.setEntryNote(id, note)
                editingId = null
            }
        }
    }
    infoId?.let { id ->
        uiState.allEntries.find { it.id == id }?.let { entry ->
            EntryInfoSheet(entry, onDismiss = { infoId = null })
        }
    }
    if (showPendingNote) {
        EntryNoteDialog(
            initialNote = uiState.pendingNote,
            onDismiss = { showPendingNote = false },
            onSave = {
                viewModel.setPendingNote(it)
                showPendingNote = false
            },
        )
    }
    noteEntryId?.let { id ->
        uiState.allEntries.find { it.id == id }?.let { entry ->
            EntryNoteDialog(
                initialNote = entry.note.orEmpty(),
                onDismiss = { noteEntryId = null },
                onSave = {
                    viewModel.setEntryNote(id, it)
                    noteEntryId = null
                },
            )
        } ?: run { noteEntryId = null }
    }

    if (showSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            modifier = Modifier.testTag("settings_sheet"),
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            SettingsSheetContent(
                options = uiState.options,
                onOption = viewModel::setOption,
                allowText = uiState.allowText,
                onAllowTextChange = viewModel::setAllowText,
                showKeyboard = uiState.showKeyboard ?: true,
                onKeyboardChange = viewModel::setShowKeyboard,
                recordLocation = uiState.recordLocation,
                onLocationChange = { enable ->
                    if (enable && !context.locationGranted()) {
                        requestLocation.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                    } else viewModel.setRecordLocation(enable)
                },
                onImport = {
                    showSettingsSheet = false
                    openImport()
                },
                allEntriesCount = uiState.allEntries.size,
                activeCategoryName = uiState.activeCategory?.name ?: "General",
                activeCategoryCount = uiState.categoryEntryCounts[uiState.activeCategory?.id] ?: 0,
                onOpenExport = {
                    showSettingsSheet = false
                    showExportSheet = true
                },
                onOpenClearCategory = {
                    showSettingsSheet = false
                    showClearCategoryDialog = true
                },
                onOpenClearAll = {
                    showSettingsSheet = false
                    showClearAllDialog = true
                },
            )
        }
    }

    if (showExportSheet) {
        ModalBottomSheet(
            onDismissRequest = { showExportSheet = false },
            modifier = Modifier.testTag("export_sheet"),
        ) {
            ExportBottomSheetContent(
                categoryName = selected.joinToString { it.name },
                periodLabel = uiState.analytics.bounds.label,
                periodCount = uiState.analytics.enrichedEntries.size,
                allCount = uiState.allEntries.size,
                onExport = { format, currentOnly ->
                    showExportSheet = false
                    exportPeriodOnly = currentOnly
                    val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                    when (format) {
                        ExportFormat.CSV -> createCsvLauncher.launch("tapstamp_$stamp.csv")
                        ExportFormat.JSON -> createJsonLauncher.launch("tapstamp_$stamp.json")
                    }
                },
            )
        }
    }

    if (showClearCategoryDialog) {
        ClearCategoryDataDialog(
            categories = uiState.categories,
            countsByCategory = uiState.categoryEntryCounts,
            initialCategoryId = uiState.activeCategory?.id ?: uiState.categories.firstOrNull()?.id ?: 1L,
            onDismiss = { showClearCategoryDialog = false },
            onConfirmClear = { cat ->
                showClearCategoryDialog = false
                viewModel.clearCategoryData(cat.id)
                scope.launch {
                    snackbarHostState.showSnackbar(
                        context.getString(R.string.category_cleared_snackbar, cat.name),
                    )
                }
            },
        )
    }

    if (showClearAllDialog) {
        AlertDialog(
            onDismissRequest = { showClearAllDialog = false },
            title = { Text(stringResource(R.string.confirm_clear_title)) },
            text = { Text(stringResource(R.string.confirm_clear_body, uiState.allEntries.size)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearAllDialog = false
                        viewModel.clearAllEntries()
                        scope.launch {
                            snackbarHostState.showSnackbar(context.getString(R.string.all_cleared_snackbar))
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.testTag("confirm_clear_all_button"),
                ) {
                    Text(stringResource(R.string.confirm_clear_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun QuickLogInputCard(
    numberKeyboard: Boolean,
    allowText: Boolean,
    inputText: String,
    pendingTimestampMillis: Long?,
    pendingNote: String,
    inputError: Boolean,
    activeCategoryName: String,
    lastCategoryValue: Double?,
    focusRequester: FocusRequester,
    onInputChanged: (String) -> Unit,
    onClearInput: () -> Unit,
    onEditPendingNote: () -> Unit,
    onSubmit: () -> Unit,
    inputFocus: InputFocus,
) {
    val numbers = LocalNumbers.current
    val lockedFormatter = remember { SimpleDateFormat("HH:mm:ss.S", Locale.getDefault()) }

    ElevatedCard(
        modifier = Modifier.fillMaxWidth().testTag("quick_log_card"),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = onInputChanged,
                    modifier = Modifier
                        .weight(1f)
                        .then(inputFocus.field)
                        .focusRequester(focusRequester)
                        .onPreviewKeyEvent { event ->
                            val isEnter = event.key == Key.Enter || event.key == Key.NumPadEnter
                            if (isEnter && event.type == KeyEventType.KeyUp) {
                                onSubmit()
                                true
                            } else {
                                isEnter && event.type == KeyEventType.KeyDown
                            }
                        }
                        .testTag("numeric_entry_input"),
                    singleLine = !numbers.wrap || allowText,
                    maxLines = if (numbers.wrap && !allowText) 4 else 1,
                    visualTransformation = remember(numbers) { ThousandsTransformation(numbers) },
                    isError = inputError,
                    textStyle = (if (allowText) MaterialTheme.typography.titleLarge else NumericHeroStyle)
                        .copy(color = MaterialTheme.colorScheme.onSurface),
                    placeholder = {
                        val placeholderText = stringResource(
                            if (allowText) R.string.input_placeholder_text else R.string.input_placeholder,
                        )
                        Text(
                            text = placeholderText,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    trailingIcon = {
                        if (inputText.isNotEmpty()) {
                            IconButton(
                                onClick = onClearInput,
                                modifier = Modifier.testTag("clear_input_button"),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_close),
                                    contentDescription = stringResource(R.string.action_clear_input),
                                )
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (numberKeyboard) KeyboardType.Decimal else KeyboardType.Text,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { onSubmit() },
                    ),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    ),
                )

                FilledIconButton(
                    onClick = onSubmit,
                    modifier = Modifier
                        .size(54.dp)
                        .testTag("submit_entry_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_send),
                        contentDescription = stringResource(R.string.action_log_entry),
                    )
                }
            }

            AnimatedVisibility(visible = inputError) {
                val errorRes = if (allowText) {
                    R.string.error_empty_text
                } else if (inputText.isEmpty() && lastCategoryValue == null) {
                    R.string.error_no_previous_repeat
                } else {
                    R.string.error_invalid_number
                }
                Text(
                    text = stringResource(errorRes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("input_error_text"),
                )
            }

            val badgeBg = when {
                pendingTimestampMillis != null -> MaterialTheme.colorScheme.primaryContainer
                lastCategoryValue != null -> MaterialTheme.colorScheme.surfaceContainerLow
                else -> MaterialTheme.colorScheme.surfaceContainerHigh
            }
            val badgeFg = if (pendingTimestampMillis != null) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = badgeBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("start_timestamp_badge"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        IconButton(
                            onClick = onEditPendingNote,
                            modifier = Modifier.size(36.dp).testTag("pending_note_button"),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_note_add),
                                contentDescription = stringResource(R.string.entry_note_button),
                                tint = badgeFg,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                        if (pendingNote.isNotBlank()) {
                            Text(
                                text = "Note: ${pendingNote.trim()}",
                                style = MaterialTheme.typography.labelMedium,
                                color = badgeFg,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (pendingTimestampMillis != null || lastCategoryValue != null) {
                            Icon(
                                if (pendingTimestampMillis != null) painterResource(R.drawable.ic_fiber_manual_record) else painterResource(R.drawable.ic_schedule),
                                contentDescription = null, tint = badgeFg, modifier = Modifier.size(14.dp),
                            )
                            val locked = pendingTimestampMillis != null
                            Text(
                                text = if (pendingTimestampMillis != null) {
                                    "${stringResource(R.string.timestamp_locked_prefix)} ${lockedFormatter.format(Date(pendingTimestampMillis))}"
                                } else {
                                    stringResource(R.string.timestamp_text_repeat, numbers.formatValue(requireNotNull(lastCategoryValue)))
                                },
                                style = if (locked) NumericReadoutStyle else MaterialTheme.typography.labelMedium,
                                color = badgeFg,
                                maxLines = if (numbers.wrap) Int.MAX_VALUE else 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier.widthIn(max = 128.dp),
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = activeCategoryName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategorySelectorStrip(
    categories: List<CategoryEntity>,
    selected: Map<Long, ChartCategory>,
    countsByCategory: Map<Long, Int>,
    onSelectCategory: (Long) -> Unit,
    onOpenManager: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("category_selector_strip"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                categories.forEach { cat ->
                    val count = countsByCategory[cat.id] ?: 0
                    val checked = cat.id in selected
                    val accent = if (selected.size > 1) selected[cat.id]?.color else null
                    val foreground = accent ?: MaterialTheme.colorScheme.primary
                    FilterChip(
                        selected = checked,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = foreground.copy(alpha = 0.13f),
                            selectedLabelColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        onClick = { onSelectCategory(cat.id) },
                        leadingIcon = if (checked) {
                            {
                                Icon(
                                    painter = painterResource(R.drawable.ic_check),
                                    tint = foreground,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else {
                            {
                                Icon(
                                    painter = painterResource(R.drawable.ic_folder),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        },
                        label = {
                            Text(
                                text = "${cat.name} · ${LocalNumbers.current.group(count.toString())}",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        modifier = Modifier.testTag("category_chip_${cat.id}"),
                    )
                }
            }
            IconButton(
                onClick = onOpenManager,
                modifier = Modifier.testTag("manage_categories_icon_button"),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_tune),
                    contentDescription = stringResource(R.string.action_manage_categories),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeframeAndPeriodCard(
    timeframe: Timeframe,
    periodLabel: String,
    isCurrentPeriod: Boolean,
    onSelectTimeframe: (Timeframe) -> Unit,
    onStepPeriod: (Int) -> Unit,
    onJumpCurrent: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val options = listOf(
                Timeframe.DAY to stringResource(R.string.timeframe_day),
                Timeframe.WEEK to stringResource(R.string.timeframe_week),
                Timeframe.MONTH to stringResource(R.string.timeframe_month),
                Timeframe.YEAR to stringResource(R.string.timeframe_year),
            )
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier.fillMaxWidth(),
            ) {
                options.forEachIndexed { index, (tf, label) ->
                    SegmentedButton(
                        selected = timeframe == tf,
                        icon = { if (timeframe == tf) Icon(painterResource(R.drawable.ic_check), null, Modifier.size(18.dp)) },
                        onClick = { onSelectTimeframe(tf) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                        modifier = Modifier.testTag("timeframe_tab_${tf.name.lowercase()}"),
                    ) {
                        Text(
                            text = label,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                FilledTonalIconButton(
                    onClick = { onStepPeriod(-1) },
                    modifier = Modifier.testTag("period_prev_button"),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_keyboard_arrow_left),
                        contentDescription = stringResource(R.string.action_previous_period),
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                ) {
                    Text(
                        text = periodLabel,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("period_label_text"),
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!isCurrentPeriod) {
                        TextButton(
                            onClick = onJumpCurrent,
                            modifier = Modifier.testTag("period_today_button"),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_calendar_today),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.action_jump_current))
                        }
                    }
                    FilledTonalIconButton(
                        onClick = { onStepPeriod(1) },
                        modifier = Modifier.testTag("period_next_button"),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_keyboard_arrow_right),
                            contentDescription = stringResource(R.string.action_next_period),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodSummaryStrip(summary: PeriodSummary) {
    val wrap = LocalNumbers.current.wrap
    Row(
        modifier = Modifier.fillMaxWidth().then(
            if (wrap) Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.large)
            else Modifier,
        ),
        horizontalArrangement = Arrangement.spacedBy(if (wrap) 2.dp else 8.dp),
    ) {
        KpiTile("Count", summary.count.toDouble(), Modifier.weight(0.86f))
        KpiTile("Latest", summary.latestValue, Modifier.weight(1f))
        KpiTile("Mean", summary.meanValue, Modifier.weight(1f))
        KpiTile("Net /min", summary.netRatePerMinute, Modifier.weight(1.2f), signed = true)
    }
}

@Composable
private fun EntriesSectionHeader(
    categoryName: String,
    count: Int,
    onSearch: () -> Unit,
    searchField: (@Composable () -> Unit)?,
) {
    Row(
        Modifier.fillMaxWidth().padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (searchField != null) {
            Box(Modifier.weight(1f).padding(end = 8.dp)) { searchField() }
        } else {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.entries_section_title), style = MaterialTheme.typography.titleMedium)
                Text(categoryName, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onSearch, modifier = Modifier.testTag("entries_search")) {
                Icon(painterResource(R.drawable.ic_search), "Search these entries")
            }
        }
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.secondaryContainer,
        ) {
            Text(
                text = LocalNumbers.current.group(count.toString()),
                style = NumericReadoutStyle.copy(color = MaterialTheme.colorScheme.onSecondaryContainer),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun EmptyEntriesCard(hasAnyData: Boolean) {
    OutlinedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("empty_state_card"),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_table_chart),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .padding(14.dp)
                        .size(26.dp),
                )
            }
            Text(
                text = stringResource(
                    if (hasAnyData) R.string.empty_period_title else R.string.empty_state_title,
                ),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(
                    if (hasAnyData) R.string.empty_period_body else R.string.empty_state_body,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LoggedEntryRowCard(
    item: EnrichedLogEntry,
    timeframe: Timeframe,
    categoryName: String? = null,
    categoryColor: Color? = null,
    global: Boolean = false,
    emphasis: Float = 0f,
    onInfo: () -> Unit,
    onEdit: () -> Unit,
    onNote: () -> Unit,
    onDelete: () -> Unit,
) {
    val chartColors = LocalPulseChartColors.current
    val timePattern = if (global) "yyyy-MM-dd · HH:mm:ss" else if (timeframe == Timeframe.DAY) "HH:mm:ss.SSS" else "MMM d · HH:mm:ss"
    val timeLabel = remember(item.entry.startTimestampMillis, timePattern) {
        SimpleDateFormat(timePattern, Locale.getDefault()).format(Date(item.entry.startTimestampMillis))
    }

    val numbers = LocalNumbers.current
    val (rateText, rateColor) = when (val st = item.rateStatus) {
        RateStatus.Text -> stringResource(R.string.text_entry) to MaterialTheme.colorScheme.primary
        is RateStatus.Baseline -> "Baseline" to chartColors.baselineBadge
        is RateStatus.InvalidInterval -> "Skipped (Δt ≤ 0)" to chartColors.negativeRate
        is RateStatus.Valid -> {
            val formatted = "${numbers.formatSigned(st.deltaValue)} · ${numbers.formatRate(st.ratePerMinute)}"
            val color = if (st.ratePerMinute < 0.0) chartColors.negativeRate else chartColors.positiveRate
            formatted to color
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("entry_row_${item.entry.id}"),
        shape = RoundedCornerShape(18.dp),
        color = lerp(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.colorScheme.primary, emphasis * 0.18f),
        shadowElevation = (emphasis * 6).dp,
        border = if (emphasis > 0f) androidx.compose.foundation.BorderStroke(
            2.dp, MaterialTheme.colorScheme.primary.copy(alpha = emphasis),
        ) else null,
    ) {
        Column(Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 2.dp)) {
            if (categoryName != null) {
                Text(categoryName, Modifier.padding(bottom = 4.dp), style = MaterialTheme.typography.labelMedium,
                    color = categoryColor ?: MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(categoryColor ?: rateColor))
                if (item.entry.text != null) {
                    Text(item.entry.text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                } else {
                    AdaptiveNumber(
                        requireNotNull(item.entry.value),
                        NumericReadoutStyle.copy(
                            fontSize = MaterialTheme.typography.titleMedium.fontSize,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        Modifier.weight(1f),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = rateColor.copy(alpha = 0.14f),
                    modifier = Modifier.widthIn(max = 156.dp),
                ) {
                    val style = NumericCaptionStyle.copy(color = rateColor, fontWeight = FontWeight.Medium)
                    val status = item.rateStatus
                    if (status is RateStatus.Valid) {
                        RateLabel(rateText, status, style, Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                    } else {
                        Text(rateText, style = style, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                    }
                }
            }
            item.entry.note?.takeIf { it.isNotBlank() }?.let { note ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 19.dp, end = 8.dp, top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_note_add),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = note,
                        modifier = Modifier.padding(start = 6.dp).weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = timeLabel,
                    modifier = Modifier.weight(1f),
                    style = NumericCaptionStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                IconButton(onClick = onInfo, modifier = Modifier.testTag("info_entry_${item.entry.id}")) {
                    Icon(painterResource(R.drawable.ic_info), stringResource(R.string.entry_info), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onNote, modifier = Modifier.testTag("note_entry_${item.entry.id}")) {
                    Icon(painterResource(R.drawable.ic_note_add), stringResource(R.string.entry_note_button), tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onEdit, modifier = Modifier.testTag("edit_entry_${item.entry.id}")) {
                    Icon(painterResource(R.drawable.ic_edit), stringResource(R.string.edit_entry), tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_entry_${item.entry.id}")) {
                    Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.action_delete_entry), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheetContent(
    options: DisplayOptions,
    onOption: (Option, Boolean) -> Unit,
    allowText: Boolean,
    onAllowTextChange: (Boolean) -> Unit,
    showKeyboard: Boolean,
    onKeyboardChange: (Boolean) -> Unit,
    recordLocation: Boolean,
    onLocationChange: (Boolean) -> Unit,
    onImport: () -> Unit,
    allEntriesCount: Int,
    activeCategoryName: String,
    activeCategoryCount: Int,
    onOpenExport: () -> Unit,
    onOpenClearCategory: () -> Unit,
    onOpenClearAll: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = stringResource(R.string.action_settings),
            style = MaterialTheme.typography.titleLarge,
        )

        SettingsSwitch(
            "settings_allow_text", stringResource(R.string.allow_text),
            stringResource(R.string.allow_text_description), allowText, onAllowTextChange,
        )
        SettingsSwitch(
            "settings_keyboard", stringResource(R.string.keyboard_launch),
            stringResource(R.string.keyboard_launch_description), showKeyboard, onKeyboardChange,
        )
        SettingsSwitch(
            "settings_keyboard_return", "Show keyboard on return",
            "Reopen the keyboard when you switch back to Tapstamp.", options.keyboardOnReturn,
        ) { onOption(Option.KEYBOARD_ON_RETURN, it) }
        Text("Entry keyboard", style = MaterialTheme.typography.titleSmall)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            listOf("Number", "Standard").forEachIndexed { index, name ->
                SegmentedButton(
                    selected = options.numberKeyboard == (index == 0),
                    icon = { if (options.numberKeyboard == (index == 0)) Icon(painterResource(R.drawable.ic_check), null, Modifier.size(18.dp)) },
                    shape = SegmentedButtonDefaults.itemShape(index, 2),
                    onClick = { onOption(Option.NUMBER_KEYBOARD, index == 0) },
                    modifier = Modifier.testTag("keyboard_$index"),
                ) { Text(name) }
            }
        }
        SettingsSwitch(
            "settings_category_focus", "Focus new category", "Open the standard keyboard when managing categories.",
            options.categoryFocus,
        ) { onOption(Option.CATEGORY_FOCUS, it) }
        SettingsSwitch(
            "settings_location", stringResource(R.string.record_location),
            stringResource(R.string.record_location_description), recordLocation, onLocationChange,
        )
        Text("Number display", style = MaterialTheme.typography.titleMedium)
        SettingsSwitch(
            "settings_scientific", "Scientific notation", "Show large or very small numbers as 1.23E9 when needed.",
            options.numbers.scientific,
        ) { onOption(Option.SCIENTIFIC, it) }
        SettingsSwitch(
            "settings_wrap", "Wrap long numbers", "Use extra lines when a number won’t fit.",
            options.numbers.wrap,
        ) { onOption(Option.WRAP, it) }
        SettingsSwitch(
            "settings_grouping", "Thousands separators", "Group digits with commas, as in 1,234,567.",
            options.numbers.grouping,
        ) { onOption(Option.GROUPING, it) }
        Text("Data", style = MaterialTheme.typography.titleMedium)
        SettingsSwitch(
            "settings_confirm_entry", "Confirm deletion", "Ask before deleting a logged entry.",
            options.confirmEntryDelete,
        ) { onOption(Option.CONFIRM_ENTRY_DELETE, it) }
        SettingsSwitch(
            "settings_confirm_category", "Confirm category deletion",
            "Ask before deleting a category and all its entries.", options.confirmDelete,
        ) { onOption(Option.CONFIRM_DELETE, it) }
        SettingsActionCard(
            icon = R.drawable.ic_upload,
            title = stringResource(R.string.action_import),
            subtitle = stringResource(R.string.import_description),
            enabled = true,
            destructive = false,
            onClick = onImport,
            modifier = Modifier.testTag("settings_import_button"),
        )

        SettingsActionCard(
            icon = R.drawable.ic_download,
            title = stringResource(R.string.action_export_menu),
            subtitle = if (allEntriesCount > 0) {
                if (allEntriesCount == 1) "Save CSV or JSON (1 entry)" else "Save CSV or JSON ($allEntriesCount entries)"
            } else {
                "Log entries first to export"
            },
            enabled = allEntriesCount > 0,
            destructive = false,
            onClick = onOpenExport,
            modifier = Modifier.testTag("settings_export_data_button"),
        )

        SettingsActionCard(
            icon = R.drawable.ic_cleaning_services,
            title = stringResource(R.string.action_clear_category),
            subtitle = "Clear entries but keep the category ($activeCategoryName · $activeCategoryCount)",
            enabled = allEntriesCount > 0,
            destructive = true,
            onClick = onOpenClearCategory,
            modifier = Modifier.testTag("settings_clear_category_button"),
        )

        SettingsActionCard(
            icon = R.drawable.ic_delete_sweep,
            title = stringResource(R.string.action_clear_all),
            subtitle = "Remove every entry across all categories",
            enabled = allEntriesCount > 0,
            destructive = true,
            onClick = onOpenClearAll,
            modifier = Modifier.testTag("settings_clear_all_button"),
        )

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
internal fun SettingsSwitch(
    tag: String,
    title: String,
    description: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(tag)
                .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = checked, onCheckedChange = null)
        }
    }
}

@Composable
private fun SettingsActionCard(
    @androidx.annotation.DrawableRes icon: Int,
    title: String,
    subtitle: String,
    enabled: Boolean,
    destructive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor = if (destructive && enabled) {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val contentTint = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
        destructive -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = contentTint,
                modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else contentTint,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ClearCategoryDataDialog(
    categories: List<CategoryEntity>,
    countsByCategory: Map<Long, Int>,
    initialCategoryId: Long,
    onDismiss: () -> Unit,
    onConfirmClear: (CategoryEntity) -> Unit,
) {
    var selectedId by remember(initialCategoryId) { mutableLongStateOf(initialCategoryId) }
    val selectedCategory = categories.firstOrNull { it.id == selectedId } ?: categories.firstOrNull()
    val selectedCount = selectedCategory?.let { countsByCategory[it.id] ?: 0 } ?: 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.confirm_clear_category_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.confirm_clear_category_body))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    categories.forEach { cat ->
                        val count = countsByCategory[cat.id] ?: 0
                        FilterChip(
                            selected = cat.id == selectedCategory?.id,
                            onClick = { selectedId = cat.id },
                            label = { Text("${cat.name} ($count)") },
                            modifier = Modifier.testTag("clear_category_pick_${cat.id}"),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { selectedCategory?.let(onConfirmClear) },
                enabled = selectedCategory != null && selectedCount > 0,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
                modifier = Modifier.testTag("confirm_clear_category_button"),
            ) {
                Text(stringResource(R.string.confirm_clear_category_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
private fun ExportBottomSheetContent(
    categoryName: String,
    periodLabel: String,
    periodCount: Int,
    allCount: Int,
    onExport: (ExportFormat, Boolean) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.action_export_menu),
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = stringResource(R.string.export_privacy),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "Selected categories ($categoryName · $periodLabel) · $periodCount entries",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FilledTonalButton(
                onClick = { onExport(ExportFormat.CSV, true) },
                enabled = periodCount > 0,
                modifier = Modifier
                    .weight(1f)
                    .testTag("export_csv_period_button"),
            ) {
                Text("CSV (Period)")
            }
            FilledTonalButton(
                onClick = { onExport(ExportFormat.JSON, true) },
                enabled = periodCount > 0,
                modifier = Modifier
                    .weight(1f)
                    .testTag("export_json_period_button"),
            ) {
                Text("JSON (Period)")
            }
        }

        HorizontalDivider()

        Text(
            text = "All locally saved readings across all categories ($allCount entries)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FilledTonalButton(
                onClick = { onExport(ExportFormat.CSV, false) },
                enabled = allCount > 0,
                modifier = Modifier
                    .weight(1f)
                    .testTag("export_csv_all_button"),
            ) {
                Text(stringResource(R.string.action_export_csv))
            }
            FilledTonalButton(
                onClick = { onExport(ExportFormat.JSON, false) },
                enabled = allCount > 0,
                modifier = Modifier
                    .weight(1f)
                    .testTag("export_json_all_button"),
            ) {
                Text(stringResource(R.string.action_export_json))
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

private fun writeTextToUri(context: Context, uri: Uri, content: String): Boolean {
    return runCatching {
        context.contentResolver.openOutputStream(uri, "wt")?.use { stream ->
            stream.write(content.toByteArray(Charsets.UTF_8))
            stream.flush()
        } ?: error("Null output stream")
    }.isSuccess
}
