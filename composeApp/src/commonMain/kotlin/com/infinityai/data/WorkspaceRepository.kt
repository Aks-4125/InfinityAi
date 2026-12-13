package com.infinityai.data

import com.infinityai.domain.ProjectWorkspace
import com.infinityai.platform.PlatformStorage
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class WorkspaceRepository {
    private val fileName = "workspaces.json"
    private val filePath: String
        get() {
            val dir = PlatformStorage.getAppDataDir()
            return if (dir.endsWith("/") || dir.endsWith("\\")) "${dir}$fileName" else "$dir/$fileName"
        }

    private val jsonFormat =
        Json {
            prettyPrint = true
            ignoreUnknownKeys = true
        }

    fun saveWorkspace(workspace: ProjectWorkspace) {
        val current = getWorkspaces().toMutableList()
        val index = current.indexOfFirst { it.id == workspace.id }
        if (index != -1) {
            current[index] = workspace
        } else {
            current.add(workspace)
        }
        val json = jsonFormat.encodeToString(current)
        PlatformStorage.writeText(filePath, json)
    }

    fun getWorkspaces(): List<ProjectWorkspace> {
        val content = PlatformStorage.readText(filePath) ?: return emptyList()
        return try {
            jsonFormat.decodeFromString(content)
        } catch (e: Exception) {
            println("Error decoding workspaces: ${e.message}")
            emptyList()
        }
    }

    fun getWorkspaceById(id: String): ProjectWorkspace? {
        return getWorkspaces().find { it.id == id }
    }

    fun deleteWorkspace(id: String) {
        val current = getWorkspaces().filter { it.id != id }
        val json = jsonFormat.encodeToString(current)
        PlatformStorage.writeText(filePath, json)
    }
}
