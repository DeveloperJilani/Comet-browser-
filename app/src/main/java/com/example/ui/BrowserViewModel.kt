package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.random.Random

data class TabState(
    val id: Long,
    val url: String = "orbit://home",
    val title: String = "New Tab",
    val isIncognito: Boolean = false,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val adsBlockedInTab: Int = 0,
    val isDesktopMode: Boolean = false
)

enum class SearchEngine(val label: String, val baseUrl: String, val iconDomain: String) {
    GOOGLE("Google", "https://www.google.com/search?q=", "google.com"),
    BING("Bing", "https://www.bing.com/search?q=", "bing.com"),
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q=", "duckduckgo.com"),
    YAHOO("Yahoo", "https://search.yahoo.com/search?p=", "yahoo.com"),
    ECOSIA("Ecosia", "https://www.ecosia.org/search?q=", "ecosia.org"),
    BAIDU("Baidu", "https://www.baidu.com/s?wd=", "baidu.com")
}

class BrowserViewModel(application: Application) : AndroidViewModel(application) {

    private val db = BrowserDatabase.getDatabase(application)
    private val repository = BrowserRepository(db.browserDao())
    private val prefs = application.getSharedPreferences("comet_browser_prefs", Context.MODE_PRIVATE)

    // --- State Variables ---
    private val _tabs = MutableStateFlow<List<TabState>>(emptyList())
    val tabs: StateFlow<List<TabState>> = _tabs.asStateFlow()

    private val _activeTabId = MutableStateFlow<Long?>(null)
    val activeTabId: StateFlow<Long?> = _activeTabId.asStateFlow()

    private val _searchEngine = MutableStateFlow(SearchEngine.GOOGLE)
    val searchEngine: StateFlow<SearchEngine> = _searchEngine.asStateFlow()

    private val _isAdBlockerEnabled = MutableStateFlow(true)
    val isAdBlockerEnabled: StateFlow<Boolean> = _isAdBlockerEnabled.asStateFlow()

    private val _totalAdsBlocked = MutableStateFlow(0)
    val totalAdsBlocked: StateFlow<Int> = _totalAdsBlocked.asStateFlow()

    // --- Database Flows ---
    val bookmarks: StateFlow<List<BookmarkEntity>> = repository.allBookmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history: StateFlow<List<HistoryEntity>> = repository.allHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val downloads: StateFlow<List<DownloadEntity>> = repository.allDownloads
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val passwords: StateFlow<List<PasswordEntity>> = repository.allPasswords
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- UI State & Sheet Visibility Flags ---
    var showTabsManager = MutableStateFlow(false)
    var showBookmarksHistory = MutableStateFlow(false)
    var showSettings = MutableStateFlow(false)
    val showAiCopilot = MutableStateFlow(false)

    // --- Onboarding & Customizations ---
    val isOnboardingCompleted = MutableStateFlow(prefs.getBoolean("onboarding_completed", false))
    val selectedTheme = MutableStateFlow(prefs.getString("selected_theme", "Space Midnight") ?: "Space Midnight")
    val activeProfile = MutableStateFlow(prefs.getString("active_profile", "Personal") ?: "Personal")
    val secureDnsMode = MutableStateFlow(prefs.getString("secure_dns", "Standard") ?: "Standard")
    val isPrivateVaultLocked = MutableStateFlow(true)
    val vaultPin = MutableStateFlow(prefs.getString("vault_pin", "") ?: "")

    // --- AI Co-pilot State ---
    val aiSummary = MutableStateFlow<String?>(null)
    val aiLoading = MutableStateFlow(false)
    val aiError = MutableStateFlow<String?>(null)
    val aiQuestion = MutableStateFlow("")
    val aiQuestionResult = MutableStateFlow<String?>(null)
    val aiQuestionLoading = MutableStateFlow(false)
    val customApiKey = MutableStateFlow(prefs.getString("custom_api_key", "") ?: "")

