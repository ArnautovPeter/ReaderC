package io.github.arnautovpeter.readerc.reader

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.RelativeUrl
import org.readium.r2.shared.util.mediatype.MediaType
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class ReaderPinyinTest {
    private val base =
        Locator(
            RelativeUrl("chapter.xhtml")!!,
            MediaType.XHTML,
            locations = Locator.Locations(progression = 0.42, totalProgression = 0.7, position = 25),
        )

    @Test
    fun originalTextQuoteSurvivesSerializationWithoutChangingBookProgress() {
        val visible = base.copy(locations = Locator.Locations(), text = Locator.Text(before = "他说：", highlight = "你好，𠮷！", after = "然后"))
        val merged = mergeReadingAnchor(base, visible)
        assertEquals(base.locations, merged.locations)
        assertEquals(visible.text, merged.text)
        assertEquals(merged, decodeReadingLocation(merged.toJSON().toString(), setOf(base.href)))
    }

    @Test
    fun staleOrUnavailableVisibleAnchorsKeepTheValidFallback() {
        assertEquals(base, mergeReadingAnchor(base, null))
        assertEquals(base, mergeReadingAnchor(base, base.copy(href = RelativeUrl("other.xhtml")!!, text = Locator.Text(highlight = "你好"))))
        assertEquals(base, mergeReadingAnchor(base, base))
        assertEquals(base, mergeReadingAnchor(base, base.copy(text = Locator.Text(highlight = "好".repeat(2049)))))
    }
}
