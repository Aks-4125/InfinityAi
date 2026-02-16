package com.infinityai.ui.wizard

import com.infinityai.backend.OllamaClient
import com.infinityai.backend.OllamaManager
import com.infinityai.backend.indexing.IndexingService
import com.infinityai.backend.indexing.IndexingStatus
import com.infinityai.backend.indexing.VectorDatabase
import com.infinityai.domain.FileEvent
import com.infinityai.ui.component.FileNode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.InternalSerializationApi
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonObject
import kotlin.math.absoluteValue
import kotlin.math.pow
import com.infinityai.common.AppStrings
import com.infinityai.common.AppConstants
import com.infinityai.domain.ProjectWorkspace
import com.infinityai.platform.PlatformStorage
import kotlinx.coroutines.Job
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
// Cloud Reasoning Architecture
import com.infinityai.domain.*
import com.infinityai.prompt.PromptRenderer
import com.infinityai.reasoning.*
import com.infinityai.orchestration.*
import com.infinityai.retrieval.HybridRetriever
import com.infinityai.reasoning.GitHubModelsBackend
import com.infinityai.config.AppConfig
import com.infinityai.config.BackendType
import com.infinityai.config.ModelDefaults
import com.infinityai.prompt.ConversationTurn
import com.infinityai.prompt.QueryMode


@OptIn(InternalSerializationApi::class)
class WizardViewModel {
    private val scope = CoroutineScope(Dispatchers.Main)

    // Services
    private val workspaceRepository = com.infinityai.data.WorkspaceRepository()
    
    // Config Imports
    // import com.infinityai.common.AppStrings // Added via package import or direct usage if I add import line

    private val fileWatcherService = com.infinityai.service.FileWatcherService()

    // Theme State
    private val _isDarkMode = MutableStateFlow(true) // Default to Light
    val isDarkMode = _isDarkMode.asStateFlow()

    // Debug Logs
    private val _debugLogs = MutableStateFlow<List<String>>(emptyList())
    val debugLogs = _debugLogs.asStateFlow()

