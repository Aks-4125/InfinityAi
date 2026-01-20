package com.infinityai.ui.wizard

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
import androidx.compose.material.Divider
import androidx.compose.material.Icon
import androidx.compose.material.ScrollableTabRow
import androidx.compose.material.Tab
import androidx.compose.material.TabRowDefaults
import androidx.compose.material.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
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
import androidx.compose.ui.input.key.type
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
import com.infinityai.ui.theme.GlassTextPrimary
import com.infinityai.ui.theme.GlassTextSecondary
import com.infinityai.ui.theme.GlassTypography
import com.infinityai.ui.util.MarkdownDisplay
import com.infinityai.ui.util.MarkdownParser
import infinityai.composeapp.generated.resources.Res
import io.github.alexzhirkevich.compottie.LottieAnimation
import io.github.alexzhirkevich.compottie.LottieCompositionSpec
import io.github.alexzhirkevich.compottie.rememberLottieComposition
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
) {
    val activeTab = tabs.find { it.id == activeTabId }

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
                GlassButton(
                    onClick = onStartNewChat,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = GlassTextPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("New Chat", style = GlassTypography.button)
                    }
                }

                Spacer(Modifier.height(24.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Project Explorer",
                        style = GlassTypography.h3,
                        color = GlassTextPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    androidx.compose.material.IconButton(onClick = onRefreshProjectContext) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh Context",
                            tint = com.infinityai.ui.theme.GlassAccent,
                        )
                    }
                    androidx.compose.material.IconButton(onClick = onClearHistory) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Reset Project",
                            tint = com.infinityai.ui.theme.GlassStateError,
                        )
                    }
                }

                Text(
                    text = "Indexed Chunks: $docCount",
                    style = GlassTypography.caption,
                    color = GlassTextSecondary,
                )

                Spacer(Modifier.height(16.dp))
                Divider(color = GlassTextSecondary.copy(alpha = 0.2f))
                Spacer(Modifier.height(16.dp))

                // Search Bar
                GlassTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = "Search files...",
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
                                    tint = GlassTextSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = node.name,
                                    style = GlassTypography.body2,
                                    color = GlassTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                if (com.infinityai.platform.FeatureDriver.shouldEnableDebugUi) {
                    Spacer(Modifier.height(16.dp))
                    Divider(color = GlassTextSecondary.copy(alpha = 0.2f))
                    Spacer(Modifier.height(8.dp))

                    // Debug Logs
                    Text("Debug Logs", style = GlassTypography.button, color = GlassTextSecondary)
                    LazyColumn(modifier = Modifier.height(150.dp).fillMaxWidth()) {
                        items(debugLogs.takeLast(20).reversed()) { log ->
                            Text(
                                text = log,
                                style = GlassTypography.body2.copy(fontSize = 10.sp),
                                color = GlassTextSecondary.copy(alpha = 0.7f),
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
                    backgroundColor = Color.Transparent,
                    contentColor = GlassTextPrimary,
                    edgePadding = 0.dp,
                    indicator = { tabPositions ->
                        val index = tabs.indexOfFirst { it.id == activeTabId }.takeIf { it != -1 } ?: 0
                        if (index < tabPositions.size) {
                            TabRowDefaults.Indicator(
                                Modifier.tabIndicatorOffset(tabPositions[index]),
                                color = com.infinityai.ui.theme.GlassAccent,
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
                                        tint = GlassTextSecondary,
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
                                style = GlassTypography.h4,
                                color = GlassTextPrimary,
                            )
                            Divider(color = GlassTextSecondary.copy(alpha = 0.2f), modifier = Modifier.padding(vertical = 8.dp))

                            if (activeFileContent != null) {
                                SelectionContainer {
                                    LazyColumn {
                                        item {
                                            Text(
                                                text = activeFileContent,
                                                style =
                                                    GlassTypography.body2.copy(
                                                        fontFamily = FontFamily.Monospace,
                                                        fontSize = 12.sp,
                                                    ),
                                                color = GlassTextSecondary,
                                            )
                                        }
                                    }
                                }
                            } else {
                                Text("Loading...", color = GlassTextSecondary)
                            }
                        }
                    }
                }

                // Chat Panel
                Column(modifier = Modifier.weight(1f)) {
                    // Messages Area
                    Box(modifier = Modifier.weight(1f).padding(bottom = 16.dp)) {
                        val listState = androidx.compose.foundation.lazy.rememberLazyListState()

                        LaunchedEffect(chatHistory.size, isAnswerLoading) {
                            if (chatHistory.isNotEmpty() || isAnswerLoading) {
                                // Scroll to the very bottom (history + loading item)
                                // We use a safe massive index or count
                                listState.animateScrollToItem(Int.MAX_VALUE)
                            }
                        }

                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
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
                                                    style = GlassTypography.body1,
                                                    color = GlassTextSecondary,
                                                )
                                            }

                                            val lastUserMessage = chatHistory.lastOrNull { it.isUser }?.content
                                            if (!lastUserMessage.isNullOrBlank()) {
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    text = lastUserMessage,
                                                    style = GlassTypography.body1,
                                                    color = GlassTextSecondary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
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
                            placeholder = "Ask about your code...",
                            modifier =
                                Modifier.weight(1f)
                                    .onKeyEvent { event ->
                                        if (event.type == KeyEventType.KeyUp && event.key == Key.Enter && !event.isShiftPressed) {
                                            if (query.isNotBlank()) {
                                                onSubmitQuery(query)
                                            }
                                            true
                                        } else {
                                            false
                                        }
                                    },
                        )

                        Spacer(Modifier.width(8.dp))

                        GlassButton(
                            onClick = {
                                if (query.isNotBlank()) {
                                    onSubmitQuery(query)
                                }
                            },
                            enabled = !isAnswerLoading && query.isNotBlank(),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send",
                                tint = GlassTextPrimary,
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
    )
}

@Composable
fun ChatMessageItem(message: ChatMessage) {
    GlassChatBubble(isUser = message.isUser) {
        if (message.isUser) {
            Text(
                text = message.content,
                style = GlassTypography.body1,
                color = GlassTextPrimary,
            )
        } else {
            val blocks = remember(message.content) { MarkdownParser.parse(message.content) }
            MarkdownDisplay(blocks)
        }
    }
}
