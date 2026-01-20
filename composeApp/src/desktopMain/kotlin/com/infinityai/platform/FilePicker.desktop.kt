package com.infinityai.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import javax.swing.JFileChooser
import javax.swing.UIManager

actual class FilePicker {
    actual fun pickDirectory(): String? {
        // Set native look and feel
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName())
        } catch (e: Exception) {
            e.printStackTrace()
        }

        val chooser = JFileChooser()
        chooser.fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
        chooser.dialogTitle = "Select Project Root"

        val result = chooser.showOpenDialog(null)
        return if (result == JFileChooser.APPROVE_OPTION) {
            val path = chooser.selectedFile.absolutePath
            println("FilePicker: Selected path: $path")
            path
        } else {
            println("FilePicker: Selection cancelled")
            null
        }
    }

    actual fun pickFile(): String? {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName())
        } catch (e: Exception) {
            e.printStackTrace()
        }

        val chooser = JFileChooser()
        chooser.fileSelectionMode = JFileChooser.FILES_ONLY
        chooser.dialogTitle = "Select Code File"

        val result = chooser.showOpenDialog(null)
        return if (result == JFileChooser.APPROVE_OPTION) {
            val path = chooser.selectedFile.absolutePath
            println("FilePicker: Selected file path: $path")
            path
        } else {
            println("FilePicker: Selection cancelled")
            null
        }
    }
}

@Composable
actual fun rememberFilePicker(): FilePicker {
    return remember { FilePicker() }
}
