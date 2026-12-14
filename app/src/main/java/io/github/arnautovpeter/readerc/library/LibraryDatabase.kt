package io.github.arnautovpeter.readerc.library

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [Book::class, ReadingProgress::class], version = 2, exportSchema = true)
internal abstract class LibraryDatabase : RoomDatabase() {
    abstract fun books(): BookDao

    abstract fun progress(): ReadingProgressDao

    companion object {
        val MIGRATIONS =
            arrayOf(
                object : Migration(1, 2) {
                    override fun migrate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `reading_progress` (" +
                                "`bookId` TEXT NOT NULL, `locator` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, " +
                                "PRIMARY KEY(`bookId`), FOREIGN KEY(`bookId`) REFERENCES `books`(`id`) " +
                                "ON UPDATE NO ACTION ON DELETE CASCADE)",
                        )
                    }
                },
            )

        @Volatile private var instance: LibraryDatabase? = null

        fun get(context: Context): LibraryDatabase =
            instance ?: synchronized(this) {
                instance ?: Room
                    .databaseBuilder(context.applicationContext, LibraryDatabase::class.java, "library.db")
                    .addMigrations(*MIGRATIONS)
                    .build()
                    .also { instance = it }
            }
    }
}
