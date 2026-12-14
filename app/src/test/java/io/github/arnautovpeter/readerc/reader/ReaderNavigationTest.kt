package io.github.arnautovpeter.readerc.reader

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.util.RelativeUrl
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class ReaderNavigationTest {
    private fun link(
        href: String,
        title: String = href,
        children: List<Link> = emptyList(),
    ) = Link(href = RelativeUrl(href)!!, title = title, children = children)

    @Test
    fun contentsPreservesAnchorsAndHierarchyAndSkipsUnknownResources() {
        val order = listOf(link("chapter.xhtml"), link("last.xhtml"))
        val contents = listOf(link("chapter.xhtml", "Chapter", listOf(link("chapter.xhtml#section", "Section"))), link("missing.xhtml"))
        val entries = readerContents(contents, order)
        assertEquals(listOf("Chapter", "Section", "last.xhtml"), entries.map { it.title })
        assertEquals(listOf(0, 1, 0), entries.map { it.depth })
        assertEquals("chapter.xhtml#section", entries[1].url.toString())
        assertEquals(order.map { it.url() }, readerContents(listOf(link("missing.xhtml")), order).map { it.url })
    }

    @Test
    fun edgeTapsAreLimitedToPageModeAndRespectTheSwitch() {
        assertEquals(ReaderTap.Left, readerTap(20f, 400f, true, false))
        assertEquals(ReaderTap.Right, readerTap(380f, 400f, true, false))
        assertEquals(ReaderTap.Controls, readerTap(200f, 400f, true, false))
        assertEquals(ReaderTap.Controls, readerTap(20f, 400f, false, false))
        assertEquals(ReaderTap.Controls, readerTap(20f, 400f, true, true))
        assertEquals(ReaderTap.Controls, readerTap(20f, 0f, true, false))
    }
}
