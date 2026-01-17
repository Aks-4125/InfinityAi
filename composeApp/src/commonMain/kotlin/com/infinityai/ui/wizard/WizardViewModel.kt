package com.infinityai.ui.wizard

import com.infinityai.backend.OllamaClient
import com.infinityai.backend.OllamaManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

class WizardViewModel {
    private val scope = CoroutineScope(Dispatchers.Main)
    
    // Services
    private val workspaceRepository = com.infinityai.data.WorkspaceRepository()
    private val fileWatcherService = com.infinityai.service.FileWatcherService()
    
    // Theme State
    private val _isDarkMode = MutableStateFlow(false) // Default to Light
    val isDarkMode = _isDarkMode.asStateFlow()
    
    // Debug Logs
    private val _debugLogs = MutableStateFlow<List<String>>(emptyList())
    val debugLogs = _debugLogs.asStateFlow()

    fun log(message: String) {
        val entry = "DEBUG: $message"
        _debugLogs.value = _debugLogs.value + entry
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
    
    private val ollamaManager = OllamaManager()
    private val ollamaClient = OllamaClient()
    
    // Dynamic Backend State
    private var vectorDb: com.infinityai.backend.indexing.VectorDatabase? = null
    private var indexingService: com.infinityai.backend.indexing.IndexingService? = null
    private var currentWorkspace: com.infinityai.domain.ProjectWorkspace? = null

    private val _currentStep = MutableStateFlow(WizardStep.Welcome)
    val currentStep = _currentStep.asStateFlow()

    private val _ollamaStatus = MutableStateFlow<OllamaStatus>(OllamaStatus.Checking)
    val ollamaStatus = _ollamaStatus.asStateFlow()
    
    // Workspace State
    private val _workspaces = MutableStateFlow<List<com.infinityai.domain.ProjectWorkspace>>(emptyList())
    val workspaces = _workspaces.asStateFlow()

    init {
        scope.launch(Dispatchers.IO) {
            _workspaces.value = workspaceRepository.getWorkspaces().sortedByDescending { it.lastOpened }
        }
        
        // Listen to File Events
        scope.launch(Dispatchers.IO) {
            fileWatcherService.events.collect { event ->
                handleFileEvent(event)
            }
        }
    }

    fun nextStep() {
        when (_currentStep.value) {
            WizardStep.Welcome -> {
                _currentStep.value = WizardStep.OllamaSetup
                checkOllama()
            }
            WizardStep.OllamaSetup -> _currentStep.value = WizardStep.ProjectSelection
            else -> {}
        }
    }


    private fun checkOllama() {
        scope.launch {
            _ollamaStatus.value = OllamaStatus.Checking
            if (ollamaManager.isOllamaRunning()) {
                val tags = ollamaClient.getTags()
                val hasDeepSeek = tags.any { it.contains(MODEL_CHAT) }
                val hasNomic = tags.any { it.contains(MODEL_EMBEDDING) }
                
                if (hasDeepSeek && hasNomic) {
                    _ollamaStatus.value = OllamaStatus.Running
                } else {
                    _ollamaStatus.value = OllamaStatus.ModelMissing
                }
            } else if (ollamaManager.isOllamaInstalled()) {
                _ollamaStatus.value = OllamaStatus.NotRunning
            } else {
                _ollamaStatus.value = OllamaStatus.NotInstalled
            }
        }
    }



    // Model Constants
    private val MODEL_EMBEDDING = "nomic-embed-text"
    private val MODEL_CHAT = "deepseek-r1:14b" // Configurable
    
    fun downloadModel() {
        scope.launch {
            _ollamaStatus.value = OllamaStatus.DownloadingModel
            val nomicSuccess = ollamaClient.pullModel(MODEL_EMBEDDING)
            val deepseekSuccess = ollamaClient.pullModel(MODEL_CHAT)
            
            if (nomicSuccess && deepseekSuccess) {
                _ollamaStatus.value = OllamaStatus.Running
            } else {
                _ollamaStatus.value = OllamaStatus.ModelMissing
            }
        }
    }
    
    // ... (rest of simple methods omitted for brevity if not changed) ...

    private fun internalSubmitQuery(query: String) {
        scope.launch {
            try {
                // 1. Generate embedding
                val queryEmbedding = ollamaClient.generateEmbeddings(MODEL_EMBEDDING, query)
                
                // 2. Search (Increased to 20)
                val db = vectorDb
                val contextDocs = db?.search(queryEmbedding, limit = 20) ?: emptyList()
                log("DEBUG: Query '$query' found ${contextDocs.size} matches.")
                
                // 3. Format Context with XML
                val contextText = contextDocs.joinToString("\n") { 
                    """
                    <context_file path="${it.filePath}">
                    ${it.content}
                    </context_file>
                    """.trimIndent() 
                }
                
                // 4. Construct prompt with history
                val historyContext = _chatHistory.value.takeLast(10).joinToString("\n") { msg ->
                    if (msg.isUser) "User: ${msg.content}" else "Assistant: ${msg.content}"
                }
                
                val prompt = """
                    <system>
                    You are an expert coding assistant designed to help with a large codebase.
                    I will provide you with RELEVANT CODE CONTEXT from the project and the CONVERSATION HISTORY.
                    
                    Instructions:
                    1. Use the provided <context_file> blocks to answer the question.
                    2. If the context contains the answer, cite the file name.
                    3. If the context is insufficient, state that you need more information or specific files.
                    4. Do not hallucinate code that is not in the context.
                    </system>

                    <code_context>
                    $contextText
                    </code_context>
                    
                    <history>
                    $historyContext
                    </history>
                    
                    <user_query>
                    $query
                    </user_query>
                """.trimIndent()
                
                // 5. Generate answer
                val answer = ollamaClient.generate(MODEL_CHAT, prompt)
                
                val aiMsg = ChatMessage(answer, false)
                val updatedList = _chatHistory.value.toMutableList()
                updatedList.add(aiMsg)
                _chatHistory.value = updatedList
            } catch (e: Exception) {
                val errorMsg = ChatMessage("Error: ${e.message}", false)
                val updatedList = _chatHistory.value.toMutableList()
                updatedList.add(errorMsg)
                _chatHistory.value = updatedList
                log("Error generating response: ${e.stackTraceToString()}")
            } finally {
                _isAnswerLoading.value = false
            }
        }
    }
}
 
data class ChatMessage(val content: String, val isUser: Boolean)

