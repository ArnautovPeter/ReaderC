package io.github.arnautovpeter.readerc.library

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
internal interface BookDao {
    @Query("SELECT * FROM books ORDER BY openedAt DESC, importedAt DESC")
    fun observeBooks(): Flow<List<Book>>

    @Query("SELECT * FROM books WHERE id = :id")
    suspend fun get(id: String): Book?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(book: Book): Long

    @Query("UPDATE books SET openedAt = :time WHERE id = :id")
    suspend fun markOpened(
        id: String,
        time: Long,
    )

    @Query("DELETE FROM books WHERE id = :id")
    suspend fun delete(id: String)
}
