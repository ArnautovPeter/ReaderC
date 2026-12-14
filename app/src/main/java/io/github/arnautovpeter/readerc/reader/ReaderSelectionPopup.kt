package io.github.arnautovpeter.readerc.reader

import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.webkit.JavascriptInterface
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.arnautovpeter.readerc.R
import io.github.arnautovpeter.readerc.translation.SelectedTextActions
import io.github.arnautovpeter.readerc.translation.TranslatorController
import io.github.arnautovpeter.readerc.translation.TranslatorPreferencesStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import kotlin.math.roundToInt

internal data class ReaderSelection(
    val text: String,
    val x: Float,
    val y: Float,
)

internal fun decodeReaderSelection(payload: String): ReaderSelection? {
    if (payload.length > 32768) return null
    return try {
        val json = JSONObject(payload)
        val text = json.getString("text")
        val x = json.getDouble("x")
        val y = json.getDouble("y")
        if (text.isBlank() || text.length > 8192 || !x.isFinite() || !y.isFinite() || x !in 0.0..1.0 || y !in 0.0..1.0) return null
        ReaderSelection(text, x.toFloat(), y.toFloat())
    } catch (_: JSONException) {
        null
    }
}

/** Only bounded selection text/coordinates cross the bridge. No file, network, or script-evaluation API. */
internal class ReaderSelectionBridge(
    private val scope: CoroutineScope,
    private val onSelection: (ReaderSelection?) -> Unit,
) {
    @Volatile var active = true

    @JavascriptInterface
    fun show(payload: String) {
        val selection = decodeReaderSelection(payload) ?: return
        scope.launch { if (active) onSelection(selection) }
    }

    @JavascriptInterface
    fun dismiss() {
        scope.launch { if (active) onSelection(null) }
    }
}

@Composable
internal fun ReaderSelectionPopup(
    selection: ReaderSelection,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val actions = remember(context) { SelectedTextActions(context) }
    val preferences = remember(context) { TranslatorPreferencesStore(context) }
    val scope = rememberCoroutineScope()
    val dismiss by rememberUpdatedState(onDismiss)
    val controller = remember(actions, preferences, selection.text) { TranslatorController(actions, preferences, scope) { dismiss() } }
    val translator by controller.state.collectAsStateWithLifecycle()
    if (translator.pickerOpen) {
        AlertDialog(
            onDismissRequest = controller::dismissPicker,
            title = { Text(stringResource(R.string.reader_choose_translator)) },
            text = {
                LazyColumn {
                    items(translator.targets, key = { it.component.flattenToString() }) { target ->
                        TextButton(onClick = { controller.choose(selection.text, target) }) { Text(target.label) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = controller::dismissPicker) { Text(stringResource(R.string.cancel)) } },
        )
    }
    val gap = with(LocalDensity.current) { 8.dp.roundToPx() }
    val position =
        remember(selection, gap) {
            object : PopupPositionProvider {
                override fun calculatePosition(
                    anchorBounds: IntRect,
                    windowSize: IntSize,
                    layoutDirection: LayoutDirection,
                    popupContentSize: IntSize,
                ): IntOffset {
                    val x = anchorBounds.left + (anchorBounds.width * selection.x).roundToInt() - popupContentSize.width / 2
                    val anchorY = anchorBounds.top + (anchorBounds.height * selection.y).roundToInt()
                    val above = anchorY - popupContentSize.height - gap
                    val y = if (above >= 0) above else anchorY + gap * 3
                    return IntOffset(
                        x.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0)),
                        y.coerceIn(
                            0,
                            (
                                windowSize.height -
                                    popupContentSize.height
                            ).coerceAtLeast(0),
                        ),
                    )
                }
            }
        }
    Popup(
        popupPositionProvider = position,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = false, dismissOnClickOutside = false),
    ) {
        Surface(tonalElevation = 8.dp, shadowElevation = 8.dp) {
            Column {
                FlowRow {
                    TextButton(onClick = {
                        actions.copy(selection.text)
                        onDismiss()
                    }) { Text(stringResource(R.string.reader_copy)) }
                    TextButton(onClick = {
                        controller.request(selection.text)
                    }) { Text(stringResource(R.string.reader_translate)) }
                    TextButton(
                        onClick = { controller.request(selection.text, changeApp = true) },
                    ) { Text(stringResource(R.string.reader_translator_app)) }
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.reader_dismiss_selection)) }
                }
                if (translator.unavailable) Text(stringResource(R.string.reader_no_translator))
                if (translator.preferenceFailed) Text(stringResource(R.string.reader_translator_save_error))
            }
        }
    }
}

/** Keep native selection handles, but replace the platform menu with our selection popup. */
internal class ReaderSelectionActionMode : ActionMode.Callback {
    override fun onCreateActionMode(
        mode: ActionMode,
        menu: Menu,
    ): Boolean {
        menu.clear()
        return true
    }

    override fun onPrepareActionMode(
        mode: ActionMode,
        menu: Menu,
    ): Boolean {
        menu.clear()
        return true
    }

    override fun onActionItemClicked(
        mode: ActionMode,
        item: MenuItem,
    ): Boolean = false

    override fun onDestroyActionMode(mode: ActionMode) = Unit
}
