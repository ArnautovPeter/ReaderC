@file:OptIn(org.readium.r2.shared.ExperimentalReadiumApi::class)

package io.github.arnautovpeter.readerc.reader

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
    var showNavigation by remember { mutableStateOf(false) }
    var controlsVisible by rememberSaveable(bookId) { mutableStateOf(false) }
    BackHandler(controlsVisible) { controlsVisible = false }
    // Keep the viewport and system-bar state fixed while opening reader controls.
    ReaderSystemBars(fullscreen = true)
    val dark = isSystemInDarkTheme()
    KeepReaderAwake(options.keepScreenOn)
    if (showOptions) ReaderOptionsSheet(options, model::updateOptions, onDismiss = { showOptions = false })
    val scope = rememberCoroutineScope()
    Surface(color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            when (val current = state) {
                ReaderState.Loading -> {
                    Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Text(stringResource(R.string.reader_loading))
                    }
                }

                ReaderState.Failed -> {
                    Column(Modifier.align(Alignment.Center).padding(24.dp)) {
                        Text(stringResource(R.string.reader_error))
                        Button(onClick = { model.openBook(bookId, repository, progress, force = true) }) {
                            Text(stringResource(R.string.reader_retry))
                        }
                    }
                }

                is ReaderState.Ready -> {
                    if (current.bookId != bookId) return@Box
                    val controller = current.rendition.controller
                    LaunchedEffect(controller, options, dark) { model.applyOptions(current, options, dark) }
                    SaveReadingPosition(bookId, current, model, progress)
                    if (showNavigation) {
                        ReaderNavigationSheet(
                            current,
                            onGoTo = { url ->
                                showNavigation = false
                                scope.launch { controller?.goTo(url) }
                            },
                            onProgress = { location ->
                                showNavigation = false
                                scope.launch { controller?.goTo(location) }
                            },
                            onDismiss = { showNavigation = false },
                        )
                    }
                    val inputListener = readerInputListener(controller, options.edgeTaps) { }
                    key(current.rendition) {
                        ReflowableWebRendition(current.rendition, modifier = Modifier.fillMaxSize(), inputListener = inputListener)
                    }
                }
            }
            if (controlsVisible) {
                Surface(Modifier.align(Alignment.TopCenter).fillMaxWidth(), tonalElevation = 6.dp, shadowElevation = 4.dp) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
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
                        FlowRow(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            TextButton(onClick = { showOptions = true }) { Text(stringResource(R.string.reader_settings)) }
                            TextButton(
                                enabled = state is ReaderState.Ready,
                                onClick = { showNavigation = true },
                            ) { Text(stringResource(R.string.reader_contents)) }
                            TextButton(onClick = { controlsVisible = false }) { Text(stringResource(R.string.reader_fullscreen)) }
                        }
                    }
                }
                val ready = state as? ReaderState.Ready
                val controller = ready?.rendition?.controller
                Surface(Modifier.align(Alignment.BottomCenter).fillMaxWidth(), tonalElevation = 6.dp) {
                    Column {
                        if (ready != null) {
                            val order = ready.publication.readingOrder
                            val index = order.indexOfFirst { it.url() == controller?.location?.href }.coerceAtLeast(0)
                            Text(
                                stringResource(R.string.reader_chapter, index + 1, order.size),
                                Modifier.align(Alignment.CenterHorizontally),
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(enabled = controller?.canMoveBackward == true, onClick = {
                                scope.launch { controller?.moveBackward() }
                            }) { Text(stringResource(R.string.reader_previous_page)) }
                            TextButton(enabled = controller?.canMoveForward == true, onClick = {
                                scope.launch { controller?.moveForward() }
                            }) { Text(stringResource(R.string.reader_next_page)) }
                        }
                    }
                }
            } else {
                TextButton(onClick = { controlsVisible = true }, modifier = Modifier.align(Alignment.BottomEnd)) {
                    Text(stringResource(R.string.reader_open_controls))
                }
            }
            if (optionsFailed || saveFailed) {
                Surface(Modifier.align(Alignment.Center), tonalElevation = 6.dp) {
                    Text(
                        stringResource(if (optionsFailed) R.string.reader_options_error else R.string.progress_save_error),
                        color = MaterialTheme.colorScheme.error,
                    )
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
