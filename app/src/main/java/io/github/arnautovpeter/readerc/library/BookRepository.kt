package io.github.arnautovpeter.readerc.library

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.text.format.Formatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.security.DigestInputStream
import java.security.MessageDigest

internal class BookRepository(
    context: Context,
    private val dao: BookDao,
    private val inspect: suspend (File) -> BookDescription,
    private val loadCover: suspend (File) -> ByteArray? = { null },
) {
    private val context = context.applicationContext
    private val directory = File(context.filesDir, "books")
    private val imports = Mutex()
    val books = dao.observeBooks()
    private val covers = Mutex()
    private val coverDirectory = File(context.cacheDir, "book-covers")

    suspend fun preview(book: Book): BookFilePreview =
        withContext(Dispatchers.IO) {
            val source = file(book)
            val bytes =
                covers.withLock {
                    val cached = File(coverDirectory, "${book.id}.png")
                    if (cached.isFile && cached.length() <= 1024 * 1024) {
                        cached.readBytes()
                    } else {
                        val cover =
                            try {
                                loadCover(source)?.takeIf { it.size <= 1024 * 1024 }
                            } catch (_: IOException) {
                                null
                            }
                        // Optional cache failure must not make an imported book unreadable.
                        try {
                            coverDirectory.mkdirs()
                            val temporary = File.createTempFile("cover-", ".tmp", coverDirectory)
                            try {
                                temporary.writeBytes(cover ?: byteArrayOf())
                                temporary.renameTo(cached)
                            } finally {
                                temporary.delete()
                            }
                        } catch (_: IOException) {
                            // The next display can retry the cache.
                        }
                        cover
                    }
                }
            BookFilePreview(
                bytes
                    ?.takeIf {
                        it.isNotEmpty()
                    }?.let { BitmapFactory.decodeByteArray(it, 0, it.size) },
                Formatter.formatShortFileSize(context, source.length()),
            )
        }

    suspend fun get(id: String): Book = dao.get(id) ?: throw IOException("Book not found")

    fun file(book: Book): File {
        val result = File(directory, book.fileName)
        if (result.canonicalFile.parentFile != directory.canonicalFile || !result.isFile) {
            throw IOException("Book file is unavailable; import it again")
        }
        return result
    }

    suspend fun markOpened(id: String) = dao.markOpened(id, System.currentTimeMillis())

    suspend fun importUri(uri: Uri): Book =
        importBook {
            context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open selected file")
        }

    suspend fun importSample(): Book = importBook { context.assets.open("books/reading-sample.epub") }

    suspend fun importBook(source: () -> InputStream): Book =
        withContext(Dispatchers.IO) {
            imports.withLock {
                if (!directory.isDirectory && !directory.mkdirs()) throw IOException("Cannot create book storage")
                val temporary = File.createTempFile("import-", ".tmp", directory)
                var destination: File? = null
                var completed = false
                var hadEntry = false
                try {
                    val digest = MessageDigest.getInstance("SHA-256")
                    source().use { raw ->
                        DigestInputStream(raw, digest).use { input ->
                            temporary.outputStream().use { output ->
                                val buffer = ByteArray(64 * 1024)
                                var total = 0L
                                while (true) {
                                    val count = input.read(buffer)
                                    if (count < 0) break
                                    total += count
                                    if (total > MAX_BOOK_BYTES) throw IOException("Book exceeds the 200 MB import limit")
                                    output.write(buffer, 0, count)
                                }
                            }
                        }
                    }
                    val id = digest.digest().joinToString("") { "%02x".format(it) }
                    val existing = dao.get(id)
                    hadEntry = existing != null
                    destination = File(directory, "$id.epub")
                    if (existing != null && destination.isFile) {
                        completed = true
                        return@withLock existing
                    }
                    val description = inspect(temporary)
                    if (!temporary.renameTo(destination)) throw IOException("Cannot save imported book")
                    val book = existing ?: Book(id, description.title, description.author, destination.name)
                    dao.insert(book)
                    completed = true
                    book
                } finally {
                    temporary.delete()
                    if (!completed && !hadEntry) destination?.delete()
                }
            }
        }

    suspend fun remove(book: Book) =
        withContext(Dispatchers.IO) {
            imports.withLock {
                val target = File(directory, book.fileName)
                if (target.canonicalFile.parentFile != directory.canonicalFile) throw IOException("Invalid book path")
                if (target.exists() && !target.delete()) throw IOException("Cannot remove app copy")
                dao.delete(book.id)
            }
        }

    companion object {
        private const val MAX_BOOK_BYTES = 200L * 1024 * 1024
    }
}

internal data class BookFilePreview(
    val cover: Bitmap?,
    val size: String,
)
