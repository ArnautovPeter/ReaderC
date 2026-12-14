package io.github.arnautovpeter.readerc.library

import androidx.room.Room
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class LibraryDatabaseTest {
    @Test
    fun catalogSurvivesReopenAndDuplicateImportPreservesExistingMetadata(): Unit =
        runBlocking {
            val context = RuntimeEnvironment.getApplication()
            val name = "catalog-${System.nanoTime()}.db"

            fun open() = Room.databaseBuilder(context, LibraryDatabase::class.java, name).build()
            val first = open()
            first.books().insert(Book("sha", "中文", "Author", "sha.epub"))
            first.books().markOpened("sha", 123)
            first.close()
            val second = open()
            try {
                assertEquals(-1L, second.books().insert(Book("sha", "Duplicate", "", "other.epub")))
                assertEquals("中文", second.books().get("sha")!!.title)
                assertEquals(123L, second.books().get("sha")!!.openedAt)
                assertEquals(
                    1,
                    second
                        .books()
                        .observeBooks()
                        .first()
                        .size,
                )
                second.books().delete("sha")
                assertNull(second.books().get("sha"))
            } finally {
                second.close()
                context.deleteDatabase(name)
            }
        }
}