    // --- Developer Tools State ---
    val devPageSource = MutableStateFlow<String?>(null)
    val devConsoleLogs = MutableStateFlow<List<String>>(emptyList())
    val devUserAgentMode = MutableStateFlow("Mobile") // "Mobile", "Desktop", "Tablet"
    val showDevTools = MutableStateFlow(false)
    val cookieViewerList = MutableStateFlow<Map<String, String>>(emptyMap())

    // --- Page Finding State ---
    val findInPageQuery = MutableStateFlow("")
    val findInPageActiveMatch = MutableStateFlow(0)
    val findInPageTotalMatches = MutableStateFlow(0)

    // --- Digital Wellbeing Dashboard State ---
    val websiteTimeLimits = MutableStateFlow<Map<String, Int>>(emptyMap()) // url to time limit in minutes
    val screenTimeLogs = MutableStateFlow<Map<String, Int>>(
        mapOf("google.com" to 12, "wikipedia.org" to 25, "youtube.com" to 40, "github.com" to 15)
    )

    // --- Active Simulated Downloads Map ---
    private val activeDownloadJobs = mutableMapOf<Long, Job>()

    init {
        // Retrieve initial settings
        val engineSaved = prefs.getString("default_engine", SearchEngine.GOOGLE.name) ?: SearchEngine.GOOGLE.name
        _searchEngine.value = SearchEngine.values().find { it.name == engineSaved } ?: SearchEngine.GOOGLE

        // Sync tabs from Room on startup
        viewModelScope.launch {
            repository.allTabs.first().let { dbTabs ->
                if (dbTabs.isNotEmpty()) {
                    val initialList = dbTabs.map { entity ->
                        TabState(
                            id = entity.id,
                            url = entity.url,
                            title = entity.title,
                            isIncognito = entity.isIncognito
                        )
                    }
                    _tabs.value = initialList
                    _activeTabId.value = initialList.first().id
                } else {
                    // Create default homepage tab
                    createNewTab(url = "orbit://home", isIncognito = false)
                }
            }
        }
    }

    // --- Settings Savers ---
    fun saveTheme(theme: String) {
        selectedTheme.value = theme
        prefs.edit().putString("selected_theme", theme).apply()
    }

    fun saveProfile(profile: String) {
        activeProfile.value = profile
        prefs.edit().putString("active_profile", profile).apply()
    }

    fun saveSecureDns(mode: String) {
        secureDnsMode.value = mode
        prefs.edit().putString("secure_dns", mode).apply()
    }

    fun setVaultPin(pin: String) {
        vaultPin.value = pin
        prefs.edit().putString("vault_pin", pin).apply()
        isPrivateVaultLocked.value = pin.isNotEmpty()
    }

    fun completeOnboarding() {
        isOnboardingCompleted.value = true
        prefs.edit().putBoolean("onboarding_completed", true).apply()
    }

    // --- Tab Actions ---
    fun createNewTab(url: String = "orbit://home", isIncognito: Boolean = false) {
        viewModelScope.launch {
            val tabId = System.currentTimeMillis()
            val newTab = TabState(id = tabId, url = url, isIncognito = isIncognito)
            
            _tabs.value = _tabs.value + newTab
            _activeTabId.value = tabId

            if (!isIncognito) {
                repository.insertTab(
                    TabEntity(id = tabId, url = url, title = "New Tab", isIncognito = false)
                )
            }
        }
    }

    fun closeTab(tabId: Long) {
        viewModelScope.launch {
            val currentList = _tabs.value
            val tabToClose = currentList.find { it.id == tabId } ?: return@launch
            val updatedList = currentList.filter { it.id != tabId }

            _tabs.value = updatedList

            if (_activeTabId.value == tabId) {
                _activeTabId.value = updatedList.lastOrNull()?.id
            }

            if (updatedList.isEmpty()) {
                createNewTab(url = "orbit://home", isIncognito = tabToClose.isIncognito)
            }

            repository.deleteTabById(tabId)
        }
    }

    fun selectTab(tabId: Long) {
        _activeTabId.value = tabId
        showTabsManager.value = false
    }

