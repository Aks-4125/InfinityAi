@file:OptIn(InternalSerializationApi::class, ExperimentalMaterial3Api::class)

package com.infinityai.ui.wizard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.ui.window.Dialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infinityai.ui.component.FileNode
import com.infinityai.ui.component.FileTree
import com.infinityai.ui.component.GlassButton
import com.infinityai.ui.component.GlassChatBubble
import com.infinityai.ui.component.GlassSurface
import com.infinityai.ui.component.GlassTextField
import com.infinityai.ui.component.GlassDropdown
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.rememberTooltipState
import com.infinityai.ui.theme.GlassTypography
import com.infinityai.ui.util.MarkdownDisplay
import com.infinityai.ui.util.MarkdownParser
import com.infinityai.common.AppStrings
import com.infinityai.config.ModelDefaults
import infinityai.composeapp.generated.resources.Res
import io.github.alexzhirkevich.compottie.LottieAnimation
import io.github.alexzhirkevich.compottie.LottieCompositionSpec
import io.github.alexzhirkevich.compottie.rememberLottieComposition
import kotlinx.serialization.InternalSerializationApi
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.ui.tooling.preview.Preview

@OptIn(ExperimentalResourceApi::class)
@Composable
fun ChatScreen(viewModel: WizardViewModel) {
    var query by remember { mutableStateOf("") }
    val isAnswerLoading by viewModel.isAnswerLoading.collectAsState()
    val fileTree by viewModel.fileTree.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()

    val tabs by viewModel.tabs.collectAsState()
    val activeTabId by viewModel.activeTabId.collectAsState()
    val activeFileContent by viewModel.activeFileContent.collectAsState()
    val docCount by viewModel.docCount.collectAsState()
    val debugLogs by viewModel.debugLogs.collectAsState()
    
    // Settings State
    val availableModels = viewModel.availableModels.map { it.id }
    val selectedModel by viewModel.selectedChatModel.collectAsState()
    val contextSize by viewModel.contextWindowSize.collectAsState()

    // Thinking toggle (Ollama-only)
    val thinkingEnabled by viewModel.thinkingEnabled.collectAsState()
    val isOllamaBackend = viewModel.isOllamaBackend
    val modelSupportsThinking = ModelDefaults.supportsThinking(selectedModel)

    val activeTab = tabs.find { it.id == activeTabId }
    val chatHistory = activeTab?.messages ?: emptyList()

    ChatScreenContent(
        query = query,
        onQueryChange = { query = it },
        isAnswerLoading = isAnswerLoading,
        fileTree = fileTree,
        searchResults = searchResults,
        searchQuery = searchQuery,
        onSearchQueryChange = { viewModel.onSearchQueryChange(it) },
        tabs = tabs,
        activeTabId = activeTabId,
        activeFileContent = activeFileContent,
        chatHistory = chatHistory,
        docCount = docCount,
        debugLogs = debugLogs,
        onStartNewChat = { viewModel.startNewChat() },
        onRefreshProjectContext = { viewModel.refreshProjectContext() },
        onClearHistory = { viewModel.clearHistory(true) },
        onOpenFileTab = { viewModel.openFileTab(it) },
        onSetActiveTab = { viewModel.setActiveTab(it) },
        onCloseTab = { viewModel.closeTab(it) },
        onOpenNewTab = { viewModel.openNewTab() },
        onSubmitQuery = {
            viewModel.submitQuery(it)
            query = ""
        },
        availableModels = availableModels,
        selectedModel = selectedModel,
        contextSize = contextSize,
        onModelChange = { viewModel.setChatModel(it) },
        onContextSizeChange = { viewModel.setContextWindowSize(it) },
        onStopGeneration = { viewModel.stopGeneration() },
        thinkingEnabled = thinkingEnabled,
        showThinkingToggle = isOllamaBackend && modelSupportsThinking,
        onThinkingToggle = { viewModel.toggleThinking() }
    )
}

