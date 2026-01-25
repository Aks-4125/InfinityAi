package com.infinityai.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Person
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.infinityai.ui.theme.GlassAccent
import androidx.compose.material3.MaterialTheme
import infinityai.composeapp.generated.resources.Res
import infinityai.composeapp.generated.resources.icon_infinity
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.painterResource

@OptIn(ExperimentalResourceApi::class)
@Composable
fun GlassChatBubble(
    isUser: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        if (!isUser) {
            // AI Icon
            GlassSurface(
                modifier = Modifier.padding(top = 4.dp),
                shape = RoundedCornerShape(8.dp),
            ) {
                androidx.compose.foundation.Image(
                    painter = painterResource(Res.drawable.icon_infinity),
                    contentDescription = "AI",
                    modifier = Modifier.padding(8.dp).size(24.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
        }

        // Message Content
        GlassSurface(
            modifier = Modifier.weight(1f, fill = false).padding(end = if (isUser) 0.dp else 48.dp, start = if (isUser) 48.dp else 0.dp),
            shape =
                RoundedCornerShape(
                    topStart = 16.dp,
                    topEnd = 16.dp,
                    bottomStart = if (isUser) 16.dp else 4.dp,
                    bottomEnd = if (isUser) 4.dp else 16.dp,
                ),
        ) {
            Box(modifier = Modifier.padding(16.dp)) {
                SelectionContainer {
                    content()
                }
            }
        }

        if (isUser) {
            Spacer(Modifier.width(12.dp))
            // User Icon
            GlassSurface(
                modifier = Modifier.padding(top = 4.dp),
                shape = RoundedCornerShape(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = "User",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(8.dp),
                )
            }
        }
    }
}