    fun log(message: String) {
        val entry = "DEBUG: $message"
        _debugLogs.value += entry
        println(entry)
        System.out.flush() // Force immediate output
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

    private val ollamaManager = OllamaManager()
    private val ollamaClient = OllamaClient()
    // Config — must be declared before fields that reference it
    private var appConfig: AppConfig = AppConfig()
    // CopilotBackend removed - using GitHubModelsBackend for GitHub ecosystem
    private var githubModelsBackend: GitHubModelsBackend? = null

    // Cloud Reasoning Architecture
    // These are re-created in loadAndApplyConfig with config-driven model names
    private var ollamaBackend = OllamaBackend(ollamaClient, appConfig.ollamaChatModel)
    private var ollamaEmbeddingProvider = OllamaEmbeddingProvider(ollamaClient, appConfig.ollamaEmbeddingModel)
    private val reasoningEngine = ReasoningEngine(
        activeBackend = ollamaBackend
    )
    private val queryOrchestrator = QueryOrchestrator(
        reasoningEngine = reasoningEngine,
        embeddingProvider = ollamaEmbeddingProvider
    )

    // Dynamic Backend State
    private var vectorDb: com.infinityai.backend.indexing.VectorDatabase? = null
    private var indexingService: com.infinityai.backend.indexing.IndexingService? = null
    private var currentWorkspace: com.infinityai.domain.ProjectWorkspace? = null

    private val _currentStep = MutableStateFlow(WizardStep.Welcome)
    val currentStep = _currentStep.asStateFlow()

    private val _ollamaStatus = MutableStateFlow<OllamaStatus>(OllamaStatus.Checking)
    val ollamaStatus = _ollamaStatus.asStateFlow()

    // Model Preload State
    private val _modelPreloadStatus = MutableStateFlow("Idle")
    val modelPreloadStatus = _modelPreloadStatus.asStateFlow()

    private val _isModelPreloaded = MutableStateFlow(false)
    val isModelPreloaded = _isModelPreloaded.asStateFlow()

    // Workspace State
    private val _workspaces = MutableStateFlow<List<com.infinityai.domain.ProjectWorkspace>>(emptyList())
    val workspaces = _workspaces.asStateFlow()

    // Feature Flag: Status Indicator
    val isStatusIndicatorEnabled = MutableStateFlow(true)
    
    private val _selectedWorkspace = MutableStateFlow<com.infinityai.domain.ProjectWorkspace?>(null)
    val selectedWorkspace = _selectedWorkspace.asStateFlow()

    fun selectWorkspace(workspace: com.infinityai.domain.ProjectWorkspace) {
        _selectedWorkspace.value = workspace
    }

    init {
        log("App started. Initializing...")

        scope.launch(Dispatchers.IO) {
            // 1. Load Workspaces
            val savedWorkspaces = workspaceRepository.getWorkspaces().sortedByDescending { it.lastOpened }
            _workspaces.value = savedWorkspaces

            // 2. Preload Config (Global or Last Project)
            // Strategy: Use last opened project's config as "global" preference for now
            val lastProject = savedWorkspaces.firstOrNull()
            val configRoot = lastProject?.rootPath ?: "." 
            
            log("Preloading config from: $configRoot")
            loadAndApplyConfig(configRoot)

            // 3. Trigger Warmup if Ollama
            if (appConfig.activeBackend == BackendType.OLLAMA) {
                log("Backend is Ollama. Triggering warmup...")
                checkOllamaService() // Ensure service is running
                preloadModelAndCheckHealth() // Warmup model
            }
        }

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

        startHealthCheckLoop()
    }

    private fun startHealthCheckLoop() {
        scope.launch(Dispatchers.IO) {
            // Skip checks for Cloud Backends (Copilot/GitHub Models)
            if (appConfig.activeBackend != BackendType.OLLAMA) {
                _ollamaStatus.value = OllamaStatus.Running
                return@launch
            }

            while (true) {
                if (isStatusIndicatorEnabled.value) {
                    val isRunning = ollamaManager.isOllamaRunning()
                    
                    if (isRunning) {
                         if (_ollamaStatus.value != OllamaStatus.Running) {
                             _ollamaStatus.value = OllamaStatus.Running
                         }
                         kotlinx.coroutines.delay(60000) // 1 minute
                    } else {
                         if (_ollamaStatus.value != OllamaStatus.NotRunning) {
                             _ollamaStatus.value = OllamaStatus.NotRunning
                         }
                         kotlinx.coroutines.delay(5000) // 5 seconds
                    }
                } else {
                     kotlinx.coroutines.delay(5000)
                }
            }
        }
    }

    fun nextStep() {
        when (_currentStep.value) {
            WizardStep.Welcome -> {
                // Skip Ollama Setup & Model Selection if using Cloud Backend
                if (appConfig.activeBackend != BackendType.OLLAMA) {
                    _currentStep.value = WizardStep.ProjectSelection
                    return
                }

                _currentStep.value = WizardStep.OllamaSetup
                // checkOllamaService() // Polling loop handles this now, but we can double check
                if (_ollamaStatus.value == OllamaStatus.Running) {
                    // Already running, maybe just ensure model availability?
                    // Let's keep existing logic but acknowledge polling
                }
                checkOllamaService() // Trigger explicit check (warmup potential)
            }
            WizardStep.OllamaSetup -> {
                _currentStep.value = WizardStep.ModelSelection
                checkSelectedModelAvailability()
            }
            WizardStep.ModelSelection -> _currentStep.value = WizardStep.ProjectSelection
            WizardStep.ProjectSelection -> _currentStep.value = WizardStep.Indexing
            else -> {}
        }
    }

    fun previousStep() {
        when (_currentStep.value) {
            WizardStep.OllamaSetup -> _currentStep.value = WizardStep.Welcome
            WizardStep.ModelSelection -> _currentStep.value = WizardStep.OllamaSetup
            WizardStep.ProjectSelection -> {
                if (appConfig.activeBackend != BackendType.OLLAMA) {
                    _currentStep.value = WizardStep.Welcome
                } else {
                    _currentStep.value = WizardStep.ModelSelection
                }
            }
            WizardStep.Indexing -> _currentStep.value = WizardStep.ProjectSelection
            // Chat - usually no back from Chat to Indexing, maybe? Let's leave it for now.
            else -> {}
        }
    }

    fun setChatModel(modelId: String) {
        _selectedChatModel.value = modelId
        _userHasSelectedModel = true // User explicitly chose a model
        _isModelPreloaded.value = false // Reset preload status when model changes
        _modelPreloadStatus.value = "Idle"
        // Auto-set thinking toggle based on model capability
        _thinkingEnabled.value = ModelDefaults.supportsThinking(modelId)
        checkSelectedModelAvailability()
        
        // If we're already in chat, preload the new model
        if (_currentStep.value == WizardStep.Chat) {
            preloadModelAndCheckHealth()
        }
    }
    
    fun setContextWindowSize(size: Int) {
        _contextWindowSize.value = size
        _userHasSetContextWindow = true // User explicitly changed via slider
    }

    private fun checkSelectedModelAvailability() {
        scope.launch {
            if (appConfig.activeBackend != BackendType.OLLAMA) {
                _ollamaStatus.value = OllamaStatus.Running
                return@launch
            }
            try {
                // Determine if models exist
                val tags = ollamaClient.getTags()
                val embeddingExists = tags.any { it.contains(modelEmbedding) }
                val chatModelExists = tags.any { it.contains(_selectedChatModel.value) }

                if (embeddingExists && chatModelExists) {
                    _ollamaStatus.value = OllamaStatus.Running
                } else {
                    _ollamaStatus.value = OllamaStatus.ModelMissing
                }
            } catch (e: Exception) {
                log("Error checking model availability: ${e.message}")
                // If we can't connect, fallback to service check or NotRunning
                if (!ollamaManager.isOllamaRunning()) {
                    _ollamaStatus.value = OllamaStatus.NotRunning
                } else {
                     // Service running but call failed? Maybe just ModelMissing to force retry/download flow
                    _ollamaStatus.value = OllamaStatus.ModelMissing
                }
            }
        }
    }

    private fun checkOllamaService() {
        scope.launch {
            if (appConfig.activeBackend != BackendType.OLLAMA) {
                _ollamaStatus.value = OllamaStatus.Running
                return@launch
            }
            _ollamaStatus.value = OllamaStatus.Checking
            if (ollamaManager.isOllamaRunning()) {
                _ollamaStatus.value = OllamaStatus.Running
            } else if (ollamaManager.isOllamaInstalled()) {
                _ollamaStatus.value = OllamaStatus.NotRunning
            } else {
                _ollamaStatus.value = OllamaStatus.NotInstalled
            }
        }
    }
    
    // Legacy checkOllama replaced by checkOllamaService for step 1
    // and specific model checks for step 2.
    private fun checkOllama() { checkOllamaService() }


    // Model names — driven by AppConfig (config.yaml), updated in loadAndApplyConfig
    private var modelEmbedding = appConfig.ollamaEmbeddingModel

    // Tracks whether user explicitly selected a model (overrides config default)
    private var _userHasSelectedModel = false

    // Configurable Settings
    private val _availableModels = listOf(
        ModelOption(
            id = "qwen3:8b",
            name = "Qwen3 8B",
            description = "Reasoning + coding with thinking mode support.",
            size = "~4.9GB",
            recommendedFor = "General tasks with reasoning",
            licenseName = "Apache 2.0",
            licenseDescription = "Permissive license allowing commercial use and modification."
        ),
        ModelOption(
            id = "qwen3:14b",
            name = "Qwen3 14B",
            description = "Stronger reasoning and deeper analysis.",
            size = "~9.0GB",
            recommendedFor = "Complex reasoning & large codebases",
            licenseName = "Apache 2.0",
            licenseDescription = "Permissive license allowing commercial use and modification."
        ),
        ModelOption(
            id = "deepseek-r1:8b",
            name = "DeepSeek-R1 8B",
            description = "Fast reasoning, low resource usage.",
            size = "~4.7GB",
            recommendedFor = "Laptops & standard machines",
            licenseName = "MIT License",
            licenseDescription = "Permissive license allowing commercial use and modification."
        ),
        ModelOption(
            id = "deepseek-r1:14b",
            name = "DeepSeek-R1 14B",
            description = "Stronger reasoning and explanations.",
            size = "~9GB",
            recommendedFor = "Workstations & large codebases",
            licenseName = "MIT License",
            licenseDescription = "Permissive license allowing commercial use and modification."
        ),
        ModelOption(
            id = "qwen2.5-coder:7b",
            name = "Qwen2.5-Coder 7B",
            description = "Faster responses with lower resource usage.",
            size = "~4.7GB",
            recommendedFor = "General coding tasks",
            licenseName = "Qwen License",
            licenseDescription = "Community license. Free for research & commercial use (<100M MAU)."
        ),
        ModelOption(
            id = "qwen2.5-coder:14b",
            name = "Qwen2.5-Coder 14B",
            description = "Optimized for large codebases and refactoring.",
            size = "~9GB",
            recommendedFor = "Multi-module projects",
            licenseName = "Qwen License",
            licenseDescription = "Community license. Free for research & commercial use (<100M MAU)."
        )
    )
    val availableModels = _availableModels // Expose as list directly or state flow if dynamic

    private val _selectedChatModel = MutableStateFlow(appConfig.ollamaChatModel)
    val selectedChatModel = _selectedChatModel.asStateFlow()
    
    private val _contextWindowSize = MutableStateFlow(appConfig.contextWindowSize)
    val contextWindowSize = _contextWindowSize.asStateFlow()
    private var _userHasSetContextWindow = false

    // Thinking Mode Toggle (Ollama-only feature)
    private val _thinkingEnabled = MutableStateFlow(false)
    val thinkingEnabled = _thinkingEnabled.asStateFlow()

    /** Whether the current backend is Ollama (used to show/hide Ollama-only UI). */
    val isOllamaBackend: Boolean
        get() = appConfig.activeBackend == BackendType.OLLAMA

    fun toggleThinking() {
        _thinkingEnabled.value = !_thinkingEnabled.value
    }
    


    // Download Progress
    private val _downloadProgress = MutableStateFlow(0.0)
    val downloadProgress = _downloadProgress.asStateFlow()

    private val _downloadMessage = MutableStateFlow("")
    val downloadMessage = _downloadMessage.asStateFlow()

    fun downloadModel() {
        scope.launch {
            _ollamaStatus.value = OllamaStatus.DownloadingModel

            // 0. Pre-flight Disk Check
            val appDir = com.infinityai.platform.PlatformStorage.getAppDataDir()
            val freeBytes = com.infinityai.platform.PlatformStorage.getUsableSpace(appDir)
            if (freeBytes < AppConstants.MIN_DISK_SPACE_BYTES) {
                val freeGb = freeBytes / (1024 * 1024 * 1024)
                val msg = AppStrings.Message.insufficientDiskSpace(freeGb)
                log(msg)
                _uiMessage.emit(msg)
                _ollamaStatus.value = OllamaStatus.NotInstalled // Or appropriate error state
                return@launch
            }

            // 1. Download Embedding Model
            _downloadMessage.value = "Downloading embedding model ($modelEmbedding)..."
            _downloadProgress.value = 0.0

            var nomicSuccess = false
            try {
                // Check if already exists first? (Optimization)
                // For now, pull logic in Ollama usually handles "already exists" quickly
                // but let's check tags first to skip 100% if present.
                val tags = ollamaClient.getTags()
                if (tags.any { it.contains(modelEmbedding) }) {
                   nomicSuccess = true
                   log("$modelEmbedding already exists.")
                } else {
                    ollamaClient.pullModelProgress(modelEmbedding).collect { progress ->
                        when (progress) {
                            is com.infinityai.backend.PullProgress.Downloading -> {
                                _downloadProgress.value = progress.progress
                                val stats = formatDownloadProgress(progress.completedBytes, progress.totalBytes)
                                val percent = (progress.progress * 100).toInt()
                                _downloadMessage.value = "$percent% ($stats)"
                            }
                            is com.infinityai.backend.PullProgress.Completed -> {
                                nomicSuccess = true
                                _downloadProgress.value = 1.0
                                _downloadMessage.value = "Download complete!"
                            }
                            is com.infinityai.backend.PullProgress.Status -> {
                                _downloadMessage.value = "Status: ${progress.status}"
                            }
                            is com.infinityai.backend.PullProgress.Error -> {
                                log("Error downloading $modelEmbedding: ${progress.message}")
                                _downloadMessage.value = "Error: ${progress.message}"
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                log("Error downloading $modelEmbedding: ${e.message}")
            }

            // 2. Download Selected Chat Model
            val chatModel = _selectedChatModel.value
            _downloadMessage.value = "Downloading chat model ($chatModel)..."
            _downloadProgress.value = 0.0

            var chatModelSuccess = false
            try {
               val tags = ollamaClient.getTags()
               if (tags.any { it.contains(chatModel) }) {
                   chatModelSuccess = true
                   log("$chatModel already exists.")
               } else {
                   ollamaClient.pullModelProgress(chatModel).collect { progress ->
                       when (progress) {
                           is com.infinityai.backend.PullProgress.Downloading -> {
                               _downloadProgress.value = progress.progress
                               val stats = formatDownloadProgress(progress.completedBytes, progress.totalBytes)
                               val percent = (progress.progress * 100).toInt()
                               _downloadMessage.value = "$percent% ($stats)"
                           }
                           is com.infinityai.backend.PullProgress.Completed -> {
                               chatModelSuccess = true
                               _downloadProgress.value = 1.0
                           }
                           is com.infinityai.backend.PullProgress.Status -> {
                               _downloadMessage.value = "Status: ${progress.status}"
                           }
                           is com.infinityai.backend.PullProgress.Error -> {
                               log("Error downloading $chatModel: ${progress.message}")
                               _downloadMessage.value = "Error: ${progress.message}"
                           }
                       }
                   }
               }
            } catch (e: Exception) {
                log("Error downloading $chatModel: ${e.message}")
            }

            if (nomicSuccess && chatModelSuccess) {
                _ollamaStatus.value = OllamaStatus.Running
            } else {
                _ollamaStatus.value = OllamaStatus.ModelMissing // Or Error state
                // Keep the error message visible
            }
        }
    }

    fun retryCheck() {
        checkOllamaService()
    }

    fun startOllama() {
        scope.launch {
            _ollamaStatus.value = OllamaStatus.Installing
            if (ollamaManager.startOllama()) {
                _ollamaStatus.value = OllamaStatus.Running
            } else {
                _ollamaStatus.value = OllamaStatus.NotRunning
            }
        }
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

    private fun getChatsFilePath(workspaceId: String): String {
        val appDir = com.infinityai.platform.PlatformStorage.getAppDataDir()
        val suffix = if (appDir.endsWith("/") || appDir.endsWith("\\")) "" else "/"
        return "${appDir}${suffix}chats_$workspaceId.json"
    }

    private fun saveChats() {
        if (!com.infinityai.platform.FeatureDriver.shouldEnableChatHistory) return
        val workspaceId = currentWorkspace?.id ?: return
        val path = getChatsFilePath(workspaceId)
        val tabs = _tabs.value
        scope.launch(Dispatchers.IO) {
            try {
                // Use built-in serialization if available or manual JSON for simplicity if quick
                // Since we added @Serializable, we can use Json
                val json = kotlinx.serialization.json.Json { prettyPrint = true; ignoreUnknownKeys = true }
                val content = json.encodeToString(kotlinx.serialization.builtins.ListSerializer(ChatTab.serializer()), tabs)
                com.infinityai.platform.PlatformStorage.writeText(path, content)
                log("Saved ${tabs.size} chats to $path")
            } catch (e: Exception) {
                log("Error saving chats: ${e.message}")
            }
        }
    }

    private fun loadChats(workspaceId: String) {
        if (!com.infinityai.platform.FeatureDriver.shouldEnableChatHistory) return
        val path = getChatsFilePath(workspaceId)
        scope.launch(Dispatchers.IO) {
            try {
                if (com.infinityai.platform.PlatformStorage.exists(path)) {
                    val content = com.infinityai.platform.PlatformStorage.readText(path)
                    if (!content.isNullOrBlank()) {
                         val json = kotlinx.serialization.json.Json { prettyPrint = true; ignoreUnknownKeys = true }
                         val loadedTabs = json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(ChatTab.serializer()), content)
                         _tabs.value = loadedTabs
                         if (loadedTabs.isNotEmpty()) {
                             _activeTabId.value = loadedTabs.last().id
                             // load file content if needed
                             loadedTabs.last().filePath?.let { fp ->
                                 _activeFileContent.value = com.infinityai.platform.PlatformStorage.readText(fp)
                             }
                         }
                         log("Loaded ${loadedTabs.size} chats from disk.")
                    }
                } else {
                     log("No saved chats found for this workspace.")
                }
            } catch (e: Exception) {
                log("Error loading chats: ${e.message}")
            }
        }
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
        
        saveChats()
    }

    fun openNewTab() {
        val newId = com.infinityai.platform.PlatformStorage.getCurrentTimeMillis().toString()
        val newTab = ChatTab(newId, "New Chat")
        _tabs.value += newTab
        _activeTabId.value = newId
        _activeFileContent.value = null // No file
        
        saveChats()
    }

    fun closeTab(tabId: String) {
        deleteChat(tabId)
    }

    fun deleteChat(tabId: String) {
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
        saveChats()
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

    // UI Messages (Snackbars)
    private val _uiMessage = kotlinx.coroutines.flow.MutableSharedFlow<String>()
    val uiMessage = _uiMessage.asSharedFlow()

    // Select or Open Project
    fun selectProject(path: String) {
        scope.launch(Dispatchers.IO) {
            // 1. Determine Root & Load Config FIRST involved in decision making
            val root = if (path.endsWith("/") || path.endsWith("\\")) path.dropLast(1) else path
            loadAndApplyConfig(root)

            // 2. Check if we should skip Ollama check (using loaded config)
            if (appConfig.activeBackend != BackendType.OLLAMA) {
                log("Skipping Ollama verification (Backend: ${appConfig.activeBackend})")
                _ollamaStatus.value = OllamaStatus.Running
            } else {
                // Always check/start Ollama to ensure warmup and verify connection
                _ollamaStatus.value = OllamaStatus.Checking
                log("Verifying Ollama connection...")
                val started = ollamaManager.startOllama()
                
                if (!started) {
                    val msg = AppStrings.Message.ollamaConnectionFailed(path)
                    log(msg)
                    _ollamaStatus.value = OllamaStatus.NotRunning
                    _uiMessage.emit(msg)
                    return@launch
                }
                
                _ollamaStatus.value = OllamaStatus.Running
                log("Ollama connection verified.")

                // 3. Verify Models Exist
                if (!verifyModelsAvailable()) {
                    return@launch
                }
            }

            val id = path.hashCode().absoluteValue.toString() // Stable-ish ID
            val existing = workspaceRepository.getWorkspaceById(id)

            // Setup DB Path - Local .ai folder
            // Setup DB Path - Local .ai folder
            val dbPath = "$root/.ai/vectors.json"

            // Initialize Backend for this project
            val newVectorDb = VectorDatabase(dbPath)
            vectorDb = newVectorDb
            // Hive Mind: Pass config-driven models for embedding & KG generation
            indexingService = IndexingService(ollamaClient, newVectorDb, modelEmbedding, _selectedChatModel.value, logger = { msg -> log(msg) })



            if (existing != null) {
                // Reuse Logic
                log("Opening existing workspace: ${existing.name}")
                currentWorkspace = existing.copy(lastOpened = com.infinityai.platform.PlatformStorage.getCurrentTimeMillis())
                workspaceRepository.saveWorkspace(currentWorkspace!!)
                _workspaces.value = workspaceRepository.getWorkspaces().sortedByDescending { it.lastOpened }

                // Load DB
                newVectorDb.load()
                
                // Dimension Check for Model Switch (Nomic 768 vs Qwen 1024)
                val currentDim = newVectorDb.getDimension()
                if (currentDim != 0 && currentDim != 1024) { // Assumes Qwen is 1024. If it's different, this will self-correct on next run.
                     log("DB Dimension Mismatch (Found $currentDim, Expected ~1024). Clearing DB for new model.")
                     newVectorDb.clear()
                }

                val count = newVectorDb.count()
                _docCount.value = count
                _indexedFiles.value = newVectorDb.listFiles()

                // Hive Mind: Always trigger smart update (Differential Indexing)
                // This ensures we catch new files or modifications since last run
                log("Triggering Smart Index Update for $path...")
                startIndexingProcess(path)
                    fileWatcherService.startWatching(path)

                    // Load Chat History
                    loadChats(existing.id)

                    // Go directly to Chat and preload model
                    _currentStep.value = WizardStep.Chat
                    preloadModelAndCheckHealth()

            } else {
                // New Project Logic
                log("Creating new workspace for: $path")
                val workspace =
                    com.infinityai.domain.ProjectWorkspace(
                        id = id,
                        name = path.replace("\\", "/").split("/").last(),
                        rootPath = path,
                        embeddingDbPath = dbPath,
                        lastOpened = PlatformStorage.getCurrentTimeMillis(),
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

    /**
     * Verifies that the required models (chat & embedding) are installed in Ollama.
     * Returns true if models are present or if backend is not Ollama.
     * Returns false if models are missing (and handles redirect/UI updates).
     */
    private suspend fun verifyModelsAvailable(): Boolean {
        if (appConfig.activeBackend != BackendType.OLLAMA) {
            return true
        }

        try {
            val tags = ollamaClient.getTags()
            val embeddingExists = tags.any { it.contains(modelEmbedding) }
            val chatModelExists = tags.any { it.contains(_selectedChatModel.value) }

            if (!embeddingExists || !chatModelExists) {
                val missing = mutableListOf<String>()
                if (!embeddingExists) missing.add(modelEmbedding)
                if (!chatModelExists) missing.add(_selectedChatModel.value)
                
                val msg = "Missing models: ${missing.joinToString()}. Redirecting to download."
                log(msg)
                
                // Update status to ModelMissing to trigger "Download" UI in ModelSelectionScreen
                _ollamaStatus.value = OllamaStatus.ModelMissing
                _currentStep.value = WizardStep.ModelSelection
                _uiMessage.emit(msg)
                return false
            }
            
            return true
        } catch (e: Exception) {
            log("Failed to verify model availability: ${e.message}")
            // If we can't verify, we might be offline or Ollama is acting up.
            // Assume missing to force user to check/download in Model Selection screen
             _ollamaStatus.value = OllamaStatus.ModelMissing
             _currentStep.value = WizardStep.ModelSelection
            return false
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
            // Always check/start Ollama to ensure warmup and verify connection
            _ollamaStatus.value = OllamaStatus.Checking
            log("Verifying Ollama connection for file mode...")
            val started = ollamaManager.startOllama()
            
            if (!started) {
                val msg = AppStrings.Message.OLLAMA_NOT_FOUND_FILE
                log("$msg Path: $path")
                _ollamaStatus.value = OllamaStatus.NotRunning
                _uiMessage.emit(msg)
                return@launch
            }
            _ollamaStatus.value = OllamaStatus.Running

        // Verify Models Exist
        if (!verifyModelsAvailable()) {
            return@launch
        }

            val id = path.hashCode().absoluteValue.toString() // Stable-ish ID
            val fileName = path.replace("\\", "/").split("/").last()

            // Setup DB Path - Local .ai folder in parent dir
            val parentDir = if (path.contains("/") || path.contains("\\")) {
                 val p = path.replace("\\", "/")
                p.take(p.lastIndexOf("/"))
            } else {
                 "."
            }
            val dbPath = "$parentDir/.ai/vectors_${fileName}.json"

            // Initialize Backend for this file
            val newVectorDb = com.infinityai.backend.indexing.VectorDatabase(dbPath)
            vectorDb = newVectorDb
            // Hive Mind: Pass config-driven models
            indexingService = IndexingService(
                ollamaClient,
                newVectorDb,
                modelEmbedding,
                _selectedChatModel.value,
                path,
                logger = { msg -> log(msg) }
            )

            // Create (or overwrite) workspace for this file selection
            // We treat it as a "project" but with a single file
            log("Opening single file workspace: $fileName")
            val workspace = ProjectWorkspace(
                id = id,
                name = fileName, // Name is filename
                rootPath = path, // Root is file path
                embeddingDbPath = dbPath,
                lastOpened = PlatformStorage.getCurrentTimeMillis(),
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
                 // Load Chat History
                 loadChats(id)
                 
                 // Go directly to Chat and preload model
                 _currentStep.value = WizardStep.Chat
                 preloadModelAndCheckHealth()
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
                is IndexingStatus.Completed -> {
                    _indexingState.value = IndexingUiState.Completed
                    _indexedFiles.value = vectorDb?.listFiles() ?: emptyList()
                    _docCount.value = vectorDb?.count() ?: 0

                    // Update workspace metadata
                    currentWorkspace = currentWorkspace?.copy(lastIndexed = PlatformStorage.getCurrentTimeMillis())
                    if (currentWorkspace != null) {
                        workspaceRepository.saveWorkspace(currentWorkspace!!)
                    }

                    // Start Watching after indexing
                    fileWatcherService.startWatching(path)
                }
                is IndexingStatus.Error -> {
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
                    log("Incremental index for $path")
                    service.indexFile(path)
                    
                    // Update UI State
                    _docCount.value = vectorDb?.count() ?: 0
                    _indexedFiles.value = vectorDb?.listFiles() ?: emptyList()
                }
                is FileEvent.Deleted -> {
                    log("Remove index for ${event.path}")
                    service.removeFile(event.path)
                    
                    // Update UI State
                    _docCount.value = vectorDb?.count() ?: 0
                    _indexedFiles.value = vectorDb?.listFiles() ?: emptyList()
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
    // Track the current generation job to allow cancellation -- todo check for superviser job if multiple chat
    private var currentGenerationJob: Job? = null

    fun stopGeneration() {
        if (_isAnswerLoading.value) {
            log("User requested to stop generation.")
            currentGenerationJob?.cancel()
            _isAnswerLoading.value = false
            currentGenerationJob = null
        }
    }

    fun preloadModelAndCheckHealth() {
        if (appConfig.activeBackend != BackendType.OLLAMA) {
            log("[PRELOAD] Skipping Ollama health check (Active Backend: ${appConfig.activeBackend})")
            _modelPreloadStatus.value = "Ready (${appConfig.activeBackend})"
            _isModelPreloaded.value = true
            return
        }

        scope.launch {
            log("[PRELOAD] Starting model health check and preload...")
            _modelPreloadStatus.value = "Checking Ollama health..."
            
            try {
                // 1. Health check
                log("[PRELOAD STEP 1] Verifying Ollama health...")
                val health = try {
                    ollamaClient.checkHealth()
                } catch (e: Exception) {
                    log("[PRELOAD] Health check failed: ${e.message}")
                    false
                }
                
                if (!health) {
                    _modelPreloadStatus.value = "Ollama not responding"
                    _isModelPreloaded.value = false
                    log("[PRELOAD] Ollama is not healthy")
                    return@launch
                }
                
                log("[PRELOAD] Ollama is healthy")
                _modelPreloadStatus.value = "Loading model ${_selectedChatModel.value}... (may take 2-5 minutes)"
                
                // 2. Load model - but don't block message submission if it times out
                log("[PRELOAD STEP 2] Pre-loading model into memory...")
                val chatModel = _selectedChatModel.value
                val modelLoaded = try {
                    ollamaClient.warmupModel(chatModel)
                } catch (e: Exception) {
                    log("[PRELOAD] Model loading error: ${e.message}")
                    false
                }
                
                if (modelLoaded) {
                    _modelPreloadStatus.value = "Ready to chat!"
                    _isModelPreloaded.value = true
                    log("[PRELOAD] Model is loaded and ready")
                } else {
                    _modelPreloadStatus.value = "Model loading in background (responses will be slower on first message)"
                    _isModelPreloaded.value = true // Allow sending even if warmup times out
                    log("[PRELOAD]  Model preload timed out - still loading or will load on first message")
                }
                
            } catch (e: Exception) {
                _modelPreloadStatus.value = "Model ready (loading in background)"
                _isModelPreloaded.value = true // Don't block user
                log("[PRELOAD] Error during preload: ${e.message} - allowing user to proceed")
            }
        }
    }

    fun navigateToChat() {
        _currentStep.value = WizardStep.Chat
        // Auto-preload model when navigating to chat
        preloadModelAndCheckHealth()
    }

    /**
     * Load config.yaml from the project's .ai/ folder and switch backend accordingly.
     * If config.yaml doesn't exist or has no github_token, falls back to OLLAMA.
     */
    private fun loadAndApplyConfig(projectRoot: String) {
        try {
            val configPath = AppConfig.configFilePath(projectRoot)
            log("DEBUG: Attempting to load config from: $configPath")
            
            val content = PlatformStorage.readText(configPath)
            if (content.isNullOrBlank()) {
                log("No config.yaml found at $configPath — using defaults (Ollama).")
                appConfig = AppConfig.fromMap(emptyMap()).copy(activeBackend = BackendType.OLLAMA)
                // AppConfig.fromMap(emptyMap()) defaults to COPILOT in code, but we force OLLAMA here
                reasoningEngine.switchBackend(ollamaBackend)
                return
            }

            val map = AppConfig.parseSimpleYaml(content)
            appConfig = AppConfig.fromMap(map)
            log("Loaded config.yaml: backend=${appConfig.activeBackend}, token=${if (appConfig.githubToken.isNotBlank()) "***" else "(empty)"}")

            // Apply config-driven model defaults (only if user hasn't explicitly selected)
            modelEmbedding = appConfig.ollamaEmbeddingModel
            if (!_userHasSelectedModel) {
                _selectedChatModel.value = appConfig.ollamaChatModel
                _thinkingEnabled.value = ModelDefaults.supportsThinking(appConfig.ollamaChatModel)
                log("Using config chat model: ${appConfig.ollamaChatModel}")
            } else {
                log("User has selected model: ${_selectedChatModel.value} (keeping override)")
            }

            // Apply config-driven context window (only if user hasn't changed via slider)
            if (!_userHasSetContextWindow) {
                _contextWindowSize.value = appConfig.contextWindowSize
                log("Using config context window: ${appConfig.contextWindowSize}")
            } else {
                log("User has set context window: ${_contextWindowSize.value} (keeping override)")
            }

            when (appConfig.activeBackend) {
                // Copilot deprecated/removed
                BackendType.GITHUB_MODELS -> {
                    if (appConfig.githubToken.isBlank()) {
                        log("⚠️ Backend set to GITHUB_MODELS but github_token is empty — falling back to Ollama.")
                        appConfig = appConfig.copy(activeBackend = BackendType.OLLAMA)
                        reasoningEngine.switchBackend(ollamaBackend)
                    } else {
                        val backend = GitHubModelsBackend(
                            token = appConfig.githubToken,
                            model = appConfig.cloudModel
                        )
                        githubModelsBackend = backend
                        reasoningEngine.switchBackend(backend)
                        log("✅ Switched reasoning backend to GitHub Models (${appConfig.cloudModel}).")
                    }
                }
                BackendType.OLLAMA -> {
                    // Re-create OllamaBackend with config-driven model
                    ollamaBackend = OllamaBackend(ollamaClient, appConfig.ollamaChatModel)
                    ollamaEmbeddingProvider = OllamaEmbeddingProvider(ollamaClient, appConfig.ollamaEmbeddingModel)
                    queryOrchestrator.updateEmbeddingProvider(ollamaEmbeddingProvider)
                    reasoningEngine.switchBackend(ollamaBackend)
                    log("Backend: Ollama (local). Chat: ${appConfig.ollamaChatModel}, Embedding: ${appConfig.ollamaEmbeddingModel}")
                }
            }
        } catch (e: Exception) {
            log("Failed to load config.yaml: ${e.message} — using Ollama defaults.")
            appConfig = AppConfig(activeBackend = BackendType.OLLAMA)
            reasoningEngine.switchBackend(ollamaBackend)
        }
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
        currentGenerationJob = scope.launch {
            try {
                log("--- New Request (via QueryOrchestrator) ---")
                log("Query: '$query'")

                val tabId = _activeTabId.value
                val activeTab = _tabs.value.find { it.id == tabId }
                val chatModel = _selectedChatModel.value
                val contextSize = _contextWindowSize.value

                // Build conversation history from tab messages
                val messages = activeTab?.messages ?: emptyList()
                val history = messages.takeLast(10).map { msg ->
                    ConversationTurn(
                        role = if (msg.isUser) "user" else "assistant",
                        content = msg.content
                    )
                }

                // Load knowledge graph if available
                val kgJson = currentWorkspace?.rootPath?.let { path ->
                    val root = if (path.endsWith("/") || path.endsWith("\\")) path.dropLast(1) else path
                    val kgPath = "$root/.ai/knowledge_graph.json"
                    if (PlatformStorage.exists(kgPath)) PlatformStorage.readText(kgPath) else null
                }

                // Cloud Backend Check
                if (appConfig.activeBackend == BackendType.OLLAMA) {
                    // Health check + warmup (keep in ViewModel — these are Ollama-specific wizard operations)
                    log("[STEP PRE] Verifying Ollama health...")
                    val ollamaHealthy = try { ollamaClient.checkHealth() } catch (e: Exception) { false }
                    if (!ollamaHealthy) {
                        throw Exception("Ollama is not responding. Try: 1) Restart Ollama, 2) Check system resources")
                    }
                    log("✓ Ollama health OK")

                    log("[STEP PRE] Warming up model $chatModel...")
                    try { ollamaClient.warmupModel(chatModel) } catch (e: Exception) {
                        log("Warmup timed out: ${e.message}")
                    }

                    // Update OllamaBackend model to match selected chat model
                    reasoningEngine.switchBackend(ollamaBackend)
                } else {
                    log("Using Cloud Backend: ${appConfig.activeBackend} (Skipping Ollama setup)")
                    // Ensure the correct backend is active (redundant if selectProject did its job, but safe)
                    when (appConfig.activeBackend) {
                        BackendType.GITHUB_MODELS -> githubModelsBackend?.let { reasoningEngine.switchBackend(it) }
                        else -> {
                            // fallback from copilot chat
                        }
                    }
                }

                // Build QueryContext
                val queryContext = QueryOrchestrator.QueryContext(
                    query = query,
                    mode = if (activeTab?.filePath != null) QueryMode.SINGLE_FILE else QueryMode.PROJECT,
                    activeFilePath = activeTab?.filePath,
                    activeFileContent = if (activeTab?.filePath != null) _activeFileContent.value else null,
                    conversationHistory = history,
                    indexedFiles = vectorDb?.listFiles()?.sorted() ?: emptyList(),
                    knowledgeGraphJson = kgJson,
                    modelName = chatModel,
                    contextWindowSize = contextSize,
                    useThinking = _thinkingEnabled.value && ModelDefaults.supportsThinking(chatModel)
                )

                // Execute pipeline via QueryOrchestrator
                // AI message is added on first chunk, not before execution
                var accumulatedThinking = ""
                var accumulatedResponse = ""
                var isFirstChunk = true
                var aiMessageInserted = false
                var tokenUsagePrompt: Int? = null
                var tokenUsageCompletion: Int? = null
                var tokenUsageTotal: Int? = null

                fun insertAiMessageIfNeeded(content: String) {
                    if (aiMessageInserted) return
                    val liveTabs = _tabs.value.toMutableList()
                    val liveIndex = liveTabs.indexOfFirst { it.id == tabId }
                    if (liveIndex != -1) {
                        val msg = ChatMessage(content, false, PlatformStorage.getCurrentTimeMillis())
                        val updatedMsgs = liveTabs[liveIndex].messages + msg
                        liveTabs[liveIndex] = liveTabs[liveIndex].copy(messages = updatedMsgs)
                        _tabs.value = liveTabs
                        aiMessageInserted = true
                    }
                }

                withTimeout(420000L) {
                    queryOrchestrator.execute(
                        context = queryContext,
                        vectorSearch = { embedding, limit ->
                            val docs = vectorDb?.search(embedding, limit) ?: emptyList()
                            docs.map { HybridRetriever.ScoredDocument(it.filePath, it.content, 1.0, "embedding") }
                        },
                        fileReader = { path -> PlatformStorage.readText(path) },
                        logger = { msg -> log(msg) }
                    ).collect { chunk ->
                        if (isFirstChunk) {
                            log("Stream started.")
                            isFirstChunk = false
                        }

                        // Capture token usage from final chunk
                        if (chunk.promptTokens != null) tokenUsagePrompt = chunk.promptTokens
                        if (chunk.completionTokens != null) tokenUsageCompletion = chunk.completionTokens
                        if (chunk.totalTokens != null) tokenUsageTotal = chunk.totalTokens

                        val thinkingPart = chunk.thinking ?: ""
                        if (thinkingPart.isNotEmpty()) accumulatedThinking += thinkingPart
                        accumulatedResponse += chunk.content

                        // Reconstruct display content
                        val displayContent = if (accumulatedThinking.isNotEmpty()) {
                            "<think>$accumulatedThinking</think>\n$accumulatedResponse"
                        } else {
                            accumulatedResponse
                        }

                        // Insert AI message on first chunk, then update on subsequent chunks
                        if (!aiMessageInserted) {
                            insertAiMessageIfNeeded(displayContent)
                        } else {
                            // Update existing AI message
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
                    }
                }

                // Log token usage
                val tokenLog = buildString {
                    append("Stream completed. Thinking: ${accumulatedThinking.length}, Response: ${accumulatedResponse.length}")
                    if (tokenUsagePrompt != null || tokenUsageCompletion != null) {
                        append(" | Tokens — Input: ${tokenUsagePrompt ?: "?"}, Output: ${tokenUsageCompletion ?: "?"}, Total: ${tokenUsageTotal ?: "?"}")
                    }
                }
                log(tokenLog)

                // RESCUE: If the model put everything in "thinking" (common with DeepSeek via Ollama if </think> is missed),
                // we treat the thinking content as the response so the user actually sees it.
                if (accumulatedResponse.isBlank() && accumulatedThinking.isNotBlank()) {
                    log("DeepSeek Rescue: Detected empty response with content in thinking. Unwrapping...")
                    insertAiMessageIfNeeded(accumulatedThinking)
                    val liveTabs = _tabs.value.toMutableList()
                    val liveIndex = liveTabs.indexOfFirst { it.id == tabId }
                    if (liveIndex != -1) {
                        val msgs = liveTabs[liveIndex].messages.toMutableList()
                        if (msgs.isNotEmpty() && !msgs.last().isUser) {
                            msgs[msgs.lastIndex] = msgs.last().copy(content = accumulatedThinking)
                            liveTabs[liveIndex] = liveTabs[liveIndex].copy(messages = msgs)
                            _tabs.value = liveTabs
                        }
                    }
                    accumulatedResponse = " (rescued) " 
                }

                if (accumulatedResponse.isBlank() && accumulatedThinking.isBlank()) {
                    val errorMsg = "No response received. The model might be failing or the context is too large."
                    insertAiMessageIfNeeded(errorMsg)
                }

                saveChats()
                log("Response complete (${accumulatedResponse.length} chars).")
            } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                log("ERROR: Request timed out after 7 minutes.")
            } catch (e: Exception) {
                log("Error generating response: ${e.stackTraceToString()}")
            } finally {
                _isAnswerLoading.value = false
                log("Loading state set to false")
            }
        }
    }
}

@InternalSerializationApi
@kotlinx.serialization.Serializable
data class ChatMessage(val content: String, val isUser: Boolean, val timestamp: Long = 0)

@InternalSerializationApi
@kotlinx.serialization.Serializable
data class ChatTab(
    val id: String,
    val title: String,
    val filePath: String? = null,
    val messages: List<ChatMessage> = emptyList(),
    val context: List<Int>? = null
)

    private fun formatDownloadProgress(current: Long, total: Long): String {
        if (total <= 0) return formatBytes(current)
        
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (kotlin.math.log10(total.toDouble()) / kotlin.math.log10(1024.0)).toInt()
        val unit = if (digitGroups in units.indices) units[digitGroups] else "B"

        val divisor = 1024.0.pow(digitGroups.toDouble())
        
        val currentVal = current / divisor
        val totalVal = total / divisor
        
        return "${formatDecimal(currentVal)} / ${formatDecimal(totalVal)} $unit"
    }

    private fun formatBytes(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (kotlin.math.log10(bytes.toDouble()) / kotlin.math.log10(1024.0)).toInt()
        return try {
            val value = bytes / 1024.0.pow(digitGroups.toDouble())
            "${formatDecimal(value)} ${units[digitGroups]}"
        } catch (e: Exception) {
            "$bytes B"
        }
    }

    private fun formatDecimal(value: Double): String {
        val str = value.toString()
        val dotIndex = str.indexOf('.')
        return if (dotIndex >= 0 && dotIndex + 3 < str.length) {
            str.substring(0, dotIndex + 3)
        } else {
            str
        }
    }

