@file:OptIn(org.readium.r2.shared.ExperimentalReadiumApi::class)

package io.github.arnautovpeter.readerc.reader

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.input.pointer.pointerInput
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
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Locator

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
    var navigator by remember(bookId) { mutableStateOf<EpubNavigatorFragment?>(null) }
    val location = navigator?.currentLocator?.collectAsStateWithLifecycle()?.value
    val scope = rememberCoroutineScope()
    Surface(color = readerPageColor(options, dark)) {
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
                    val controller = navigator
                    controller?.let { SaveReadingPosition(bookId, it, model, progress, options.pinyin) }
                    if (showNavigation) {
                        ReaderNavigationSheet(
                            current,
                            location =
                                location
                                    ?: current.publication.locatorFromLink(current.publication.readingOrder.first())!!,
                            onGoTo = { url ->
                                showNavigation = false
                                scope.launch {
                                    controller?.go(
                                        Link(href = url),
                                        animated = true,
                                    )
                                }
                            },
                            onProgress = { location ->
                                showNavigation = false
                                scope.launch { controller?.go(location, animated = true) }
                            },
                            onDismiss = { showNavigation = false },
                        )
                    }
                    key(current.publication) {
                        ReaderNavigator(current, model, options, dark, Modifier.fillMaxSize().padding(bottom = 36.dp), onReady = {
                            navigator =
                                it
                        })
                    }
                }
            }
            val ready = state as? ReaderState.Ready
            val bookProgress = ready?.let { bookProgress(it.positions, location) }
            if (bookProgress != null && !controlsVisible) {
                Surface(Modifier.align(Alignment.BottomCenter).fillMaxWidth(), color = readerPageColor(options, dark)) {
                    ReaderProgressFooter(bookProgress, color = readerTextColor(options, dark), showCounter = options.showPageCounter)
                }
            }
            if (controlsVisible) {
                Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures(onTap = { controlsVisible = false }) })
                Surface(
                    Modifier.align(Alignment.TopCenter).fillMaxWidth(),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shadowElevation = 4.dp,
                ) {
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
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                        val author =
                            ready
                                ?.publication
                                ?.metadata
                                ?.authors
                                ?.mapNotNull { it.name }
                                ?.joinToString(", ")
                                .orEmpty()
                        if (author.isNotBlank()) {
                            Text(
                                author,
                                Modifier.padding(horizontal = 16.dp),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        ready?.let {
                            val chapter =
                                it.publication.readingOrder
                                    .indexOfFirst { link -> link.url() == location?.href }
                                    .coerceAtLeast(0) + 1
                            Text(
                                stringResource(R.string.reader_chapter, chapter, it.publication.readingOrder.size),
                                Modifier.padding(horizontal = 16.dp),
                                style = MaterialTheme.typography.labelSmall,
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
                if (bookProgress != null) {
                    Surface(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(top = 8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ) {
                        ReaderProgressFooter(
                            bookProgress,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            showCounter = true,
                            modifier = Modifier.padding(vertical = 12.dp),
                        )
                    }
                }
            } else {
                TextButton(onClick = { controlsVisible = true }, modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = 36.dp)) {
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
    navigator: EpubNavigatorFragment,
    model: ReadiumSession,
    progress: ReadingProgressStore,
    pinyin: Boolean,
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    var anchored by remember(navigator) { mutableStateOf<Locator?>(null) }

    fun currentLocation(): String {
        val current = navigator.currentLocator.value
        return (
            anchored?.takeIf {
                it.href == current.href && it.locations.progression == current.locations.progression
            } ?: current
        ).toJSON().toString()
    }
    LaunchedEffect(navigator, bookId, pinyin) {
        navigator.currentLocator.sample(1000).collect { location ->
            val saved = if (pinyin) mergeReadingAnchor(location, navigator.firstVisibleElementLocator()) else location
            anchored = saved
            model.rememberLocation(saved)
            model.savePosition(bookId, saved.toJSON().toString(), progress)
        }
    }
    DisposableEffect(navigator, bookId, lifecycle) {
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
