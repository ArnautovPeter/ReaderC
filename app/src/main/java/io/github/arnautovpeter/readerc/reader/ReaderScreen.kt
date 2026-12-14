@file:OptIn(org.readium.r2.shared.ExperimentalReadiumApi::class)

package io.github.arnautovpeter.readerc.reader

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.arnautovpeter.readerc.R
import io.github.arnautovpeter.readerc.library.BookRepository
import kotlinx.coroutines.launch
import org.readium.navigator.web.reflowable.ReflowableWebRendition

@Composable
internal fun ReaderScreen(
    bookId: String,
    repository: BookRepository,
    onBack: () -> Unit,
    model: ReadiumSession = viewModel(),
) {
    LaunchedEffect(bookId) { model.openBook(bookId, repository) }
    val state by model.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onBack) { Text(stringResource(R.string.reader_back)) }
                Text(
                    (state as? ReaderState.Ready)
                        ?.publication
                        ?.metadata
                        ?.title
                        .orEmpty(),
                    maxLines = 1,
                )
            }
            when (val current = state) {
                ReaderState.Loading -> {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Text(stringResource(R.string.reader_loading))
                        }
                    }
                }

                ReaderState.Failed -> {
                    Column(Modifier.weight(1f).padding(24.dp), verticalArrangement = Arrangement.Center) {
                        Text(stringResource(R.string.reader_error))
                        Button(
                            onClick = { model.openBook(bookId, repository, force = true) },
                        ) { Text(stringResource(R.string.reader_retry)) }
                    }
                }

                is ReaderState.Ready -> {
                    val controller = current.rendition.controller
                    val order = current.publication.readingOrder
                    val index = order.indexOfFirst { it.url() == controller?.location?.href }.coerceAtLeast(0)
                    ReflowableWebRendition(current.rendition, modifier = Modifier.weight(1f))
                    Text(
                        stringResource(R.string.reader_chapter, index + 1, order.size),
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        TextButton(enabled = controller != null && index > 0, onClick = {
                            scope.launch { controller?.goTo(order[index - 1].url()) }
                        }) { Text(stringResource(R.string.reader_previous)) }
                        TextButton(enabled = controller != null && index < order.lastIndex, onClick = {
                            scope.launch { controller?.goTo(order[index + 1].url()) }
                        }) { Text(stringResource(R.string.reader_next)) }
                    }
                }
            }
        }
    }
}
