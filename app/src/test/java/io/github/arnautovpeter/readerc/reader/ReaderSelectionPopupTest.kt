package io.github.arnautovpeter.readerc.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class ReaderSelectionPopupTest {
    @Test
    fun acceptsOriginalTextAndViewportRelativeAnchor() {
        assertEquals(ReaderSelection("𠮷，你好！", 0.5f, 0.25f), decodeReaderSelection("""{"text":"𠮷，你好！","x":0.5,"y":0.25}"""))
    }

    @Test
    fun rejectsMalformedOversizedAndOffViewportMessages() {
        for (payload in listOf(
            "not json",
            "{}",
            """{"text":" ","x":0.5,"y":0.5}""",
            """{"text":"好","x":2,"y":0}""",
            """{"text":"好","x":0,"y":-1}""",
            "x".repeat(32769),
        )) {
            assertNull(decodeReaderSelection(payload))
        }
    }
}
