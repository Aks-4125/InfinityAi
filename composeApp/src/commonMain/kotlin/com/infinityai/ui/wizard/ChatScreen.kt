package com.infinityai.ui.wizard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Divider
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infinityai.ui.component.GlassButton
import com.infinityai.ui.component.GlassChatBubble
import com.infinityai.ui.component.GlassSurface
import com.infinityai.ui.component.GlassTextField
import com.infinityai.ui.theme.GlassTextPrimary
import com.infinityai.ui.theme.GlassTextSecondary
import com.infinityai.ui.theme.GlassTypography
import com.infinityai.ui.util.MarkdownDisplay
import com.infinityai.ui.util.MarkdownParser
import infinityai.composeapp.generated.resources.Res
import io.github.alexzhirkevich.compottie.LottieAnimation
import io.github.alexzhirkevich.compottie.LottieCompositionSpec
import io.github.alexzhirkevich.compottie.rememberLottieComposition
import org.jetbrains.compose.resources.ExperimentalResourceApi

@OptIn(ExperimentalResourceApi::class)
@Composable
fun ChatScreen(viewModel: WizardViewModel) {
    var query by remember { mutableStateOf("") }
    val chatHistory by viewModel.chatHistory.collectAsState()
    val isAnswerLoading by viewModel.isAnswerLoading.collectAsState()

    Row(
        modifier = Modifier.fillMaxSize()
            .padding(16.dp), // Global padding for the "floating window" feel
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // --- sidebar: Project Explorer ---
        GlassSurface(
            modifier = Modifier.width(260.dp).fillMaxHeight(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                GlassButton(
                    onClick = { viewModel.startNewChat() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = GlassTextPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("New Chat", style = GlassTypography.button)
                    }
                }
                
                Spacer(Modifier.height(24.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Project Explorer",
                        style = GlassTypography.h3,
                        color = GlassTextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    androidx.compose.material.IconButton(onClick = { viewModel.refreshProjectContext() }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh Context",
                            tint = com.infinityai.ui.theme.GlassAccent
                        )
                    }
                }

                val count by viewModel.docCount.collectAsState()
                Text(
                    text = "Indexed Chunks: $count",
                    style = GlassTypography.caption,
                    color = GlassTextSecondary
                )
                
                Spacer(Modifier.height(16.dp))
                Divider(color = GlassTextSecondary.copy(alpha = 0.2f))
                Spacer(Modifier.height(16.dp))

                val fileList by viewModel.indexedFiles.collectAsState()
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(fileList) { path ->
                        val filename = path.replace("\\", "/").split("/").last()
                        Text(
                            text = "• $filename",
                            style = GlassTypography.body2,
                            color = GlassTextSecondary,
                            maxLines = 1,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }
                }
                
                Spacer(Modifier.height(16.dp))
                Divider(color = GlassTextSecondary.copy(alpha = 0.2f))
                Spacer(Modifier.height(8.dp))
                
                // Debug Logs
                Text("Debug Logs", style = GlassTypography.button, color = GlassTextSecondary)
                val debugLogs by viewModel.debugLogs.collectAsState()
                LazyColumn(modifier = Modifier.height(150.dp).fillMaxWidth()) {
                    items(debugLogs.takeLast(20).reversed()) { log ->
                        Text(
                            text = log,
                            style = GlassTypography.body2.copy(fontSize = 10.sp),
                            color = GlassTextSecondary.copy(alpha = 0.7f),
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }

        // --- Chat Area ---
        Column(modifier = Modifier.weight(1f)) {
            // Messages
            // Messages Area
            Box(modifier = Modifier.weight(1f).padding(bottom = 16.dp)) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(chatHistory) { message ->
                        ChatMessageItem(message)
                    }
                }

                if (isAnswerLoading) {
                    // Load Lottie Animation
                    var animationBytes by remember { mutableStateOf<ByteArray?>(null) }

                    LaunchedEffect(Unit) {
                        try {
                            animationBytes = Res.readBytes("files/loading.json")
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }

                    if (animationBytes != null) {
                        val composition by rememberLottieComposition {
                            LottieCompositionSpec.JsonString(animationBytes!!.decodeToString())
                        }
                        
                        LottieAnimation(
                            composition = composition,
                            iterations = Int.MAX_VALUE,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(300.dp)
                                .padding(8.dp)
                        )
                    } else {
                        Text(
                            text = "Thinking...",
                            style = GlassTypography.body2,
                            color = GlassTextSecondary,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(16.dp)
                        )
                    }
                }
            }

//            // Input Area
//            GlassSurface(
//                modifier = Modifier.fillMaxWidth(),
//                shape = RoundedCornerShape(16.dp)
//            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GlassTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = "Ask about your code...",
                        modifier = Modifier.weight(1f)
                            .onKeyEvent { event ->
                                if (event.type == KeyEventType.KeyUp && event.key == Key.Enter && !event.isShiftPressed) {
                                    if (query.isNotBlank()) {
                                        viewModel.submitQuery(query)
                                        query = ""
                                    }
                                    true
                                } else {
                                    false
                                }
                            }
                    )
                    
                    Spacer(Modifier.width(8.dp))
                    
                    GlassButton(
                        onClick = {
                            if (query.isNotBlank()) {
                                viewModel.submitQuery(query)
                                query = ""
                            }
                        },
                        enabled = !isAnswerLoading && query.isNotBlank()
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send",
                            tint = GlassTextPrimary
                        )
                    }
                }
//            }
        }
    }
}

@Composable
fun ChatMessageItem(message: ChatMessage) {
    GlassChatBubble(isUser = message.isUser) {
        if (message.isUser) {
            Text(
                text = message.content,
                style = GlassTypography.body1,
                color = GlassTextPrimary
            )
        } else {
            val blocks = remember(message.content) { MarkdownParser.parse(message.content) }
            MarkdownDisplay(blocks)
        }
    }
}
