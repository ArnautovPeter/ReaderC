@file:OptIn(org.readium.r2.shared.ExperimentalReadiumApi::class)

package io.github.arnautovpeter.readerc.reader

import android.app.Application
import android.database.sqlite.SQLiteException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.arnautovpeter.readerc.library.BookRepository
import io.github.arnautovpeter.readerc.library.ReadingProgressStore
import kotlinx.collections.immutable.persistentListOf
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
import org.readium.navigator.web.reflowable.ReflowableWebConfiguration
import org.readium.navigator.web.reflowable.ReflowableWebGoLocation
import org.readium.navigator.web.reflowable.ReflowableWebRenditionFactory
import org.readium.navigator.web.reflowable.ReflowableWebRenditionState
import org.readium.navigator.web.reflowable.preferences.ReflowableWebPreferences
import org.readium.r2.navigator.preferences.FontFamily
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.util.getOrElse
import java.io.IOException

internal sealed interface ReaderState {
    data object Loading : ReaderState

    data object Failed : ReaderState

    data class Ready(
        val bookId: String,
        val publication: Publication,
        val rendition: ReflowableWebRenditionState,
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
    private var factory: ReflowableWebRenditionFactory? = null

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

    suspend fun applyOptions(
        ready: ReaderState.Ready,
        options: ReaderOptions,
        dark: Boolean,
    ) {
        val controller = ready.rendition.controller ?: return
        val factory = factory ?: return
        val settings = factory.createPreferencesEditor(options.preferences(dark)).settings
        if (settings == controller.settings) return
        // Readium 3.2 does not reliably restore position after live CSS reflow.
        // Recreate only the rendition, anchored to the original publication location.
        val location = ReflowableWebGoLocation(controller.location.toLocator())
        val rendition =
            factory.createRenditionState(settings, initialLocation = location).getOrElse {
                mutableOptionsFailed.value = true
                return
            }
        if (mutableState.value == ready) mutableState.value = ready.copy(rendition = rendition)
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
                    val factory =
                        ReflowableWebRenditionFactory(
                            application,
                            publication,
                            ReflowableWebConfiguration(servedAssets = persistentListOf("reader/selection.js")),
                        )
                            ?: throw IOException("Unsupported publication layout")
                    this@ReadiumSession.factory = factory
                    val options = optionsStore.options.first()
                    mutableOptions.value = options
                    val dark =
                        application.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK ==
                            android.content.res.Configuration.UI_MODE_NIGHT_YES
                    val settings = factory.createPreferencesEditor(options.preferences(dark)).settings
                    val saved = progressWrites.withLock { progress.load(id) }
                    val location = decodeReadingLocation(saved, publication.readingOrder.map { it.url() }.toSet())
                    val rendition =
                        factory.createRenditionState(settings, initialLocation = location).getOrElse {
                            throw IOException("Cannot initialize reader")
                        }
                    ownedPublication?.close()
                    ownedPublication = publication
                    candidate = null
                    repository.markOpened(id)
                    mutableState.value = ReaderState.Ready(id, publication, rendition)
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

private fun ReaderOptions.preferences(systemDark: Boolean): ReflowableWebPreferences {
    val colors =
        when (theme) {
            ReaderTheme.System -> if (systemDark) ReflowableWebPreferences.DarkTheme else ReflowableWebPreferences.LightTheme
            ReaderTheme.Dark -> ReflowableWebPreferences.DarkTheme
            ReaderTheme.Paper -> ReflowableWebPreferences.LightTheme
            ReaderTheme.Sepia -> ReflowableWebPreferences.SepiaTheme
        }
    return colors.copy(
        overridePublisherColors = true,
        fontSize = fontSize.toDouble(),
        fontFamily =
            when (font) {
                ReaderFont.Publisher -> null
                ReaderFont.Serif -> FontFamily("serif")
                ReaderFont.Sans -> FontFamily("sans-serif")
            },
        lineHeight = lineHeight.toDouble(),
        paragraphSpacing = paragraphSpacing.toDouble(),
        minMargins = margins.toDouble(),
        scroll = scroll,
        verticalText = false,
        columnCount = 1,
    )
}
