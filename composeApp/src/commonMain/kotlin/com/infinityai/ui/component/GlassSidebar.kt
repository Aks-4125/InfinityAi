package com.infinityai.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.infinityai.ui.theme.GlassAccent
import com.infinityai.ui.theme.GlassTextPrimary
import com.infinityai.ui.theme.GlassTextSecondary
import com.infinityai.ui.theme.GlassTypography

@Composable
fun GlassSidebar(
    modifier: Modifier = Modifier,
    onNewChat: () -> Unit,
    onSettings: () -> Unit
) {
    GlassSurface(
        modifier = modifier
            .width(260.dp)
            .fillMaxHeight(),
        shape = RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            // Header / New Chat
            GlassButton(
                onClick = onNewChat,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "New Chat",
                        tint = GlassTextPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "New Chat",
                        style = GlassTypography.button
                    )
                }
            }
            
            Spacer(Modifier.height(24.dp))
            Text(
                text = "Recent",
                style = GlassTypography.body2,
                modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
            )
            
            // Placeholder List
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                GlassSidebarItem("Project Architect Plan", Icons.Default.List) {}
                GlassSidebarItem("Refactor User Auth", Icons.Default.List) {}
                GlassSidebarItem("Fix NullPointer", Icons.Default.List) {}
            }
            
            Spacer(Modifier.weight(1f))
            
            // Settings
            GlassSidebarItem("Settings", Icons.Default.Settings, onClick = onSettings)
        }
    }
}

@Composable
fun GlassSidebarItem(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 10.dp, horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = GlassTextSecondary,
            modifier = Modifier.width(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = text,
            style = GlassTypography.body2.copy(color = GlassTextPrimary),
            maxLines = 1
        )
    }
}
