@file:OptIn(org.readium.r2.shared.ExperimentalReadiumApi::class)

package io.github.arnautovpeter.readerc.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.readium.r2.shared.util.RelativeUrl
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class ReaderLocationTest {
    private val href = RelativeUrl("EPUB/chapter2.xhtml")!!

    @Test
    fun restoresPublicationRelativeProgressAndOriginalTextAnchors() {
        val saved = """{"href":"EPUB/chapter2.xhtml","type":"application/xhtml+xml",
            "locations":{"progression":0.42,"position":7},
            "text":{"highlight":"湖面很安静","before":"朋友说：","after":"。"}}"""
        val restored = checkNotNull(decodeReadingLocation(saved, setOf(href)))
        assertEquals(href, restored.href)
        assertEquals(0.42, restored.locations.progression!!, 0.00001)
        // Text anchors are passed to Readium rather than being reduced to screen offsets.
        org.junit.Assert.assertNotNull(restored.text.highlight)
    }

    @Test
    fun missingCorruptAndStaleLocationsFallBackToBookStart() {
        for (saved in listOf(null, "not-json", "{}", """{"href":"missing.xhtml","type":"application/xhtml+xml"}""")) {
            assertNull(decodeReadingLocation(saved, setOf(href)))
        }
        assertNull(
            decodeReadingLocation(
                """{"href":"EPUB/chapter2.xhtml","type":"application/xhtml+xml","locations":{"progression":1.5}}""",
                setOf(href),
            ),
        )
    }
}
