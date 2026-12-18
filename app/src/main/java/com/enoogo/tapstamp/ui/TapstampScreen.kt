package com.enoogo.tapstamp.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Numbers
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.enoogo.tapstamp.R
import com.enoogo.tapstamp.data.CategoryEntity
import com.enoogo.tapstamp.data.LogEntryEntity
import com.enoogo.tapstamp.domain.EnrichedLogEntry
import com.enoogo.tapstamp.domain.NumberFormatter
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
import kotlinx.coroutines.launch

private enum class ExportFormat { CSV, JSON }

private data class PendingExportRequest(
    val format: ExportFormat,
    val currentPeriodOnly: Boolean,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TapstampScreen(
    viewModel: TapstampViewModel,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    var showCategoriesSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var showClearAllDialog by remember { mutableStateOf(false) }
    var showClearCategoryDialog by remember { mutableStateOf(false) }
    var categoryPendingDelete by remember { mutableStateOf<CategoryEntity?>(null) }
    var pendingExport by remember { mutableStateOf<PendingExportRequest?>(null) }

    val createCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri: Uri? ->
        val req = pendingExport
        pendingExport = null
        if (uri != null && req != null) {
            val content = viewModel.buildCsvExport(req.currentPeriodOnly)
            val count = if (req.currentPeriodOnly) uiState.analytics.enrichedEntries.size else uiState.allEntries.size
            val ok = writeTextToUri(context, uri, content)
            scope.launch {
                snackbarHostState.showSnackbar(
                    if (ok) context.getString(R.string.export_success, count)
                    else context.getString(R.string.export_error),
                )
            }
        }
    }

    val createJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        val req = pendingExport
        pendingExport = null
        if (uri != null && req != null) {
            val content = viewModel.buildJsonExport(req.currentPeriodOnly)
            val count = if (req.currentPeriodOnly) uiState.analytics.enrichedEntries.size else uiState.allEntries.size
            val ok = writeTextToUri(context, uri, content)
            scope.launch {
                snackbarHostState.showSnackbar(
                    if (ok) context.getString(R.string.export_success, count)
                    else context.getString(R.string.export_error),
                )
            }
        }
    }

    val handleSubmit: () -> Unit = {
        viewModel.submitEntry()
        runCatching { focusRequester.requestFocus() }
        keyboardController?.show()
    }

    val handleDeleteEntry: (LogEntryEntity) -> Unit = { entry ->
        viewModel.deleteEntry(entry)
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = context.getString(R.string.entry_deleted_snackbar, entry.text?.take(40) ?: NumberFormatter.formatValue(requireNotNull(entry.value))),
                actionLabel = context.getString(R.string.action_undo),
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.undoLastDelete()
            }
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Numbers,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier
                                    .padding(7.dp)
                                    .size(20.dp),
                            )
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                            )
                            Text(
                                text = stringResource(R.string.app_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                },
                actions = {
                    FilledTonalButton(
                        onClick = { showCategoriesSheet = true },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .padding(end = 4.dp)
                            .testTag("new_category_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CreateNewFolder,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.action_new_category))
                    }
                    IconButton(
                        onClick = { showSettingsSheet = true },
                        modifier = Modifier.testTag("settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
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
            if (isExpanded) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .weight(0.44f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        item(key = "quick_log") {
                            QuickLogInputCard(
                                allowText = uiState.allowText,
                                inputText = uiState.inputText,
                                pendingTimestampMillis = uiState.pendingStartTimestampMillis,
                                inputError = uiState.inputError,
                                activeCategoryName = uiState.activeCategory?.name ?: "General",
                                lastCategoryValue = uiState.lastCategoryValue,
                                focusRequester = focusRequester,
                                onInputChanged = viewModel::onInputChanged,
                                onClearInput = {
                                    viewModel.clearInput()
                                    focusRequester.requestFocus()
                                },
                                onSubmit = handleSubmit,
                            )
                        }
                        item(key = "category_strip") {
                            CategorySelectorStrip(
                                categories = uiState.categories,
                                activeCategory = uiState.activeCategory,
                                countsByCategory = uiState.categoryEntryCounts,
                                onSelectCategory = viewModel::selectCategory,
                                onOpenManager = { showCategoriesSheet = true },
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
                        item(key = "entries_header") {
                            EntriesSectionHeader(
                                categoryName = uiState.activeCategory?.name,
                                count = uiState.analytics.enrichedEntries.size,
                            )
                        }
                        if (uiState.analytics.enrichedEntries.isEmpty()) {
                            item(key = "empty_entries") {
                                EmptyEntriesCard(
                                    hasAnyData = (uiState.categoryEntryCounts[uiState.activeCategory?.id] ?: 0) > 0,
                                )
                            }
                        } else {
                            items(
                                items = uiState.analytics.enrichedEntries.asReversed(),
                                key = { it.entry.id },
                            ) { enriched ->
                                LoggedEntryRowCard(
                                    item = enriched,
                                    timeframe = uiState.timeframe,
                                    onDelete = { handleDeleteEntry(enriched.entry) },
                                )
                            }
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .weight(0.56f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        item(key = "kpi_summary") {
                            PeriodSummaryStrip(summary = uiState.analytics.summary)
                        }
                        item(key = "values_chart") {
                            ValuesLineChartCard(
                                points = uiState.analytics.valueSeries,
                                xTicks = uiState.analytics.valueAxisTicks,
                                timeframe = uiState.timeframe,
                                aggregation = uiState.aggregation,
                                onAggregationChange = viewModel::selectAggregation,
                            )
                        }
                        item(key = "rate_chart") {
                            RateOfChangeChartCard(
                                points = uiState.analytics.rateSeries,
                                xTicks = uiState.analytics.rateAxisTicks,
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .align(Alignment.TopCenter),
                ) {
                    QuickLogInputCard(
                        allowText = uiState.allowText,
                        inputText = uiState.inputText,
                        pendingTimestampMillis = uiState.pendingStartTimestampMillis,
                        inputError = uiState.inputError,
                        activeCategoryName = uiState.activeCategory?.name ?: "General",
                        lastCategoryValue = uiState.lastCategoryValue,
                        focusRequester = focusRequester,
                        onInputChanged = viewModel::onInputChanged,
                        onClearInput = {
                            viewModel.clearInput()
                            focusRequester.requestFocus()
                        },
                        onSubmit = handleSubmit,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    )

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .testTag("dashboard_lazy_list"),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        item(key = "category_strip") {
                            CategorySelectorStrip(
                                categories = uiState.categories,
                                activeCategory = uiState.activeCategory,
                                countsByCategory = uiState.categoryEntryCounts,
                                onSelectCategory = viewModel::selectCategory,
                                onOpenManager = { showCategoriesSheet = true },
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
                        item(key = "kpi_summary") {
                            PeriodSummaryStrip(summary = uiState.analytics.summary)
                        }
                        item(key = "values_chart") {
                            ValuesLineChartCard(
                                points = uiState.analytics.valueSeries,
                                xTicks = uiState.analytics.valueAxisTicks,
                                timeframe = uiState.timeframe,
                                aggregation = uiState.aggregation,
                                onAggregationChange = viewModel::selectAggregation,
                            )
                        }
                        item(key = "rate_chart") {
                            RateOfChangeChartCard(
                                points = uiState.analytics.rateSeries,
                                xTicks = uiState.analytics.rateAxisTicks,
                            )
                        }
                        item(key = "entries_header") {
                            EntriesSectionHeader(
                                categoryName = uiState.activeCategory?.name,
                                count = uiState.analytics.enrichedEntries.size,
                            )
                        }
                        if (uiState.analytics.enrichedEntries.isEmpty()) {
                            item(key = "empty_entries") {
                                EmptyEntriesCard(
                                    hasAnyData = (uiState.categoryEntryCounts[uiState.activeCategory?.id] ?: 0) > 0,
                                )
                            }
                        } else {
                            items(
                                items = uiState.analytics.enrichedEntries.asReversed(),
                                key = { it.entry.id },
                            ) { enriched ->
                                LoggedEntryRowCard(
                                    item = enriched,
                                    timeframe = uiState.timeframe,
                                    onDelete = { handleDeleteEntry(enriched.entry) },
                                )
                            }
                        }
                        item(key = "bottom_spacer") {
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    }
                }
            }
        }
    }

    if (showCategoriesSheet) {
        ModalBottomSheet(
            onDismissRequest = { showCategoriesSheet = false },
            modifier = Modifier.testTag("categories_sheet"),
        ) {
            CategoriesManagementSheetContent(
                categories = uiState.categories,
                activeCategoryId = uiState.activeCategory?.id,
                countsByCategory = uiState.categoryEntryCounts,
                onCreateCategory = { name ->
                    val created = viewModel.createCategory(name)
                    if (created) {
                        showCategoriesSheet = false
                    }
                    created
                },
                onSelectCategory = { cat ->
                    viewModel.selectCategory(cat.id)
                    showCategoriesSheet = false
                },
                onRequestDeleteCategory = { cat ->
                    val count = uiState.categoryEntryCounts[cat.id] ?: 0
                    if (count == 0) {
                        viewModel.deleteCategory(cat.id)
                    } else {
                        categoryPendingDelete = cat
                    }
                },
            )
        }
    }

    if (showSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            modifier = Modifier.testTag("settings_sheet"),
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            SettingsSheetContent(
                allowText = uiState.allowText,
                onAllowTextChange = viewModel::setAllowText,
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
                categoryName = uiState.activeCategory?.name ?: "General",
                periodLabel = uiState.analytics.bounds.label,
                periodCount = uiState.analytics.enrichedEntries.size,
                allCount = uiState.allEntries.size,
                onExport = { format, currentOnly ->
                    showExportSheet = false
                    pendingExport = PendingExportRequest(format, currentOnly)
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
}

@Composable
private fun QuickLogInputCard(
    allowText: Boolean,
    inputText: String,
    pendingTimestampMillis: Long?,
    inputError: Boolean,
    activeCategoryName: String,
    lastCategoryValue: Double?,
    focusRequester: FocusRequester,
    onInputChanged: (String) -> Unit,
    onClearInput: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val lockedFormatter = remember { SimpleDateFormat("HH:mm:ss.S", Locale.getDefault()) }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(focusRequester) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    ElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("quick_log_card"),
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
                    singleLine = true,
                    isError = inputError,
                    textStyle = (if (allowText) MaterialTheme.typography.titleLarge else NumericHeroStyle)
                        .copy(color = MaterialTheme.colorScheme.onSurface),
                    placeholder = {
                        val placeholderText = if (allowText) {
                            stringResource(R.string.input_placeholder_text)
                        } else if (lastCategoryValue != null) {
                            stringResource(
                                R.string.input_placeholder_repeat,
                                NumberFormatter.formatValue(lastCategoryValue),
                            )
                        } else {
                            stringResource(R.string.input_placeholder)
                        }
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
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.action_clear_input),
                                )
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (allowText) KeyboardType.Text else KeyboardType.Decimal,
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
                        imageVector = Icons.AutoMirrored.Rounded.Send,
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

            val badgeBg = if (pendingTimestampMillis != null) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
            val badgeFg = if (pendingTimestampMillis != null) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }

            Surface(
                shape = RoundedCornerShape(50),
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = if (pendingTimestampMillis != null) {
                                Icons.Rounded.FiberManualRecord
                            } else {
                                Icons.Rounded.Schedule
                            },
                            contentDescription = null,
                            tint = badgeFg,
                            modifier = Modifier.size(14.dp),
                        )
                        val statusText = when {
                            pendingTimestampMillis != null -> {
                                "${stringResource(R.string.timestamp_locked_prefix)} ${lockedFormatter.format(Date(pendingTimestampMillis))}"
                            }
                            allowText && lastCategoryValue != null -> stringResource(
                                R.string.timestamp_text_repeat,
                                NumberFormatter.formatValue(lastCategoryValue),
                            )
                            allowText -> stringResource(R.string.timestamp_text)
                            lastCategoryValue != null -> {
                                stringResource(
                                    R.string.timestamp_waiting_repeat,
                                    NumberFormatter.formatValue(lastCategoryValue),
                                )
                            }
                            else -> stringResource(R.string.timestamp_waiting)
                        }
                        Text(
                            text = statusText,
                            style = if (pendingTimestampMillis != null) {
                                NumericReadoutStyle.copy(color = badgeFg)
                            } else {
                                MaterialTheme.typography.labelMedium.copy(color = badgeFg)
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Surface(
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
    activeCategory: CategoryEntity?,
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
                    val selected = cat.id == activeCategory?.id
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectCategory(cat.id) },
                        leadingIcon = if (selected) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Folder,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        },
                        label = {
                            Text(
                                text = "${cat.name} · $count",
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
                    imageVector = Icons.Rounded.Tune,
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
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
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
                                imageVector = Icons.Rounded.CalendarToday,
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
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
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
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        KpiTile(
            label = "Count",
            value = summary.count.toString(),
            modifier = Modifier.weight(1f),
        )
        KpiTile(
            label = "Latest",
            value = summary.latestValue?.let(NumberFormatter::formatValue) ?: "—",
            modifier = Modifier.weight(1f),
        )
        KpiTile(
            label = "Mean",
            value = summary.meanValue?.let(NumberFormatter::formatValue) ?: "—",
            modifier = Modifier.weight(1f),
        )
        KpiTile(
            label = "Net /min",
            value = summary.netRatePerMinute?.let(NumberFormatter::formatRate) ?: "—",
            modifier = Modifier.weight(1.15f),
        )
    }
}

@Composable
private fun KpiTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Text(
                text = value,
                style = NumericReadoutStyle.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun EntriesSectionHeader(
    categoryName: String?,
    count: Int,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.entries_section_title),
                style = MaterialTheme.typography.titleMedium,
            )
            if (!categoryName.isNullOrBlank()) {
                Text(
                    text = "· $categoryName",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.secondaryContainer,
        ) {
            Text(
                text = "$count",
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
                    imageVector = Icons.Rounded.TableChart,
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
    onDelete: () -> Unit,
) {
    val chartColors = LocalPulseChartColors.current
    val timePattern = if (timeframe == Timeframe.DAY) "HH:mm:ss.S" else "MMM d · HH:mm:ss"
    val timeLabel = remember(item.entry.startTimestampMillis, timeframe) {
        SimpleDateFormat(timePattern, Locale.getDefault()).format(Date(item.entry.startTimestampMillis))
    }

    val (rateText, rateColor) = when (val st = item.rateStatus) {
        RateStatus.Text -> stringResource(R.string.text_entry) to MaterialTheme.colorScheme.primary
        is RateStatus.Baseline -> "Baseline" to chartColors.baselineBadge
        is RateStatus.InvalidInterval -> "Skipped (Δt ≤ 0)" to chartColors.negativeRate
        is RateStatus.Valid -> {
            val formatted = "${NumberFormatter.formatSigned(st.deltaValue)} · ${NumberFormatter.formatRate(st.ratePerMinute)}"
            val color = if (st.ratePerMinute < 0.0) chartColors.negativeRate else chartColors.positiveRate
            formatted to color
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("entry_row_${item.entry.id}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(rateColor),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = item.entry.text ?: NumberFormatter.formatValue(requireNotNull(item.entry.value)),
                        modifier = Modifier.weight(1f, fill = false),
                        style = if (item.entry.text != null) MaterialTheme.typography.bodyLarge else NumericReadoutStyle.copy(
                            fontSize = MaterialTheme.typography.titleMedium.fontSize,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = rateColor.copy(alpha = 0.14f),
                    ) {
                        Text(
                            text = rateText,
                            style = NumericCaptionStyle.copy(color = rateColor, fontWeight = FontWeight.Medium),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Text(
                    text = "Start $timeLabel",
                    style = NumericCaptionStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_entry_${item.entry.id}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.action_delete_entry),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CategoriesManagementSheetContent(
    categories: List<CategoryEntity>,
    activeCategoryId: Long?,
    countsByCategory: Map<Long, Int>,
    onCreateCategory: (String) -> Boolean,
    onSelectCategory: (CategoryEntity) -> Unit,
    onRequestDeleteCategory: (CategoryEntity) -> Unit,
) {
    var draftName by remember { mutableStateOf("") }
    var nameError by remember { mutableStateOf(false) }

    val tryCreate: () -> Unit = {
        val ok = onCreateCategory(draftName)
        if (ok) {
            draftName = ""
            nameError = false
        } else {
            nameError = true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.categories_title),
            style = MaterialTheme.typography.titleLarge,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = draftName,
                onValueChange = {
                    draftName = it
                    nameError = false
                },
                label = { Text(stringResource(R.string.new_category_label)) },
                placeholder = { Text(stringResource(R.string.new_category_placeholder)) },
                singleLine = true,
                isError = nameError,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { tryCreate() }),
                modifier = Modifier
                    .weight(1f)
                    .testTag("new_category_name_input"),
                shape = RoundedCornerShape(14.dp),
            )
            Button(
                onClick = tryCreate,
                modifier = Modifier.testTag("create_category_button"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.create_category_action))
            }
        }

        if (nameError) {
            Text(
                text = stringResource(R.string.category_error_invalid),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        HorizontalDivider()

        val canDelete = categories.size > 1
        categories.forEach { cat ->
            val count = countsByCategory[cat.id] ?: 0
            val isActive = cat.id == activeCategoryId
            Surface(
                onClick = { onSelectCategory(cat) },
                shape = RoundedCornerShape(16.dp),
                color = if (isActive) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manage_category_row_${cat.id}"),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = cat.name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (isActive) "Active · $count entries" else "$count entries",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = { onRequestDeleteCategory(cat) },
                        enabled = canDelete,
                        modifier = Modifier.testTag("delete_category_${cat.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete_category),
                            tint = if (canDelete) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            },
                        )
                    }
                }
            }
        }

        if (!canDelete) {
            Text(
                text = stringResource(R.string.category_min_one_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun SettingsSheetContent(
    allowText: Boolean,
    onAllowTextChange: (Boolean) -> Unit,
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

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_allow_text")
                    .toggleable(value = allowText, role = Role.Switch, onValueChange = onAllowTextChange)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.allow_text), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(R.string.allow_text_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = allowText, onCheckedChange = null)
            }
        }

        SettingsActionCard(
            icon = Icons.Rounded.Download,
            title = stringResource(R.string.action_export_menu),
            subtitle = if (allEntriesCount > 0) {
                "Save CSV or JSON ($allEntriesCount entries)"
            } else {
                "Log entries first to export"
            },
            enabled = allEntriesCount > 0,
            destructive = false,
            onClick = onOpenExport,
            modifier = Modifier.testTag("settings_export_data_button"),
        )

        SettingsActionCard(
            icon = Icons.Rounded.CleaningServices,
            title = stringResource(R.string.action_clear_category),
            subtitle = "Wipe entries in a category without deleting it ($activeCategoryName: $activeCategoryCount)",
            enabled = allEntriesCount > 0,
            destructive = true,
            onClick = onOpenClearCategory,
            modifier = Modifier.testTag("settings_clear_category_button"),
        )

        SettingsActionCard(
            icon = Icons.Rounded.DeleteSweep,
            title = stringResource(R.string.action_clear_all),
            subtitle = "Wipe all $allEntriesCount logged entries across all categories",
            enabled = allEntriesCount > 0,
            destructive = true,
            onClick = onOpenClearAll,
            modifier = Modifier.testTag("settings_clear_all_button"),
        )

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun SettingsActionCard(
    icon: ImageVector,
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
                imageVector = icon,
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
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.action_export_menu),
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = "Current category ($categoryName · $periodLabel): $periodCount entries",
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
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(content.toByteArray(Charsets.UTF_8))
            stream.flush()
        } ?: error("Null output stream")
    }.isSuccess
}
