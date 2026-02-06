package com.infinityai.ui.wizard

import com.infinityai.backend.llamacpp.LlamaCppRuntime
import com.infinityai.backend.llamacpp.GenerationOptions
import com.infinityai.backend.llamacpp.TokenChunk
import com.infinityai.backend.llamacpp.DownloadProgress
import com.infinityai.backend.llamacpp.ModelLoadConfig
import com.infinityai.backend.models.ModelRegistry
import com.infinityai.backend.models.ModelDownloader
import com.infinityai.backend.models.ModelStorage
import com.infinityai.backend.embeddings.EmbeddingEngine
import com.infinityai.domain.FileEvent
import com.infinityai.ui.component.FileNode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.InternalSerializationApi
import kotlin.math.absoluteValue



@OptIn(InternalSerializationApi::class)
class WizardViewModel {
    private val scope = CoroutineScope(Dispatchers.Main)

    // Services
    private val workspaceRepository = com.infinityai.data.WorkspaceRepository()
    private val fileWatcherService = com.infinityai.service.FileWatcherService()

    // Theme State
    private val _isDarkMode = MutableStateFlow(true) // Default to Dark because its my choice
    val isDarkMode = _isDarkMode.asStateFlow()

    // Debug Logs
    private val _debugLogs = MutableStateFlow<List<String>>(emptyList())
    val debugLogs = _debugLogs.asStateFlow()

    fun log(message: String) {
        val entry = "DEBUG: $message"
        _debugLogs.value += entry
        println(entry)
    }

    fun toggleTheme() {
        _isDarkMode.value = !_isDarkMode.value
    }

    // Language State
    private val _currentLanguage = MutableStateFlow("en")
    val currentLanguage = _currentLanguage.asStateFlow()

    fun setLanguage(lang: String) {
        _currentLanguage.value = lang
        com.infinityai.ui.util.changeLanguage(lang)
    }

    // llama.cpp Runtime and Services
    private val llamaRuntime = LlamaCppRuntime()
    private val embeddingEngine = EmbeddingEngine.getInstance()
    private val modelStorage = ModelStorage()
    private val modelDownloader = ModelDownloader(modelStorage)

    // Dynamic Backend State
    private var vectorDb: com.infinityai.backend.indexing.VectorDatabase? = null
    private var indexingService: com.infinityai.backend.indexing.IndexingService? = null
    private var currentWorkspace: com.infinityai.domain.ProjectWorkspace? = null

    // Model State (must be declared before init block)
    private val _availableModels = MutableStateFlow<List<ModelOption>>(emptyList())
    val availableModels: List<ModelOption> get() = _availableModels.value

    private val _selectedChatModel = MutableStateFlow("qwen2.5-coder-14b-q4")
    val selectedChatModel = _selectedChatModel.asStateFlow()
    
    private val _contextWindowSize = MutableStateFlow(14592) // Default context window (14.5K)
    val contextWindowSize = _contextWindowSize.asStateFlow()

    private val _currentStep = MutableStateFlow(WizardStep.Welcome)
    val currentStep = _currentStep.asStateFlow()

    // Workspace State
    private val _workspaces = MutableStateFlow<List<com.infinityai.domain.ProjectWorkspace>>(emptyList())
    val workspaces = _workspaces.asStateFlow()

    init {
        scope.launch(Dispatchers.IO) {
            _workspaces.value = workspaceRepository.getWorkspaces().sortedByDescending { it.lastOpened }
            
            // Initialize embedding engine
            embeddingEngine.initialize()
        }

        // Initialize available models from registry
        updateAvailableModelsWithDownloadStatus()

        // Listen to File Events
        scope.launch(Dispatchers.IO) {
            fileWatcherService.events.collect { event ->
                handleFileEvent(event)
            }
        }

        // React to file index changes to rebuild tree
        scope.launch {
            _indexedFiles.collect {
                updateFileTree()
            }
        }
    }

