package io.github.arnautovpeter.readerc.reader

import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.util.Url

internal data class ContentsEntry(
    val title: String,
    val url: Url,
    val depth: Int,
)

internal fun readerContents(
    contents: List<Link>,
    readingOrder: List<Link>,
): List<ContentsEntry> {
    val resources = readingOrder.map { it.url().removeFragment() }.toSet()
    val entries = mutableListOf<ContentsEntry>()

    fun append(
        links: List<Link>,
        depth: Int,
    ) {
        if (depth > 32) return
        for (link in links) {
            if (entries.size >= 10000) return
            if (link.url().removeFragment() in resources) {
                entries += ContentsEntry(link.title ?: link.href.toString(), link.url(), depth)
            }
            append(link.children, depth + 1)
        }
    }
    append(contents, 0)
    val listed = entries.map { it.url.removeFragment() }.toSet()
    append(readingOrder.filter { it.url().removeFragment() !in listed }, 0)
    return entries
}

internal enum class ReaderTap { Left, Right, Controls }

internal fun readerTap(
    x: Float,
    width: Float,
    edgeTaps: Boolean,
    scroll: Boolean,
): ReaderTap =
    when {
        !edgeTaps || scroll || !x.isFinite() || !width.isFinite() || width <= 0f -> ReaderTap.Controls
        x < width * 0.25f -> ReaderTap.Left
        x > width * 0.75f -> ReaderTap.Right
        else -> ReaderTap.Controls
    }
