package io.github.arnautovpeter.readerc.library

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert

@Entity(
    tableName = "reading_progress",
    foreignKeys = [
        ForeignKey(
            entity = Book::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
internal data class ReadingProgress(
    @PrimaryKey val bookId: String,
    val locator: String,
    val updatedAt: Long,
)

@Dao
internal interface ReadingProgressDao {
    @Query("SELECT * FROM reading_progress WHERE bookId = :bookId")
    suspend fun get(bookId: String): ReadingProgress?

    @Upsert
    suspend fun save(progress: ReadingProgress)
}

/** Storage treats locations as opaque data; only the reader interprets them. */
internal class ReadingProgressStore(
    private val dao: ReadingProgressDao,
) {
    suspend fun load(bookId: String): String? = dao.get(bookId)?.locator

    suspend fun save(
        bookId: String,
        locator: String,
    ) {
        dao.save(ReadingProgress(bookId, locator, System.currentTimeMillis()))
    }
}