    fun nextStep() {
        when (_currentStep.value) {
            WizardStep.Welcome -> {
                _currentStep.value = WizardStep.ModelSelection
                updateAvailableModelsWithDownloadStatus()
            }
            WizardStep.ModelSelection -> {
                // Check if selected model is downloaded
                val selected = _selectedChatModel.value
                if (modelStorage.isModelDownloaded(selected) && modelStorage.isModelDownloaded("nomic-embed-text-v1.5")) {
                    _currentStep.value = WizardStep.ProjectSelection
                } else {
                    _currentStep.value = WizardStep.ModelDownload
                    startModelDownload()
                }
            }
            WizardStep.ModelDownload -> _currentStep.value = WizardStep.ProjectSelection
            else -> {}
        }
    }

    fun setChatModel(modelId: String) {
        _selectedChatModel.value = modelId
        updateAvailableModelsWithDownloadStatus()
    }
    
    fun setContextWindowSize(size: Int) {
        _contextWindowSize.value = size
    }
    
    private fun updateAvailableModelsWithDownloadStatus() {
        val updatedModels = ModelRegistry.getChatModels().map { modelInfo ->
            ModelOption(
                id = modelInfo.id,
                name = modelInfo.displayName,
                description = modelInfo.description,
                size = modelInfo.size,
                recommendedFor = modelInfo.recommendedFor,
                licenseName = modelInfo.licenseName,
                licenseDescription = modelInfo.licenseDescription,
                requiredRamGb = modelInfo.requiredRamGb,
                contextSize = modelInfo.contextSize,
                isDownloaded = modelStorage.isModelDownloaded(modelInfo.id)
            )
        }
        _availableModels.value = updatedModels
    }
    


    // Download Progress (now for GGUF download)
    private val _downloadProgress = MutableStateFlow<DownloadProgress>(DownloadProgress.Idle)
    val downloadProgress = _downloadProgress.asStateFlow()

    private fun startModelDownload() {
        scope.launch {
            val chatModel = _selectedChatModel.value
            val embeddingModel = "nomic-embed-text-v1.5"
            
            try {
                // Download chat model
                modelDownloader.downloadModel(chatModel).collect { progress ->
                    _downloadProgress.value = progress
                    log("Download progress: $progress")
                }
                
                // Download embedding model (if not already downloaded)
                if (!modelStorage.isModelDownloaded(embeddingModel)) {
                    modelDownloader.downloadModel(embeddingModel).collect { progress ->
                        _downloadProgress.value = progress
                        log("Embedding download progress: $progress")
                    }
                }
                
                log("All models downloaded successfully")
            } catch (e: Exception) {
                log("Error downloading models: ${e.message}")
                _downloadProgress.value = DownloadProgress.Error(
                    message = "Download failed: ${e.message}",
                    canRetry = true
                )
            }
        }
    }

    fun retryModelDownload() {
        _downloadProgress.value = DownloadProgress.Idle
        startModelDownload()
    }

    fun cancelModelDownload() {
        _currentStep.value = WizardStep.ModelSelection
        _downloadProgress.value = DownloadProgress.Idle
    }

    // --- Search & Tree ---
    private val _fileTree = MutableStateFlow<List<FileNode>>(emptyList())
    val fileTree = _fileTree.asStateFlow()

    // Flat list for search results
    private val _searchResults = MutableStateFlow<List<FileNode>>(emptyList())
    val searchResults = _searchResults.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    // --- Tabbed Chat State ---
    private val _tabs = MutableStateFlow(listOf(ChatTab("default", "New Chat")))
    val tabs = _tabs.asStateFlow()

    private val _activeTabId = MutableStateFlow("default")
    val activeTabId = _activeTabId.asStateFlow()

