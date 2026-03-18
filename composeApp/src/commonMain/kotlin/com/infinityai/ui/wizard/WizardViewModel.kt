package com.infinityai.ui.wizard

import com.infinityai.backend.GpuDetector
import com.infinityai.backend.GpuType
import com.infinityai.backend.OllamaClient
import com.infinityai.backend.OllamaDownloadState
import com.infinityai.backend.OllamaDownloader
import com.infinityai.backend.OllamaManager
import com.infinityai.backend.indexing.IndexingService
import com.infinityai.backend.indexing.IndexingStatus
import com.infinityai.backend.indexing.VectorDatabase
import com.infinityai.common.AppConstants
import com.infinityai.common.AppStrings
import com.infinityai.config.AppConfig
import com.infinityai.config.BackendType
import com.infinityai.config.ModelDefaults
import com.infinityai.domain.FileEvent
import com.infinityai.domain.ProjectWorkspace
import com.infinityai.orchestration.QueryOrchestrator
import com.infinityai.platform.FeatureDriver
import com.infinityai.platform.PlatformStorage
import com.infinityai.prompt.ConversationTurn
import com.infinityai.prompt.QueryMode
import com.infinityai.reasoning.GitHubModelsBackend
import com.infinityai.reasoning.OllamaBackend
import com.infinityai.reasoning.OllamaEmbeddingProvider
import com.infinityai.reasoning.ReasoningEngine
import com.infinityai.retrieval.HybridRetriever
import com.infinityai.ui.component.FileNode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.InternalSerializationApi
import kotlin.math.absoluteValue
import kotlin.math.pow


@OptIn(InternalSerializationApi::class)
class WizardViewModel {
    private val scope = CoroutineScope(Dispatchers.Main)

    /**
     * Cleanup resources on app exit.
     * Stops bundled Ollama process tree, closes HTTP clients,
     * cancels all coroutines, and hints GC.
     */
    fun cleanup() {
        // 1. Cancel all coroutine children first
        scope.cancel()

        // 2. Stop bundled Ollama process tree (taskkill /F /T on Windows)
        ollamaManager.stopBundled()

        // 3. Close the Ktor HTTP client (releases connection pool & threads)
        ollamaClient.close()

        // 4. Stop file watcher
        fileWatcherService.stopWatching()

        // 5. Hint JVM to release memory
        System.gc()
    }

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

    var appConfig: AppConfig = AppConfig()
        private set

    // CopilotBackend removed - using GitHubModelsBackend for GitHub ecosystem
    private var githubModelsBackend: GitHubModelsBackend? = null

    // Cloud Reasoning Architecture
    // These are re-created in loadAndApplyConfig with config-driven model names
    private var ollamaBackend = OllamaBackend(ollamaClient, appConfig.ollamaChatModel)
    private var ollamaEmbeddingProvider =
        OllamaEmbeddingProvider(ollamaClient, appConfig.ollamaEmbeddingModel)
    private val reasoningEngine = ReasoningEngine(
        activeBackend = ollamaBackend
    )
    private val queryOrchestrator = QueryOrchestrator(
        reasoningEngine = reasoningEngine,
        embeddingProvider = ollamaEmbeddingProvider
    )

    // Dynamic Backend State
    private var vectorDb: VectorDatabase? = null
    private var indexingService: IndexingService? = null
    private var currentWorkspace: ProjectWorkspace? = null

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
    private val _workspaces = MutableStateFlow<List<ProjectWorkspace>>(emptyList())
    val workspaces = _workspaces.asStateFlow()

    // Feature Flag: Status Indicator
    val isStatusIndicatorEnabled = MutableStateFlow(true)

    private val _selectedWorkspace = MutableStateFlow<ProjectWorkspace?>(null)
    val selectedWorkspace = _selectedWorkspace.asStateFlow()

    fun selectWorkspace(workspace: ProjectWorkspace) {
        _selectedWorkspace.value = workspace
    }

    // --- Provider Selection State ---
    // Tracks whether user has selected a provider on the ProviderSelection screen
    private var _providerSelected = false



