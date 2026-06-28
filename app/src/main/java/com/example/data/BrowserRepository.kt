package com.example.data

import kotlinx.coroutines.flow.Flow

class BrowserRepository(private val browserDao: BrowserDao) {

    // --- Tabs ---
    val allTabs: Flow<List<TabEntity>> = browserDao.getAllTabs()

    suspend fun insertTab(tab: TabEntity) {
        browserDao.insertTab(tab)
    }

    suspend fun deleteTab(tab: TabEntity) {
        browserDao.deleteTab(tab)
    }

    suspend fun deleteTabById(tabId: Long) {
        browserDao.deleteTabById(tabId)
    }

    suspend fun clearAllTabs() {
        browserDao.clearAllTabs()
    }

    // --- Bookmarks ---
    val allBookmarks: Flow<List<BookmarkEntity>> = browserDao.getAllBookmarks()

    suspend fun insertBookmark(bookmark: BookmarkEntity) {
        browserDao.insertBookmark(bookmark)
    }

    suspend fun deleteBookmark(bookmark: BookmarkEntity) {
        browserDao.deleteBookmark(bookmark)
    }

    suspend fun deleteBookmarkByUrl(url: String) {
        browserDao.deleteBookmarkByUrl(url)
    }

    fun isBookmarked(url: String): Flow<Boolean> {
        return browserDao.isBookmarked(url)
    }

    // --- History ---
    val allHistory: Flow<List<HistoryEntity>> = browserDao.getAllHistory()

    suspend fun insertHistory(history: HistoryEntity) {
        // Only insert if it is not the home page or empty URL
        if (history.url.isNotBlank() && !history.url.startsWith("about:") && !history.url.startsWith("chrome:")) {
            browserDao.insertHistory(history)
        }
    }

    suspend fun deleteHistory(history: HistoryEntity) {
        browserDao.deleteHistory(history)
    }

    suspend fun clearHistory() {
        browserDao.clearHistory()
    }

    // --- Downloads ---
    val allDownloads: Flow<List<DownloadEntity>> = browserDao.getAllDownloads()

    suspend fun insertDownload(download: DownloadEntity) {
        browserDao.insertDownload(download)
    }

    suspend fun deleteDownload(download: DownloadEntity) {
        browserDao.deleteDownload(download)
    }

    suspend fun clearDownloads() {
        browserDao.clearDownloads()
    }

    // --- Passwords ---
    val allPasswords: Flow<List<PasswordEntity>> = browserDao.getAllPasswords()

    suspend fun insertPassword(password: PasswordEntity) {
        browserDao.insertPassword(password)
    }

    suspend fun deletePassword(password: PasswordEntity) {
        browserDao.deletePassword(password)
    }
}
