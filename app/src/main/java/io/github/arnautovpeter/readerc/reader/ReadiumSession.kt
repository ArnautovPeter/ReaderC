@file:OptIn(org.readium.r2.shared.ExperimentalReadiumApi::class)

package io.github.arnautovpeter.readerc.reader

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.readium.navigator.web.reflowable.ReflowableWebRenditionFactory
import org.readium.navigator.web.reflowable.ReflowableWebRenditionState
import org.readium.navigator.web.reflowable.preferences.ReflowableWebPreferences
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.util.getOrElse
import java.io.File
import java.io.IOException

internal sealed interface ReaderState {
    data object Loading : ReaderState

    data object Failed : ReaderState

    data class Ready(
        val publication: Publication,
        val rendition: ReflowableWebRenditionState,
    ) : ReaderState
}

/** Owns the open publication for the activity lifetime, including configuration changes. */
internal class ReadiumSession(
    private val application: Application,
) : AndroidViewModel(application) {
    private val mutableState = MutableStateFlow<ReaderState>(ReaderState.Loading)
    val state = mutableState.asStateFlow()
    private var ownedPublication: Publication? = null

    init {
        openSample()
    }

    fun openSample() {
        mutableState.value = ReaderState.Loading
        viewModelScope.launch {
            var candidate: Publication? = null
            try {
                withContext(Dispatchers.IO) {
                    val file = File(application.cacheDir, "reading-sample.epub")
                    application.assets.open("books/reading-sample.epub").use { input ->
                        file.outputStream().use { input.copyTo(it) }
                    }
                    candidate = openEpub(application, file)
                }
                val publication = checkNotNull(candidate)
                val factory =
                    ReflowableWebRenditionFactory(application, publication)
                        ?: throw IOException("Unsupported publication layout")
                val settings = factory.createPreferencesEditor(ReflowableWebPreferences(scroll = true)).settings
                val rendition =
                    factory.createRenditionState(settings).getOrElse {
                        throw IOException("Cannot initialize reader")
                    }
                ownedPublication?.close()
                ownedPublication = publication
                candidate = null
                mutableState.value = ReaderState.Ready(publication, rendition)
            } catch (_: IOException) {
                mutableState.value = ReaderState.Failed
            } finally {
                candidate?.close()
            }
        }
    }

    override fun onCleared() {
        ownedPublication?.close()
    }
}
