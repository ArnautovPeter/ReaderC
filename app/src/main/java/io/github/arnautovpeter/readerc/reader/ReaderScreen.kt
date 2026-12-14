@file:OptIn(org.readium.r2.shared.ExperimentalReadiumApi::class)

package io.github.arnautovpeter.readerc.reader

import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.arnautovpeter.readerc.R
import io.github.arnautovpeter.readerc.library.BookRepository
import io.github.arnautovpeter.readerc.library.ReadingProgressStore
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.launch
import org.readium.navigator.web.reflowable.ReflowableWebRendition

@Composable
internal fun ReaderScreen(
    bookId: String,
    repository: BookRepository,
    progress: ReadingProgressStore,
    onBack: () -> Unit,
    model: ReadiumSession = viewModel(),
) {
    LaunchedEffect(bookId) { model.openBook(bookId, repository, progress) }
    val state by model.state.collectAsStateWithLifecycle()
    val saveFailed by model.saveFailed.collectAsStateWithLifecycle()
    val options by model.options.collectAsStateWithLifecycle()
    val optionsFailed by model.optionsFailed.collectAsStateWithLifecycle()
    var showOptions by remember { mutableStateOf(false) }
    val dark = isSystemInDarkTheme()
    KeepReaderAwake(options.keepScreenOn)
    if (showOptions) ReaderOptionsSheet(options, model::updateOptions, onDismiss = { showOptions = false })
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
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
            }
            TextButton(onClick = { showOptions = true }) { Text(stringResource(R.string.reader_settings)) }
            if (optionsFailed) Text(stringResource(R.string.reader_options_error), color = MaterialTheme.colorScheme.error)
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
                            onClick = { model.openBook(bookId, repository, progress, force = true) },
                        ) { Text(stringResource(R.string.reader_retry)) }
                    }
                }

                is ReaderState.Ready -> {
                    if (current.bookId != bookId) return@Column
                    val controller = current.rendition.controller
                    LaunchedEffect(controller, options, dark) { model.applyOptions(current, options, dark) }
                    SaveReadingPosition(bookId, current, model, progress)
                    val order = current.publication.readingOrder
                    val index = order.indexOfFirst { it.url() == controller?.location?.href }.coerceAtLeast(0)
                    ReflowableWebRendition(current.rendition, modifier = Modifier.weight(1f))
                    if (saveFailed) Text(stringResource(R.string.progress_save_error), color = MaterialTheme.colorScheme.error)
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

@OptIn(FlowPreview::class)
@Composable
private fun SaveReadingPosition(
    bookId: String,
    state: ReaderState.Ready,
    model: ReadiumSession,
    progress: ReadingProgressStore,
) {
    val controller = state.rendition.controller ?: return
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    fun currentLocation() =
        controller.location
            .toLocator()
            .toJSON()
            .toString()
    LaunchedEffect(controller, bookId) {
        snapshotFlow { currentLocation() }.filterNotNull().distinctUntilChanged().sample(1000).collect { locator ->
            model.savePosition(bookId, locator, progress)
        }
    }
    DisposableEffect(controller, bookId, lifecycle) {
        val observer =
            LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP) model.savePosition(bookId, currentLocation(), progress)
            }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            model.savePosition(bookId, currentLocation(), progress)
        }
    }
}
