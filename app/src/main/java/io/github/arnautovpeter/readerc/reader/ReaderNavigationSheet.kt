@file:OptIn(org.readium.r2.shared.ExperimentalReadiumApi::class)

package io.github.arnautovpeter.readerc.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.arnautovpeter.readerc.R
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.Url

@Composable
internal fun ReaderNavigationSheet(
    state: ReaderState.Ready,
    location: Locator,
    onGoTo: (Url) -> Unit,
    onProgress: (Locator) -> Unit,
    onDismiss: () -> Unit,
) {
    val entries = remember(state.publication) { readerContents(state.publication.tableOfContents, state.publication.readingOrder) }
    var draft by remember(location.href, location.locations.progression) {
        mutableFloatStateOf((location.locations.progression ?: 0.0).toFloat())
    }
    val active =
        remember(
            entries,
            location.href,
        ) { entries.indexOfFirst { it.url.removeFragment() == location.href.removeFragment() }.coerceAtLeast(0) }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = active)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.88f), shape = MaterialTheme.shapes.large) {
            Column(Modifier.padding(16.dp)) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.reader_dismiss_selection)) }
                Text(stringResource(R.string.reader_chapter_position, (draft * 100).toInt()))
                Slider(value = draft, onValueChange = { draft = it }, onValueChangeFinished = {
                    onProgress(location.copy(locations = Locator.Locations(progression = draft.toDouble()), text = Locator.Text()))
                })
                Text(stringResource(R.string.reader_contents))
                LazyColumn(state = listState, modifier = Modifier.weight(1f)) {
                    itemsIndexed(entries) { index, entry ->
                        val indent = (entry.depth.coerceAtMost(6) * 12).dp
                        TextButton(
                            onClick = { onGoTo(entry.url) },
                            modifier = Modifier.fillMaxWidth().padding(start = indent),
                        ) {
                            Surface(
                                color =
                                    if (index ==
                                        active
                                    ) {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                            ) {
                                Text(
                                    stringResource(R.string.reader_contents_entry, index + 1, entry.title),
                                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
