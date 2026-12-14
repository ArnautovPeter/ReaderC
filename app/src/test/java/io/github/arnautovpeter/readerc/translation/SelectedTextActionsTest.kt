package io.github.arnautovpeter.readerc.translation

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class SelectedTextActionsTest {
    @Test
    fun translationHandsOffExactOriginalTextAsReadOnly() {
        val text = "他说：“𠮷，你好！”"
        val intent = translationIntent(text)
        assertEquals(Intent.ACTION_PROCESS_TEXT, intent.action)
        assertEquals("text/plain", intent.type)
        assertEquals(text, intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT).toString())
        assertTrue(intent.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false))
    }

    @Test
    fun noInstalledTextHandlerReturnsAnUnavailableResult() {
        val application = RuntimeEnvironment.getApplication()
        assertFalse(SelectedTextActions(application).translate("你好", "Translate"))
    }
}