    /**
     * Called when user picks a provider on the ProviderSelection screen.
     * Sets the active backend and navigates to the appropriate next step.
     */
    fun selectProvider(backend: BackendType) {
        _providerSelected = true
        appConfig = appConfig.copy(activeBackend = backend)
        log("Provider selected: $backend")

        when (backend) {
            BackendType.OLLAMA, BackendType.GITHUB_MODELS -> {
                // Cloud models ALSO need Ollama for embeddings
                // For GitHub Models, we still go to GitHubTokenSetup first.
                // Auto-setup will be triggered when they submit a valid token.
                if (backend == BackendType.OLLAMA) {
                    scope.launch(Dispatchers.IO) {
                        checkOllamaService()
                    }
                    _currentStep.value = WizardStep.OllamaSetup
                } else {
                    // Create GitHubModelsBackend early if token is already available from pre-loaded config
                    if (appConfig.githubToken.isNotBlank()) {
                        val cloudBackend = GitHubModelsBackend(
                            token = appConfig.githubToken,
                            model = appConfig.cloudModel
                        )
                        githubModelsBackend = cloudBackend
                        reasoningEngine.switchBackend(cloudBackend)
                        log("✅ Pre-switched reasoning backend to GitHub Models (${appConfig.cloudModel})")
                    } else {
                        log("⚠️ GitHub token not yet available — backend will be switched after config load.")
                    }
                    _currentStep.value = WizardStep.GitHubTokenSetup
                }
            }
        }
    }

    // GPU Type state (detected on init)
    private val _gpuType = MutableStateFlow(GpuType.CPU_ONLY)
    val gpuType = _gpuType.asStateFlow()

