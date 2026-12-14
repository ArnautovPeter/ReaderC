package io.github.arnautovpeter.readerc.reader

import android.webkit.JavascriptInterface
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import io.github.arnautovpeter.readerc.R
import io.github.arnautovpeter.readerc.translation.SelectedTextActions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.json.JSONException
import org.json.JSONObject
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
    var unavailable by remember(selection) { mutableStateOf(false) }
    val chooserTitle = stringResource(R.string.reader_translate)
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
                Row {
                    TextButton(onClick = {
                        actions.copy(selection.text)
                        onDismiss()
                    }) { Text(stringResource(R.string.reader_copy)) }
                    TextButton(onClick = {
                        if (actions.translate(selection.text, chooserTitle)) onDismiss() else unavailable = true
                    }) { Text(stringResource(R.string.reader_translate)) }
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.reader_dismiss_selection)) }
                }
                if (unavailable) Text(stringResource(R.string.reader_no_translator))
            }
        }
    }
}
