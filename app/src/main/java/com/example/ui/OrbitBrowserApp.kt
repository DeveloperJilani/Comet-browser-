package com.example.ui

import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.SubcomposeAsyncImage
import com.example.data.BookmarkEntity
import com.example.data.DownloadEntity
import com.example.data.HistoryEntity
import com.example.data.PasswordEntity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.absoluteValue

// --- Dynamic Color Palettes for Comet Browser Themes ---
@Composable
fun getThemeColors(themeName: String): ThemeColors {
    return when (themeName) {
        "AMOLED Black" -> ThemeColors(
            background = Color(0xFF000000),
            surface = Color(0xFF121212),
            primary = Color(0xFFFFFFFF),
            accent = Color(0xFF94A3B8),
            onBackground = Color(0xFFFFFFFF),
            onSurface = Color(0xFFE2E8F0),
            gradient = Brush.verticalGradient(listOf(Color(0xFF000000), Color(0xFF0F172A)))
        )
        "Ocean Breeze" -> ThemeColors(
            background = Color(0xFF042F2E),
            surface = Color(0xFF0B1F21),
            primary = Color(0xFF2DD4BF),
            accent = Color(0xFF06B6D4),
            onBackground = Color(0xFFF0FDFA),
            onSurface = Color(0xFFCCFBF1),
            gradient = Brush.verticalGradient(listOf(Color(0xFF042F2E), Color(0xFF083344)))
        )
        "Dynamic Light" -> ThemeColors(
            background = Color(0xFFF8FAFC),
            surface = Color(0xFFFFFFFF),
            primary = Color(0xFF1E293B),
            accent = Color(0xFF3B82F6),
            onBackground = Color(0xFF0F172A),
            onSurface = Color(0xFF334155),
            gradient = Brush.verticalGradient(listOf(Color(0xFFF1F5F9), Color(0xFFE2E8F0)))
        )
        else -> ThemeColors( // "Space Midnight" - Default
            background = Color(0xFF030712),
            surface = Color(0xFF0F172A),
            primary = Color(0xFF00E5FF),
            accent = Color(0xFF818CF8),
            onBackground = Color(0xFFF9FAFB),
            onSurface = Color(0xFFF3F4F6),
            gradient = Brush.verticalGradient(listOf(Color(0xFF030712), Color(0xFF0B0F24), Color(0xFF1E1B4B)))
        )
    }
}

data class ThemeColors(
    val background: Color,
    val surface: Color,
    val primary: Color,
    val accent: Color,
    val onBackground: Color,
    val onSurface: Color,
    val gradient: Brush
)

