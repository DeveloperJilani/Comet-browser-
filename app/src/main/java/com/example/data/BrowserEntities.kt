package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "browser_tabs")
data class TabEntity(
    @PrimaryKey val id: Long, // Unique ID, can use system timestamp or random long
    val url: String,
    val title: String,
    val isIncognito: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val title: String,
    val folder: String = "Favorites",
    val tags: String = "",
    val notes: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "history_items")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val title: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val fileName: String,
    val filePath: String,
    val fileSize: Long, // in bytes
    val fileType: String, // "video", "audio", "image", "document", "apk", "other"
    val status: String, // "COMPLETED", "PAUSED", "DOWNLOADING", "FAILED"
    val progress: Int, // 0 to 100
    val downloadSpeed: String = "0 KB/s",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "passwords")
data class PasswordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val username: String,
    val passwordHex: String, // stored password
    val notes: String = "",
    val timestamp: Long = System.currentTimeMillis()
)
