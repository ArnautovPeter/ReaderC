package io.github.arnautovpeter.readerc.reader

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

private val Context.readerOptions by preferencesDataStore(name = "reader_options")

internal enum class ReaderTheme { System, Paper, Sepia, Dark }

internal enum class ReaderFont { Publisher, Serif, Sans }

internal data class ReaderOptions(
    val fontSize: Float = 1.2f,
    val lineHeight: Float = 1.6f,
    val paragraphSpacing: Float = 0.5f,
    val margins: Float = 1f,
    val font: ReaderFont = ReaderFont.Publisher,
    val theme: ReaderTheme = ReaderTheme.System,
    val scroll: Boolean = false,
    val keepScreenOn: Boolean = false,
    val edgeTaps: Boolean = true,
    val showPageCounter: Boolean = false,
    val pinyin: Boolean = false,
) {
    fun normalized() =
        copy(
            fontSize = fontSize.bounded(0.7f, 2.5f, 1.2f),
            lineHeight = lineHeight.bounded(1f, 2.5f, 1.6f),
            paragraphSpacing = paragraphSpacing.bounded(0f, 2f, 0.5f),
            margins = margins.bounded(0f, 3f, 1f),
        )
}

private fun Float.bounded(
    min: Float,
    max: Float,
    fallback: Float,
) = if (isFinite()) coerceIn(min, max) else fallback

/** The one persisted source for reader preferences; edits transform the latest value atomically. */
internal class ReaderOptionsStore(
    private val store: DataStore<Preferences>,
) {
    constructor(context: Context) : this(context.applicationContext.readerOptions)

    val options = store.data.map(::decode)

    suspend fun update(transform: (ReaderOptions) -> ReaderOptions) {
        store.edit { values ->
            val next = transform(decode(values)).normalized()
            values[fontSize] = next.fontSize
            values[lineHeight] = next.lineHeight
            values[paragraphSpacing] = next.paragraphSpacing
            values[margins] = next.margins
            values[font] = next.font.name
            values[theme] = next.theme.name
            values[scroll] = next.scroll
            values[keepScreenOn] = next.keepScreenOn
            values[edgeTaps] = next.edgeTaps
            values[showPageCounter] = next.showPageCounter
            values[pinyin] = next.pinyin
        }
    }

    private fun decode(values: Preferences) =
        ReaderOptions(
            fontSize = values[fontSize] ?: 1.2f,
            lineHeight = values[lineHeight] ?: 1.6f,
            paragraphSpacing = values[paragraphSpacing] ?: 0.5f,
            margins = values[margins] ?: 1f,
            font = ReaderFont.entries.find { it.name == values[font] } ?: ReaderFont.Publisher,
            theme = ReaderTheme.entries.find { it.name == values[theme] } ?: ReaderTheme.System,
            scroll = values[scroll] ?: false,
            keepScreenOn = values[keepScreenOn] ?: false,
            edgeTaps = values[edgeTaps] ?: true,
            showPageCounter = values[showPageCounter] ?: false,
            pinyin = values[pinyin] ?: false,
        ).normalized()

    private companion object {
        val fontSize = floatPreferencesKey("font_size")
        val lineHeight = floatPreferencesKey("line_height")
        val paragraphSpacing = floatPreferencesKey("paragraph_spacing")
        val margins = floatPreferencesKey("margins")
        val font = stringPreferencesKey("font")
        val theme = stringPreferencesKey("theme")
        val scroll = booleanPreferencesKey("scroll")
        val pinyin = booleanPreferencesKey("pinyin")
        val showPageCounter = booleanPreferencesKey("show_page_counter")
        val edgeTaps = booleanPreferencesKey("edge_taps")
        val keepScreenOn = booleanPreferencesKey("keep_screen_on")
    }
}
