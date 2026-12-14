package io.github.arnautovpeter.readerc.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.arnautovpeter.readerc.R

@Composable
internal fun LibraryScreen(
    repository: BookRepository,
    onRead: (String) -> Unit,
) {
    val model: LibraryViewModel = viewModel(factory = viewModelFactory { initializer { LibraryViewModel(repository) } })
    val books by model.books.collectAsStateWithLifecycle()
    val busy by model.busy.collectAsStateWithLifecycle()
    val error by model.error.collectAsStateWithLifecycle()
    var removing by remember { mutableStateOf<Book?>(null) }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let(model::import)
        }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp)) {
            Text(
                stringResource(R.string.library_title),
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.padding(vertical = 20.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = !busy, onClick = { picker.launch(arrayOf("application/epub+zip", "application/octet-stream")) }) {
                    Text(stringResource(R.string.library_import))
                }
                TextButton(enabled = !busy, onClick = model::sample) { Text(stringResource(R.string.open_sample)) }
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (books.isEmpty() && !busy) Text(stringResource(R.string.library_empty), modifier = Modifier.padding(vertical = 32.dp))
            LazyColumn(Modifier.weight(1f)) {
                items(books, key = { it.id }) { book ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        Column(Modifier.weight(1f).clickable { onRead(book.id) }.padding(vertical = 12.dp)) {
                            Text(book.title, style = MaterialTheme.typography.titleMedium)
                            if (book.author.isNotBlank()) Text(book.author, style = MaterialTheme.typography.bodyMedium)
                        }
                        TextButton(enabled = !busy, onClick = { removing = book }) { Text(stringResource(R.string.library_remove)) }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
    removing?.let { book ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text(stringResource(R.string.library_remove)) },
            text = { Text(stringResource(R.string.library_remove_message, book.title)) },
            confirmButton = {
                TextButton(onClick = {
                    model.remove(book)
                    removing = null
                }) { Text(stringResource(R.string.library_remove)) }
            },
            dismissButton = { TextButton(onClick = { removing = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    error?.let { message ->
        AlertDialog(
            onDismissRequest = model::clearError,
            title = { Text(stringResource(R.string.library_error)) },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = model::clearError) { Text(stringResource(R.string.ok)) } },
        )
    }
}
