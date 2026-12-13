package com.infinityai.backend.indexing

import com.infinityai.backend.OllamaClient
import kotlinx.serialization.InternalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class FeatureComponent(
    val layer: String? = null, // UI, Data, Domain
    val components: Map<String, String>, // "repository" -> "AuthRepository.kt"
    val technologies: List<String> = emptyList(),
    val tests: List<String> = emptyList()
)

@OptIn(InternalSerializationApi::class)
class KnowledgeGraphGenerator(
    private val ollamaClient: OllamaClient,
    private val model: String
) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    suspend fun generateGraph(filePaths: List<String>): String {
        // Filter for relevant source files to reduce noise
        val relevantFiles = filePaths.filter {
            val f = it.lowercase()
            val ext = f.substringAfterLast(".", "")
            com.infinityai.common.AppConstants.FileExtensions.ALL_INDEXABLE.contains(ext)
        }.sorted()

        if (relevantFiles.isEmpty()) return "{}"

        // We can't send thousands of files if the project is huge.
        // Let's create a consolidated list string.
        // If it's too large, we might need a more sophisticated strategy (chunking),
        // but for now, let's assume reasonable project size or take top 2000 files.
        val fileListString = relevantFiles.take(2000).joinToString("\n")

        val prompt = """
            You are a Senior Software Architect. Your task is to analyze the file structure of a project and generate a Knowledge Graph in JSON format.
            
            GOAL: Group files into logical "Features" or "Modules" and identify their key architectural components.
            
            INPUT FILES:
            $fileListString
            
            INSTRUCTIONS:
            1. Identify distinct features (e.g., 'Auth', 'Dashboard', 'Settings').
            2. For each feature, look for:
               - entryPoint (Screens, Activities, ViewModels, ViewControllers, Routers)
               - repository (Data layer, Managers)
               - api/datasource (Network/DB, Providers)
               - tests
            3. Output STRICT JSON format. No markdown, no conversation.
            
            EXAMPLE OUTPUT FORMAT:
            {
              "Auth": {
                "layer": "Feature",
                "components": {
                  "ui": "AuthScreen.kt",
                  "viewModel": "AuthViewModel.kt",
                  "data": "AuthRepository.kt"
                },
                "tests": ["AuthViewModelTest.kt"]
              },
               "Network": {
                "layer": "Core",
                "components": {
                   "client": "NetworkModule.kt",
                   "ios_client": "NetworkManager.swift"
                }
               }
            }
            
            Generate the JSON now.
        """.trimIndent()

        return try {
            // We use generate (not chat) for raw output processing usually, but if OllamaClient only has generate, use that.
            // Using a high temperature might be bad for JSON, but let's trust the model's instruction following.
            // We will use the 'model' passed in (likely the chat model as it's smarter than the embedding model).
            
            // Note: We need a non-streaming generation method. 
            // If OllamaClient only has streaming, we collect it.
            var response = ""
            ollamaClient.generateStream(model, prompt, false).collect {
                response += (it.response ?: "")
            }
            
            // Basic cleanup to ensure we get just the JSON block if the model chats
            extractJson(response)
        } catch (e: Exception) {
            println("KnowledgeGraphGenerator: Error generating graph: ${e.message}")
            "{}"
        }
    }

    private fun extractJson(text: String): String {
        val start = text.indexOf("{")
        val end = text.lastIndexOf("}")
        if (start != -1 && end != -1 && end > start) {
            return text.substring(start, end + 1)
        }
        return text // Fallback, maybe it's raw JSON
    }
}