    init {
        log("App started. Initializing...")

        scope.launch(Dispatchers.IO) {
            // 1. Load Workspaces
            val savedWorkspaces =
                workspaceRepository.getWorkspaces().sortedByDescending { it.lastOpened }
            _workspaces.value = savedWorkspaces

            // 2. Preload Config (Global or Last Project)
            val lastProject = savedWorkspaces.firstOrNull()
            val configRoot = lastProject?.rootPath ?: "."

            log("Preloading config from: $configRoot")
            loadAndApplyConfig(configRoot)

            // 3. Auto-setup Ollama is now deferred until provider selection.
            //    It will be triggered by selectProvider(BackendType.OLLAMA).
            log("Ollama auto-setup deferred to provider selection.")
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
                // Always go to Provider Selection first
                _currentStep.value = WizardStep.ProviderSelection
            }

            WizardStep.ProviderSelection -> {
                // Navigation handled by selectProvider() — this case is a safety fallback
                if (appConfig.activeBackend != BackendType.OLLAMA) {
                    _currentStep.value = WizardStep.GitHubTokenSetup
                } else {
                    _currentStep.value = WizardStep.OllamaSetup
                    checkOllamaService()
                }
            }

            WizardStep.OllamaSetup -> {
                if (appConfig.activeBackend == BackendType.GITHUB_MODELS) {
                    // Cloud AI skips ModelSelection — embedding was downloaded on this screen
                    _currentStep.value = WizardStep.ProjectSelection
                } else {
                    _currentStep.value = WizardStep.ModelSelection
                    checkSelectedModelAvailability()
                }
            }

            WizardStep.ModelSelection -> _currentStep.value = WizardStep.ProjectSelection

            WizardStep.GitHubTokenSetup -> {
                // Cloud AI: Token Setup -> Ollama Setup (for embeddings)
                _currentStep.value = WizardStep.OllamaSetup
                checkOllamaService()
            }

            WizardStep.ProjectSelection -> {
                _currentStep.value = WizardStep.Indexing
            }
            else -> {}
        }
    }

    fun previousStep() {
        when (_currentStep.value) {
            WizardStep.ProviderSelection -> _currentStep.value = WizardStep.Welcome

            WizardStep.OllamaSetup -> {
                if (appConfig.activeBackend == BackendType.GITHUB_MODELS) {
                    _currentStep.value = WizardStep.GitHubTokenSetup
                } else {
                    _currentStep.value = WizardStep.ProviderSelection
                }
            }

            WizardStep.ModelSelection -> {
                _currentStep.value = WizardStep.OllamaSetup
            }

            WizardStep.GitHubTokenSetup -> _currentStep.value = WizardStep.ProviderSelection

            WizardStep.ProjectSelection -> {
                if (appConfig.activeBackend == BackendType.GITHUB_MODELS) {
                    _currentStep.value = WizardStep.OllamaSetup
                } else {
                    _currentStep.value = WizardStep.ModelSelection
                }
            }

            WizardStep.Indexing -> _currentStep.value = WizardStep.ProjectSelection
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
            _ollamaStatus.value = OllamaStatus.Checking
            if (ollamaManager.isOllamaRunning()) {
                if (appConfig.activeBackend == BackendType.GITHUB_MODELS) {
                    // Cloud AI: check if embedding model exists too
                    preloadModelAndCheckHealth()
                } else {
                    _ollamaStatus.value = OllamaStatus.Running
                }
            } else if (ollamaManager.isOllamaInstalled()) {
                _ollamaStatus.value = OllamaStatus.NotRunning
            } else {
                _ollamaStatus.value = OllamaStatus.NotInstalled
            }
        }
    }

    // Legacy checkOllama replaced by checkOllamaService for step 1
    // and specific model checks for step 2.
    private fun checkOllama() {
        checkOllamaService()
    }


    // Model names — driven by AppConfig (config.yaml), updated in loadAndApplyConfig
    private var modelEmbedding = appConfig.ollamaEmbeddingModel

    // Tracks whether user explicitly selected a model (overrides config default)
    private var _userHasSelectedModel = false

    // Configurable Settings
    private val _availableModels = listOf(
        ModelOption(
            id = "qwen3.5:9b",
            name = "Qwen3.5 9B",
            description = "Latest reasoning + coding with thinking mode.",
            size = "~5.5GB",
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
        )
    )
    val availableModels = _availableModels // Expose as list directly or state flow if dynamic

    private val _selectedChatModel = MutableStateFlow(
        if (_availableModels.any { it.id == appConfig.ollamaChatModel }) 
            appConfig.ollamaChatModel 
        else 
            ModelDefaults.CHAT_MODEL
    )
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

    private val _downloadFilename = MutableStateFlow("")
    val downloadFilename = _downloadFilename.asStateFlow()

    private val _downloadLocation = MutableStateFlow("")
    val downloadLocation = _downloadLocation.asStateFlow()

    /** Last error message from auto-setup — displayed on NotInstalled screen. */
    private val _lastSetupError = MutableStateFlow("")
    val lastSetupError = _lastSetupError.asStateFlow()

    private var ollamaDownloadJob: Job? = null

    fun cancelOllamaDownload() {
        ollamaDownloadJob?.cancel()
        _downloadMessage.value = "Download cancelled."
        _ollamaStatus.value = OllamaStatus.NotInstalled
    }
    private var modelDownloadJob: Job? = null

    fun cancelModelDownload() {
        modelDownloadJob?.cancel()
        _downloadMessage.value = "Download cancelled."
        _ollamaStatus.value = OllamaStatus.NotRunning // Reset so user can try again
    }

    fun downloadModel() {
        modelDownloadJob = scope.launch(Dispatchers.IO) {
            _ollamaStatus.value = OllamaStatus.DownloadingModel

            // 0. Pre-flight Disk Check
            val appDir = PlatformStorage.getAppDataDir()
            val freeBytes = PlatformStorage.getUsableSpace(appDir)
            if (freeBytes < AppConstants.MIN_DISK_SPACE_BYTES) {
                val freeGb = freeBytes / (1024 * 1024 * 1024)
                val msg = AppStrings.Message.insufficientDiskSpace(freeGb)
                log(msg)
                _uiMessage.emit(msg)
                _ollamaStatus.value = OllamaStatus.NotInstalled // Or appropriate error state
                return@launch
            }

            // 1. Download Embedding Model
            _downloadFilename.value = modelEmbedding
            _downloadLocation.value = "Ollama models repository"
            _downloadMessage.value = "Downloading embedding model…"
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
                                val stats = formatDownloadProgress(
                                    progress.completedBytes,
                                    progress.totalBytes
                                )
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
                                _downloadFilename.value = ""
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                log("Error downloading $modelEmbedding: ${e.message}")
            }

            // 2. Download Selected Chat Model (Only if Local AI backend)
            var chatModelSuccess = true
            
            if (appConfig.activeBackend == BackendType.OLLAMA) {
                chatModelSuccess = false
                val chatModel = _selectedChatModel.value
                _downloadFilename.value = chatModel
                _downloadLocation.value = "Ollama models repository"
                _downloadMessage.value = "Downloading chat model…"
                _downloadProgress.value = 0.0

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
                                    val stats = formatDownloadProgress(
                                        progress.completedBytes,
                                        progress.totalBytes
                                    )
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
                                    _downloadFilename.value = ""
                                }
                            }
                        }
                    }
                } catch (e: Exception) {
                    log("Error downloading $chatModel: ${e.message}")
                }
            }

            if (nomicSuccess && chatModelSuccess) {
                _downloadFilename.value = ""
                _ollamaStatus.value = OllamaStatus.Running
            } else {
                _downloadFilename.value = ""
                _ollamaStatus.value = OllamaStatus.ModelMissing // Or Error state
            }
        }
    }

    private val isOllamaSettingUp = java.util.concurrent.atomic.AtomicBoolean(false)

    /**
     * Auto-setup flow for bundled Ollama mode:
     * 1. Detect GPU type
     * 2. Check if external Ollama is already running → reuse it
     * 3. Download binary if not already downloaded
     * 4. Launch process via OllamaManager.startBundled()
     * 5. Health poll (500ms × 30 = 15s timeout)
     * 6. Preload model into memory (warmup gate)
     */
    private suspend fun autoSetupOllama() {
        if (!isOllamaSettingUp.compareAndSet(false, true)) {
            log("[AUTO-SETUP] Already in progress — skipping duplicate call.")
            return
        }

        log("[AUTO-SETUP] Starting bundled Ollama auto-setup…")

        // 1. Detect GPU
        val gpu = GpuDetector.detect()
        _gpuType.value = gpu
        log("[AUTO-SETUP] Detected GPU: $gpu")

        // 2. Check if Ollama is already running externally
        if (ollamaManager.isOllamaRunning()) {
            log("[AUTO-SETUP] External Ollama already running — reusing.")
            _ollamaStatus.value = OllamaStatus.Running
            preloadModelAndCheckHealth()
            isOllamaSettingUp.set(false)
            return
        }

        // 2b. Check if we already launched the bundled process (e.g. from a prior call)
        if (ollamaManager.isBundledProcessRunning()) {
            log("[AUTO-SETUP] Bundled Ollama process already running — polling health.")
            _ollamaStatus.value = OllamaStatus.Installing
            _downloadMessage.value = "Starting AI engine…"
            launchOllamaAndPollHealthOnly()
            isOllamaSettingUp.set(false)
            return
        }

        // 3. Download if needed
        if (!OllamaDownloader.isAlreadyDownloaded()) {
            log("[AUTO-SETUP] Ollama binary not found. Downloading…")
            _ollamaStatus.value = OllamaStatus.Installing
            _downloadMessage.value = "Downloading Ollama engine…"
            _downloadProgress.value = 0.0
            
            // Expose the download directory to the UI
            val appDir = PlatformStorage.getAppDataDir()
            _downloadLocation.value = "$appDir/ollama"

            // Guard stays true — only the download job's finally resets it
            ollamaDownloadJob = scope.launch {
                try {
                    OllamaDownloader.download(gpu).collect { state ->
                        when (state) {
                            is OllamaDownloadState.Downloading -> {
                                _downloadProgress.value = state.progress.toDouble()
                                _downloadMessage.value = state.message
                                _downloadFilename.value = state.filename
                            }

                            is OllamaDownloadState.Extracting -> {
                                _downloadMessage.value = "Extracting ${_downloadFilename.value}…"
                                _downloadProgress.value = 0.9
                                // Keep filename visible — don't blank it (avoids layout flicker)
                            }

                            is OllamaDownloadState.Completed -> {
                                _downloadProgress.value = 1.0
                                _downloadMessage.value = "Download complete!"
                                // Keep filename visible — don't blank it (avoids layout flicker)
                                log("[AUTO-SETUP] Ollama binary downloaded successfully.")
                            }

                            is OllamaDownloadState.Error -> {
                                log("[AUTO-SETUP] Download failed: ${state.message}")
                                _lastSetupError.value = "Download failed: ${state.message}"
                                _downloadMessage.value = "Download failed: ${state.message}"
                                _downloadFilename.value = ""
                                _ollamaStatus.value = OllamaStatus.NotInstalled
                                return@collect
                            }

                            else -> {}
                        }
                    }
                    
                    // Proceed to step 4 only when download completes successfully
                    launchOllamaAndPollHealth(gpu)
                    
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) {
                        log("[AUTO-SETUP] Download cancelled by user.")
                        throw e // Let coroutines handle cancellation naturally
                    } else {
                        log("[AUTO-SETUP] Download error: ${e.message}")
                        _lastSetupError.value = "Download error: ${e.message}"
                        _downloadMessage.value = "Error: ${e.message}"
                        _ollamaStatus.value = OllamaStatus.NotInstalled
                    }
                } finally {
                    isOllamaSettingUp.set(false)
                }
            }
            return  // download job handles the rest asynchronously
        }

        // 4. Launch bundled Ollama directly if already downloaded
        try {
            launchOllamaAndPollHealth(gpu)
            log("[AUTO-SETUP] Auto-setup complete.")
        } finally {
            isOllamaSettingUp.set(false)
        }
    }

    /**
     * Polls health only — used when the bundled process is already running
     * but we need to wait for it to become responsive.
     */
    private suspend fun launchOllamaAndPollHealthOnly() {
        val pollStartMs = System.currentTimeMillis()
        var healthy = false
        while (System.currentTimeMillis() - pollStartMs < AppConstants.OLLAMA_HEALTH_POLL_TIMEOUT_MS) {
            if (ollamaClient.checkHealth()) {
                healthy = true
                break
            }
            kotlinx.coroutines.delay(AppConstants.OLLAMA_HEALTH_POLL_INTERVAL_MS)
        }
        if (!healthy) {
            log("[AUTO-SETUP] Ollama did not respond within ${AppConstants.OLLAMA_HEALTH_POLL_TIMEOUT_MS / 1000}s.")
            _ollamaStatus.value = OllamaStatus.NotRunning
            return
        }
        log("[AUTO-SETUP] Ollama is healthy!")
        _ollamaStatus.value = OllamaStatus.Running
        preloadModelAndCheckHealth()
        log("[AUTO-SETUP] Auto-setup complete.")
    }

    private suspend fun launchOllamaAndPollHealth(gpu: GpuType) {
        val binaryPath = OllamaDownloader.getBinaryPath()
        if (binaryPath == null) {
            log("[AUTO-SETUP] Binary path is null after download. Falling back to manual setup.")
            _lastSetupError.value = "Ollama binary not found after download."
            _ollamaStatus.value = OllamaStatus.NotInstalled
            return
        }

        log("[AUTO-SETUP] Launching Ollama from: $binaryPath")
        _ollamaStatus.value = OllamaStatus.Installing
        _downloadMessage.value = "Starting AI engine…"

        val launched = ollamaManager.startBundled(binaryPath)
        if (!launched) {
            log("[AUTO-SETUP] Failed to launch Ollama process.")
            _lastSetupError.value = "Failed to launch Ollama process. Check app permissions."
            _ollamaStatus.value = OllamaStatus.NotRunning
            return
        }

        // 5. Health poll — wait for Ollama to be responsive
        log("[AUTO-SETUP] Waiting for Ollama to become responsive…")
        val pollStartMs = System.currentTimeMillis()
        var healthy = false
        while (System.currentTimeMillis() - pollStartMs < AppConstants.OLLAMA_HEALTH_POLL_TIMEOUT_MS) {
            if (ollamaClient.checkHealth()) {
                healthy = true
                break
            }
            kotlinx.coroutines.delay(AppConstants.OLLAMA_HEALTH_POLL_INTERVAL_MS)
        }

        if (!healthy) {
            log("[AUTO-SETUP] Ollama did not respond within ${AppConstants.OLLAMA_HEALTH_POLL_TIMEOUT_MS / 1000}s.")
            _lastSetupError.value = "Ollama did not respond within ${AppConstants.OLLAMA_HEALTH_POLL_TIMEOUT_MS / 1000}s."
            _ollamaStatus.value = OllamaStatus.NotRunning
            return
        }

        log("[AUTO-SETUP] Ollama is healthy!")
        _ollamaStatus.value = OllamaStatus.Running

        // 6. Preload model into memory (warmup gate)
        preloadModelAndCheckHealth()
        log("[AUTO-SETUP] Auto-setup complete.")
    }

    fun retryCheck() {
        checkOllamaService()
    }

    fun startOllama() {
        scope.launch {
            _lastSetupError.value = ""  // Clear previous error
            _ollamaStatus.value = OllamaStatus.Installing
            if (FeatureDriver.shouldUseBundledOllama) {
                // Bundled mode: re-run auto-setup
                autoSetupOllama()
            } else {
                // Legacy mode
                if (ollamaManager.startOllama()) {
                    _ollamaStatus.value = OllamaStatus.Running
                } else {
                    _ollamaStatus.value = OllamaStatus.NotRunning
                }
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
        val isSingleFile = PlatformStorage.isFile(rootPath)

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
        val appDir = PlatformStorage.getAppDataDir()
        val suffix = if (appDir.endsWith("/") || appDir.endsWith("\\")) "" else "/"
        return "${appDir}${suffix}chats_$workspaceId.json"
    }

    private fun saveChats() {
        if (!FeatureDriver.shouldEnableChatHistory) return
        val workspaceId = currentWorkspace?.id ?: return
        val path = getChatsFilePath(workspaceId)
        val tabs = _tabs.value
        scope.launch(Dispatchers.IO) {
            try {
                // Use built-in serialization if available or manual JSON for simplicity if quick
                // Since we added @Serializable, we can use Json
                val json =
                    kotlinx.serialization.json.Json { prettyPrint = true; ignoreUnknownKeys = true }
                val content = json.encodeToString(
                    kotlinx.serialization.builtins.ListSerializer(ChatTab.serializer()),
                    tabs
                )
                PlatformStorage.writeText(path, content)
                log("Saved ${tabs.size} chats to $path")
            } catch (e: Exception) {
                log("Error saving chats: ${e.message}")
            }
        }
    }

    private fun loadChats(workspaceId: String) {
        if (!FeatureDriver.shouldEnableChatHistory) return
        val path = getChatsFilePath(workspaceId)
        scope.launch(Dispatchers.IO) {
            try {
                if (PlatformStorage.exists(path)) {
                    val content = PlatformStorage.readText(path)
                    if (!content.isNullOrBlank()) {
                        val json = kotlinx.serialization.json.Json {
                            prettyPrint = true; ignoreUnknownKeys = true
                        }
                        val loadedTabs = json.decodeFromString(
                            kotlinx.serialization.builtins.ListSerializer(ChatTab.serializer()),
                            content
                        )
                        _tabs.value = loadedTabs
                        if (loadedTabs.isNotEmpty()) {
                            _activeTabId.value = loadedTabs.last().id
                            // load file content if needed
                            loadedTabs.last().filePath?.let { fp ->
                                _activeFileContent.value = PlatformStorage.readText(fp)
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
            val content = PlatformStorage.readText(path)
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
        val newId = PlatformStorage.getCurrentTimeMillis().toString()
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
            val newId = PlatformStorage.getCurrentTimeMillis().toString()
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
                        _activeFileContent.value = PlatformStorage.readText(last.filePath)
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
                _activeFileContent.value = PlatformStorage.readText(tab.filePath)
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

        data class Progress(val indexed: Int, val total: Int, val currentFile: String) :
            IndexingUiState()

        data class Finalizing(val message: String) : IndexingUiState()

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
            indexingService = IndexingService(
                ollamaClient,
                newVectorDb,
                modelEmbedding,
                _selectedChatModel.value,
                logger = { msg -> log(msg) })



            if (existing != null) {
                // Reuse Logic
                log("Opening existing workspace: ${existing.name}")
                currentWorkspace =
                    existing.copy(lastOpened = PlatformStorage.getCurrentTimeMillis())
                workspaceRepository.saveWorkspace(currentWorkspace!!)
                _workspaces.value =
                    workspaceRepository.getWorkspaces().sortedByDescending { it.lastOpened }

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
                    ProjectWorkspace(
                        id = id,
                        name = path.replace("\\", "/").split("/").last(),
                        rootPath = path,
                        embeddingDbPath = dbPath,
                        lastOpened = PlatformStorage.getCurrentTimeMillis(),
                        lastIndexed = 0,
                    )
                currentWorkspace = workspace
                workspaceRepository.saveWorkspace(workspace)
                _workspaces.value =
                    workspaceRepository.getWorkspaces().sortedByDescending { it.lastOpened }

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
        if (PlatformStorage.isFile(path)) {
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
            val newVectorDb = VectorDatabase(dbPath)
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
            _workspaces.value =
                workspaceRepository.getWorkspaces().sortedByDescending { it.lastOpened }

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
                is IndexingStatus.Progress -> {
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
                    currentWorkspace =
                        currentWorkspace?.copy(lastIndexed = PlatformStorage.getCurrentTimeMillis())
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
                    val path =
                        if (event is FileEvent.Created) event.path else (event as FileEvent.Modified).path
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
        val defaultId = PlatformStorage.getCurrentTimeMillis().toString()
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
                _modelPreloadStatus.value =
                    "Loading model ${_selectedChatModel.value}... (may take 2-5 minutes)"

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
                    _modelPreloadStatus.value =
                        "Model loading in background (responses will be slower on first message)"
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
        // Defensive: ensure reasoningEngine is on the correct backend before entering chat
        ensureCorrectBackendActive()
        _currentStep.value = WizardStep.Chat
        // Auto-preload model when navigating to chat
        preloadModelAndCheckHealth()
    }

    /**
     * Ensures [reasoningEngine] is pointing at the correct backend based on [appConfig.activeBackend].
     * Safety net for cases where config was loaded but the engine wasn't switched.
     */
    private fun ensureCorrectBackendActive() {
        when (appConfig.activeBackend) {
            BackendType.GITHUB_MODELS -> {
                if (githubModelsBackend != null) {
                    reasoningEngine.switchBackend(githubModelsBackend!!)
                    log("✅ [ensureBackend] Confirmed GitHub Models backend active.")
                } else if (appConfig.githubToken.isNotBlank()) {
                    // Token is available but backend was never created — create it now
                    val backend = GitHubModelsBackend(
                        token = appConfig.githubToken,
                        model = appConfig.cloudModel
                    )
                    githubModelsBackend = backend
                    reasoningEngine.switchBackend(backend)
                    log("✅ [ensureBackend] Created and switched to GitHub Models backend (recovery).")
                } else {
                    log("⚠️ [ensureBackend] GITHUB_MODELS active but no token — falling back to Ollama.")
                    appConfig = appConfig.copy(activeBackend = BackendType.OLLAMA)
                    reasoningEngine.switchBackend(ollamaBackend)
                }
            }
            BackendType.OLLAMA -> {
                reasoningEngine.switchBackend(ollamaBackend)
            }
        }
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
                val configModel = appConfig.ollamaChatModel
                val finalModel = if (_availableModels.any { it.id == configModel }) configModel else ModelDefaults.CHAT_MODEL
                
                _selectedChatModel.value = finalModel
                _thinkingEnabled.value = ModelDefaults.supportsThinking(finalModel)
                log("Using config chat model: $finalModel (from config: $configModel)")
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
                    ollamaEmbeddingProvider =
                        OllamaEmbeddingProvider(ollamaClient, appConfig.ollamaEmbeddingModel)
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
                    val root =
                        if (path.endsWith("/") || path.endsWith("\\")) path.dropLast(1) else path
                    val kgPath = "$root/.ai/knowledge_graph.json"
                    if (PlatformStorage.exists(kgPath)) PlatformStorage.readText(kgPath) else null
                }

                // Cloud Backend Check
                if (appConfig.activeBackend == BackendType.OLLAMA) {
                    // Health check + warmup (keep in ViewModel — these are Ollama-specific wizard operations)
                    log("[STEP PRE] Verifying Ollama health...")
                    val ollamaHealthy = try {
                        ollamaClient.checkHealth()
                    } catch (e: Exception) {
                        false
                    }
                    if (!ollamaHealthy) {
                        throw Exception("Ollama is not responding. Try: 1) Restart Ollama, 2) Check system resources")
                    }
                    log("✓ Ollama health OK")

                    log("[STEP PRE] Warming up model $chatModel...")
                    try {
                        ollamaClient.warmupModel(chatModel)
                    } catch (e: Exception) {
                        log("Warmup timed out: ${e.message}")
                    }

                    // Update OllamaBackend model to match selected chat model
                    reasoningEngine.switchBackend(ollamaBackend)
                } else {
                    log("Using Cloud Backend: ${appConfig.activeBackend} (Skipping Ollama setup)")
                    // Ensure the correct backend is active
                    ensureCorrectBackendActive()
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
                        val msg =
                            ChatMessage(content, false, PlatformStorage.getCurrentTimeMillis())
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
                            docs.map {
                                HybridRetriever.ScoredDocument(
                                    it.filePath,
                                    it.content,
                                    1.0,
                                    "embedding"
                                )
                            }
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
                        if (chunk.completionTokens != null) tokenUsageCompletion =
                            chunk.completionTokens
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
                                    msgs[msgs.lastIndex] =
                                        msgs.last().copy(content = displayContent)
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
                    val errorMsg =
                        "No response received. The model might be failing or the context is too large."
                    insertAiMessageIfNeeded(errorMsg)
                }

                saveChats()
                log("Response complete (${accumulatedResponse.length} chars).")
            } catch (e: TimeoutCancellationException) {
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

