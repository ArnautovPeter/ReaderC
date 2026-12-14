package io.github.arnautovpeter.readerc.reader

import android.webkit.JavascriptInterface
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.Url

/** Shares only an enable flag and completion signals with trusted publication documents. */
internal class ReaderPinyin(
    initialEnabled: Boolean,
    private val scope: CoroutineScope,
    private val onApplied: (Url) -> Unit,
    private val onFailed: () -> Unit,
) {
    @Volatile var enabled = initialEnabled

    @Volatile var active = true

    fun document(href: Url) = Document(href)

    inner class Document(
        private val href: Url,
    ) {
        @JavascriptInterface fun enabled(): Boolean = this@ReaderPinyin.enabled

        @JavascriptInterface
        fun ready(value: Boolean) {
            scope.launch { if (active && value == this@ReaderPinyin.enabled) onApplied(href) }
        }

        @JavascriptInterface
        fun failed() {
            scope.launch { if (active) onFailed() }
        }
    }
}

/** Keep source-relative progress as fallback and add the visible original-text quote for reflow. */
internal fun mergeReadingAnchor(
    base: Locator,
    visible: Locator?,
): Locator {
    val quote = visible?.text?.highlight
    if (visible == null || visible.href != base.href || quote.isNullOrBlank()) return base
    // Readium can return an entire paragraph. Do not persist an unbounded quote or force a long
    // paragraph back to its beginning; the publication-relative fallback remains meaningful.
    if (quote.length > 2048) return base
    return base.copy(
        locations =
            visible.locations.copy(
                progression = base.locations.progression,
                totalProgression = base.locations.totalProgression,
                position = base.locations.position,
            ),
        text = visible.text,
    )
}