    fun toggleDesktopMode(tabId: Long) {
        updateTabState(tabId) { it.copy(isDesktopMode = !it.isDesktopMode) }
    }

    fun updateTabState(tabId: Long, block: (TabState) -> TabState) {
        _tabs.value = _tabs.value.map { tab ->
            if (tab.id == tabId) {
                val updated = block(tab)
                if (!updated.isIncognito && (updated.url != tab.url || updated.title != tab.title)) {
                    viewModelScope.launch {
                        repository.insertTab(
                            TabEntity(
                                id = updated.id,
                                url = updated.url,
                                title = updated.title,
                                isIncognito = false,
                                timestamp = System.currentTimeMillis()
                            )
                        )
                    }
                }
                updated
            } else {
                tab
            }
        }
    }

    fun updateTabProgress(tabId: Long, progress: Int, isLoading: Boolean) {
        updateTabState(tabId) { it.copy(progress = progress, isLoading = isLoading) }
    }

    fun updateNavigationState(tabId: Long, canGoBack: Boolean, canGoForward: Boolean) {
        updateTabState(tabId) { it.copy(canGoBack = canGoBack, canGoForward = canGoForward) }
    }

    fun handlePageStarted(tabId: Long, url: String) {
        updateTabState(tabId) { it.copy(url = url, isLoading = true, progress = 0) }
    }

    fun handlePageFinished(tabId: Long, url: String, title: String) {
        updateTabState(tabId) { 
            it.copy(
                url = url, 
                title = title.ifBlank { url }, 
                isLoading = false, 
                progress = 100
            ) 
        }

        val tab = _tabs.value.find { it.id == tabId }
        if (tab != null && !tab.isIncognito) {
            viewModelScope.launch {
                repository.insertHistory(
                    HistoryEntity(url = url, title = title.ifBlank { url })
                )
            }
        }
    }

    // --- Search & Load URL ---
    fun loadUrlInActiveTab(query: String) {
        val tabId = _activeTabId.value ?: return
        val tab = _tabs.value.find { it.id == tabId } ?: return

        val formattedUrl = formatQueryToUrl(query)
        updateTabState(tabId) { it.copy(url = formattedUrl) }
    }

