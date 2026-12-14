package io.github.arnautovpeter.readerc.library

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [Book::class], version = 1, exportSchema = true)
internal abstract class LibraryDatabase : RoomDatabase() {
    abstract fun books(): BookDao

    companion object {
        @Volatile private var instance: LibraryDatabase? = null

        fun get(context: Context): LibraryDatabase =
            instance ?: synchronized(this) {
                instance ?: Room
                    .databaseBuilder(context.applicationContext, LibraryDatabase::class.java, "library.db")
                    .build()
                    .also { instance = it }
            }
    }
}
