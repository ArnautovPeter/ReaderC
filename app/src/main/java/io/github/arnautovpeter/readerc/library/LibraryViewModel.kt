package io.github.arnautovpeter.readerc.library

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.IOException

internal class LibraryViewModel(
    private val repository: BookRepository,
    private val readingFraction: suspend (String) -> Float?,
) : ViewModel() {
    val books = repository.books.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    private val mutableBusy = MutableStateFlow(false)
    val busy = mutableBusy.asStateFlow()
    private val mutableError = MutableStateFlow<String?>(null)
    val error = mutableError.asStateFlow()

    suspend fun details(book: Book): BookCardDetails =
        try {
            val preview = repository.preview(book)
            BookCardDetails(preview.cover, preview.size, readingFraction(book.id), false)
        } catch (_: IOException) {
            BookCardDetails(null, "", null, true)
        }

    fun import(uri: Uri) = perform { repository.importUri(uri) }

    fun sample() = perform { repository.importSample() }

    fun remove(book: Book) = perform { repository.remove(book) }

    fun clearError() {
        mutableError.value = null
    }

    private fun perform(action: suspend () -> Unit) {
        if (mutableBusy.value) return
        mutableBusy.value = true
        mutableError.value = null
        viewModelScope.launch {
            try {
                action()
            } catch (error: IOException) {
                mutableError.value = error.message ?: "Could not complete the operation"
            } catch (_: SecurityException) {
                mutableError.value = "Access to the selected file was denied. Select it again."
            } finally {
                mutableBusy.value = false
            }
        }
    }
}

internal data class BookCardDetails(
    val cover: Bitmap?,
    val size: String,
    val progress: Float?,
    val unavailable: Boolean,
)
