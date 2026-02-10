package com.infinityai.ui.wizard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.List
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infinityai.domain.ProjectWorkspace
import com.infinityai.ui.component.GlassCard
import androidx.compose.material3.MaterialTheme
import com.infinityai.ui.theme.GlassTypography
import com.infinityai.common.AppStrings

@Composable
fun ProjectHistoryList(
    workspaces: List<ProjectWorkspace>,
    onSelect: (ProjectWorkspace) -> Unit,
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        items(workspaces) { workspace ->
            com.infinityai.ui.component.GlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(workspace) },
                shape = RoundedCornerShape(24.dp),
                alpha = 0.3f // Light bubble effect
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp, horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Default.List,
                        contentDescription = AppStrings.Label.PROJECT,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(end = 16.dp),
                    )

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = workspace.name,
                            style = GlassTypography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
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
        style = GlassTypography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
        maxLines = 1,
        modifier = Modifier.padding(top = 2.dp),
    )
}

@Composable
private fun DisplayTime(timestamp: Long) {
    // Simple time logic or use java.time if available
    // For now simple placeholder or basic formatting
    Text(
        text = AppStrings.Label.RECENTLY,
        style = GlassTypography.labelSmall.copy(fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant),
    )
}