    private fun formatQueryToUrl(query: String): String {
        val trimmed = query.trim()
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            return trimmed
        }
        if (trimmed.startsWith("orbit://home") || trimmed.startsWith("about:blank")) {
            return trimmed
        }
        val matchesWebPattern = trimmed.contains(".") && !trimmed.contains(" ")
        if (matchesWebPattern) {
            return "https://$trimmed"
        }
        return _searchEngine.value.baseUrl + trimmed
    }

    // --- Advanced Bookmarks with Folders & Tags ---
    fun toggleBookmark(url: String, title: String) {
        viewModelScope.launch {
            val isBookmarkedCurrently = repository.isBookmarked(url).first()
            if (isBookmarkedCurrently) {
                repository.deleteBookmarkByUrl(url)
            } else {
                repository.insertBookmark(
                    BookmarkEntity(url = url, title = title, folder = "Favorites", tags = "web")
                )
            }
        }
    }

    fun addBookmarkDetailed(url: String, title: String, folder: String, tags: String, notes: String) {
        viewModelScope.launch {
            repository.insertBookmark(
                BookmarkEntity(
                    url = url,
                    title = title,
                    folder = folder.ifBlank { "Favorites" },
                    tags = tags,
                    notes = notes
                )
            )
        }
    }

    fun isBookmarkedFlow(url: String): Flow<Boolean> = repository.isBookmarked(url)

    fun deleteBookmark(bookmark: BookmarkEntity) {
        viewModelScope.launch { repository.deleteBookmark(bookmark) }
    }

    // --- History Control ---
    fun deleteHistoryItem(item: HistoryEntity) {
        viewModelScope.launch { repository.deleteHistory(item) }
    }

    fun clearBrowserHistory() {
        viewModelScope.launch { repository.clearHistory() }
    }

    // --- Ad Blocker Stats ---
    fun incrementAdsBlocked(tabId: Long) {
        _totalAdsBlocked.value += 1
        updateTabState(tabId) { it.copy(adsBlockedInTab = it.adsBlockedInTab + 1) }
    }

    fun toggleAdBlocker() {
        _isAdBlockerEnabled.value = !_isAdBlockerEnabled.value
    }

    fun updateSearchEngine(engine: SearchEngine) {
        _searchEngine.value = engine
        prefs.edit().putString("default_engine", engine.name).apply()
    }

    // --- Advanced Password Manager Flow ---
    fun saveCredential(url: String, user: String, passHex: String, notes: String = "") {
        viewModelScope.launch {
            repository.insertPassword(
                PasswordEntity(url = url, username = user, passwordHex = passHex, notes = notes)
            )
        }
    }

    fun deleteCredential(password: PasswordEntity) {
        viewModelScope.launch {
            repository.deletePassword(password)
        }
    }

    // --- Advanced Downloads Manager Simulation Engine ---
    fun startSimulatedDownload(url: String, customFileName: String? = null) {
        val fileName = customFileName ?: extractFileNameFromUrl(url)
        val fileType = getFileTypeFromExtension(fileName)
        val downloadId = System.currentTimeMillis()
        val totalSize = Random.nextLong(2_000_000, 85_000_000) // 2MB to 85MB

        val initialDownload = DownloadEntity(
            id = downloadId,
            url = url,
            fileName = fileName,
            filePath = "/storage/emulated/0/Download/CometBrowser/$fileName",
            fileSize = totalSize,
            fileType = fileType,
            status = "DOWNLOADING",
            progress = 0,
            downloadSpeed = "0 KB/s"
        )

        viewModelScope.launch {
            repository.insertDownload(initialDownload)
            
            // Cancel any existing job for this ID
            activeDownloadJobs[downloadId]?.cancel()

            // Launch simulation coroutine job
            val job = launch(Dispatchers.Default) {
                var currentProgress = 0
                val speedCalculator = Random.nextDouble(1.5, 8.2) // MB/s
                
                while (currentProgress < 100) {
                    delay(800)
                    currentProgress += Random.nextInt(5, 15)
                    if (currentProgress > 100) currentProgress = 100

                    val speedStr = String.format("%.1f MB/s", speedCalculator + Random.nextDouble(-0.5, 0.5))
                    
                    val updated = initialDownload.copy(
                        progress = currentProgress,
                        status = if (currentProgress == 100) "COMPLETED" else "DOWNLOADING",
                        downloadSpeed = if (currentProgress == 100) "0 KB/s" else speedStr
                    )
                    
                    repository.insertDownload(updated)
                }
                activeDownloadJobs.remove(downloadId)
            }
            activeDownloadJobs[downloadId] = job
        }
    }

    fun pauseDownload(download: DownloadEntity) {
        activeDownloadJobs[download.id]?.cancel()
        activeDownloadJobs.remove(download.id)
        viewModelScope.launch {
            repository.insertDownload(download.copy(status = "PAUSED", downloadSpeed = "0 KB/s"))
        }
    }

    fun resumeDownload(download: DownloadEntity) {
        val downloadId = download.id
        val job = viewModelScope.launch(Dispatchers.Default) {
            var currentProgress = download.progress
            repository.insertDownload(download.copy(status = "DOWNLOADING"))

            while (currentProgress < 100) {
                delay(800)
                currentProgress += Random.nextInt(4, 12)
                if (currentProgress > 100) currentProgress = 100

                val speedStr = String.format("%.1f MB/s", Random.nextDouble(1.2, 5.5))
                repository.insertDownload(
                    download.copy(
                        progress = currentProgress,
                        status = if (currentProgress == 100) "COMPLETED" else "DOWNLOADING",
                        downloadSpeed = if (currentProgress == 100) "0 KB/s" else speedStr
                    )
                )
            }
            activeDownloadJobs.remove(downloadId)
        }
        activeDownloadJobs[downloadId] = job
    }

    fun deleteDownloadHistory(download: DownloadEntity) {
        activeDownloadJobs[download.id]?.cancel()
        activeDownloadJobs.remove(download.id)
        viewModelScope.launch {
            repository.deleteDownload(download)
        }
    }

    fun clearAllDownloads() {
        activeDownloadJobs.values.forEach { it.cancel() }
        activeDownloadJobs.clear()
        viewModelScope.launch {
            repository.clearDownloads()
        }
    }

    private fun extractFileNameFromUrl(url: String): String {
        return try {
            val lastSegment = url.substringAfterLast("/")
            val clean = lastSegment.substringBefore("?").substringBefore("#")
            if (clean.contains(".") && clean.length > 3) clean else "comet_download_${System.currentTimeMillis().toString().takeLast(5)}.bin"
        } catch (e: Exception) {
            "comet_download_${System.currentTimeMillis().toString().takeLast(5)}.bin"
        }
    }

    private fun getFileTypeFromExtension(fileName: String): String {
        val ext = fileName.substringAfterLast(".").lowercase()
        return when (ext) {
            "mp4", "mkv", "avi", "mov", "webm" -> "video"
            "mp3", "wav", "m4a", "flac", "ogg" -> "audio"
            "jpg", "jpeg", "png", "webp", "gif", "svg" -> "image"
            "pdf", "doc", "docx", "txt", "xls", "xlsx", "ppt", "epub" -> "document"
            "apk" -> "apk"
            else -> "other"
        }
    }

    // --- Developer Tools Controls ---
    fun addConsoleLog(tag: String, message: String) {
        val newLog = "[${tag.uppercase()}] $message"
        devConsoleLogs.value = (devConsoleLogs.value + newLog).takeLast(100)
    }

    fun clearConsoleLogs() {
        devConsoleLogs.value = emptyList()
    }

    fun setPageSource(source: String) {
        devPageSource.value = source
    }

    fun setCookies(cookiesMap: Map<String, String>) {
        cookieViewerList.value = cookiesMap
    }

    // --- Digital Wellbeing Website Limit Setting ---
    fun updateWebsiteLimit(domain: String, minutes: Int) {
        val current = websiteTimeLimits.value.toMutableMap()
        if (minutes <= 0) current.remove(domain) else current[domain] = minutes
        websiteTimeLimits.value = current
    }

    // --- Gemini AI Co-pilot & Assistants ---
    fun summarizeActivePage(title: String, extractedText: String) {
        if (extractedText.isBlank()) {
            aiError.value = "Webpage content is empty or could not be loaded."
            return
        }

        viewModelScope.launch {
            aiLoading.value = true
            aiError.value = null
            aiSummary.value = null
            aiQuestionResult.value = null
            aiQuestion.value = ""

            try {
                val cleanText = preProcessWebpageText(extractedText)
                val summary = withContext(Dispatchers.IO) {
                    GeminiClient.fetchSummary(customApiKey.value, title, cleanText)
                }
                aiSummary.value = summary
            } catch (e: Exception) {
                aiError.value = e.localizedMessage ?: "Failed to generate summary"
            } finally {
                aiLoading.value = false
            }
        }
    }

    fun askAiQuestion(title: String, extractedText: String, question: String) {
        if (question.isBlank() || extractedText.isBlank()) return

        viewModelScope.launch {
            aiQuestionLoading.value = true
            aiQuestionResult.value = null
            try {
                val cleanText = preProcessWebpageText(extractedText)
                val result = withContext(Dispatchers.IO) {
                    GeminiClient.askQuestion(customApiKey.value, title, cleanText, question)
                }
                aiQuestionResult.value = result
            } catch (e: Exception) {
                aiQuestionResult.value = "Error: ${e.localizedMessage ?: "Could not fetch answer."}"
            } finally {
                aiQuestionLoading.value = false
            }
        }
    }

    private fun preProcessWebpageText(text: String): String {
        val cleaned = text.replace(Regex("\\s+"), " ").trim()
        return if (cleaned.length > 35000) {
            cleaned.take(35000) + "... [truncated for brevity]"
        } else {
            cleaned
        }
    }
}

