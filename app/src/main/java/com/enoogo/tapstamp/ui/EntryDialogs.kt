package com.enoogo.tapstamp.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.enoogo.tapstamp.R
import com.enoogo.tapstamp.data.LogEntryEntity
import com.enoogo.tapstamp.domain.NumberInputParser
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal fun parseEntryTime(date: String, time: String): Long? {
    val pattern = when {
        time.matches(Regex("""\d{2}:\d{2}""")) -> "HH:mm"
        time.matches(Regex("""\d{2}:\d{2}:\d{2}""")) -> "HH:mm:ss"
        else -> "HH:mm:ss.SSS"
    }
    val format = SimpleDateFormat("yyyy-MM-dd $pattern", Locale.US).apply { isLenient = false }
    val input = "$date $time"
    return runCatching { format.parse(input) }.getOrNull()?.takeIf { format.format(it) == input }?.time
}

@Composable
internal fun EntryNoteDialog(
    initialNote: String,
    onDismiss: () -> Unit,
    onSave: (String?) -> Unit,
) {
    var note by rememberSaveable(initialNote) { mutableStateOf(initialNote) }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.entry_note_label)) },
        text = {
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                modifier = Modifier.fillMaxWidth().focusRequester(focusRequester).testTag("entry_note_input"),
                label = { Text(stringResource(R.string.entry_note_hint)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                singleLine = false,
                maxLines = 5,
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(note.trim().takeIf(String::isNotEmpty)) },
                modifier = Modifier.testTag("save_entry_note"),
            ) { Text(stringResource(R.string.save_entry)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditEntrySheet(
    entry: LogEntryEntity,
    allowText: Boolean,
    onDismiss: () -> Unit,
    onSave: (Double?, String?, Long, String?) -> Unit,
) {
    val numbers = LocalNumbers.current
    val start = entry.startTimestampMillis
    val originalDate = remember(start) { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(start)) }
    val originalTime = remember(start) { SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date(start)) }
    var date by rememberSaveable(entry.id) { mutableStateOf(originalDate) }
    var time by rememberSaveable(entry.id) { mutableStateOf(originalTime) }
    var content by rememberSaveable(entry.id) { mutableStateOf(entry.text ?: numbers.editable(requireNotNull(entry.value))) }
    var note by rememberSaveable(entry.id) { mutableStateOf(entry.note.orEmpty()) }
    var pickDate by rememberSaveable { mutableStateOf(false) }
    val textEnabled = allowText || entry.text != null
    val number = if (entry.text == content) null else NumberInputParser.parseOrNull(content.trim())
    val text = content.takeIf { textEnabled && number == null && it.isNotBlank() }
    val invalidValue = text == null && number == null
    // Keep the exact instant during a daylight-saving overlap when only the content changes.
    val timestamp = if (date == originalDate && time == originalTime) start else parseEntryTime(date, time)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        val focus = rememberInputFocus()
        Column(
            modifier = focus.container.verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.edit_entry), style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = content, onValueChange = { content = it },
                modifier = focus.field.fillMaxWidth().testTag("edit_value"),
                label = { Text(stringResource(if (textEnabled) R.string.edit_content else R.string.input_label)) },
                visualTransformation = remember(numbers) { ThousandsTransformation(numbers) },
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (textEnabled || content.contains('E', true)) KeyboardType.Text else KeyboardType.Decimal,
                ),
                singleLine = number != null && !numbers.wrap,
                maxLines = if (number != null && !numbers.wrap) 1 else 4,
                isError = invalidValue,
            )
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                modifier = focus.field.fillMaxWidth().testTag("edit_note"),
                label = { Text(stringResource(R.string.entry_note_label)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                singleLine = false,
                maxLines = 4,
            )
            OutlinedTextField(
                value = date, onValueChange = { date = it },
                modifier = focus.field.fillMaxWidth().testTag("edit_date"),
                label = { Text("Date · YYYY-MM-DD") },
                trailingIcon = {
                    IconButton(onClick = { focus.dismiss(); pickDate = true }) {
                        Icon(painterResource(R.drawable.ic_calendar_today), "Choose date")
                    }
                },
                singleLine = true,
            )
            OutlinedTextField(
                value = time, onValueChange = { time = it },
                modifier = focus.field.fillMaxWidth().testTag("edit_time"),
                label = { Text("Local time · HH:mm:ss.SSS") },
                singleLine = true, isError = timestamp == null,
            )
            if (timestamp == null || invalidValue) {
                Text(
                    stringResource(when {
                        timestamp == null -> R.string.invalid_time
                        textEnabled -> R.string.error_empty_text
                        else -> R.string.error_invalid_number
                    }),
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                Button(
                    onClick = { timestamp?.let { onSave(number, text, it, note.trim().takeIf(String::isNotEmpty)) } },
                    enabled = timestamp != null && !invalidValue,
                    modifier = Modifier.testTag("save_entry"),
                ) { Text(stringResource(R.string.save_entry)) }
            }
        }
    }

    if (pickDate) {
        // Material's calendar represents a date by midnight UTC, independent of device time zone.
        val utc = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") } }
        val currentDate = if (timestamp == null) originalDate else date
        val selected = rememberDatePickerState(
            initialSelectedDateMillis = currentDate.takeIf { it.take(4).toIntOrNull() in 1900..2100 }
                ?.let { utc.parse(it)?.time },
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    selected.selectedDateMillis?.let { date = utc.format(Date(it)) }
                    pickDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(state = selected) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EntryInfoSheet(entry: LogEntryEntity, onDismiss: () -> Unit) {
    val format = remember { SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS Z", Locale.US) }
    fun stamp(millis: Long) = format.format(Date(millis))
    val numbers = LocalNumbers.current
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        LazyColumn(
            modifier = Modifier.navigationBarsPadding().testTag("entry_details"),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Text(stringResource(R.string.entry_info), style = type.titleLarge) }
            item {
                Surface(color = colors.secondaryContainer, shape = MaterialTheme.shapes.large) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            entry.text ?: numbers.group(numbers.editable(requireNotNull(entry.value))),
                            style = type.titleLarge,
                            modifier = if (numbers.wrap || entry.text != null) Modifier
                                else Modifier.horizontalScroll(rememberScrollState()),
                        )
                        entry.note?.takeIf { it.isNotBlank() }?.let {
                            Text("Note: $it", style = type.bodyMedium, color = colors.onSurfaceVariant)
                        }
                        Text(stamp(entry.startTimestampMillis), style = type.bodyMedium)
                        Text("Created ${stamp(entry.createdAtMillis)}", style = type.bodySmall)
                        if (entry.latitude != null) {
                            Text("Location", style = type.labelLarge, modifier = Modifier.padding(top = 8.dp))
                            Text("${numbers.editable(entry.latitude)}, ${numbers.editable(requireNotNull(entry.longitude))}", style = type.bodyMedium)
                            entry.accuracyMeters?.let { Text("Accuracy ±${it.toInt()} m", style = type.bodySmall) }
                        }
                    }
                }
            }
            item { Text(stringResource(R.string.edit_history), style = type.titleMedium) }
            if (entry.history.isEmpty()) {
                item { Text(stringResource(R.string.no_edits), color = colors.onSurfaceVariant) }
            }
            itemsIndexed(entry.history.asReversed()) { index, edit ->
                Surface(shape = MaterialTheme.shapes.large, color = colors.surfaceContainerHigh) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Edit ${entry.history.size - index} · ${stamp(edit.editedAtMillis)}", style = type.labelMedium, color = colors.primary)
                        Text("Previous value", style = type.labelSmall, color = colors.onSurfaceVariant)
                        Text(
                            edit.text ?: numbers.group(numbers.editable(requireNotNull(edit.value))),
                            style = type.bodyLarge,
                            modifier = if (numbers.wrap || edit.text != null) Modifier
                                else Modifier.horizontalScroll(rememberScrollState()),
                        )
                        Text(stamp(edit.startTimestampMillis), style = type.bodySmall)
                    }
                }
            }
        }
    }
}
