package io.github.arnautovpeter.readerc.reader

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ReaderOptionsStoreTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun savesAcrossStoreRecreationAndRetainsOtherOptions() =
        runBlocking {
            val file = folder.root.resolve("reader.preferences_pb")
            val job = SupervisorJob()
            val first =
                ReaderOptionsStore(PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job), produceFile = { file }))
            assertFalse(first.options.first().scroll)
            assertFalse(first.options.first().showPageCounter)
            assertFalse(first.options.first().pinyin)
            first.update { it.copy(theme = ReaderTheme.Sepia, fontSize = 1.8f) }
            first.update { it.copy(scroll = true, keepScreenOn = true, showPageCounter = true, pinyin = true) }
            job.cancelAndJoin()
            val nextJob = SupervisorJob()
            try {
                val next =
                    ReaderOptionsStore(
                        PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + nextJob), produceFile = { file }),
                    )
                assertEquals(
                    ReaderOptions(
                        theme = ReaderTheme.Sepia,
                        fontSize = 1.8f,
                        scroll = true,
                        keepScreenOn = true,
                        showPageCounter = true,
                        pinyin = true,
                    ),
                    next.options.first(),
                )
            } finally {
                nextJob.cancelAndJoin()
            }
        }

    @Test
    fun invalidSavedValuesCannotReachTheRenderer() =
        runBlocking {
            val job = SupervisorJob()
            try {
                val store =
                    PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job), produceFile = {
                        folder.root.resolve("invalid.preferences_pb")
                    })
                store.edit {
                    it[floatPreferencesKey("font_size")] = Float.NaN
                    it[floatPreferencesKey("margins")] = -100f
                    it[stringPreferencesKey("theme")] = "unknown"
                }
                val options = ReaderOptionsStore(store).options.first()
                assertEquals(1.2f, options.fontSize)
                assertEquals(0f, options.margins)
                assertEquals(ReaderTheme.System, options.theme)
            } finally {
                job.cancelAndJoin()
            }
        }
}
