package com.infinityai.common

object AppStrings {
    object Title {
        const val APP_NAME = "InfinityAI"
        const val SETUP_OLLAMA = "Setup Ollama"
        const val MODEL_SELECTION = "Select Local AI Model"
        const val PROJECT_SELECTION = "Select Project"
        const val INDEXING_PROJECT = "Indexing Project"
        const val AI_SETTINGS = "AI Settings"
    }
    
    object Subtitle {
        const val MODEL_SELECTION_DESC = "Choose a model to run fully offline on your machine."
        const val PROJECT_SELECTION_DESC = "Choose the root folder of your codebase."
        const val CREATE_NEW_PROJECT_DESC = "Select a folder to start indexing."
    }
    
    object Language {
        const val ENGLISH = "English"
        const val FRENCH = "Français"
    }
    
    object Message {
        const val OLLAMA_NOT_RUNNING = "Ollama is not running."
        const val OLLAMA_NOT_INSTALLED = "Ollama is not installed."
        const val OLLAMA_CHECKING = "Checking Ollama status..."
        const val OLLAMA_STARTING = "Starting Ollama..."
        const val OLLAMA_IS_RUNNING = "✅ Ollama Service is running"
        const val OLLAMA_INSTALLED_NOT_RUNNING = "Ollama is installed but not running."
        const val OLLAMA_NOT_FOUND_SYSTEM = "Ollama was not found on your system."
        
        const val RECENT_PROJECTS = "Recent Projects"
        
        const val MODEL_MISSING = "Model is missing."
        const val DOWNLOAD_COMPLETE = "Download complete!"
        
        fun insufficientDiskSpace(freeGb: Long) = "Insufficient disk space. Need 10GB, spread only ${freeGb}GB."
        fun ollamaConnectionFailed(path: String) = "Ollama not found or not running. Cannot open project. Path: $path"
        const val OLLAMA_NOT_FOUND_FILE = "Ollama not found. Cannot open file."
        
        const val INDEXING_PREPARING = "Preparing to index..."
        const val INDEXING_COMPLETE = "Indexing Complete!"
        const val LOADING = "Loading..."
    }

    object Action {
        const val NEXT_SELECT_MODEL = "Next: Select Model"
        const val START_OLLAMA = "Start Ollama"
        const val DOWNLOAD_INSTALLER = "Download Installer"
        const val OPEN_BROWSER = "Open Browser"
        const val PROCEED_PROJECT_SELECTION = "Proceed to Project Selection"
        const val DOWNLOAD_AND_CONTINUE = "Download & Continue"
        const val BROWSE_DIR = "Browse Dir"
        const val SELECT_FILE = "Select File"
        const val OPEN_PROJECT = "Open"
        const val START_QUERYING = "Start Querying"
        const val RETRY = "Retry"
        const val DONE = "Done"
        const val CHECK_AGAIN = "Check Again"
        const val INITIALIZING_THOUGHT = "Initializing thought process..."
        const val INDEX_AND_CONTINUE = "Index & Continue"
        const val CREATE_NEW_PROJECT = "Create New Project"
        const val COPY = "Copy"
    }
    
    object Label {
        const val DOWNLOADING_MODELS = "Downloading models... Please wait."
        const val MODEL_READY = "✅ Model Ready!"
        const val DOWNLOAD_PROGRESS = "Download Progress"
        fun license(name: String) = "License: $name"
        const val PROJECT_PATH_PLACEHOLDER = "Project Path"
        
        fun processingFile(filename: String) = "Processing: $filename"
        fun indexedFiles(current: Int, total: Int) = "$current / $total files"
        fun contextWindow(size: Int) = "Context Window: $size tokens"
        const val CONTEXT_WARNING = "Warning: Larger context requires more RAM/VRAM."
        const val CHAT_MODEL = "Chat Model"
        const val EXPLORER = "Explorer"
        const val HISTORY = "History"
        fun indexedChunks(count: Int) = "Indexed Chunks: $count"
        fun activeChats(count: Int) = "$count Active Chats"
        const val SEARCH_PLACEHOLDER = "Search files..."
        const val CONSOLE = "Console"
        const val ASK_PLACEHOLDER = "Ask about your code..."
        const val NEW_CHAT = "New Chat"
        const val RECENTLY = "Recently"
        const val PROJECT = "Project"
    }
    
    object Log {
        fun debug(msg: String) = "DEBUG: $msg"
        fun error(msg: String) = "ERROR: $msg"
    }
}