    // Derived state for UI convenience
    private val _activeFileContent = MutableStateFlow<String?>(null)
    val activeFileContent = _activeFileContent.asStateFlow()

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
        updateFileTree()
    }

    // Match Scoring for Search
    private fun calculateMatchScore(
        query: String,
        target: String,
    ): Int {
        if (query.isBlank()) return 0
        val q = query.lowercase()
        val t = target.lowercase()

        if (q == t) return 100
        if (t.startsWith(q)) return 90
        // Word boundary match (e.g. "pdf" matches "PdfUtility")
        if (t.contains("_$q") || t.contains(" $q") || (t.contains(q) && t[t.indexOf(q)].isUpperCase())) return 80
        if (t.contains(q)) return 70
        if (subsequenceMatch(q, t)) return 50
        return 0
    }

    // Subsequence Match: "pt" matches "PlatformStorage"
    private fun subsequenceMatch(
        query: String,
        target: String,
    ): Boolean {
        if (query.isBlank()) return true
        var queryIdx = 0
        var targetIdx = 0
        val q = query.lowercase()
        val t = target.lowercase()

        while (queryIdx < q.length && targetIdx < t.length) {
            if (q[queryIdx] == t[targetIdx]) {
                queryIdx++
            }
            targetIdx++
        }
        return queryIdx == q.length
    }

    private fun updateFileTree() {
        val allFiles = _indexedFiles.value
        val query = _searchQuery.value

        if (query.isNotBlank()) {
            // Search Mode: Scored Flat list
            val scored =
                allFiles.map { path ->
                    val name = path.replace("\\", "/").split("/").last()
                    val score = calculateMatchScore(query, name)
                    Triple(path, name, score)
                }.filter { it.third > 0 }

            // Sort: Score Descending, then Name Ascending, then shorter length preferred
            _searchResults.value =
                scored.sortedWith(
                    compareByDescending<Triple<String, String, Int>> { it.third }
                        .thenBy { it.second.length }
                        .thenBy { it.second },
                ).map {
                    FileNode(it.second, it.first, false)
                }
        } else {
            _searchResults.value = emptyList()
            _fileTree.value = buildTree(allFiles)
        }
    }

    private fun buildTree(paths: List<String>): List<FileNode> {
        // Root logic: Find the common project root
        val rootPath = currentWorkspace?.rootPath ?: return emptyList()
        val rootName = currentWorkspace?.name ?: "Project"
        val isSingleFile = com.infinityai.platform.PlatformStorage.isFile(rootPath)

        class MutableNode(val name: String, var path: String, val isDir: Boolean) {
            val children = mutableMapOf<String, MutableNode>()
        }

        // Context: 'isDir' arg for RootNode
        val rootNode = MutableNode(rootName, rootPath, !isSingleFile)

        if (isSingleFile) {
            // If it's a single file, we just return the root node as the file
             return listOf(
                FileNode(
                    name = rootNode.name,
                    path = rootNode.path,
                    isDirectory = false,
                    children = emptyList(),
                    isExpanded = false
                )
            )
        }

        paths.forEach { fullPath ->
            if (fullPath == rootPath) return@forEach // Skip root itself if listed

            // Basic relativity check - simple string replacement for now
            // Ideally use Path.relativize logic but we are in commonMain
            // normalize separators
            val f = fullPath.replace("\\", "/")
            val r = rootPath.replace("\\", "/")

            if (f.startsWith(r)) {
                val relative = f.removePrefix(r).trimStart('/')
                val segments = relative.split("/").filter { it.isNotEmpty() }

                var current = rootNode
                segments.forEachIndexed { index, segment ->
                    val isLast = index == segments.size - 1
                    val existing = current.children[segment]
                    if (existing == null) {
                        val newNode = MutableNode(segment, if (isLast) fullPath else "", !isLast)
                        current.children[segment] = newNode
                        current = newNode
                    } else {
                        current = existing
                        // If we found a node that was previously implicit (dir) but now is explicit file?
                        // Unlikely in file system. But we should update path if it was empty (implicit dir)
                        if (isLast) current.path = fullPath
                    }
                }
            }
        }

        fun convert(node: MutableNode): FileNode {
            val childrenNodes =
                node.children.values
                    .sortedWith(compareBy({ !it.isDir }, { it.name }))
                    .map { convert(it) }

            return FileNode(
                name = node.name,
                path = node.path,
                isDirectory = node.isDir,
                children = childrenNodes,
                isExpanded = true, // Auto-expand root
            )
        }

        return listOf(convert(rootNode))
    }

    fun openFileTab(path: String) {
        val filename = path.replace("\\", "/").split("/").last()

        // Check if already open
        val existing = _tabs.value.find { it.filePath == path }
        if (existing != null) {
            _activeTabId.value = existing.id
            _currentStep.value = WizardStep.Chat
            return
        }

        // Create new tab
        val newTabId = path.hashCode().absoluteValue.toString() // Stable ID
        // Load content
        scope.launch(Dispatchers.IO) {
            val content = com.infinityai.platform.PlatformStorage.readText(path)
            log("Loaded file content for $filename")
            _activeFileContent.value = content
        }

        val newTab = ChatTab(newTabId, filename, path)
        _tabs.value += newTab
        _activeTabId.value = newTabId
        _currentStep.value = WizardStep.Chat
    }

    fun openNewTab() {
        val newId = com.infinityai.platform.PlatformStorage.getCurrentTimeMillis().toString()
        val newTab = ChatTab(newId, "New Chat")
        _tabs.value += newTab
        _activeTabId.value = newId
        _activeFileContent.value = null // No file
    }

    fun closeTab(tabId: String) {
        val currentTabs = _tabs.value.toMutableList()
        currentTabs.removeAll { it.id == tabId }

        if (currentTabs.isEmpty()) {
            // "if user close the only open single chat then open new empty chat"
            val newId = com.infinityai.platform.PlatformStorage.getCurrentTimeMillis().toString()
            currentTabs.add(ChatTab(newId, "New Chat"))
            _activeTabId.value = newId
            _activeFileContent.value = null
        } else {
            // If we closed the active one, switch to last
            if (_activeTabId.value == tabId) {
                val last = currentTabs.last()
                _activeTabId.value = last.id
                // Load content if file tab
                if (last.filePath != null) {
                    scope.launch(Dispatchers.IO) {
                        _activeFileContent.value = com.infinityai.platform.PlatformStorage.readText(last.filePath)
                    }
                } else {
                    _activeFileContent.value = null
                }
            }
        }
        _tabs.value = currentTabs
    }

    fun setActiveTab(tabId: String) {
        _activeTabId.value = tabId
        val tab = _tabs.value.find { it.id == tabId }
        if (tab?.filePath != null) {
            scope.launch(Dispatchers.IO) {
                _activeFileContent.value = com.infinityai.platform.PlatformStorage.readText(tab.filePath)
            }
        } else {
            _activeFileContent.value = null
        }
    }

    private val _indexedFiles = MutableStateFlow<List<String>>(emptyList())
    val indexedFiles = _indexedFiles.asStateFlow()

    // Indexing State
    sealed class IndexingUiState {
        object Idle : IndexingUiState()

        data class Progress(val indexed: Int, val total: Int, val currentFile: String) : IndexingUiState()

        object Completed : IndexingUiState()

        data class Error(val message: String) : IndexingUiState()
    }

    private val _indexingState = MutableStateFlow<IndexingUiState>(IndexingUiState.Idle)
    val indexingState = _indexingState.asStateFlow()

    private val _docCount = MutableStateFlow(0)
    val docCount = _docCount.asStateFlow()

    // Select or Open Project
    fun selectProject(path: String) {
        scope.launch(Dispatchers.IO) {
            val id = path.hashCode().absoluteValue.toString() // Stable-ish ID
            val existing = workspaceRepository.getWorkspaceById(id)

            // Setup DB Path
            val appDir = com.infinityai.platform.PlatformStorage.getAppDataDir()
            val dbName = "db_$id.json"
            val dbPath = if (appDir.endsWith("/") || appDir.endsWith("\\")) "${appDir}$dbName" else "$appDir/$dbName"

            // Initialize Backend for this project
            val newVectorDb = com.infinityai.backend.indexing.VectorDatabase(dbPath)
            vectorDb = newVectorDb
            indexingService = com.infinityai.backend.indexing.IndexingService(embeddingEngine, newVectorDb) { msg -> log(msg) }

            if (existing != null) {
                // Reuse Logic
                log("Opening existing workspace: ${existing.name}")
                currentWorkspace = existing.copy(lastOpened = com.infinityai.platform.PlatformStorage.getCurrentTimeMillis())
                workspaceRepository.saveWorkspace(currentWorkspace!!)
                _workspaces.value = workspaceRepository.getWorkspaces().sortedByDescending { it.lastOpened }

                // Load DB
                newVectorDb.load()
                val count = newVectorDb.count()
                _docCount.value = count
                _indexedFiles.value = newVectorDb.listFiles()

                if (count == 0) {
                    log("Existing workspace has 0 indexed files. Starting initial index.")
                    startIndexingProcess(path)
                } else {
                    log("Loaded existing index with $count documents")
                    
                    // Update file tree from indexed files
                    updateFileTree()
                    
                    // Start Watching
                    fileWatcherService.startWatching(path)

                    // Go directly to Chat
                    _currentStep.value = WizardStep.Chat
                }
            } else {
                // New Project Logic
                log("Creating new workspace for: $path")
                val workspace =
                    com.infinityai.domain.ProjectWorkspace(
                        id = id,
                        name = path.replace("\\", "/").split("/").last(),
                        rootPath = path,
                        embeddingDbPath = dbPath,
                        lastOpened = com.infinityai.platform.PlatformStorage.getCurrentTimeMillis(),
                        lastIndexed = 0,
                    )
                currentWorkspace = workspace
                workspaceRepository.saveWorkspace(workspace)
                _workspaces.value = workspaceRepository.getWorkspaces().sortedByDescending { it.lastOpened }

                // Start Indexing
                startIndexingProcess(path)
            }
        }
    }

    fun openPath(path: String) {
        if (com.infinityai.platform.PlatformStorage.isFile(path)) {
            selectFile(path)
        } else {
            selectProject(path)
        }
    }

    // Single File Selection
    fun selectFile(path: String) {
        scope.launch(Dispatchers.IO) {
            val id = path.hashCode().absoluteValue.toString() // Stable-ish ID
            val fileName = path.replace("\\", "/").split("/").last()

            // Setup DB Path
            val appDir = com.infinityai.platform.PlatformStorage.getAppDataDir()
            val dbName = "db_file_$id.json"
            val dbPath = if (appDir.endsWith("/") || appDir.endsWith("\\")) "${appDir}$dbName" else "$appDir/$dbName"

            // Initialize Backend for this file
            val newVectorDb = com.infinityai.backend.indexing.VectorDatabase(dbPath)
            vectorDb = newVectorDb
            indexingService = com.infinityai.backend.indexing.IndexingService(embeddingEngine, newVectorDb) { msg -> log(msg) }

            // Create (or overwrite) workspace for this file selection
            // We treat it as a "project" but with a single file
            log("Opening single file workspace: $fileName")
            val workspace = com.infinityai.domain.ProjectWorkspace(
                id = id,
                name = fileName, // Name is filename
                rootPath = path, // Root is file path
                embeddingDbPath = dbPath,
                lastOpened = com.infinityai.platform.PlatformStorage.getCurrentTimeMillis(),
                lastIndexed = 0
            )

            currentWorkspace = workspace
            workspaceRepository.saveWorkspace(workspace)
            _workspaces.value = workspaceRepository.getWorkspaces().sortedByDescending { it.lastOpened }

             // Load DB
             newVectorDb.load()
             val count = newVectorDb.count()
             _docCount.value = count
             _indexedFiles.value = newVectorDb.listFiles()
 
             if (count == 0) {
                 log("Single file workspace has 0 indexed files. Forcing index.")
                 startIndexingProcess(path)
             } else {
                 // Go directly to Chat
                 _currentStep.value = WizardStep.Chat
             }
             
             // Auto-open the file tab
             openFileTab(path)
        }
    }

    private suspend fun startIndexingProcess(path: String) {
        _currentStep.value = WizardStep.Indexing
        val accumulatedFiles = mutableListOf<String>()

        indexingService?.startIndexing(path)?.collect { status ->
            when (status) {
                is com.infinityai.backend.indexing.IndexingStatus.Progress -> {
                    _indexingState.value =
                        IndexingUiState.Progress(
                            status.filesIndexed,
                            status.totalFiles,
                            status.currentFile,
                        )
                    if (status.currentFile.isNotEmpty()) {
                        accumulatedFiles.add(status.currentFile)
                    }
                }
                is com.infinityai.backend.indexing.IndexingStatus.Completed -> {
                    _indexingState.value = IndexingUiState.Completed
                    _indexedFiles.value = accumulatedFiles
                    _docCount.value = vectorDb?.count() ?: 0

                    // Update workspace metadata
                    currentWorkspace = currentWorkspace?.copy(lastIndexed = com.infinityai.platform.PlatformStorage.getCurrentTimeMillis())
                    if (currentWorkspace != null) {
                        workspaceRepository.saveWorkspace(currentWorkspace!!)
                    }

                    // Start Watching after indexing
                    fileWatcherService.startWatching(path)
                }
                is com.infinityai.backend.indexing.IndexingStatus.Error -> {
                    _indexingState.value = IndexingUiState.Error(status.message)
                }
            }
        }
    }

    // Handlers
    private fun handleFileEvent(event: FileEvent) {
        scope.launch(Dispatchers.IO) {
            log("File Event: $event")
            val service = indexingService ?: return@launch
            when (event) {
                is FileEvent.Created,
                is FileEvent.Modified,
                -> {
                    val path = if (event is FileEvent.Created) event.path else (event as FileEvent.Modified).path
                    log("TODO: Incremental index for $path")
                }
                is FileEvent.Deleted -> {
                    log("TODO: Remove index for ${event.path}")
                }
            }
        }
    }

    fun startNewChat() {
        _chatHistory.value = emptyList()
    }

    fun refreshProjectContext() {
        val path = currentWorkspace?.rootPath
        if (path != null) {
            log("Manual refresh triggered for $path")
            fileWatcherService.manualScan(path)
        }
    }

    fun clearHistory(resetDb: Boolean) {
        // 1. Clear Chat History (for active tab or all?)
        // "clear history of project" -> implies all chats for this project workspace?
        // Current implementation: _chatHistory is legacy? Now we have Tabs.
        // We should clear messages in ALL tabs or just active?
        // "History of project" implies everything.
        // Let's reset tabs to default state.
        val defaultId = com.infinityai.platform.PlatformStorage.getCurrentTimeMillis().toString()
        _tabs.value = listOf(ChatTab(defaultId, "New Chat"))
        _activeTabId.value = defaultId
        _activeFileContent.value = null

        // 2. Clear DB if requested
        if (resetDb) {
            log("Clearing Vector Database and Index...")
            vectorDb?.clear()
            _docCount.value = 0
            _indexedFiles.value = emptyList()
            _searchResults.value = emptyList()
            _fileTree.value = emptyList()
            
            // Update workspace metadata
            currentWorkspace = currentWorkspace?.copy(lastIndexed = 0)
            if (currentWorkspace != null) {
                workspaceRepository.saveWorkspace(currentWorkspace!!)
            }
            log("Project memory reset complete.")
        } else {
            log("Chat history cleared.")
        }
    }

    // Chat State
    private val _chatHistory = MutableStateFlow<List<ChatMessage>>(emptyList())
    val chatHistory = _chatHistory.asStateFlow()

    private val _isAnswerLoading = MutableStateFlow(false)
    val isAnswerLoading = _isAnswerLoading.asStateFlow()

    fun navigateToChat() {
        _currentStep.value = WizardStep.Chat
    }

    fun submitQuery(query: String) {
        val userMsg = ChatMessage(query, true)
        val tabId = _activeTabId.value

        // Append to active tab
        val currentTabs = _tabs.value.toMutableList()
        val index = currentTabs.indexOfFirst { it.id == tabId }

        if (index != -1) {
            val updatedMsgs = currentTabs[index].messages + userMsg
            currentTabs[index] = currentTabs[index].copy(messages = updatedMsgs)
            _tabs.value = currentTabs
        }

        _isAnswerLoading.value = true
        internalSubmitQuery(query)
    }

    private fun internalSubmitQuery(query: String) {
        scope.launch {
            try {
                log("--- New Request ---")
                log("Query: '$query'")

                // 1. Generate embedding using llama.cpp
                val queryEmbedding = embeddingEngine.generateEmbedding(query)

                // 2. Determine Context based on Mode
                val contextText: String
                val tabId = _activeTabId.value
                val activeTab = _tabs.value.find { it.id == tabId }

                if (activeTab?.filePath != null) {
                    // --- Code Chat Mode (File Tab) ---
                    log("Mode: Single File (${activeTab.filePath})")
                    val fileContext =
                        """
                        <context_file path="${activeTab.filePath}">
                        ${_activeFileContent.value}
                        </context_file>
                        """.trimIndent()

                    // Add related docs?
                    val relatedDocs = vectorDb?.search(queryEmbedding, limit = 5) ?: emptyList()
                    log("Retrieved ${relatedDocs.size} related chunks.")

                    val relatedContext =
                        relatedDocs.joinToString("\n") {
                            if (it.filePath != activeTab.filePath) {
                                """
                                <related_file path="${it.filePath}">
                                ${it.content}
                                </related_file>
                                """.trimIndent()
                            } else {
                                ""
                            }
                        }

                    contextText = "$fileContext\n$relatedContext"
                } else {
                    // --- Standard Chat Mode ---
                    log("Mode: Project Search")
                    val contextDocs = vectorDb?.search(queryEmbedding, limit = 20) ?: emptyList()
                    log("Retrieved ${contextDocs.size} context chunks.")

                    contextText =
                        contextDocs.joinToString("\n") {
                            """
                            <context_file path="${it.filePath}">
                            ${it.content}
                            </context_file>
                            """.trimIndent()
                        }
                }

                log("Context Length: ${contextText.length} chars")

                val tab = _tabs.value.find { it.id == tabId }
                val messages = tab?.messages ?: emptyList()
                val historyStr =
                    messages.takeLast(10).joinToString("\n") { msg ->
                        if (msg.isUser) "User: ${msg.content}" else "Assistant: ${msg.content}"
                    }

                val prompt =
                    """
                    <system>
                    You are an expert Senior Software Engineer and coding assistant designed to help with a large codebase.
                    I will provide you with RELEVANT CODE CONTEXT from the project and the CONVERSATION HISTORY.
                    
                    Instructions:
                    1. ANALYZE the provided <context_file> blocks and the User's Query.
                    2. THINK STEP-BY-STEP. Break down your reasoning logically before providing the final answer.
                    3. COMPREHENSIVE ANSWER: Provide detailed explanations, not just brief summaries.
                    4. CITATIONS: When using information from a file, you MUST cite the file name.
                    5. CODE: If providing code snippets, explain exactly how they work and where they fit.
                    6. LIMITATIONS: If the context is insufficient, state clearly what is missing and ask for clarification. Do not hallucinate code.
                    7. FORMATTING: Use Markdown headers, bullet points, and code blocks to make your answer easy to read.
                    </system>

                    <code_context>
                    $contextText
                    </code_context>
                    
                    <history>
                    $historyStr
                    </history>
                    
                    <user_query>
                    $query
                    </user_query>
                    """.trimIndent()

                // Tokens Estimate (Roughly 4 chars per token)
                val estTokens = prompt.length / 4
                log("Est. Prompt Tokens: ~$estTokens")
//                log("Prompt Preview: ${prompt.take(100).replace("\n", " ")}...")

                // 4. Generate answer using llama.cpp
                val chatModel = _selectedChatModel.value
                val contextSize = _contextWindowSize.value
                log("Sending request to llama.cpp ($chatModel) with ctx=$contextSize...")
                
                val options = GenerationOptions(
                    temperature = 0.7f,
                    topP = 0.9f,
                    maxTokens = 4096
                )

                // Load model if not already loaded
                val modelPath = modelStorage.getModelPath(chatModel)
                val modelConfig = ModelLoadConfig(
                    modelPath = modelPath,
                    contextSize = contextSize,
                    gpuLayers = -1 // Auto-detect
                )
                
                if (!llamaRuntime.isModelLoaded()) {
                    log("Loading model into llama.cpp runtime...")
                    llamaRuntime.loadModel(modelConfig)
                }
                
                // Stream response using llama.cpp
                var isFirstChunk = true
                var accumulatedThinking = ""
                var accumulatedResponse = ""
                
                llamaRuntime.generateStream(prompt, options).collect { tokenChunk ->
                    if (isFirstChunk) {
                        log("Stream started.")
                        isFirstChunk = false
                        
                        // Add initial empty AI message
                        val currentTabs = _tabs.value.toMutableList()
                        val index = currentTabs.indexOfFirst { it.id == tabId }
                        if (index != -1) {
                            val initialMsg = ChatMessage("", false, com.infinityai.platform.PlatformStorage.getCurrentTimeMillis())
                            val updatedMsgs = currentTabs[index].messages + initialMsg
                            currentTabs[index] = currentTabs[index].copy(messages = updatedMsgs)
                             _tabs.value = currentTabs
                        }
                    }
                    
                    // Parse token chunk (llama.cpp format)
                    if (tokenChunk.isThinking) {
                        accumulatedThinking += tokenChunk.text
                        log("Rx Thinking chunk: ${tokenChunk.text.length} chars")
                    } else {
                        accumulatedResponse += tokenChunk.text
                    }
                    
                    // Reconstruct content with standard format for UI parsing
                    val displayContent = if (accumulatedThinking.isNotEmpty()) {
                        "<think>$accumulatedThinking</think>\n$accumulatedResponse"
                    } else {
                        accumulatedResponse
                    }
                    
                    // Update the last message (which is the AI response we just added)
                    val liveTabs = _tabs.value.toMutableList()
                    val liveIndex = liveTabs.indexOfFirst { it.id == tabId }
                    if (liveIndex != -1) {
                        val msgs = liveTabs[liveIndex].messages.toMutableList()
                        if (msgs.isNotEmpty() && !msgs.last().isUser) {
                            msgs[msgs.lastIndex] = msgs.last().copy(content = displayContent)
                            liveTabs[liveIndex] = liveTabs[liveIndex].copy(messages = msgs)
                            _tabs.value = liveTabs
                        }
                    }
                }
                log("Stream completed. Thinking: ${accumulatedThinking.length}, Response: ${accumulatedResponse.length}")
                
                if (accumulatedResponse.isBlank() && accumulatedThinking.isBlank()) {
                     // Fallback for empty response
                     val errorMsg = "⚠️ No response received from Ollama. The model might be failing or the context is too large."
                     val liveTabs = _tabs.value.toMutableList()
                     val liveIndex = liveTabs.indexOfFirst { it.id == tabId }
                     if (liveIndex != -1) {
                        val msgs = liveTabs[liveIndex].messages.toMutableList()
                        if (msgs.isNotEmpty() && !msgs.last().isUser) {
                            msgs[msgs.lastIndex] = msgs.last().copy(content = errorMsg)
                            liveTabs[liveIndex] = liveTabs[liveIndex].copy(messages = msgs)
                            _tabs.value = liveTabs
                        }
                    }
                }

                log("Response complete (${accumulatedResponse.length} chars).")
            } catch (e: Exception) {
                // handle error
                log("Error generating response: ${e.stackTraceToString()}")
            } finally {
                _isAnswerLoading.value = false
            }
        }
    }

    /**
     * Called when the application is shutting down.
     * Cleans up resources, stops processes, and saves state.
     */
    suspend fun cleanup() {
        log("App shutdown initiated. Cleaning up resources...")
        
        try {
            // Unload chat model
            if (llamaRuntime.isModelLoaded()) {
                log("Unloading chat model...")
                llamaRuntime.unloadModel()
            }
            
            // Shutdown embedding engine
            log("Shutting down embedding engine...")
            embeddingEngine.shutdown()
            
            log("Cleanup complete.")
        } catch (e: Exception) {
            log("Error during cleanup: ${e.message}")
            e.printStackTrace()
        }
    }
}

data class ChatMessage(val content: String, val isUser: Boolean, val timestamp: Long = 0)

data class ChatTab(
    val id: String,
    val title: String,
    val filePath: String? = null,
    val messages: List<ChatMessage> = emptyList(),
)
