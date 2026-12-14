package io.github.arnautovpeter.readerc.library

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "books")
internal data class Book(
    @PrimaryKey val id: String,
    val title: String,
    val author: String,
    val fileName: String,
    val importedAt: Long = System.currentTimeMillis(),
    val openedAt: Long = 0,
)

/** Plain import metadata; no rendering-engine types cross this boundary. */
internal data class BookDescription(
    val title: String,
    val author: String,
)
