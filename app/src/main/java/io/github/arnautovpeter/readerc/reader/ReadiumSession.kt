@file:OptIn(org.readium.r2.shared.ExperimentalReadiumApi::class)

package io.github.arnautovpeter.readerc.reader

import android.app.Application
import android.database.sqlite.SQLiteException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.arnautovpeter.readerc.library.BookRepository
import io.github.arnautovpeter.readerc.library.ReadingProgressStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.readium.r2.navigator.epub.EpubPreferences
import org.readium.r2.navigator.preferences.ColumnCount
import org.readium.r2.navigator.preferences.FontFamily
import org.readium.r2.navigator.preferences.Theme
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.services.positionsByReadingOrder
import org.readium.r2.shared.util.getOrElse
import java.io.IOException

internal sealed interface ReaderState {
    data object Loading : ReaderState

    data object Failed : ReaderState

    data class Ready(
        val bookId: String,
        val publication: Publication,
        val initialLocator: Locator?,
        val positions: List<List<Locator>>,
    ) : ReaderState
}

/** Owns the open publication for the activity lifetime, including configuration changes. */
internal class ReadiumSession(
    private val application: Application,
) : AndroidViewModel(application) {
    private val optionsStore = ReaderOptionsStore(application)
    private val mutableOptions = MutableStateFlow(ReaderOptions())
    val options = mutableOptions.asStateFlow()
    private val mutableOptionsFailed = MutableStateFlow(false)
    val optionsFailed = mutableOptionsFailed.asStateFlow()
    var latestLocation: Locator? = null
        private set

    fun rememberLocation(locator: Locator) {
        latestLocation = locator
    }

    init {
        viewModelScope.launch {
            optionsStore.options
                .catch { error ->
                    if (error is IOException) mutableOptionsFailed.value = true else throw error
                }.collect { mutableOptions.value = it }
        }
    }

    fun updateOptions(transform: (ReaderOptions) -> ReaderOptions) {
        viewModelScope.launch {
            try {
                optionsStore.update(transform)
                mutableOptionsFailed.value = false
            } catch (_: IOException) {
                mutableOptionsFailed.value = true
            }
        }
    }

    private val mutableState = MutableStateFlow<ReaderState>(ReaderState.Loading)
    val state = mutableState.asStateFlow()
    private var ownedPublication: Publication? = null
    private var currentId: String? = null
    private var opening: Job? = null
    private val progressWrites = Mutex()
    private val mutableSaveFailed = MutableStateFlow(false)
    val saveFailed = mutableSaveFailed.asStateFlow()

    fun openBook(
        id: String,
        repository: BookRepository,
        progress: ReadingProgressStore,
        force: Boolean = false,
    ) {
        if (!force && currentId == id && (opening?.isActive == true || ownedPublication != null)) return
        opening?.cancel()
        currentId = id
        mutableSaveFailed.value = false
        mutableState.value = ReaderState.Loading
        ownedPublication?.close()
        ownedPublication = null
        opening =
            viewModelScope.launch {
                var candidate: Publication? = null
                try {
                    withContext(Dispatchers.IO) {
                        candidate = openEpub(application, repository.file(repository.get(id)))
                    }
                    val publication = checkNotNull(candidate)
                    val options = optionsStore.options.first()
                    mutableOptions.value = options
                    val saved = progressWrites.withLock { progress.load(id) }
                    val location = decodeReadingLocation(saved, publication.readingOrder.map { it.url() }.toSet())
                    val positions = withContext(Dispatchers.IO) { publication.positionsByReadingOrder() }
                    latestLocation = location
                    ownedPublication?.close()
                    ownedPublication = publication
                    candidate = null
                    repository.markOpened(id)
                    mutableState.value = ReaderState.Ready(id, publication, location, positions)
                } catch (_: IOException) {
                    mutableState.value = ReaderState.Failed
                } catch (_: SQLiteException) {
                    mutableState.value = ReaderState.Failed
                } finally {
                    candidate?.close()
                }
            }
    }

    fun savePosition(
        bookId: String,
        locator: String,
        progress: ReadingProgressStore,
    ) {
        viewModelScope.launch {
            progressWrites.withLock {
                try {
                    progress.save(bookId, locator)
                    mutableSaveFailed.value = false
                } catch (_: SQLiteException) {
                    mutableSaveFailed.value = true
                }
            }
        }
    }

    override fun onCleared() {
        ownedPublication?.close()
    }
}

internal fun ReaderOptions.preferences(systemDark: Boolean): EpubPreferences =
    EpubPreferences(
        theme =
            when (theme) {
                ReaderTheme.System -> if (systemDark) Theme.DARK else Theme.LIGHT
                ReaderTheme.Dark -> Theme.DARK
                ReaderTheme.Paper -> Theme.LIGHT
                ReaderTheme.Sepia -> Theme.SEPIA
            },
        publisherStyles = false,
        fontSize = fontSize.toDouble(),
        fontFamily =
            when (font) {
                ReaderFont.Publisher -> null
                ReaderFont.Serif -> FontFamily("serif")
                ReaderFont.Sans -> FontFamily("sans-serif")
            },
        lineHeight = lineHeight.toDouble(),
        paragraphSpacing = paragraphSpacing.toDouble(),
        pageMargins = margins.toDouble(),
        scroll = scroll,
        verticalText = false,
        columnCount = ColumnCount.ONE,
    )
