package com.infinityai.ui.wizard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Info
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infinityai.domain.ProjectWorkspace
import com.infinityai.ui.component.GlassCard
import com.infinityai.ui.theme.GlassAccent
import com.infinityai.ui.theme.GlassTextPrimary
import com.infinityai.ui.theme.GlassTextSecondary
import com.infinityai.ui.theme.GlassTypography

@Composable
fun ProjectHistoryList(
    workspaces: List<ProjectWorkspace>,
    onSelect: (ProjectWorkspace) -> Unit
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(workspaces) { workspace ->
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(workspace) },
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.List,
                        contentDescription = "Project",
                        tint = GlassAccent,
                        modifier = Modifier.padding(end = 16.dp)
                    )
                    
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = workspace.name,
                            style = GlassTypography.body1.copy(color = GlassTextPrimary)
                        )
                        DisplayPath(workspace.rootPath)
                    }
                    
                    DisplayTime(workspace.lastOpened)
                }
            }
        }
    }
}

@Composable
private fun DisplayPath(path: String) {
    Text(
        text = path,
        style = GlassTypography.caption.copy(color = GlassTextSecondary),
        maxLines = 1,
        modifier = Modifier.padding(top = 2.dp)
    )
}

@Composable
private fun DisplayTime(timestamp: Long) {
    // Simple time logic or use java.time if available
    // For now simple placeholder or basic formatting
    Text(
        text = "Recently", 
        style = GlassTypography.caption.copy(fontSize = 10.sp, color = GlassTextSecondary)
    )
}
