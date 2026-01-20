package com.infinityai.ui.component

import androidx.compose.foundation.HorizontalScrollbar
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import com.infinityai.ui.theme.GlassTypography

data class FileNode(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val children: List<FileNode> = emptyList(),
    val isExpanded: Boolean = false, // Helper for UI initialization if needed, mostly handled by local state
)

@Composable
fun FileTree(
    items: List<FileNode>,
    onItemClick: (FileNode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val horizontalScrollState = rememberScrollState()

    // Dynamic width calculation to support horizontal scroll
    var maxContentWidth by remember { mutableStateOf(0.dp) }
    val density = androidx.compose.ui.platform.LocalDensity.current

    Box(modifier = modifier) {
        Box(
            modifier =
                Modifier
                    .horizontalScroll(horizontalScrollState)
                    .fillMaxHeight(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.width(maxContentWidth.coerceAtLeast(200.dp)),
            ) {
                items(items) { node ->
                    FileTreeItem(
                        node = node,
                        onClick = onItemClick,
                        level = 0,
                        onWidthChanged = { widthPx ->
                            val widthDp = with(density) { widthPx.toDp() }
                            if (widthDp > maxContentWidth) {
                                maxContentWidth = widthDp
                            }
                        },
                    )
                }
            }
        }

        VerticalScrollbar(
            adapter = rememberScrollbarAdapter(listState),
            modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
        )

        HorizontalScrollbar(
            adapter = rememberScrollbarAdapter(horizontalScrollState),
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
        )
    }
}

@Composable
fun FileTreeItem(
    node: FileNode,
    onClick: (FileNode) -> Unit,
    level: Int,
    onWidthChanged: ((Int) -> Unit)? = null, // Callback for dynamic width
) {
    var expanded by remember(node.path) { mutableStateOf(false) }

    // Indentation for hierarchy
    val paddingLeft = (level * 16).dp

    Column(
        modifier =
            Modifier
                .wrapContentWidth(unbounded = true) // Allow measuring beyond parent bounds
                .onGloballyPositioned { coordinates ->
                    onWidthChanged?.invoke(coordinates.size.width)
                },
    ) {
        Row(
            modifier =
                Modifier
                    .clickable {
                        if (node.isDirectory) {
                            expanded = !expanded
                        } else {
                            onClick(node)
                        }
                    }
                    .padding(start = paddingLeft, top = 4.dp, bottom = 4.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Icon handling
            val icon =
                if (node.isDirectory) {
                    if (expanded) Icons.Default.FolderOpen else Icons.Default.Folder
                } else {
                    Icons.Default.Description
                }

            val tint = if (node.isDirectory) Color(0xFFE6DB74) else MaterialTheme.colorScheme.onSurfaceVariant

            // Disclosure triangle for dirs
            if (node.isDirectory) {
                Icon(
                    imageVector = if (expanded) Icons.Default.KeyboardArrowDown else Icons.Default.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            } else {
                Spacer(Modifier.size(16.dp))
            }

            Spacer(Modifier.width(4.dp))

            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp),
            )

            Spacer(Modifier.width(8.dp))

            Text(
                text = node.name,
                style = GlassTypography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Children rendering
        if (expanded && node.children.isNotEmpty()) {
            node.children.forEach { child ->
                FileTreeItem(child, onClick, level + 1, onWidthChanged)
            }
        }
    }
}