@Composable
fun OrbitBrowserApp(viewModel: BrowserViewModel) {
    val tabs by viewModel.tabs.collectAsState()
    val activeTabId by viewModel.activeTabId.collectAsState()
    val currentTab = tabs.find { it.id == activeTabId } ?: tabs.firstOrNull()

    val showTabsManager by viewModel.showTabsManager.collectAsState()
    val showBookmarksHistory by viewModel.showBookmarksHistory.collectAsState()
    val showSettings by viewModel.showSettings.collectAsState()
    val showAiCopilot by viewModel.showAiCopilot.collectAsState()

    val selectedTheme by viewModel.selectedTheme.collectAsState()
    val themeColors = getThemeColors(selectedTheme)

    val isOnboardingCompleted by viewModel.isOnboardingCompleted.collectAsState()
    val webViews = remember { mutableMapOf<Long, WebView>() }
    val scope = rememberCoroutineScope()

    // Modals of advanced bar items
    var voiceSearchActive by remember { mutableStateOf(false) }
    var qrScannerActive by remember { mutableStateOf(false) }
    var qrGeneratorActive by remember { mutableStateOf(false) }
    var showDevToolsOverlay by remember { mutableStateOf(false) }

    // Edge-to-edge support backpress handling
    BackHandler(enabled = currentTab != null && currentTab.canGoBack) {
        currentTab?.let { tab ->
            webViews[tab.id]?.let { webView ->
                if (webView.canGoBack()) {
                    webView.goBack()
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(themeColors.gradient)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        if (!isOnboardingCompleted) {
            OnboardingFlow(
                viewModel = viewModel,
                themeColors = themeColors
            )
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                // 1. Navigation / Address Bar with QR & Voice controls
                if (currentTab != null) {
                    AddressAndControlsBar(
                        tab = currentTab,
                        viewModel = viewModel,
                        themeColors = themeColors,
                        onOpenSettings = { viewModel.showSettings.value = true },
                        onVoiceClick = { voiceSearchActive = true },
                        onQrScanClick = { qrScannerActive = true },
                        onQrGenClick = { qrGeneratorActive = true },
                        onOpenAiCopilot = {
                            viewModel.showAiCopilot.value = true
                            scope.launch {
                                val activeWebView = webViews[currentTab.id]
                                if (activeWebView != null) {
                                    activeWebView.evaluateJavascript("document.body.innerText") { rawText ->
                                        val cleanText = cleanJavascriptString(rawText)
                                        viewModel.summarizeActivePage(
                                            activeWebView.title ?: currentTab.title,
                                            cleanText
                                        )
                                    }
                                } else {
                                    viewModel.aiError.value = "Webpage content is unavailable."
                                }
                            }
                        }
                    )
                }

                // 2. Loading Linear Progress
                if (currentTab?.isLoading == true) {
                    LinearProgressIndicator(
                        progress = { currentTab.progress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                        color = themeColors.primary,
                        trackColor = Color.Transparent
                    )
                } else {
                    Spacer(modifier = Modifier.height(3.dp))
                }

                // 3. Main Frame (PWA Web Content vs Home Tab)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    tabs.forEach { tab ->
                        val isActive = tab.id == activeTabId
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (isActive) Modifier else Modifier
                                        .size(0.dp)
                                        .alpha(0f)
                                )
                        ) {
                            if (tab.url == "orbit://home") {
                                CometHomepage(
                                    tab = tab,
                                    viewModel = viewModel,
                                    themeColors = themeColors,
                                    onQrScan = { qrScannerActive = true },
                                    onVoice = { voiceSearchActive = true }
                                )
                            } else {
                                BrowserWebView(
                                    tab = tab,
                                    viewModel = viewModel,
                                    onWebViewCreated = { id, webView ->
                                        webViews[id] = webView
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }

                // 4. Compact Premium Bottom Nav Bar
                if (currentTab != null) {
                    BottomNavigationBar(
                        tab = currentTab,
                        viewModel = viewModel,
                        themeColors = themeColors,
                        tabsCount = tabs.size,
                        onGoBack = { webViews[currentTab.id]?.goBack() },
                        onGoForward = { webViews[currentTab.id]?.goForward() },
                        onReload = { webViews[currentTab.id]?.reload() },
                        onOpenTabs = { viewModel.showTabsManager.value = true },
                        onOpenBookmarks = { viewModel.showBookmarksHistory.value = true }
                    )
                }
            }

            // --- Advanced Overlay Modals & Dialogs ---

            // A. Tabs Manager
            if (showTabsManager) {
                TabsManagerOverlay(
                    viewModel = viewModel,
                    tabs = tabs,
                    activeTabId = activeTabId,
                    themeColors = themeColors,
                    onClose = { viewModel.showTabsManager.value = false }
                )
            }

            // B. Bookmarks, History & Download Manager Sheet
            if (showBookmarksHistory) {
                BookmarksHistorySheet(
                    viewModel = viewModel,
                    themeColors = themeColors,
                    onDismiss = { viewModel.showBookmarksHistory.value = false }
                )
            }

            // C. Settings Dialog
            if (showSettings) {
                SettingsDialog(
                    viewModel = viewModel,
                    themeColors = themeColors,
                    onOpenDevTools = {
                        showDevToolsOverlay = true
                        viewModel.showSettings.value = false
                    },
                    onDismiss = { viewModel.showSettings.value = false }
                )
            }

            // D. AI Assistant Companion panel
            if (showAiCopilot && currentTab != null) {
                val activeWebView = webViews[currentTab.id]
                AiCopilotSheet(
                    viewModel = viewModel,
                    themeColors = themeColors,
                    tabTitle = activeWebView?.title ?: currentTab.title,
                    onGetText = { callback ->
                        activeWebView?.evaluateJavascript("document.body.innerText") { rawText ->
                            callback(cleanJavascriptString(rawText))
                        }
                    },
                    onDismiss = { viewModel.showAiCopilot.value = false }
                )
            }

            // E. Voice Search pulsing simulation
            if (voiceSearchActive) {
                VoiceSearchModal(
                    themeColors = themeColors,
                    onResult = { query ->
                        viewModel.loadUrlInActiveTab(query)
                        voiceSearchActive = false
                    },
                    onDismiss = { voiceSearchActive = false }
                )
            }

            // F. QR Code Scanner Simulation
            if (qrScannerActive) {
                QrScannerModal(
                    themeColors = themeColors,
                    onScanResult = { url ->
                        viewModel.loadUrlInActiveTab(url)
                        qrScannerActive = false
                    },
                    onDismiss = { qrScannerActive = false }
                )
            }

            // G. QR Code Generator from current URL
            if (qrGeneratorActive && currentTab != null) {
                QrGeneratorModal(
                    url = currentTab.url,
                    themeColors = themeColors,
                    onDismiss = { qrGeneratorActive = false }
                )
            }

            // H. Developer Console & Source Code Viewer Overlay
            if (showDevToolsOverlay) {
                DevToolsModal(
                    viewModel = viewModel,
                    themeColors = themeColors,
                    onDismiss = { showDevToolsOverlay = false }
                )
            }
        }
    }
}

// --- ONBOARDING FLOW COMPONENT ---
@Composable
fun OnboardingFlow(
    viewModel: BrowserViewModel,
    themeColors: ThemeColors
) {
    var step by remember { mutableStateOf(1) }
    var tempEngine by remember { mutableStateOf(SearchEngine.GOOGLE) }
    var tempTheme by remember { mutableStateOf("Space Midnight") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // App Title Logo Animation
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 20.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .drawBehind {
                        drawCircle(color = themeColors.primary, radius = size.width / 2.5f)
                        drawOval(
                            color = Color.White,
                            topLeft = Offset(0f, size.height / 3.5f),
                            size = size.copy(height = size.height / 2.2f),
                            style = Stroke(width = 2.5.dp.toPx())
                        )
                    }
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "COMET",
                fontSize = 32.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 6.sp,
                color = themeColors.onBackground
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface.copy(alpha = 0.9f)),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, themeColors.primary.copy(alpha = 0.2f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when (step) {
                    1 -> {
                        Text(
                            text = "Welcome to Comet",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = themeColors.onBackground
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Experience a secure, blazing-fast web browser packed with client-side ad blocking, tab organization, downloading speed queues, and local AI summaries.",
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            color = themeColors.onSurface.copy(alpha = 0.7f),
                            lineHeight = 18.sp
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Shield On",
                            tint = themeColors.primary,
                            modifier = Modifier.size(52.dp)
                        )
                    }
                    2 -> {
                        Text(
                            text = "Choose Search Engine",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = themeColors.onBackground
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Pick your default search provider. You can switch engines instantly from the address bar anytime.",
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            color = themeColors.onSurface.copy(alpha = 0.7f)
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.height(140.dp)
                        ) {
                            items(SearchEngine.values()) { engine ->
                                val selected = engine == tempEngine
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) themeColors.primary else themeColors.background)
                                        .clickable { tempEngine = engine }
                                        .padding(10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = engine.label,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) Color.Black else themeColors.onBackground,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                    3 -> {
                        Text(
                            text = "Personalize Atmosphere",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = themeColors.onBackground
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Match Comet to your aesthetic. Turn on dynamic AMOLED black to conserve phone battery.",
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center,
                            color = themeColors.onSurface.copy(alpha = 0.7f)
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        val themes = listOf("Space Midnight", "AMOLED Black", "Ocean Breeze", "Dynamic Light")
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            themes.forEach { t ->
                                val active = t == tempTheme
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(if (active) themeColors.accent else themeColors.background)
                                        .clickable {
                                            tempTheme = t
                                            viewModel.saveTheme(t)
                                        }
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = t,
                                        fontWeight = FontWeight.Bold,
                                        color = if (active) Color.White else themeColors.onBackground,
                                        fontSize = 13.sp
                                    )
                                    if (active) {
                                        Icon(Icons.Default.Check, contentDescription = "Active", tint = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Stepper Buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (step > 1) {
                TextButton(onClick = { step-- }) {
                    Text("Back", color = themeColors.onBackground.copy(alpha = 0.6f))
                }
            } else {
                Spacer(modifier = Modifier.width(1.dp))
            }

            Button(
                onClick = {
                    if (step < 3) {
                        if (step == 2) {
                            viewModel.updateSearchEngine(tempEngine)
                        }
                        step++
                    } else {
                        viewModel.completeOnboarding()
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = themeColors.primary),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = if (step == 3) "Get Started" else "Next",
                    color = if (themeColors.background == Color.White) Color.White else Color.Black,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

// --- NAVIGATION ADDRESS BAR ---
@Composable
fun AddressAndControlsBar(
    tab: TabState,
    viewModel: BrowserViewModel,
    themeColors: ThemeColors,
    onOpenSettings: () -> Unit,
    onVoiceClick: () -> Unit,
    onQrScanClick: () -> Unit,
    onQrGenClick: () -> Unit,
    onOpenAiCopilot: () -> Unit
) {
    var textState by remember(tab.id, tab.url) {
        mutableStateOf(if (tab.url == "orbit://home") "" else tab.url)
    }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val isBookmarked by viewModel.isBookmarkedFlow(tab.url).collectAsState(initial = false)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .windowInsetsPadding(WindowInsets.statusBars),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Logo / Settings Orb
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(if (tab.isIncognito) Color(0xFF451A03) else themeColors.accent.copy(alpha = 0.2f))
                .clickable { onOpenSettings() }
                .testTag("app_branding_orb"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (tab.isIncognito) Icons.Default.Lock else Icons.Default.Settings,
                contentDescription = "Preferences",
                tint = if (tab.isIncognito) Color(0xFFFF9800) else themeColors.primary,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Input Field
        TextField(
            value = textState,
            onValueChange = { textState = it },
            placeholder = {
                Text(
                    text = "Search or type URL...",
                    color = themeColors.onSurface.copy(alpha = 0.5f),
                    fontSize = 13.sp
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search",
                    tint = themeColors.primary,
                    modifier = Modifier.size(18.dp)
                )
            },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (textState.isNotEmpty()) {
                        IconButton(onClick = { textState = "" }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, "Clear", tint = themeColors.onSurface, modifier = Modifier.size(14.dp))
                        }
                    } else {
                        // Quick Voice & QR shortcuts
                        IconButton(onClick = onVoiceClick, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.PlayArrow, "Voice", tint = themeColors.primary, modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = onQrScanClick, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Check, "Scan QR", tint = themeColors.accent, modifier = Modifier.size(16.dp))
                        }
                    }

                    if (tab.url != "orbit://home") {
                        IconButton(
                            onClick = { viewModel.toggleBookmark(tab.url, tab.title) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = "Bookmark",
                                tint = if (isBookmarked) Color(0xFFFFD700) else themeColors.onSurface.copy(alpha = 0.4f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
                onSearch = {
                    if (textState.isNotBlank()) {
                        viewModel.loadUrlInActiveTab(textState)
                    } else {
                        viewModel.loadUrlInActiveTab("orbit://home")
                    }
                    focusManager.clearFocus()
                    keyboardController?.hide()
                }
            ),
            singleLine = true,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = themeColors.surface,
                unfocusedContainerColor = themeColors.surface.copy(alpha = 0.6f),
                focusedTextColor = themeColors.onBackground,
                unfocusedTextColor = themeColors.onSurface,
                cursorColor = themeColors.primary,
                focusedIndicatorColor = themeColors.primary,
                unfocusedIndicatorColor = Color.Transparent
            ),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .shadow(elevation = 2.dp, shape = RoundedCornerShape(24.dp))
                .testTag("address_bar_input")
        )

        // AI sparkles floating companion trigger
        if (tab.url != "orbit://home") {
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = onOpenAiCopilot,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(listOf(themeColors.primary, themeColors.accent))
                    )
                    .testTag("ai_sparkle_button")
            ) {
                Canvas(modifier = Modifier.size(16.dp)) {
                    val path = Path().apply {
                        moveTo(size.width / 2, 0f)
                        quadraticTo(size.width / 2, size.height / 2, size.width, size.height / 2)
                        quadraticTo(size.width / 2, size.height / 2, size.width / 2, size.height)
                        quadraticTo(size.width / 2, size.height / 2, 0f, size.height / 2)
                        quadraticTo(size.width / 2, size.height / 2, size.width / 2, 0f)
                    }
                    drawPath(path = path, color = Color.White)
                }
            }
        }
    }
}

// --- COMET NEW TAB / HOMEPAGE SCREEN ---
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CometHomepage(
    tab: TabState,
    viewModel: BrowserViewModel,
    themeColors: ThemeColors,
    onQrScan: () -> Unit,
    onVoice: () -> Unit
) {
    val searchEngine by viewModel.searchEngine.collectAsState()
    val totalAdsBlocked by viewModel.totalAdsBlocked.collectAsState()
    var searchInput by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(10.dp))

        // Large Premium Branding
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .drawBehind {
                        drawCircle(color = themeColors.primary, radius = size.width / 2.3f)
                        drawOval(
                            color = themeColors.accent,
                            topLeft = Offset(0f, size.height / 4f),
                            size = size.copy(height = size.height / 2f),
                            style = Stroke(width = 3.dp.toPx())
                        )
                    }
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = if (tab.isIncognito) "COMET PRIVATE" else "COMET",
                fontSize = 32.sp,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Black,
                letterSpacing = 4.sp,
                color = themeColors.onBackground
            )
        }

        Text(
            text = if (tab.isIncognito) "Locked Incognito Mode — No traces, high security." else "Next-gen web browser, customized & automated.",
            fontSize = 11.sp,
            color = themeColors.onSurface.copy(alpha = 0.5f),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 20.dp)
        )

        // Dropdown Search engine selector
        Row(
            modifier = Modifier
                .padding(bottom = 12.dp)
                .background(themeColors.surface.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                .padding(4.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.Center
        ) {
            SearchEngine.values().forEach { engine ->
                val isSelected = engine == searchEngine
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) themeColors.primary else Color.Transparent)
                        .clickable { viewModel.updateSearchEngine(engine) }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = engine.label,
                        color = if (isSelected) Color.Black else themeColors.onBackground,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Direct Homepage Input Box with Voice & QR buttons
        OutlinedTextField(
            value = searchInput,
            onValueChange = { searchInput = it },
            placeholder = {
                Text(
                    text = "Search ${searchEngine.label} or write URL",
                    color = themeColors.onSurface.copy(alpha = 0.5f),
                    fontSize = 13.sp
                )
            },
            leadingIcon = {
                Icon(Icons.Default.Search, "Search", tint = themeColors.primary)
            },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onVoice, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.PlayArrow, "Voice", tint = themeColors.primary, modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onQrScan, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Check, "Scan QR", tint = themeColors.accent, modifier = Modifier.size(16.dp))
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go, keyboardType = KeyboardType.Uri),
            keyboardActions = KeyboardActions(
                onGo = {
                    if (searchInput.isNotBlank()) {
                        viewModel.loadUrlInActiveTab(searchInput)
                    }
                    focusManager.clearFocus()
                    keyboardController?.hide()
                }
            ),
            singleLine = true,
            shape = RoundedCornerShape(24.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = themeColors.primary,
                unfocusedBorderColor = themeColors.onSurface.copy(alpha = 0.15f),
                focusedContainerColor = themeColors.surface,
                unfocusedContainerColor = themeColors.surface.copy(alpha = 0.5f),
                focusedTextColor = themeColors.onBackground,
                unfocusedTextColor = themeColors.onSurface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 20.dp)
                .testTag("home_search_input")
        )

        // Custom Speed Dial Links / Pinned shortcuts
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Start
        ) {
            Text(
                text = "SPEED DIAL",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = themeColors.onSurface.copy(alpha = 0.5f),
                letterSpacing = 1.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        val shortcuts = listOf(
            Triple("Google", "https://google.com", "google.com"),
            Triple("YouTube", "https://youtube.com", "youtube.com"),
            Triple("Wikipedia", "https://wikipedia.org", "wikipedia.org"),
            Triple("GitHub", "https://github.com", "github.com"),
            Triple("Reddit", "https://reddit.com", "reddit.com"),
            Triple("BBC Tech", "https://www.bbc.com/news/technology", "bbc.com")
        )

        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            maxItemsInEachRow = 3
        ) {
            shortcuts.forEach { site ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .padding(bottom = 12.dp)
                        .width(90.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { viewModel.loadUrlInActiveTab(site.second) }
                        .padding(vertical = 8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(themeColors.surface.copy(alpha = 0.7f))
                            .border(1.dp, themeColors.onSurface.copy(alpha = 0.08f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        SubcomposeAsyncImage(
                            model = "https://www.google.com/s2/favicons?sz=64&domain=${site.third}",
                            contentDescription = site.first,
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape),
                            error = {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = site.first,
                                    tint = themeColors.primary
                                )
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = site.first,
                        color = themeColors.onBackground,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Active Ad Shield statistics card
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface.copy(alpha = 0.8f)),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, themeColors.primary.copy(alpha = 0.15f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(themeColors.primary.copy(alpha = 0.12f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Shield Active",
                        tint = themeColors.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column {
                    Text(
                        text = "Comet Tracker Shield",
                        color = themeColors.onBackground,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$totalAdsBlocked telemetry elements blocked",
                        color = themeColors.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        // Daily Tip / AI Copilot Callout widget
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface.copy(alpha = 0.4f)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "🌌 MULTI-PROFILE COGNITIVE CO-PILOT",
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = themeColors.primary,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Tap the glowing sparkles on any live website to summarize pages instantly, translate to 5+ languages, or ask deep questions with local AI engines.",
                    fontSize = 11.sp,
                    color = themeColors.onSurface.copy(alpha = 0.8f),
                    lineHeight = 16.sp
                )
            }
        }
    }
}

// --- BOTTOM NAVIGATION BAR ---
@Composable
fun BottomNavigationBar(
    tab: TabState,
    viewModel: BrowserViewModel,
    themeColors: ThemeColors,
    tabsCount: Int,
    onGoBack: () -> Unit,
    onGoForward: () -> Unit,
    onReload: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenBookmarks: () -> Unit
) {
    Surface(
        color = themeColors.surface.copy(alpha = 0.95f),
        tonalElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 1. Back Arrow
            IconButton(onClick = onGoBack, enabled = tab.canGoBack, modifier = Modifier.testTag("nav_back_button")) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = "Go Back",
                    tint = if (tab.canGoBack) themeColors.onBackground else themeColors.onSurface.copy(alpha = 0.3f)
                )
            }

            // 2. Forward Arrow
            IconButton(onClick = onGoForward, enabled = tab.canGoForward, modifier = Modifier.testTag("nav_forward_button")) {
                Icon(
                    imageVector = Icons.Default.ArrowForward,
                    contentDescription = "Go Forward",
                    tint = if (tab.canGoForward) themeColors.onBackground else themeColors.onSurface.copy(alpha = 0.3f)
                )
            }

            // 3. Home / Reload Button
            IconButton(
                onClick = {
                    if (tab.url == "orbit://home") onReload() else viewModel.loadUrlInActiveTab("orbit://home")
                },
                modifier = Modifier.testTag("nav_home_button")
            ) {
                Icon(
                    imageVector = if (tab.url == "orbit://home") Icons.Default.Refresh else Icons.Default.Home,
                    contentDescription = "Home/Refresh",
                    tint = themeColors.primary
                )
            }

            // 4. Tabs Count Badge button
            IconButton(onClick = onOpenTabs, modifier = Modifier.testTag("nav_tabs_button")) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .border(
                                width = 2.dp,
                                color = if (tab.isIncognito) Color(0xFFFF9800) else themeColors.primary,
                                shape = RoundedCornerShape(6.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tabsCount.toString(),
                            color = themeColors.onBackground,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            // 5. Bookmarks/History/Downloads trigger
            IconButton(onClick = onOpenBookmarks, modifier = Modifier.testTag("nav_bookmarks_button")) {
                Icon(
                    imageVector = Icons.Default.Menu,
                    contentDescription = "Lists",
                    tint = themeColors.onBackground
                )
            }
        }
    }
}

// --- TABS MANAGER SHEET OVERLAY ---
@Composable
fun TabsManagerOverlay(
    viewModel: BrowserViewModel,
    tabs: List<TabState>,
    activeTabId: Long?,
    themeColors: ThemeColors,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(themeColors.background.copy(alpha = 0.98f))
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Comet Active Tabs",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = themeColors.onBackground
                )
                IconButton(onClick = onClose, modifier = Modifier.testTag("close_tab_manager")) {
                    Icon(Icons.Default.Close, "Close", tint = themeColors.onBackground)
                }
            }

            // Grid list of tabs
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(tabs) { tab ->
                    val isActive = tab.id == activeTabId
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (tab.isIncognito) Color(0xFF1C1304) else themeColors.surface
                        ),
                        border = BorderStroke(
                            width = if (isActive) 2.5.dp else 1.dp,
                            color = if (isActive) {
                                if (tab.isIncognito) Color(0xFFFF9800) else themeColors.primary
                            } else {
                                themeColors.onSurface.copy(alpha = 0.15f)
                            }
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                            .clickable { viewModel.selectTab(tab.id) }
                            .testTag("tab_card_${tab.id}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (tab.isIncognito) Icons.Default.Lock else Icons.Default.Home,
                                        contentDescription = "type",
                                        tint = if (tab.isIncognito) Color(0xFFFF9800) else themeColors.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = tab.title,
                                        color = themeColors.onBackground,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.closeTab(tab.id) },
                                    modifier = Modifier
                                        .size(24.dp)
                                        .testTag("close_tab_btn_${tab.id}")
                                ) {
                                    Icon(Icons.Default.Close, "Close tab", tint = themeColors.onSurface, modifier = Modifier.size(12.dp))
                                }
                            }

                            Text(
                                text = if (tab.url == "orbit://home") "New Tab" else tab.url,
                                color = themeColors.onSurface.copy(alpha = 0.6f),
                                fontSize = 10.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth()
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (tab.isIncognito) {
                                    Box(
                                        modifier = Modifier
                                            .background(Color(0xFFE65100).copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text("Private", color = Color(0xFFFF9800), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                    }
                                } else {
                                    Text(
                                        text = "${tab.adsBlockedInTab} blocked",
                                        color = Color(0xFF10B981),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                if (tab.isDesktopMode) {
                                    Box(
                                        modifier = Modifier
                                            .background(themeColors.primary.copy(alpha = 0.15f), RoundedCornerShape(6.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text("Desktop", color = themeColors.primary, fontSize = 8.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Add Action
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = {
                        viewModel.createNewTab(url = "orbit://home", isIncognito = false)
                        viewModel.showTabsManager.value = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.primary),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("add_normal_tab_button")
                ) {
                    Icon(Icons.Default.Add, "Normal", tint = Color.Black)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New Tab", color = Color.Black, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        viewModel.createNewTab(url = "orbit://home", isIncognito = true)
                        viewModel.showTabsManager.value = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF9800)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("add_private_tab_button")
                ) {
                    Icon(Icons.Default.Lock, "Private", tint = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Private Tab", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// --- BOOKMARKS, HISTORY & SIMULATED DOWNLOADS SLIDING SHEET ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksHistorySheet(
    viewModel: BrowserViewModel,
    themeColors: ThemeColors,
    onDismiss: () -> Unit
) {
    val bookmarks by viewModel.bookmarks.collectAsState()
    val history by viewModel.history.collectAsState()
    val downloads by viewModel.downloads.collectAsState()

    var activeSheetTab by remember { mutableStateOf(0) } // 0 = Bookmarks, 1 = History, 2 = Downloads
    var folderFilter by remember { mutableStateOf("All") }
    var historySearch by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.5f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onDismiss() }
        ) {
            Surface(
                color = themeColors.surface,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                border = BorderStroke(1.dp, themeColors.onSurface.copy(alpha = 0.08f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.85f)
                    .align(Alignment.BottomCenter)
                    .clickable(enabled = false) {}
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Header slider notch
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(top = 10.dp, bottom = 10.dp)
                            .size(width = 40.dp, height = 4.dp)
                            .background(themeColors.onSurface.copy(alpha = 0.2f), CircleShape)
                    )

                    // Three tab rows
                    TabRow(
                        selectedTabIndex = activeSheetTab,
                        containerColor = Color.Transparent,
                        contentColor = themeColors.onBackground,
                        indicator = { tabPositions ->
                            TabRowDefaults.SecondaryIndicator(
                                Modifier.tabIndicatorOffset(tabPositions[activeSheetTab]),
                                color = themeColors.primary
                            )
                        }
                    ) {
                        Tab(
                            selected = activeSheetTab == 0,
                            onClick = { activeSheetTab = 0 },
                            text = { Text("Bookmarks", fontWeight = FontWeight.Bold) }
                        )
                        Tab(
                            selected = activeSheetTab == 1,
                            onClick = { activeSheetTab = 1 },
                            text = { Text("History", fontWeight = FontWeight.Bold) }
                        )
                        Tab(
                            selected = activeSheetTab == 2,
                            onClick = { activeSheetTab = 2 },
                            text = { Text("Downloads", fontWeight = FontWeight.Bold) }
                        )
                    }

                    // Content Area
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        when (activeSheetTab) {
                            0 -> { // --- Bookmarks Panel with Folder filter ---
                                Column(modifier = Modifier.fillMaxSize()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                            .padding(bottom = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf("All", "Favorites", "Work", "News", "Social").forEach { folder ->
                                            val active = folderFilter == folder
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(if (active) themeColors.primary else themeColors.background)
                                                    .clickable { folderFilter = folder }
                                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                            ) {
                                                Text(
                                                    text = folder,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (active) Color.Black else themeColors.onBackground
                                                )
                                            }
                                        }
                                    }

                                    val filteredBookmarks = if (folderFilter == "All") bookmarks else bookmarks.filter { it.folder.equals(folderFilter, ignoreCase = true) }

                                    if (filteredBookmarks.isEmpty()) {
                                        EmptyStatePlaceholder(
                                            title = "No Bookmarks in '$folderFilter'",
                                            desc = "Star a loaded website from the address bar to bookmark your links!"
                                        )
                                    } else {
                                        LazyColumn(
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            items(filteredBookmarks) { bookmark ->
                                                BookmarkRow(
                                                    bookmark = bookmark,
                                                    themeColors = themeColors,
                                                    onVisit = {
                                                        viewModel.loadUrlInActiveTab(bookmark.url)
                                                        onDismiss()
                                                    },
                                                    onDelete = { viewModel.deleteBookmark(bookmark) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            1 -> { // --- History Panel with Search ---
                                Column(modifier = Modifier.fillMaxSize()) {
                                    OutlinedTextField(
                                        value = historySearch,
                                        onValueChange = { historySearch = it },
                                        placeholder = { Text("Search history...", fontSize = 12.sp) },
                                        leadingIcon = { Icon(Icons.Default.Search, "Search") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = themeColors.primary,
                                            focusedContainerColor = themeColors.background
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 8.dp)
                                    )

                                    val filteredHistory = if (historySearch.isEmpty()) history else history.filter {
                                        it.title.contains(historySearch, ignoreCase = true) || it.url.contains(historySearch, ignoreCase = true)
                                    }

                                    if (filteredHistory.isEmpty()) {
                                        EmptyStatePlaceholder(
                                            title = "No History Found",
                                            desc = "Links you browse will automatically appear here."
                                        )
                                    } else {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            TextButton(
                                                onClick = { viewModel.clearBrowserHistory() },
                                                colors = ButtonDefaults.textButtonColors(contentColor = Color.Red)
                                            ) {
                                                Icon(Icons.Default.Delete, "clear", modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Clear All", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }

                                        LazyColumn(
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            items(filteredHistory) { historyItem ->
                                                HistoryRow(
                                                    item = historyItem,
                                                    themeColors = themeColors,
                                                    onVisit = {
                                                        viewModel.loadUrlInActiveTab(historyItem.url)
                                                        onDismiss()
                                                    },
                                                    onDelete = { viewModel.deleteHistoryItem(historyItem) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            2 -> { // --- Downloads manager ---
                                Column(modifier = Modifier.fillMaxSize()) {
                                    if (downloads.isEmpty()) {
                                        EmptyStatePlaceholder(
                                            title = "Download Queue is Empty",
                                            desc = "Files you download from web sources will display with live progress graphs here."
                                        )
                                    } else {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "Simulated Queue",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                color = themeColors.onSurface.copy(alpha = 0.5f)
                                            )
                                            TextButton(
                                                onClick = { viewModel.clearAllDownloads() },
                                                colors = ButtonDefaults.textButtonColors(contentColor = Color.Red)
                                            ) {
                                                Text("Clear Queue", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }

                                        LazyColumn(
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            items(downloads) { dl ->
                                                DownloadItemRow(
                                                    download = dl,
                                                    themeColors = themeColors,
                                                    onPause = { viewModel.pauseDownload(dl) },
                                                    onResume = { viewModel.resumeDownload(dl) },
                                                    onDelete = { viewModel.deleteDownloadHistory(dl) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// --- BOOKMARK ROW COMPONENT ---
@Composable
fun BookmarkRow(
    bookmark: BookmarkEntity,
    themeColors: ThemeColors,
    onVisit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = themeColors.background.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onVisit() }
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SubcomposeAsyncImage(
                model = "https://www.google.com/s2/favicons?sz=64&domain=${bookmark.url}",
                contentDescription = "Favicon",
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(themeColors.onSurface.copy(alpha = 0.1f)),
                error = {
                    Icon(Icons.Default.Star, "star", tint = Color(0xFFFFD700))
                }
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = bookmark.title,
                    color = themeColors.onBackground,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .background(themeColors.accent.copy(alpha = 0.15f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(bookmark.folder, fontSize = 8.sp, color = themeColors.accent, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = bookmark.url,
                        color = themeColors.onSurface.copy(alpha = 0.5f),
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.Close, "Delete", tint = themeColors.onSurface.copy(alpha = 0.5f), modifier = Modifier.size(14.dp))
            }
        }
    }
}

// --- HISTORY ROW COMPONENT ---
@Composable
fun HistoryRow(
    item: HistoryEntity,
    themeColors: ThemeColors,
    onVisit: () -> Unit,
    onDelete: () -> Unit
) {
    val formatter = remember { SimpleDateFormat("HH:mm, MMM d", Locale.getDefault()) }
    val dateString = formatter.format(Date(item.timestamp))

    Card(
        colors = CardDefaults.cardColors(containerColor = themeColors.background.copy(alpha = 0.3f)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onVisit() }
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SubcomposeAsyncImage(
                model = "https://www.google.com/s2/favicons?sz=64&domain=${item.url}",
                contentDescription = "Favicon",
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(themeColors.onSurface.copy(alpha = 0.05f)),
                error = {
                    Icon(Icons.Default.Refresh, "History", tint = themeColors.onSurface.copy(alpha = 0.4f))
                }
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    color = themeColors.onBackground,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.url,
                        color = themeColors.onSurface.copy(alpha = 0.4f),
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = dateString,
                        color = themeColors.onSurface.copy(alpha = 0.4f),
                        fontSize = 10.sp
                    )
                }
            }

            IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.Close, "Delete", tint = themeColors.onSurface.copy(alpha = 0.4f), modifier = Modifier.size(14.dp))
            }
        }
    }
}

// --- DOWNLOAD ITEM ROW ---
@Composable
fun DownloadItemRow(
    download: DownloadEntity,
    themeColors: ThemeColors,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onDelete: () -> Unit
) {
    val sizeInMb = String.format("%.1f MB", download.fileSize / 1_000_000f)

    Card(
        colors = CardDefaults.cardColors(containerColor = themeColors.background.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, themeColors.onSurface.copy(alpha = 0.05f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Category icon
                val icon = when (download.fileType) {
                    "video" -> Icons.Default.PlayArrow
                    "audio" -> Icons.Default.Refresh
                    "image" -> Icons.Default.Share
                    "document" -> Icons.Default.Info
                    "apk" -> Icons.Default.Build
                    else -> Icons.Default.Add
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(themeColors.primary.copy(alpha = 0.1f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, download.fileType, tint = themeColors.primary, modifier = Modifier.size(16.dp))
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = download.fileName,
                        color = themeColors.onBackground,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$sizeInMb • ${download.status}",
                        color = themeColors.onSurface.copy(alpha = 0.5f),
                        fontSize = 10.sp
                    )
                }

                // Speed Wave Indicator
                if (download.status == "DOWNLOADING") {
                    Text(
                        text = download.downloadSpeed,
                        color = themeColors.primary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    when (download.status) {
                        "DOWNLOADING" -> {
                            IconButton(onClick = onPause, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.Close, "Pause", tint = themeColors.onBackground)
                            }
                        }
                        "PAUSED" -> {
                            IconButton(onClick = onResume, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Default.PlayArrow, "Resume", tint = themeColors.primary)
                            }
                        }
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Delete, "Delete", tint = Color.Red.copy(alpha = 0.7f), modifier = Modifier.size(14.dp))
                    }
                }
            }

            if (download.status == "DOWNLOADING" || download.status == "PAUSED") {
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LinearProgressIndicator(
                        progress = { download.progress / 100f },
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp)
                            .clip(CircleShape),
                        color = themeColors.primary,
                        trackColor = themeColors.onSurface.copy(alpha = 0.1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("${download.progress}%", fontSize = 11.sp, color = themeColors.onBackground, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// --- CHAT AI COPILOT COMPONENT ---
@Composable
fun AiCopilotSheet(
    viewModel: BrowserViewModel,
    themeColors: ThemeColors,
    tabTitle: String,
    onGetText: ((String) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val summary by viewModel.aiSummary.collectAsState()
    val loading by viewModel.aiLoading.collectAsState()
    val error by viewModel.aiError.collectAsState()

    var questionInput by remember { mutableStateOf("") }
    val questionResult by viewModel.aiQuestionResult.collectAsState()
    val questionLoading by viewModel.aiQuestionLoading.collectAsState()

    var activeAiTask by remember { mutableStateOf(0) } // 0=Summarize, 1=Translate, 2=Grammar

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.4f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onDismiss() }
        ) {
            Surface(
                color = themeColors.surface,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.2f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.85f)
                    .align(Alignment.BottomCenter)
                    .clickable(enabled = false) {}
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(themeColors.accent.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.size(12.dp)) {
                                    val path = Path().apply {
                                        moveTo(size.width / 2, 0f)
                                        quadraticTo(size.width / 2, size.height / 2, size.width, size.height / 2)
                                        quadraticTo(size.width / 2, size.height / 2, size.width / 2, size.height)
                                        quadraticTo(size.width / 2, size.height / 2, 0f, size.height / 2)
                                        quadraticTo(size.width / 2, size.height / 2, size.width / 2, 0f)
                                    }
                                    drawPath(path = path, color = themeColors.primary)
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Comet AI Co-pilot",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = themeColors.onBackground
                            )
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_ai_copilot")) {
                            Icon(Icons.Default.Close, "Close AI", tint = themeColors.onBackground)
                        }
                    }

                    Text(
                        text = "Page context: $tabTitle",
                        fontSize = 11.sp,
                        color = themeColors.onSurface.copy(alpha = 0.5f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    // Sub task chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("Summary", "Translator", "Writing Helper").forEachIndexed { index, task ->
                            val active = activeAiTask == index
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) themeColors.accent else themeColors.background)
                                    .clickable { activeAiTask = index }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = task,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) Color.White else themeColors.onBackground
                                )
                            }
                        }
                    }

                    // Task layouts
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                    ) {
                        if (loading) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 40.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator(color = themeColors.primary)
                                Spacer(modifier = Modifier.height(16.dp))
                                Text("Comet Engine processing context...", color = themeColors.onSurface, fontSize = 12.sp)
                            }
                        } else if (error != null) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF451A1A)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
                            ) {
                                Row(modifier = Modifier.padding(14.dp)) {
                                    Icon(Icons.Default.Warning, "error", tint = Color.Red)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(error ?: "Unknown error", color = Color.White, fontSize = 12.sp)
                                }
                            }
                        } else {
                            when (activeAiTask) {
                                0 -> { // Summary Tab
                                    if (summary != null) {
                                        Text(
                                            text = "EXECUTIVE SUMMARY",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = themeColors.primary,
                                            letterSpacing = 1.sp,
                                            modifier = Modifier.padding(bottom = 6.dp)
                                        )
                                        Card(
                                            colors = CardDefaults.cardColors(containerColor = themeColors.background.copy(alpha = 0.5f)),
                                            border = BorderStroke(1.dp, themeColors.primary.copy(alpha = 0.15f)),
                                            shape = RoundedCornerShape(16.dp),
                                            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                                        ) {
                                            Text(
                                                text = summary ?: "",
                                                color = themeColors.onBackground,
                                                fontSize = 13.sp,
                                                lineHeight = 20.sp,
                                                modifier = Modifier.padding(14.dp)
                                            )
                                        }
                                    }
                                }
                                1 -> { // Translator Tab
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = themeColors.background),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Text("Language Translation Engine", fontWeight = FontWeight.Bold, color = themeColors.onBackground)
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text("Translate parsed page segments seamlessly into Spanish, German, French, or Japanese dynamically.", fontSize = 11.sp, color = themeColors.onSurface.copy(alpha = 0.6f))
                                            Spacer(modifier = Modifier.height(12.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                listOf("ES", "FR", "DE", "JA").forEach { lang ->
                                                    Button(
                                                        onClick = {
                                                            onGetText { text ->
                                                                viewModel.askAiQuestion(tabTitle, text, "Translate the key parts of this text to $lang.")
                                                            }
                                                        },
                                                        colors = ButtonDefaults.buttonColors(containerColor = themeColors.primary),
                                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                        modifier = Modifier.height(30.dp)
                                                    ) {
                                                        Text(lang, fontSize = 11.sp, color = Color.Black)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                2 -> { // Writing Helper Tab
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = themeColors.background),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Text("AI Email & Blog Assistant", fontWeight = FontWeight.Bold, color = themeColors.onBackground)
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text("Draft quick summaries, write replies based on this webpage's contents.", fontSize = 11.sp, color = themeColors.onSurface.copy(alpha = 0.6f))
                                            Spacer(modifier = Modifier.height(12.dp))
                                            Button(
                                                onClick = {
                                                    onGetText { text ->
                                                        viewModel.askAiQuestion(tabTitle, text, "Draft a professional business response email using details of this webpage content.")
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent)
                                            ) {
                                                Text("Draft Reply Email", color = Color.White, fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Bottom Q&A block (Always accessible once summary loaded)
                        if (summary != null) {
                            Text(
                                text = "ASK DEEP QUESTIONS",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = themeColors.accent,
                                letterSpacing = 1.sp,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                            Card(
                                colors = CardDefaults.cardColors(containerColor = themeColors.background.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    if (questionLoading) {
                                        CircularProgressIndicator(color = themeColors.accent, modifier = Modifier.size(20.dp).align(Alignment.CenterHorizontally))
                                    } else if (questionResult != null) {
                                        Text(questionResult ?: "", color = themeColors.onBackground, fontSize = 12.sp, lineHeight = 18.sp, fontStyle = FontStyle.Italic)
                                        Spacer(modifier = Modifier.height(10.dp))
                                    }

                                    OutlinedTextField(
                                        value = questionInput,
                                        onValueChange = { questionInput = it },
                                        placeholder = { Text("Ask about statistics, code, or claims...", fontSize = 11.sp) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = themeColors.accent),
                                        trailingIcon = {
                                            IconButton(
                                                onClick = {
                                                    onGetText { page ->
                                                        viewModel.askAiQuestion(tabTitle, page, questionInput)
                                                    }
                                                },
                                                enabled = questionInput.isNotBlank() && !questionLoading
                                            ) {
                                                Icon(Icons.Default.Send, "send", tint = themeColors.primary, modifier = Modifier.size(16.dp))
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// --- VOICE SEARCH SIMULATION MODAL ---
@Composable
fun VoiceSearchModal(
    themeColors: ThemeColors,
    onResult: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var stateText by remember { mutableStateOf("Listening for speech...") }
    val pulseScale = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        // Pulse animation loop
        launch {
            while (true) {
                pulseScale.animateTo(1.4f, animationSpec = tween(600, easing = EaseInOutSine))
                pulseScale.animateTo(1f, animationSpec = tween(600, easing = EaseInOutSine))
            }
        }
        // Simulated voice inputs
        delay(2000)
        stateText = "Analyzing audio waveforms..."
        delay(1200)
        onResult("comet web browser documentation")
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            border = BorderStroke(1.dp, themeColors.primary.copy(alpha = 0.2f)),
            shape = RoundedCornerShape(24.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("Voice Search Assistant", fontWeight = FontWeight.Bold, color = themeColors.onBackground, fontSize = 16.sp)
                Spacer(modifier = Modifier.height(24.dp))

                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size((64.dp.value * pulseScale.value).dp)
                            .background(themeColors.primary.copy(alpha = 0.15f), CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .background(themeColors.primary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.PlayArrow, "Mic", tint = Color.Black, modifier = Modifier.size(28.dp))
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
                Text(stateText, color = themeColors.onSurface.copy(alpha = 0.7f), fontSize = 13.sp)
            }
        }
    }
}

// --- QR SCANNER MODAL ---
@Composable
fun QrScannerModal(
    themeColors: ThemeColors,
    onScanResult: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val laserOffset = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        // Laser loop
        launch {
            while (true) {
                laserOffset.animateTo(180f, animationSpec = tween(1500, easing = EaseInOutSine))
                laserOffset.animateTo(0f, animationSpec = tween(1500, easing = EaseInOutSine))
            }
        }
        // Scan simulated success after 3.2s
        delay(3200)
        onScanResult("https://github.com/kotlin")
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.2f))
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("QR Code Laser Scanner", fontWeight = FontWeight.Bold, color = themeColors.onBackground)
                Spacer(modifier = Modifier.height(16.dp))

                // Custom camera simulation container with laser line
                Box(
                    modifier = Modifier
                        .size(200.dp)
                        .background(Color.Black, RoundedCornerShape(12.dp))
                        .border(2.dp, themeColors.primary, RoundedCornerShape(12.dp))
                ) {
                    // Scanning brackets
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeW = 4.dp.toPx()
                        // Top Left Corner
                        drawLine(themeColors.primary, Offset(10.dp.toPx(), 10.dp.toPx()), Offset(30.dp.toPx(), 10.dp.toPx()), strokeWidth = strokeW)
                        drawLine(themeColors.primary, Offset(10.dp.toPx(), 10.dp.toPx()), Offset(10.dp.toPx(), 30.dp.toPx()), strokeWidth = strokeW)
                        // Bottom Right
                        drawLine(themeColors.primary, Offset(size.width - 10.dp.toPx(), size.height - 10.dp.toPx()), Offset(size.width - 30.dp.toPx(), size.height - 10.dp.toPx()), strokeWidth = strokeW)
                        drawLine(themeColors.primary, Offset(size.width - 10.dp.toPx(), size.height - 10.dp.toPx()), Offset(size.width - 10.dp.toPx(), size.height - 30.dp.toPx()), strokeWidth = strokeW)
                    }

                    // Laser red/accent line
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .offset(y = laserOffset.value.dp)
                            .background(themeColors.accent)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text("Align scanner frame with barcode...", fontSize = 11.sp, color = themeColors.onSurface.copy(alpha = 0.5f))
            }
        }
    }
}

// --- QR CODE GENERATOR ---
@Composable
fun QrGeneratorModal(
    url: String,
    themeColors: ThemeColors,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("QR Code Generator", fontWeight = FontWeight.Bold, color = themeColors.onBackground)
                Spacer(modifier = Modifier.height(12.dp))

                // Custom dynamic QR Matrix rendering based on URL hash!
                Box(
                    modifier = Modifier
                        .size(160.dp)
                        .background(Color.White, RoundedCornerShape(8.dp))
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val numGrid = 15
                        val blockSizeX = size.width / numGrid
                        val blockSizeY = size.height / numGrid
                        val urlHash = url.hashCode().absoluteValue

                        for (x in 0 until numGrid) {
                            for (y in 0 until numGrid) {
                                // Dynamic deterministic pseudo-random QR block based on coordinates and url hash
                                val fill = ((x * 7 + y * 13 + urlHash) % 3 == 0) ||
                                           (x < 4 && y < 4) || (x >= numGrid - 4 && y < 4) || (x < 4 && y >= numGrid - 4) // mock standard corner squares
                                if (fill) {
                                    drawRect(
                                        color = Color.Black,
                                        topLeft = Offset(x * blockSizeX, y * blockSizeY),
                                        size = Size(blockSizeX - 0.5f, blockSizeY - 0.5f)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = url,
                    fontSize = 11.sp,
                    color = themeColors.onSurface.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.primary)
                ) {
                    Text("Share QR Code", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

// --- DEVELOPER TOOLS MODAL OVERLAY ---
@Composable
fun DevToolsModal(
    viewModel: BrowserViewModel,
    themeColors: ThemeColors,
    onDismiss: () -> Unit
) {
    val sourceCode by viewModel.devPageSource.collectAsState()
    val consoleLogs by viewModel.devConsoleLogs.collectAsState()
    val cookies by viewModel.cookieViewerList.collectAsState()

    var activeDevTab by remember { mutableStateOf(0) } // 0=Source, 1=Console, 2=Cookies

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.95f))
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Comet Inspector DevTools", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 16.sp)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, "Close", tint = Color.White)
                    }
                }

                // Dev tabs
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("HTML Source", "JS Console", "Cookies").forEachIndexed { idx, tab ->
                        val selected = activeDevTab == idx
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) themeColors.accent else Color.DarkGray)
                                .clickable { activeDevTab = idx }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(tab, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Body content
                Box(modifier = Modifier.weight(1f)) {
                    when (activeDevTab) {
                        0 -> { // Source viewer
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFF0F172A), RoundedCornerShape(12.dp))
                                    .verticalScroll(rememberScrollState())
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = sourceCode ?: "No page loaded or source is unavailable.",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = Color(0xFF38BDF8)
                                )
                            }
                        }
                        1 -> { // Console panel
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(onClick = { viewModel.clearConsoleLogs() }) {
                                        Text("Clear Logs", color = Color.Red, fontSize = 11.sp)
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .background(Color.Black, RoundedCornerShape(12.dp))
                                        .verticalScroll(rememberScrollState())
                                        .padding(10.dp)
                                ) {
                                    Column {
                                        if (consoleLogs.isEmpty()) {
                                            Text("Console logs are empty.", color = Color.LightGray, fontSize = 12.sp)
                                        } else {
                                            consoleLogs.forEach { log ->
                                                Text(
                                                    text = log,
                                                    fontFamily = FontFamily.Monospace,
                                                    fontSize = 10.sp,
                                                    color = if (log.contains("ERROR")) Color.Red else Color.Green,
                                                    modifier = Modifier.padding(bottom = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        2 -> { // Cookie inspector
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFF0F172A), RoundedCornerShape(12.dp))
                                    .verticalScroll(rememberScrollState())
                                    .padding(12.dp)
                            ) {
                                Column {
                                    Text("Captured Cookies", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    if (cookies.isEmpty()) {
                                        Text("No cookies saved for this domain.", color = Color.LightGray, fontSize = 11.sp)
                                    } else {
                                        cookies.forEach { (k, v) ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(k, color = themeColors.primary, fontFamily = FontFamily.Monospace, fontSize = 11.sp, modifier = Modifier.weight(0.4f))
                                                Text(v, color = Color.LightGray, fontFamily = FontFamily.Monospace, fontSize = 11.sp, modifier = Modifier.weight(0.6f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// --- PRECISE EMPTY STATE WRAPPER ---
@Composable
fun EmptyStatePlaceholder(title: String, desc: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Info,
            contentDescription = "Empty",
            tint = Color.LightGray.copy(alpha = 0.2f),
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(6.dp))
        Text(desc, color = Color.LightGray.copy(alpha = 0.5f), fontSize = 11.sp, textAlign = TextAlign.Center, lineHeight = 16.sp)
    }
}

// --- NESTED SYSTEM SETTINGS SCREEN ---
@Composable
fun SettingsDialog(
    viewModel: BrowserViewModel,
    themeColors: ThemeColors,
    onOpenDevTools: () -> Unit,
    onDismiss: () -> Unit
) {
    val adBlockerEnabled by viewModel.isAdBlockerEnabled.collectAsState()
    val searchEngine by viewModel.searchEngine.collectAsState()
    val activeProfile by viewModel.activeProfile.collectAsState()
    val selectedTheme by viewModel.selectedTheme.collectAsState()
    val secureDnsMode by viewModel.secureDnsMode.collectAsState()

    var keyInput by remember { mutableStateOf(viewModel.customApiKey.value) }
    var passwordInput by remember { mutableStateOf("") }
    var userSavedInput by remember { mutableStateOf("") }
    var domainSavedInput by remember { mutableStateOf("") }

    var settingsTab by remember { mutableStateOf(0) } // 0=General/Appearance, 1=Privacy/DNS, 2=Autofill Passwords, 3=Wellbeing

    // Vault PIN properties
    val passwordsList by viewModel.passwords.collectAsState()
    val vaultPinSaved by viewModel.vaultPin.collectAsState()
    val isVaultLocked by viewModel.isPrivateVaultLocked.collectAsState()
    var pinVerificationInput by remember { mutableStateOf("") }
    var pinSetupInput by remember { mutableStateOf("") }

    // Screen Time Metrics
    val wellbeingLimits by viewModel.websiteTimeLimits.collectAsState()
    val wellbeingScreenTimes by viewModel.screenTimeLogs.collectAsState()

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(themeColors.background)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Comet Preferences", fontWeight = FontWeight.Bold, color = themeColors.onBackground, fontSize = 18.sp)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, "close", tint = themeColors.onBackground)
                    }
                }

                // Sub Navigation Categories
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("General & Theme", "Privacy & DNS", "Passwords Vault", "Wellbeing Dashboard").forEachIndexed { idx, title ->
                        val isSel = settingsTab == idx
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSel) themeColors.accent else themeColors.surface)
                                .clickable { settingsTab = idx }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(title, color = if (isSel) Color.White else themeColors.onBackground, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Dynamic Preferences content block
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                ) {
                    when (settingsTab) {
                        0 -> { // General & Theme
                            Text("Theme Selection", fontWeight = FontWeight.Bold, color = themeColors.onBackground, fontSize = 13.sp)
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf("Space Midnight", "AMOLED Black", "Ocean Breeze", "Dynamic Light").forEach { t ->
                                    val active = t == selectedTheme
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (active) themeColors.primary else themeColors.surface)
                                            .clickable { viewModel.saveTheme(t) }
                                            .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(t.replace(" ", "\n"), color = if (active) Color.Black else themeColors.onBackground, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                                    }
                                }
                            }

                            Divider(color = themeColors.onSurface.copy(alpha = 0.1f), modifier = Modifier.padding(vertical = 16.dp))

                            Text("Active Sync Profile", fontWeight = FontWeight.Bold, color = themeColors.onBackground, fontSize = 13.sp)
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf("Personal", "Work", "Kids", "Guest").forEach { p ->
                                    val active = p == activeProfile
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (active) themeColors.accent else themeColors.surface)
                                            .clickable { viewModel.saveProfile(p) }
                                            .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(p, color = if (active) Color.White else themeColors.onBackground, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            Divider(color = themeColors.onSurface.copy(alpha = 0.1f), modifier = Modifier.padding(vertical = 16.dp))

                            // Advanced developer options toggle link
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(themeColors.surface)
                                    .clickable { onOpenDevTools() }
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("HTML Inspector & Console logs", fontWeight = FontWeight.Bold, color = themeColors.onBackground, fontSize = 13.sp)
                                    Text("Inspect raw page source code and web storage", fontSize = 11.sp, color = themeColors.onSurface.copy(alpha = 0.5f))
                                }
                                Icon(Icons.Default.Build, "DevTools", tint = themeColors.primary)
                            }
                        }
                        1 -> { // Privacy & DNS
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(0.7f)) {
                                    Text("Comet Shield (Built-in Ad Blocker)", fontWeight = FontWeight.Bold, color = themeColors.onBackground, fontSize = 13.sp)
                                    Text("Blocks intrusive telemetry logs, cookies, and network tracking elements locally.", fontSize = 11.sp, color = themeColors.onSurface.copy(alpha = 0.5f), lineHeight = 15.sp)
                                }
                                Switch(
                                    checked = adBlockerEnabled,
                                    onCheckedChange = { viewModel.toggleAdBlocker() },
                                    colors = SwitchDefaults.colors(checkedThumbColor = themeColors.primary, checkedTrackColor = themeColors.primary.copy(alpha = 0.5f))
                                )
                            }

                            Divider(color = themeColors.onSurface.copy(alpha = 0.1f), modifier = Modifier.padding(vertical = 16.dp))

                            Text("Secure DNS Mode (DNS over HTTPS)", fontWeight = FontWeight.Bold, color = themeColors.onBackground, fontSize = 13.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Encrypt connection lookups to bypass tracker spoofing.", fontSize = 11.sp, color = themeColors.onSurface.copy(alpha = 0.5f), modifier = Modifier.padding(bottom = 8.dp))

                            listOf("Standard", "Cloudflare Secure DNS", "Google Public DNS", "AdGuard Safe DNS").forEach { dns ->
                                val selected = secureDnsMode == dns
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 6.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) themeColors.accent.copy(alpha = 0.2f) else Color.Transparent)
                                        .clickable { viewModel.saveSecureDns(dns) }
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(dns, color = themeColors.onBackground, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                                    if (selected) Icon(Icons.Default.Check, "Selected", tint = themeColors.primary, modifier = Modifier.size(16.dp))
                                }
                            }

                            Divider(color = themeColors.onSurface.copy(alpha = 0.1f), modifier = Modifier.padding(vertical = 12.dp))

                            Text("Gemini API Overrides", fontWeight = FontWeight.Bold, color = themeColors.onBackground, fontSize = 13.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedTextField(
                                value = keyInput,
                                onValueChange = {
                                    keyInput = it
                                    viewModel.customApiKey.value = it
                                },
                                placeholder = { Text("Personal Gemini API Key...", fontSize = 12.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        2 -> { // Passwords Vault & Locked credentials
                            if (vaultPinSaved.isEmpty()) {
                                // Vault Setup screen
                                Text("Encrypt Password Vault", fontWeight = FontWeight.Bold, color = themeColors.onBackground)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text("Protect your autofill login database with a biometric / security PIN.", fontSize = 11.sp, color = themeColors.onSurface.copy(alpha = 0.5f))
                                Spacer(modifier = Modifier.height(14.dp))
                                OutlinedTextField(
                                    value = pinSetupInput,
                                    onValueChange = { pinSetupInput = it },
                                    placeholder = { Text("Enter 4-digit numeric PIN", fontSize = 12.sp) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                                )
                                Button(
                                    onClick = {
                                        if (pinSetupInput.length >= 4) {
                                            viewModel.setVaultPin(pinSetupInput)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.primary),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Activate PIN Lock", color = Color.Black, fontWeight = FontWeight.Bold)
                                }
                            } else if (isVaultLocked) {
                                // Pin unlock challenge screen
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(Icons.Default.Lock, "Lock", tint = themeColors.accent, modifier = Modifier.size(48.dp))
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text("Private Vault Encrypted", fontWeight = FontWeight.Bold, color = themeColors.onBackground)
                                    Spacer(modifier = Modifier.height(16.dp))
                                    OutlinedTextField(
                                        value = pinVerificationInput,
                                        onValueChange = { pinVerificationInput = it },
                                        placeholder = { Text("Enter PIN...", fontSize = 12.sp) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                        visualTransformation = PasswordVisualTransformation(),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Button(
                                        onClick = {
                                            if (pinVerificationInput == vaultPinSaved) {
                                                viewModel.isPrivateVaultLocked.value = false
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = themeColors.primary)
                                    ) {
                                        Text("Unlock Database", color = Color.Black, fontWeight = FontWeight.Bold)
                                    }
                                }
                            } else {
                                // Fully Unlocked Credential Dashboard
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Autofill credentials (${passwordsList.size})", fontWeight = FontWeight.Bold, color = themeColors.onBackground)
                                    TextButton(onClick = { viewModel.isPrivateVaultLocked.value = true }) {
                                        Text("Re-Lock", color = themeColors.accent)
                                    }
                                }

                                // Quick password insertion form
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text("Add Login Credential", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = themeColors.primary)
                                        Spacer(modifier = Modifier.height(8.dp))
                                        OutlinedTextField(
                                            value = domainSavedInput,
                                            onValueChange = { domainSavedInput = it },
                                            placeholder = { Text("Domain (e.g. github.com)", fontSize = 11.sp) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                                        )
                                        OutlinedTextField(
                                            value = userSavedInput,
                                            onValueChange = { userSavedInput = it },
                                            placeholder = { Text("Username / Email", fontSize = 11.sp) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                                        )
                                        OutlinedTextField(
                                            value = passwordInput,
                                            onValueChange = { passwordInput = it },
                                            placeholder = { Text("Secure Password", fontSize = 11.sp) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                                        )
                                        Button(
                                            onClick = {
                                                if (domainSavedInput.isNotEmpty() && userSavedInput.isNotEmpty()) {
                                                    viewModel.saveCredential(domainSavedInput, userSavedInput, passwordInput)
                                                    domainSavedInput = ""
                                                    userSavedInput = ""
                                                    passwordInput = ""
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = themeColors.primary),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Save Login Info", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    passwordsList.forEach { p ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(themeColors.surface)
                                                .padding(12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(p.url, fontWeight = FontWeight.Bold, color = themeColors.onBackground, fontSize = 13.sp)
                                                Text(p.username, color = themeColors.onSurface.copy(alpha = 0.6f), fontSize = 11.sp)
                                                Text("••••••••", color = themeColors.primary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                            }
                                            IconButton(onClick = { viewModel.deleteCredential(p) }) {
                                                Icon(Icons.Default.Delete, "Delete", tint = Color.Red.copy(alpha = 0.7f), modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        3 -> { // Digital Wellbeing Dashboard
                            Text("Screen Time Analytics", fontWeight = FontWeight.Bold, color = themeColors.onBackground)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Total minutes consumed browsing individual websites today.", fontSize = 11.sp, color = themeColors.onSurface.copy(alpha = 0.5f))

                            Spacer(modifier = Modifier.height(16.dp))

                            // Custom Chart representation on Canvas / layouts
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                wellbeingScreenTimes.forEach { (domain, mins) ->
                                    val percent = (mins / 45f).coerceAtMost(1f) // relative to max 45 mins
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(domain, color = themeColors.onBackground, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            Text("$mins mins", color = themeColors.primary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(8.dp)
                                                .clip(CircleShape)
                                                .background(themeColors.onSurface.copy(alpha = 0.1f))
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(percent)
                                                    .height(8.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        Brush.horizontalGradient(listOf(themeColors.primary, themeColors.accent))
                                                    )
                                            )
                                        }
                                    }
                                }
                            }

                            Divider(color = themeColors.onSurface.copy(alpha = 0.1f), modifier = Modifier.padding(vertical = 16.dp))

                            Text("Configure Website Time Limits", fontWeight = FontWeight.Bold, color = themeColors.onBackground)
                            Spacer(modifier = Modifier.height(8.dp))
                            listOf("youtube.com", "reddit.com", "instagram.com").forEach { site ->
                                val activeLimit = wellbeingLimits[site] ?: 0
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 6.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(themeColors.surface)
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(site, color = themeColors.onBackground, fontSize = 12.sp)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (activeLimit > 0) {
                                            Text("$activeLimit mins Limit", color = themeColors.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            Spacer(modifier = Modifier.width(10.dp))
                                        }
                                        Button(
                                            onClick = {
                                                val next = if (activeLimit == 0) 30 else if (activeLimit == 30) 60 else 0
                                                viewModel.updateWebsiteLimit(site, next)
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            modifier = Modifier.height(28.dp)
                                        ) {
                                            Text(if (activeLimit == 0) "Set limit" else "Modify", fontSize = 11.sp, color = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
