package com.enoogo.tapstamp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.enoogo.tapstamp.R
import com.enoogo.tapstamp.data.CategoryEntity

// Search results occupy the same slots as before. Unmatched categories never move.
internal fun mergeOrder(categories: List<CategoryEntity>, reordered: List<CategoryEntity>): List<Long> {
    val changed = reordered.mapTo(mutableSetOf()) { it.id }
    val replacements = reordered.iterator()
    return categories.map { if (it.id in changed) replacements.next().id else it.id }
}

private class CategoryDrag(val list: LazyListState, initial: List<CategoryEntity>) {
    var rows by mutableStateOf(initial)
    var dragging by mutableStateOf<Long?>(null)
    var center by mutableFloatStateOf(0f)
    private val visible get() = list.layoutInfo.visibleItemsInfo

    fun start(id: Long) {
        val item = visible.firstOrNull { it.key == id } ?: return
        center = item.offset + item.size / 2f
        dragging = id
    }

    fun translation(id: Long): Float {
        val item = visible.firstOrNull { it.key == id } ?: return 0f
        return center - item.offset - item.size / 2f
    }

    fun move(from: Int, to: Int) {
        if (from != to && from in rows.indices && to in rows.indices) {
            rows = rows.toMutableList().apply { add(to, removeAt(from)) }
        }
    }

    fun update(dy: Float) {
        val id = dragging ?: return
        val height = list.layoutInfo.viewportEndOffset
        center = (center + dy).coerceIn(0f, height.toFloat())
        val target = visible.minByOrNull { kotlin.math.abs(it.offset + it.size / 2f - center) } ?: return
        move(rows.indexOfFirst { it.id == id }, target.index)
    }

    suspend fun scrollAtEdge() {
        while (dragging != null) {
            withFrameNanos { }
            val threshold = (visible.firstOrNull()?.size ?: continue) * 0.75f
            val distance = when {
                center < threshold -> center - threshold
                center > list.layoutInfo.viewportEndOffset - threshold -> center - list.layoutInfo.viewportEndOffset + threshold
                else -> 0f
            }
            if (distance != 0f && list.scrollBy(distance * 0.15f) != 0f) update(0f)
        }
    }
}

