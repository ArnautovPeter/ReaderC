package io.github.arnautovpeter.readerc.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.RelativeUrl
import org.readium.r2.shared.util.mediatype.MediaType
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class ReaderProgressTest {
    private fun location(
        page: Int,
        fraction: Double,
    ) = Locator(
        RelativeUrl("chapter.xhtml")!!,
        MediaType.XHTML,
        locations = Locator.Locations(position = page, totalProgression = fraction),
    )

    @Test
    fun chapterMarksUseBookPositionsAndSkipEmptyResources() {
        val positions = listOf(listOf(location(1, 0.0), location(2, 0.25)), emptyList(), listOf(location(3, 0.5), location(4, 0.75)))
        assertEquals(BookProgress(3, 4, 0.5f, listOf(0f, 0.5f)), bookProgress(positions, location(3, 0.5)))
        assertEquals(4, bookProgress(positions, location(4, 1.0))!!.page)
    }

    @Test
    fun missingPositionsDoNotInventPageCounts() {
        assertNull(bookProgress(emptyList(), null))
        assertEquals(1, bookProgress(listOf(listOf(location(1, 0.0))), null)!!.page)
    }

    @Test
    fun catalogSummaryRejectsCorruptOrInvalidProgress() {
        assertEquals(0.42f, storedReadingFraction("""{"locations":{"totalProgression":0.42}}"""))
        for (value in listOf(null, "bad json", "{}", """{"locations":{"totalProgression":2}}""")) assertNull(storedReadingFraction(value))
    }
}
