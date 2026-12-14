package io.github.arnautovpeter.readerc

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.fragment.app.FragmentActivity
import io.github.arnautovpeter.readerc.library.BookRepository
import io.github.arnautovpeter.readerc.library.LibraryDatabase
import io.github.arnautovpeter.readerc.library.LibraryScreen
import io.github.arnautovpeter.readerc.library.ReadingProgressStore
import io.github.arnautovpeter.readerc.reader.ReaderScreen
import io.github.arnautovpeter.readerc.reader.epubCover
import io.github.arnautovpeter.readerc.reader.inspectEpub
import io.github.arnautovpeter.readerc.reader.prepareReaderRestore
import io.github.arnautovpeter.readerc.reader.removeRestoredReader
import io.github.arnautovpeter.readerc.reader.storedReadingFraction

class MainActivity : FragmentActivity() {
    private val progress by lazy { ReadingProgressStore(LibraryDatabase.get(application).progress()) }
    private val repository by lazy {
        val app = application
        BookRepository(app, LibraryDatabase.get(app).books(), inspect = { file ->
            inspectEpub(app, file)
        }, loadCover = { file -> epubCover(app, file) })
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        prepareReaderRestore(this)
        super.onCreate(savedInstanceState)
        removeRestoredReader(this)
        enableEdgeToEdge()
        setContent {
            val colors =
                if (isSystemInDarkTheme()) {
                    darkColorScheme(background = Color(0xFF191C19), onBackground = Color(0xFFE4E9E1))
                } else {
                    lightColorScheme(background = Color(0xFFFAF8F1), onBackground = Color(0xFF252D27))
                }
            MaterialTheme(colorScheme = colors) {
                var selectedBook by rememberSaveable { mutableStateOf<String?>(null) }
                BackHandler(enabled = selectedBook != null) { selectedBook = null }
                val id = selectedBook
                if (id != null) {
                    ReaderScreen(id, repository, progress, onBack = { selectedBook = null })
                } else {
                    LibraryScreen(repository, readingFraction = { id -> storedReadingFraction(progress.load(id)) }, onRead = {
                        selectedBook =
                            it
                    })
                }
            }
        }
    }
}
