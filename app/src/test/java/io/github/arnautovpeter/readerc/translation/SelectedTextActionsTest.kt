package io.github.arnautovpeter.readerc.translation

import android.content.ComponentName
import android.content.Intent
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class SelectedTextActionsTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun translationHandsOffExactOriginalTextAsReadOnly() {
        val text = "他说：“𠮷，你好！”"
        val component = ComponentName("example.translator", "example.translator.Translate")
        val intent = translationIntent(text, component)
        assertEquals(component, intent.component)
        assertEquals(Intent.ACTION_PROCESS_TEXT, intent.action)
        assertEquals("text/plain", intent.type)
        assertEquals(text, intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT).toString())
        assertTrue(intent.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false))
    }

    @Test
    fun noInstalledTextHandlerReturnsAnUnavailableResult() =
        runBlocking {
            val application = RuntimeEnvironment.getApplication()
            val job = SupervisorJob()
            try {
                val preferences =
                    TranslatorPreferencesStore(
                        PreferenceDataStoreFactory.create(
                            scope = CoroutineScope(Dispatchers.IO + job),
                            produceFile = { folder.root.resolve("missing.preferences_pb") },
                        ),
                    )
                val controller =
                    TranslatorController(SelectedTextActions(application), preferences, this) { error("Must not launch without a handler") }
                controller.request("你好")
                val result = controller.state.first { !it.busy }
                assertTrue(result.unavailable)
                assertFalse(result.pickerOpen)
            } finally {
                job.cancelAndJoin()
            }
        }

    @Test
    fun remembersAndCanReplaceTheChosenTranslatorAcrossRestart() =
        runBlocking {
            val file = folder.root.resolve("translator.preferences_pb")
            val firstJob = SupervisorJob()
            val first =
                TranslatorPreferencesStore(
                    PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + firstJob), produceFile = { file }),
                )
            val target = ComponentName("example.first", "example.first.Translate")
            val replacement = ComponentName("example.second", "example.second.Translate")
            first.choose(target)
            firstJob.cancelAndJoin()
            val nextJob = SupervisorJob()
            try {
                val next =
                    TranslatorPreferencesStore(
                        PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + nextJob), produceFile = { file }),
                    )
                assertEquals(target, next.preferred.first())
                next.choose(replacement)
                assertEquals(replacement, next.preferred.first())
            } finally {
                nextJob.cancelAndJoin()
            }
        }
}