@OptIn(ExperimentalResourceApi::class)
@Composable
fun ChatScreenContent(
    query: String,
    onQueryChange: (String) -> Unit,
    isAnswerLoading: Boolean,
    fileTree: List<FileNode>,
    searchResults: List<FileNode>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    tabs: List<ChatTab>,
    activeTabId: String?,
    activeFileContent: String?,
    chatHistory: List<ChatMessage>,
    docCount: Int,
    debugLogs: List<String>,
    onStartNewChat: () -> Unit,
    onRefreshProjectContext: () -> Unit,
    onClearHistory: () -> Unit,
    onOpenFileTab: (String) -> Unit,
    onSetActiveTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onOpenNewTab: () -> Unit,
    onSubmitQuery: (String) -> Unit,
    availableModels: List<String>,
    selectedModel: String,
    contextSize: Int,
    onModelChange: (String) -> Unit,
    onContextSizeChange: (Int) -> Unit,
    onStopGeneration: () -> Unit,
    thinkingEnabled: Boolean = false,
    showThinkingToggle: Boolean = false,
    onThinkingToggle: () -> Unit = {},
) {
    val activeTab = tabs.find { it.id == activeTabId }
    var showSettings by remember { mutableStateOf(false) }

    if (showSettings) {
        Dialog(onDismissRequest = { showSettings = false }) {
            GlassSurface(
                modifier = Modifier.width(400.dp).padding(16.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text(
                        AppStrings.Title.AI_SETTINGS,
                        style = GlassTypography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(24.dp))
                    
                    Text(AppStrings.Label.CHAT_MODEL, style = GlassTypography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    GlassDropdown(
                        options = availableModels,
                        selectedOption = selectedModel,
                        onOptionSelected = onModelChange,
                        modifier = Modifier.fillMaxWidth()
                    )
                    
                    Spacer(Modifier.height(24.dp))
                    
                    Spacer(Modifier.height(24.dp))
                    
                    Text(AppStrings.Label.contextWindow(contextSize), style = GlassTypography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(AppStrings.Label.CONTEXT_WARNING, style = GlassTypography.bodySmall, color = MaterialTheme.colorScheme.error.copy(alpha=0.8f))
                    Spacer(Modifier.height(8.dp))
                    
                    Slider(
                        value = contextSize.toFloat(),
                        onValueChange = { onContextSizeChange(it.toInt()) },
                        valueRange = 2048f..65536f,
                        steps = 30, // 2k increments up to 64k
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f)
                        )
                    )
                    
                    Spacer(Modifier.height(24.dp))
                    
                    Button(
                        onClick = { showSettings = false },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text(AppStrings.Action.DONE)
                    }
                }
            }
        }
    }

    Row(
        modifier =
            Modifier.fillMaxSize()
                .padding(16.dp),
        // Global padding for the "floating window" feel
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // --- sidebar: Project Explorer ---
        GlassSurface(
            modifier = Modifier.width(260.dp).fillMaxHeight(),
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {

                Spacer(Modifier.height(24.dp))

                // Sidebar Toggle (Files vs History)
                var sidebarMode by remember { mutableStateOf(SidebarMode.Files) }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Toggle Button (Always visible first)
                    if (com.infinityai.platform.FeatureDriver.shouldEnableChatHistory) {
                         IconButton(
                             onClick = { sidebarMode = if (sidebarMode == SidebarMode.Files) SidebarMode.History else SidebarMode.Files },
                             modifier = Modifier.size(32.dp)
                         ) {
                            Icon(
                                imageVector = if (sidebarMode == SidebarMode.Files) androidx.compose.material.icons.Icons.Default.List else androidx.compose.material.icons.Icons.Default.Description,
                                contentDescription = "Toggle View",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                    }

                    // Title
                    Text(
                        text = if (sidebarMode == SidebarMode.Files) AppStrings.Label.EXPLORER else AppStrings.Label.HISTORY,
                        style = GlassTypography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    
                    if (sidebarMode == SidebarMode.Files) {
                         IconButton(onClick = onRefreshProjectContext) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refresh Context",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    } else {
                         IconButton(onClick = onOpenNewTab) {
                              Icon(
                                 imageVector = Icons.Default.Add,
                                 contentDescription = "New Chat",
                                 tint = MaterialTheme.colorScheme.primary,
                             )
                         }
                    }

                    if (sidebarMode == SidebarMode.Files) {
                        IconButton(onClick = onClearHistory) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Reset Project",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    
                    IconButton(onClick = { showSettings = true }) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                
                Text(
                    text = if (sidebarMode == SidebarMode.Files) AppStrings.Label.indexedChunks(docCount) else AppStrings.Label.activeChats(tabs.size),
                    style = GlassTypography.labelSmall, // caption -> labelSmall/bodySmall
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(Modifier.height(16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f))
                Spacer(Modifier.height(16.dp))

                if (sidebarMode == SidebarMode.Files) {
                    // --- FILES VIEW ---
                    // Search Bar
                    GlassTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = AppStrings.Label.SEARCH_PLACEHOLDER,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    )

                    Spacer(Modifier.height(8.dp))
                    Spacer(Modifier.height(8.dp))

                    if (searchQuery.isBlank()) {
                        FileTree(
                            items = fileTree,
                            onItemClick = { node ->
                                if (!node.isDirectory) {
                                    onOpenFileTab(node.path)
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        LazyColumn(modifier = Modifier.weight(1f)) {
                            items(searchResults) { node ->
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenFileTab(node.path) }
                                            .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        Icons.Default.Description,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = node.name,
                                        style = GlassTypography.bodyMedium, // body2 -> bodyMedium
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // --- HISTORY VIEW ---
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        items(tabs) { tab ->
                            val isActive = tab.id == activeTabId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSetActiveTab(tab.id) }
                                    .background(
                                        if (isActive) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f) else Color.Transparent,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (tab.filePath != null) Icons.Default.Description else androidx.compose.material.icons.Icons.Default.List,
                                    contentDescription = null,
                                    tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = tab.title.ifBlank { AppStrings.Label.NEW_CHAT },
                                    style = GlassTypography.bodyMedium,
                                    color = if (isActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                
                                IconButton(onClick = { onCloseTab(tab.id) }, modifier = Modifier.size(24.dp)) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Delete Chat",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha=0.5f),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (com.infinityai.platform.FeatureDriver.shouldEnableDebugUi) {
                    Spacer(Modifier.height(16.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f))
                    Spacer(Modifier.height(8.dp))

                    // Debug Logs
                    val clipboardManager = LocalClipboardManager.current
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(AppStrings.Label.CONSOLE, style = GlassTypography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = AppStrings.Action.COPY,
                            style = GlassTypography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clickable {
                                    val consoleText = debugLogs.takeLast(20).reversed().joinToString("\n")
                                    clipboardManager.setText(AnnotatedString(consoleText))
                                }
                                .padding(4.dp)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    LazyColumn(modifier = Modifier.height(150.dp).fillMaxWidth()) {
                        items(debugLogs.takeLast(20).reversed()) { log ->
                            Text(
                                text = log,
                                style = GlassTypography.bodyMedium.copy(fontSize = 10.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.padding(vertical = 2.dp),
                            )
                        }
                    }
                }
            }
        }

        // --- Chat Area with Tabs ---
        Column(modifier = Modifier.weight(1f)) {
            // Tab Row
            if (tabs.isNotEmpty()) {
                ScrollableTabRow(
                    selectedTabIndex = tabs.indexOfFirst { it.id == activeTabId }.takeIf { it != -1 } ?: 0,
                    containerColor = Color.Transparent, // backgroundColor -> containerColor
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    edgePadding = 0.dp,
                    indicator = { tabPositions ->
                        val index = tabs.indexOfFirst { it.id == activeTabId }.takeIf { it != -1 } ?: 0
                        if (index < tabPositions.size) {
                            TabRowDefaults.SecondaryIndicator( // Indicator -> SecondaryIndicator in M3
                                Modifier.tabIndicatorOffset(tabPositions[index]),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    },
                ) {
                    tabs.forEach { tab ->
                        Tab(
                            selected = tab.id == activeTabId,
                            onClick = { onSetActiveTab(tab.id) },
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(tab.title.take(20))
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Close",
                                        modifier = Modifier.size(14.dp).clickable { onCloseTab(tab.id) },
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            },
                        )
                    }
                    // Add New Tab Button
                    Tab(
                        selected = false,
                        onClick = onOpenNewTab,
                        icon = { Icon(Icons.Default.Add, contentDescription = "New Tab") },
                    )
                }
            }

            // Content
            Row(modifier = Modifier.weight(1f)) {
                // Split View Code Panel (if active)
                if (activeTab?.filePath != null) {
                    GlassSurface(
                        modifier = Modifier.weight(1f).fillMaxHeight().padding(end = 8.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = activeTab.title,
                                style = GlassTypography.headlineSmall, // h4 -> headlineSmall
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f), modifier = Modifier.padding(vertical = 8.dp))

                            if (activeFileContent != null) {
                                SelectionContainer {
                                    LazyColumn {
                                        item {
                                            Text(
                                                text = activeFileContent,
                                                style =
                                                    GlassTypography.bodyMedium.copy(
                                                        fontFamily = FontFamily.Monospace,
                                                        fontSize = 12.sp,
                                                    ),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            } else {
                                Text(AppStrings.Message.LOADING, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                // Chat Panel
                Column(modifier = Modifier.weight(1f)) {
                    // Messages Area
                    Box(modifier = Modifier.weight(1f).padding(bottom = 16.dp)) {
                        val listState = androidx.compose.foundation.lazy.rememberLazyListState()
                        val lastMessageText = chatHistory.lastOrNull { !it.isUser }?.content ?: ""

                        LaunchedEffect(chatHistory.size, isAnswerLoading, lastMessageText.length) {
                            val itemCount = chatHistory.size + if (isAnswerLoading) 1 else 0
                            if (itemCount > 0) {
                                // Only auto-scroll if the user is already near the bottom
                                // (i.e., they haven't manually scrolled up to read past history)
                                val visibleItemsInfo = listState.layoutInfo.visibleItemsInfo
                                val lastVisibleItemIndex = visibleItemsInfo.lastOrNull()?.index ?: 0
                                // If the last visible item is the last or second-to-last item, keep scrolling down
                                if (lastVisibleItemIndex >= itemCount - 2 || listState.firstVisibleItemIndex == 0 && itemCount <= visibleItemsInfo.size) {
                                    listState.animateScrollToItem(itemCount - 1)
                                }
                            }
                        }

                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize().padding(end = 12.dp), // Padding for scrollbar
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(chatHistory) { message ->
                                ChatMessageItem(message)
                            }

                            if (isAnswerLoading) {
                                item {
                                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                                        // Load Lottie Animation
                                        var animationBytes by remember { mutableStateOf<ByteArray?>(null) }

                                        LaunchedEffect(Unit) {
                                            try {
                                                animationBytes = Res.readBytes("files/loading.json")
                                            } catch (e: Exception) {
                                                e.printStackTrace()
                                            }
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(start = 16.dp, bottom = 8.dp),
                                        ) {
                                            if (animationBytes != null) {
                                                val composition by rememberLottieComposition(
                                                    LottieCompositionSpec.JsonString(animationBytes!!.decodeToString()),
                                                )

                                                LottieAnimation(
                                                    composition = composition,
                                                    iterations = Int.MAX_VALUE,
                                                    modifier = Modifier.size(40.dp),
                                                )
                                            } else {
                                                Text(
                                                    text = "...",
                                                    style = GlassTypography.bodyLarge,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }

                                            val lastUserMessage = chatHistory.lastOrNull { it.isUser }?.content
                                            if (!lastUserMessage.isNullOrBlank()) {
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = lastUserMessage,
                                                    style = GlassTypography.bodyLarge,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        
                        // Glassmorphism Scrollbar
                        androidx.compose.runtime.CompositionLocalProvider(
                            androidx.compose.foundation.LocalScrollbarStyle provides androidx.compose.foundation.defaultScrollbarStyle().copy(
                                hoverColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                                unhoverColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(4.dp),
                                hoverDurationMillis = 300
                            )
                        ) {
                            androidx.compose.foundation.VerticalScrollbar(
                                adapter = androidx.compose.foundation.rememberScrollbarAdapter(listState),
                                modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight()
                            )
                        }
                    }

//            // Input Area
//            GlassSurface(
//                modifier = Modifier.fillMaxWidth(),
//                shape = RoundedCornerShape(16.dp)
//            ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        GlassTextField(
                            value = query,
                            onValueChange = onQueryChange,
                            placeholder = AppStrings.Label.ASK_PLACEHOLDER,
                            singleLine = false,
                            modifier =
                                Modifier.weight(1f)
                                    .heightIn(max = 200.dp)
                                    .onPreviewKeyEvent { event ->
                                        if (event.key == Key.Enter && event.type == KeyEventType.KeyDown) {
                                            if (event.isShiftPressed) {
                                                // Manually insert newline
                                                onQueryChange(query + "\n")
                                                true
                                            } else {
                                                if (query.isNotBlank()) {
                                                    onSubmitQuery(query)
                                                }
                                                true
                                            }
                                        } else {
                                            false
                                        }
                                    },
                        )

                        Spacer(Modifier.width(8.dp))

                        // Thinking Mode Toggle (Ollama-only)
                        if (showThinkingToggle) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .background(
                                        if (thinkingEnabled)
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                                        else
                                            Color.Transparent,
                                        RoundedCornerShape(20.dp)
                                    )
                                    .clickable { onThinkingToggle() }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Psychology,
                                    contentDescription = if (thinkingEnabled) "Thinking ON" else "Thinking OFF",
                                    tint = if (thinkingEnabled)
                                        MaterialTheme.colorScheme.primary
                                    else
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                    modifier = Modifier.size(26.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (thinkingEnabled) "Think: ON" else "Think: OFF",
                                    style = GlassTypography.labelSmall,
                                    color = if (thinkingEnabled)
                                        MaterialTheme.colorScheme.primary
                                    else
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                        }

                        GlassButton(
                            onClick = {
                                if (isAnswerLoading) {
                                    onStopGeneration()
                                } else if (query.isNotBlank()) {
                                    onSubmitQuery(query)
                                }
                            },
                            enabled = isAnswerLoading || query.isNotBlank(),
                        ) {
                            Icon(
                                imageVector = if (isAnswerLoading) Icons.Default.Stop else Icons.AutoMirrored.Filled.Send,
                                contentDescription = if (isAnswerLoading) "Stop" else "Send",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
    }
}

}

@Preview
@Composable
fun ChatScreenPreview() {
    ChatScreenContent(
        query = "Hello World",
        onQueryChange = {},
        isAnswerLoading = false,
        fileTree = listOf(FileNode("File1.kt", "path/1", false), FileNode("Dir", "path/2", true)),
        searchResults = emptyList(),
        searchQuery = "",
        onSearchQueryChange = {},
        tabs = emptyList(),
        activeTabId = null,
        activeFileContent = null,
        chatHistory = listOf(ChatMessage("Hi", true), ChatMessage("Hello!", false)),
        docCount = 42,
        debugLogs = listOf("Log 1", "Log 2"),
        onStartNewChat = {},
        onRefreshProjectContext = {},
        onClearHistory = {},
        onOpenFileTab = {},
        onSetActiveTab = {},
        onCloseTab = {},
        onOpenNewTab = {},
        onSubmitQuery = {},
        availableModels = listOf("deepseek-r1:14b", "deepseek-r1:8b"),
        selectedModel = "deepseek-r1:14b",
        contextSize = 2048,
        onModelChange = {},
        onContextSizeChange = {},
        onStopGeneration = {}
    )
}

@Composable
fun ChatMessageItem(message: ChatMessage) {
    GlassChatBubble(isUser = message.isUser) {
        if (message.isUser) {
            Text(
                text = message.content,
                style = GlassTypography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        } else {
            if (com.infinityai.platform.FeatureDriver.shouldEnableThinkingUi) {
                val parsed = remember(message.content) { parseThinking(message.content) }
                
                Column {
                    // Check if we are thinking or have a thought to show
                    val isThinking = parsed.thought != null
                    
                    if (isThinking) {
                        // If thought is null/empty but we detected the tag, show raw thought or placeholder
                        val thoughtText = if (parsed.thought.isNullOrBlank()) "Initializing thought process..." else parsed.thought
                        
                        // Show Thinking Block
                        ThinkingBlock(
                            thought = thoughtText, 
                            isFinished = parsed.answer.isNotBlank() // If answer started, thought is likely done
                        )

                        // Add divider if we have an answer
                        if (parsed.answer.isNotBlank()) {
                            Spacer(Modifier.height(12.dp))
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.1f),
                                thickness = 1.dp
                            )
                            Spacer(Modifier.height(12.dp))
                        }
                    }

                    if (parsed.answer.isNotBlank()) {
                        val blocks = remember(parsed.answer) { MarkdownParser.parse(parsed.answer) }
                        MarkdownDisplay(blocks)
                    } else if (!isThinking && message.content.isBlank()) {
                        // Fallback for completely empty message (waiting for first token)
                        Text(
                            text = "...",
                            style = GlassTypography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                    } else if (!isThinking) {
                        // Regular message without think tags
                        val blocks = remember(message.content) { MarkdownParser.parse(message.content) }
                        MarkdownDisplay(blocks)
                    }
                }
            } else {
                val blocks = remember(message.content) { MarkdownParser.parse(message.content) }
                MarkdownDisplay(blocks)
            }
        }
    }
}

@Composable
fun ThinkingBlock(thought: String, isFinished: Boolean) {
    var isExpanded by remember { mutableStateOf(true) }
    
    // Auto-collapse when finished? Optional. User didn't ask, but it's good UX.
    // Keeping it expanded for now as per "dropdown" which usually implies user control.

    // Simple container
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { isExpanded = !isExpanded }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Icon
            if (!isFinished) {
                 Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Thinking",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                 )
            } else {
                 Icon(
                    imageVector = Icons.Default.Checklist,
                    contentDescription = "Thought Process",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                 )
            }
            
            Spacer(Modifier.width(8.dp))
            
            Text(
                text = if (isFinished) "Thought Process" else "Thinking...",
                style = GlassTypography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            
            Icon(
                imageVector = if (isExpanded) androidx.compose.material.icons.Icons.Default.KeyboardArrowUp else androidx.compose.material.icons.Icons.Default.KeyboardArrowDown,
                contentDescription = if (isExpanded) "Collapse" else "Expand",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
        
        // Content
        androidx.compose.animation.AnimatedVisibility(visible = isExpanded) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 200.dp)
            ) {
                val scrollState = androidx.compose.foundation.rememberScrollState()
                
                // Auto-scroll to bottom while thinking
                LaunchedEffect(thought) {
                    if (!isFinished) {
                        scrollState.scrollTo(scrollState.maxValue)
                    }
                }
                
                Text(
                    text = thought,
                    style = GlassTypography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .verticalScroll(scrollState)
                )
            }
        }
    }
}

data class ThinkingContent(val thought: String?, val answer: String)

fun parseThinking(content: String): ThinkingContent {
    val startTag = "<think>"
    val endTag = "</think>"
    
    val startIndex = content.indexOf(startTag)
    if (startIndex == -1) return ThinkingContent(null, content)
    
    val endIndex = content.indexOf(endTag)
    
    if (endIndex == -1) {
        // Still thinking, no end tag yet
        val thought = content.substring(startIndex + startTag.length)
        return ThinkingContent(thought, "")
    } else {
        // Finished thinking
        val thought = content.substring(startIndex + startTag.length, endIndex)
        val answer = content.substring(endIndex + endTag.length).trimStart()
        return ThinkingContent(thought, answer)
    }
}

enum class SidebarMode {
    Files,
    History
}
