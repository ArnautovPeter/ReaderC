package io.github.arnautovpeter.readerc.library

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class LibraryDatabaseTest {
    @Test
    fun migratesExistingCatalogAndPreservesIndependentPositionsAcrossReopen(): Unit =
        runBlocking {
            val context = RuntimeEnvironment.getApplication()
            val name = "migration-${System.nanoTime()}.db"
            val path = context.getDatabasePath(name)
            path.parentFile!!.mkdirs()
            val oldSchema =
                JSONObject(
                    File("schemas/io.github.arnautovpeter.readerc.library.LibraryDatabase/1.json").readText(),
                ).getJSONObject("database")
            SQLiteDatabase.openOrCreateDatabase(path, null).use { old ->
                val entities = oldSchema.getJSONArray("entities")
                for (index in 0 until entities.length()) {
                    val entity = entities.getJSONObject(index)
                    old.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", entity.getString("tableName")))
                }
                val setup = oldSchema.getJSONArray("setupQueries")
                for (index in 0 until setup.length()) old.execSQL(setup.getString(index))
                old.execSQL("INSERT INTO books VALUES ('first', 'Existing book', 'Author', 'first.epub', 1, 0)")
                old.version = 1
            }

            fun open() =
                Room
                    .databaseBuilder(context, LibraryDatabase::class.java, name)
                    .addMigrations(*LibraryDatabase.MIGRATIONS)
                    .build()
            val migrated = open()
            try {
                assertEquals("Existing book", migrated.books().get("first")!!.title)
                migrated.books().insert(Book("second", "Second book", "", "second.epub"))
                val store = ReadingProgressStore(migrated.progress())
                store.save("first", "first-location")
                store.save("second", "second-location")
                store.save("first", "first-location-updated")
            } finally {
                migrated.close()
            }
            val reopened = open()
            try {
                val store = ReadingProgressStore(reopened.progress())
                assertEquals("first-location-updated", store.load("first"))
                assertEquals("second-location", store.load("second"))
                reopened.books().delete("first")
                assertNull(store.load("first"))
                assertEquals("second-location", store.load("second"))
            } finally {
                reopened.close()
                context.deleteDatabase(name)
            }
        }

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
