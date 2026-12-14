@file:OptIn(org.readium.r2.shared.ExperimentalReadiumApi::class)

package io.github.arnautovpeter.readerc.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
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
import io.github.arnautovpeter.readerc.R
import org.readium.navigator.common.Progression
import org.readium.navigator.web.reflowable.ReflowableWebGoLocation
import org.readium.r2.shared.util.Url

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReaderNavigationSheet(
    state: ReaderState.Ready,
    onGoTo: (Url) -> Unit,
    onProgress: (ReflowableWebGoLocation) -> Unit,
    onDismiss: () -> Unit,
) {
    val controller = state.rendition.controller ?: return
    val entries = remember(state.publication) { readerContents(state.publication.tableOfContents, state.publication.readingOrder) }
    val location = controller.location
    var draft by remember(location.href, location.progression) { mutableFloatStateOf(location.progression.value.toFloat()) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 24.dp)) {
            Text(stringResource(R.string.reader_chapter_position, (draft * 100).toInt()))
            Slider(value = draft, onValueChange = { draft = it }, onValueChangeFinished = {
                onProgress(ReflowableWebGoLocation(location.href, progression = Progression(draft.toDouble())))
            })
            Text(stringResource(R.string.reader_contents))
            LazyColumn {
                itemsIndexed(entries) { index, entry ->
                    val indent = (entry.depth.coerceAtMost(6) * 12).dp
                    TextButton(
                        onClick = { onGoTo(entry.url) },
                        modifier = Modifier.fillMaxWidth().padding(start = indent),
                    ) {
                        Text(stringResource(R.string.reader_contents_entry, index + 1, entry.title), modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}
