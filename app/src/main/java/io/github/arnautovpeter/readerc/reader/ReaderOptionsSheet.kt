package io.github.arnautovpeter.readerc.reader

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.arnautovpeter.readerc.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReaderOptionsSheet(
    options: ReaderOptions,
    onChange: ((ReaderOptions) -> ReaderOptions) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = readerPageColor(options, isSystemInDarkTheme()),
        contentColor = readerTextColor(options, isSystemInDarkTheme()),
        scrimColor = Color.Transparent,
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(R.string.reader_settings))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.reader_pinyin))
                Switch(options.pinyin, { value -> onChange { it.copy(pinyin = value) } })
            }
            Text(stringResource(R.string.reader_pinyin_note), style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.reader_theme))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReaderTheme.entries.forEach { theme ->
                    FilterChip(options.theme == theme, { onChange { it.copy(theme = theme) } }, { Text(themeLabel(theme)) })
                }
            }
            Text(stringResource(R.string.reader_font))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReaderFont.entries.forEach { font ->
                    FilterChip(options.font == font, { onChange { it.copy(font = font) } }, { Text(fontLabel(font)) })
                }
            }
            OptionSlider(
                stringResource(R.string.reader_font_size),
                options.fontSize,
                0.7f..2.5f,
            ) { value -> onChange { it.copy(fontSize = value) } }
            OptionSlider(stringResource(R.string.reader_line_height), options.lineHeight, 1f..2.5f) { value ->
                onChange {
                    it.copy(lineHeight = value)
                }
            }
            OptionSlider(stringResource(R.string.reader_paragraph_spacing), options.paragraphSpacing, 0f..2f) { value ->
                onChange {
                    it.copy(paragraphSpacing = value)
                }
            }
            OptionSlider(
                stringResource(R.string.reader_margins),
                options.margins,
                0f..3f,
            ) { value -> onChange { it.copy(margins = value) } }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(!options.scroll, { onChange { it.copy(scroll = false) } }, { Text(stringResource(R.string.reader_pages)) })
                FilterChip(options.scroll, { onChange { it.copy(scroll = true) } }, { Text(stringResource(R.string.reader_scroll)) })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.reader_show_page_counter))
                Switch(options.showPageCounter, { value -> onChange { it.copy(showPageCounter = value) } })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.reader_edge_taps))
                Switch(options.edgeTaps, { value -> onChange { it.copy(edgeTaps = value) } })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.reader_keep_awake))
                Switch(options.keepScreenOn, { value -> onChange { it.copy(keepScreenOn = value) } })
            }
        }
    }
}

@Composable
private fun OptionSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onCommit: (Float) -> Unit,
) {
    var draft by remember(value) { mutableFloatStateOf(value) }
    Text("$label: ${"%.1f".format(draft)}")
    Slider(value = draft, onValueChange = { draft = it }, valueRange = range, onValueChangeFinished = { onCommit(draft) })
}

@Composable
private fun themeLabel(theme: ReaderTheme) =
    stringResource(
        when (theme) {
            ReaderTheme.System -> R.string.reader_system
            ReaderTheme.Paper -> R.string.reader_paper
            ReaderTheme.Sepia -> R.string.reader_sepia
            ReaderTheme.Dark -> R.string.reader_dark
        },
    )

@Composable
private fun fontLabel(font: ReaderFont) =
    stringResource(
        when (font) {
            ReaderFont.Publisher -> R.string.reader_publisher
            ReaderFont.Serif -> R.string.reader_serif
            ReaderFont.Sans -> R.string.reader_sans
        },
    )

@Composable
internal fun KeepReaderAwake(enabled: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, enabled) {
        val previous = view.keepScreenOn
        view.keepScreenOn = enabled
        onDispose { view.keepScreenOn = previous }
    }
}
