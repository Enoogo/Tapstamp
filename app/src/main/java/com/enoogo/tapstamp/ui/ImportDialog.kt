package com.enoogo.tapstamp.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.enoogo.tapstamp.R
import com.enoogo.tapstamp.domain.ImportParser
import com.enoogo.tapstamp.domain.ImportRow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStreamReader

@Composable
internal fun rememberImportLauncher(viewModel: TapstampViewModel, snackbar: SnackbarHostState): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pending by remember { mutableStateOf<List<ImportRow>?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun runImport(action: suspend () -> String?) {
        busy = true
        scope.launch {
            val message = try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                context.getString(R.string.import_failed)
            } finally {
                busy = false
            }
            if (message != null) snackbar.showSnackbar(message)
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runImport {
            pending = withContext(Dispatchers.IO) {
                val input = requireNotNull(context.contentResolver.openInputStream(uri))
                InputStreamReader(input, Charsets.UTF_8.newDecoder()).use(ImportParser::parse)
            }
            null
        }
    }
    if (busy) {
        AlertDialog(
            onDismissRequest = {}, confirmButton = {},
            icon = { CircularProgressIndicator() },
            title = { Text(stringResource(R.string.action_import)) },
        )
    }
    pending?.let { rows ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(pluralStringResource(R.plurals.import_confirm, rows.size, rows.size)) },
            text = { Text("Existing entries stay in place. Matching entries are skipped. New categories are created as needed.") },
            confirmButton = {
                TextButton(onClick = {
                    pending = null
                    runImport {
                        val added = viewModel.importRows(rows)
                        context.getString(R.string.import_summary, added, rows.size - added)
                    }
                }) { Text("Import") }
            },
            dismissButton = {
                TextButton(onClick = { pending = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
    // Document providers sometimes identify CSV as an Excel or binary file. Validate by content.
    return { picker.launch(arrayOf("*/*")) }
}