@Composable
internal fun CategoryManager(
    onBack: () -> Unit,
    categories: List<CategoryEntity>,
    activeCategoryId: Long?,
    countsByCategory: Map<Long, Int>,
    autoFocus: Boolean,
    confirmDelete: Boolean,
    onConfirmDeleteChange: (Boolean) -> Unit,
    onCreateCategory: (String) -> Boolean,
    onSelectCategory: (CategoryEntity) -> Unit,
    onRequestDeleteCategory: (CategoryEntity) -> Unit,
    onRename: (Long, String) -> Boolean,
    onReorder: (List<Long>) -> Unit,
) {
    val focus = rememberInputFocus()
    val requester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var settings by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf("") }
    var invalid by rememberSaveable { mutableStateOf(false) }
    var renameId by rememberSaveable { mutableStateOf<Long?>(null) }
    var renamed by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    val filtered = remember(categories, query) { categories.filter { it.name.contains(query.trim(), ignoreCase = true) } }
    val list = rememberLazyListState()
    val drag = remember(filtered) { CategoryDrag(list, filtered) }
    val haptics = LocalHapticFeedback.current
    fun saveOrder() { onReorder(mergeOrder(categories, drag.rows)) }
    LaunchedEffect(query) { list.scrollToItem(0) }
    LaunchedEffect(drag, drag.dragging) { drag.scrollAtEdge() }
    LaunchedEffect(Unit) {
        if (autoFocus && !searching && renameId == null) {
            requester.requestFocus()
            keyboard?.show()
        }
    }
    fun stopRename() {
        focus.dismiss()
        renameId = null
        invalid = false
    }
    fun saveName() {
        val id = renameId
        if (id == null) invalid = !onCreateCategory(draft)
        else if (onRename(id, renamed.text)) stopRename()
        else invalid = true
    }
    fun goBack() {
        focus.dismiss()
        if (renameId != null) stopRename()
        else if (searching) {
            query = ""
            searching = false
        } else onBack()
    }
    BackHandler(onBack = ::goBack)
    Column(
        focus.container.fillMaxSize().safeDrawingPadding().imePadding()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (renameId != null) {
                IconButton(onClick = ::stopRename) { Icon(Icons.Rounded.Close, "Cancel rename") }
                Text("Rename category", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            } else if (searching) {
                val searchFocus = remember { FocusRequester() }
                LaunchedEffect(Unit) { searchFocus.requestFocus(); keyboard?.show() }
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    placeholder = { Text("Search categories") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    trailingIcon = {
                        IconButton(onClick = { query = ""; searching = false; focus.dismiss() }) {
                            Icon(Icons.Rounded.Close, "Close search")
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { focus.dismiss() }),
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = focus.field.weight(1f).focusRequester(searchFocus).testTag("category_query"),
                )
            } else {
                IconButton(onClick = ::goBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                }
                Text(stringResource(R.string.categories_title), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = { searching = true }, modifier = Modifier.testTag("category_search")) {
                    Icon(Icons.Rounded.Search, "Search categories")
                }
            }
            IconButton(onClick = { settings = true }, modifier = Modifier.testTag("category_settings")) {
                Icon(Icons.Rounded.Settings, "Category settings")
            }
        }
        if (!searching || renameId != null) {
            val editing = renameId != null
            val actions = KeyboardActions(onDone = { saveName() })
            val options = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Done)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val field = focus.field.weight(1f).focusRequester(requester)
                if (editing) {
                    LaunchedEffect(renameId) { requester.requestFocus(); keyboard?.show() }
                    OutlinedTextField(
                        value = renamed, onValueChange = { renamed = it; invalid = false },
                        label = { Text("Category name") }, singleLine = true, isError = invalid,
                        keyboardOptions = options, keyboardActions = actions,
                        modifier = field.testTag("rename_input"), shape = MaterialTheme.shapes.medium,
                    )
                } else {
                    OutlinedTextField(
                        value = draft, onValueChange = { draft = it; invalid = false },
                        label = { Text(stringResource(R.string.new_category_label)) },
                        placeholder = { Text(stringResource(R.string.new_category_placeholder), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        singleLine = true, isError = invalid, keyboardOptions = options, keyboardActions = actions,
                        modifier = field.testTag("new_category_name_input"), shape = MaterialTheme.shapes.medium,
                    )
                }
                Button(
                    onClick = ::saveName,
                    modifier = Modifier.testTag(if (editing) "rename_save" else "create_category_button"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Icon(if (editing) Icons.Rounded.Check else Icons.Rounded.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (editing) "Save" else stringResource(R.string.create_category_action))
                }
            }
            if (invalid) Text(stringResource(R.string.category_error_invalid), color = MaterialTheme.colorScheme.error)
        }
        HorizontalDivider()
        if (filtered.isEmpty()) Text("No matching categories", color = MaterialTheme.colorScheme.onSurfaceVariant)
        LazyColumn(
            state = list, modifier = Modifier.fillMaxWidth().weight(1f).testTag("category_list"),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(vertical = 6.dp),
        ) {
            itemsIndexed(drag.rows, key = { _, category -> category.id }) { index, cat ->
                val active = cat.id == activeCategoryId
                val held = cat.id == drag.dragging
                val count = LocalNumbers.current.group((countsByCategory[cat.id] ?: 0).toString())
                Surface(
                    onClick = { onSelectCategory(cat) },
                    color = when {
                        held -> MaterialTheme.colorScheme.secondaryContainer
                        active -> MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        else -> MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    contentColor = if (held) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                    shape = RoundedCornerShape(16.dp),
                    shadowElevation = if (held) 6.dp else 0.dp,
                    modifier = Modifier.fillMaxWidth().testTag("manage_category_row_${cat.id}")
                        .zIndex(if (held) 1f else 0f)
                        .then(if (held) Modifier.graphicsLayer { translationY = drag.translation(cat.id) } else Modifier)
                        .semantics {
                            customActions = buildList {
                                if (index > 0) add(CustomAccessibilityAction("Move up") {
                                    drag.move(index, index - 1); saveOrder(); true
                                })
                                if (index < drag.rows.lastIndex) add(CustomAccessibilityAction("Move down") {
                                    drag.move(index, index + 1); saveOrder(); true
                                })
                            }
                        },
                ) {
                    Row(Modifier.padding(vertical = 8.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            painterResource(R.drawable.ic_drag_handle), "Reorder ${cat.name}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(48.dp).testTag("drag_${cat.id}").pointerInput(drag, cat.id) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        drag.start(cat.id)
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    },
                                    onDrag = { change, delta -> change.consume(); drag.update(delta.y) },
                                    onDragCancel = { drag.dragging = null; drag.rows = filtered },
                                    onDragEnd = {
                                        drag.dragging = null
                                        if (drag.rows != filtered) saveOrder()
                                    },
                                )
                            }.padding(12.dp),
                        )
                        Column(Modifier.weight(1f)) {
                            Text(cat.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                (if (active) "Active · " else "") + count + if (count == "1") " entry" else " entries",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = {
                                renamed = TextFieldValue(cat.name, selection = TextRange(0, cat.name.length))
                                renameId = cat.id
                                invalid = false
                            },
                            modifier = Modifier.testTag("rename_${cat.id}"),
                        ) {
                            Icon(Icons.Rounded.Edit, "Rename ${cat.name}")
                        }
                        IconButton(
                            onClick = { onRequestDeleteCategory(cat) }, enabled = categories.size > 1 && renameId == null,
                            modifier = Modifier.testTag("delete_category_${cat.id}"),
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.action_delete_category),
                                tint = if (categories.size > 1 && renameId == null) MaterialTheme.colorScheme.error else LocalContentColor.current)
                        }
                    }
                }
            }
            if (categories.size == 1 && !searching) item {
                Text(stringResource(R.string.category_min_one_hint), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    if (settings) {
        AlertDialog(
            onDismissRequest = { settings = false },
            title = { Text("Category settings") },
            text = {
                SettingsSwitch("confirm_deletion", "Confirm deletion",
                    "Ask before deleting a category and all its entries.", confirmDelete, onConfirmDeleteChange)
            },
            confirmButton = { TextButton(onClick = { settings = false }) { Text("Done") } },
        )
    }
}
