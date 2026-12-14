package io.github.arnautovpeter.readerc.library

import android.graphics.Bitmap
import androidx.room.Room
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class BookRepositoryTest {
    @Test
    fun importCopiesSourceDeduplicatesAndSurvivesRepositoryRecreation(): Unit =
        runBlocking {
            val context = RuntimeEnvironment.getApplication()
            val database = Room.inMemoryDatabaseBuilder(context, LibraryDatabase::class.java).build()
            val source = File(context.cacheDir, "source.epub").apply { writeText("original bytes") }
            val inspect: suspend (File) -> BookDescription = { BookDescription("测试", "作者") }
            try {
                val repository = BookRepository(context, database.books(), inspect)
                val first = repository.importBook { source.inputStream() }
                assertEquals(first.id, repository.importBook { source.inputStream() }.id)
                assertEquals(
                    1,
                    database
                        .books()
                        .observeBooks()
                        .first()
                        .size,
                )
                source.delete()
                val reopened = BookRepository(context, database.books(), inspect)
                assertEquals("original bytes", reopened.file(reopened.get(first.id)).readText())
                reopened.remove(first)
                assertFalse(File(context.filesDir, "books/${first.fileName}").exists())
            } finally {
                database.close()
            }
        }

    @Test
    fun invalidAndInterruptedImportsLeaveNeitherEntriesNorPartialFiles(): Unit =
        runBlocking {
            val context = RuntimeEnvironment.getApplication()
            File(context.filesDir, "books").deleteRecursively()
            val database = Room.inMemoryDatabaseBuilder(context, LibraryDatabase::class.java).build()
            val repository = BookRepository(context, database.books(), inspect = { throw IOException("Invalid EPUB") })
            try {
                for (source in listOf<() -> java.io.InputStream>(
                    { ByteArrayInputStream("invalid".toByteArray()) },
                    {
                        object : java.io.InputStream() {
                            override fun read(): Int = throw IOException("Interrupted")
                        }
                    },
                )) {
                    try {
                        repository.importBook(source)
                        fail("Expected import failure")
                    } catch (_: IOException) {
                    }
                }
                assertTrue(
                    database
                        .books()
                        .observeBooks()
                        .first()
                        .isEmpty(),
                )
                assertTrue(File(context.filesDir, "books").listFiles().orEmpty().isEmpty())
            } finally {
                database.close()
            }
        }

    @Test
    fun thumbnailCacheSurvivesRecreationAndMissingCoversUseAPlaceholder() =
        runBlocking {
            val context = RuntimeEnvironment.getApplication()
            File(context.cacheDir, "book-covers").deleteRecursively()
            val database = Room.inMemoryDatabaseBuilder(context, LibraryDatabase::class.java).build()
            val bytes =
                ByteArrayOutputStream().use { output ->
                    Bitmap.createBitmap(2, 3, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, output)
                    output.toByteArray()
                }
            var loads = 0
            val inspect: suspend (File) -> BookDescription = { BookDescription("封面测试", "作者") }
            try {
                val repository =
                    BookRepository(context, database.books(), inspect, loadCover = {
                        loads++
                        bytes
                    })
                val book = repository.importBook { "cover-test-book".byteInputStream() }
                assertNotNull(repository.preview(book).cover)
                val reopened =
                    BookRepository(context, database.books(), inspect, loadCover = {
                        loads++
                        null
                    })
                assertNotNull(reopened.preview(book).cover)
                assertEquals(1, loads)
                File(context.cacheDir, "book-covers/${book.id}.png").delete()
                assertNull(reopened.preview(book).cover)
                assertNull(reopened.preview(book).cover)
                assertEquals(2, loads)
            } finally {
                database.close()
            }
        }
}
