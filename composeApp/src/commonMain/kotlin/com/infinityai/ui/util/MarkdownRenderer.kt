package com.infinityai.ui.util

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.infinityai.ui.component.GlassCard
import com.infinityai.ui.util.MdBlock.Blockquote
import com.infinityai.ui.util.MdBlock.Bullet
import com.infinityai.ui.util.MdBlock.CodeBlock
import com.infinityai.ui.util.MdBlock.Divider
import com.infinityai.ui.util.MdBlock.Header
import com.infinityai.ui.util.MdBlock.OrderedListItem
import com.infinityai.ui.util.MdBlock.Table
import com.infinityai.ui.theme.GlassTypography
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.BorderStroke

@Composable
fun MarkdownDisplay(
    blocks: List<MdBlock>,
    modifier: Modifier = Modifier,
) {
    val sections = remember(blocks) { groupBlocksIntoSections(blocks) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        sections.forEach { section ->
            when (section) {
                is MarkdownSection.Leaf -> {
                    RenderBlock(section.block)
                }
                is MarkdownSection.Collapsible -> {
                    CollapsibleHeaderSection(section)
                }
            }
        }
    }
}

private sealed class MarkdownSection {
    data class Leaf(val block: MdBlock) : MarkdownSection()

    data class Collapsible(val header: Header, val children: List<MdBlock>) : MarkdownSection()
}

/**
 * Groups a flat list of blocks into collapsible sections based on Headers.
 * A Header starts a section that consumes all subsequent non-Header blocks
 * (or blocks until the next Header).
 */
private fun groupBlocksIntoSections(blocks: List<MdBlock>): List<MarkdownSection> {
    val result = mutableListOf<MarkdownSection>()
    var currentHeader: Header? = null
    var currentChildren = mutableListOf<MdBlock>()

    fun flush() {
        if (currentHeader != null) {
            result.add(MarkdownSection.Collapsible(currentHeader!!, currentChildren.toList()))
        } else if (currentChildren.isNotEmpty()) {
            // Content before any header
            currentChildren.forEach { result.add(MarkdownSection.Leaf(it)) }
        }
        currentChildren.clear()
        currentHeader = null
    }

    blocks.forEach { block ->
        if (block is Header) {
            flush()
            currentHeader = block
        } else {
            currentChildren.add(block)
        }
    }
    flush()
    return result
}

@Composable
private fun CollapsibleHeaderSection(section: MarkdownSection.Collapsible) {
    // Default to expanded state
    val shouldStartExpanded = true

    var isExpanded by remember { mutableStateOf(shouldStartExpanded) }

    Column(modifier = Modifier.fillMaxWidth()) {
        // Header Row
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clickable { isExpanded = !isExpanded }
                    .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val icon = getHeaderIcon(section.header.text)
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
            }

            val codeBackgroundColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            val codeTextColor = MaterialTheme.colorScheme.onSurfaceVariant
            val linkColor = MaterialTheme.colorScheme.primary
            val styledHeaderText = remember(section.header.text, codeBackgroundColor, codeTextColor, linkColor) {
                parseInlineFormatting(section.header.text, codeBackgroundColor, codeTextColor, linkColor)
            }

            Text(
                text = styledHeaderText,
                style =
                    GlassTypography.titleLarge.copy(
                        fontSize = (20 - (section.header.level * 2)).coerceAtLeast(14).sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )

            val rotation by animateFloatAsState(if (isExpanded) 180f else 0f)
            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = if (isExpanded) "Collapse" else "Expand",
                modifier = Modifier.rotate(rotation),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Content
        AnimatedVisibility(visible = isExpanded) {
            Column(
                modifier = Modifier.padding(start = 16.dp, top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                section.children.forEach { RenderBlock(it) }
            }
        }
    }
}

private fun getHeaderIcon(text: String): ImageVector? {
    val t = text.lowercase()
    return when {
        t.contains("summary") -> Icons.Default.Info
        t.contains("risk") || t.contains("warning") -> Icons.Default.Warning
        t.contains("key files") || t.contains("list") -> Icons.Default.List
        t.contains("suggestion") -> Icons.Default.Star
        else -> null
    }
}

@Composable
private fun RenderBlock(block: MdBlock) {
    when (block) {
        is Header -> {
            Text(block.text, style = GlassTypography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
        }
        is MdBlock.Paragraph -> RenderParagraph(block)
        is CodeBlock -> RenderCodeBlock(block)
        is Bullet -> RenderBullet(block)
        is OrderedListItem -> RenderOrderedListItem(block)
        is Blockquote -> RenderBlockquote(block)
        is Divider -> HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f))
        is Table -> RenderTable(block)
    }
}

@Composable
private fun RenderParagraph(block: MdBlock.Paragraph) {
    FormattedText(text = block.text)
}

@Composable
private fun RenderCodeBlock(block: CodeBlock) {
    val clipboardManager = LocalClipboardManager.current
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
    val containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.3f)

    androidx.compose.material3.Surface(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
        border = androidx.compose.foundation.BorderStroke(1.dp, borderColor)
    ) {
        Column {
            // Header
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (block.language != null) {
                    Text(
                        text = block.language.uppercase(),
                        style = GlassTypography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Spacer(Modifier.width(1.dp))
                }

                Row(
                    modifier =
                        Modifier
                            .clickable { clipboardManager.setText(AnnotatedString(block.code)) }
                            .padding(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Copy",
                        style = GlassTypography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            HorizontalDivider(color = borderColor)

            // Code
            Text(
                text = block.code,
                modifier = Modifier.padding(12.dp),
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun RenderBullet(block: Bullet) {
    Row(modifier = Modifier.padding(start = 8.dp, bottom = 4.dp)) {
        Text("•", modifier = Modifier.padding(end = 8.dp), color = MaterialTheme.colorScheme.onSurface)
        FormattedText(
            text = block.text,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
private fun FormattedText(
    text: String,
    style: TextStyle = GlassTypography.bodyLarge.copy(lineHeight = 24.sp),
    color: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier,
) {
    val codeBackgroundColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    val codeTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    val linkColor = MaterialTheme.colorScheme.primary
    val uriHandler = LocalUriHandler.current

    val styledText = remember(text, codeBackgroundColor, codeTextColor, linkColor) {
        parseInlineFormatting(text, codeBackgroundColor, codeTextColor, linkColor)
    }

    ClickableText(
        text = styledText,
        style = style.merge(TextStyle(color = color)),
        modifier = modifier,
        onClick = { offset ->
            styledText.getStringAnnotations(tag = "URL", start = offset, end = offset)
                .firstOrNull()?.let { annotation ->
                    try { uriHandler.openUri(annotation.item) } catch (_: Exception) {}
                }
        }
    )
}

@Composable
private fun RenderOrderedListItem(block: OrderedListItem) {
    Row(modifier = Modifier.padding(start = 8.dp, bottom = 4.dp)) {
        Text(
            "${block.index}.",
            modifier = Modifier.padding(end = 8.dp).widthIn(min = 20.dp),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyLarge,
        )
        FormattedText(
            text = block.text,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
private fun RenderBlockquote(block: Blockquote) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(vertical = 4.dp),
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                    RoundedCornerShape(2.dp),
                ),
        )
        Spacer(Modifier.width(12.dp))
        FormattedText(
            text = block.text,
            style = GlassTypography.bodyLarge.copy(
                lineHeight = 24.sp,
                fontStyle = FontStyle.Italic,
            ),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
        )
    }
}

@Composable
private fun RenderTable(block: Table) {
    val scrollState = rememberScrollState()
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
    val codeBackgroundColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    val codeTextColor = MaterialTheme.colorScheme.onSurfaceVariant

    androidx.compose.material3.Surface(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.3f),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .horizontalScroll(scrollState)
                .padding(4.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                    .padding(vertical = 8.dp)
            ) {
                block.headers.forEach { header ->
                    val styled = remember(header, codeBackgroundColor, codeTextColor) {
                        parseInlineFormatting(header, codeBackgroundColor, codeTextColor)
                    }
                    Text(
                        text = styled,
                        style = GlassTypography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .widthIn(min = 120.dp)
                            .padding(horizontal = 8.dp)
                    )
                }
            }

            HorizontalDivider(color = borderColor)

            // Data Rows
            block.rows.forEachIndexed { index, row ->
                val rowColor = if (index % 2 == 0) Color.Transparent else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.1f)

                Row(
                    modifier = Modifier
                        .background(rowColor)
                        .padding(vertical = 8.dp)
                ) {
                    block.headers.indices.forEach { colIndex ->
                        val cellText = row.getOrElse(colIndex) { "" }
                        val styled = remember(cellText, codeBackgroundColor, codeTextColor) {
                            parseInlineFormatting(cellText, codeBackgroundColor, codeTextColor)
                        }
                        Text(
                            text = styled,
                            style = GlassTypography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .widthIn(min = 120.dp)
                                .padding(horizontal = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

// Inline formatting parser — supports [links](url), **bold**, *italic*, `code`
private fun parseInlineFormatting(
    text: String,
    codeBackgroundColor: Color,
    codeTextColor: Color,
    linkColor: Color = Color(0xFF64B5F6),
): AnnotatedString {
    return buildAnnotatedString {
        var currentIndex = 0

        val regex = """(\[.*?\]\(.*?\))|(\*\*.*?\*\*)|(\*.*?\*)|(`.*?`)""".toRegex()

        regex.findAll(text).forEach { match ->
            if (match.range.first > currentIndex) {
                append(text.substring(currentIndex, match.range.first))
            }

            val value = match.value
            when {
                value.startsWith("[") && value.contains("](") -> {
                    val linkTextEnd = value.indexOf(']')
                    val linkText = value.substring(1, linkTextEnd)
                    val urlStart = value.indexOf('(', linkTextEnd) + 1
                    val url = value.substring(urlStart, value.length - 1)
                    pushStyle(SpanStyle(
                        color = linkColor,
                        textDecoration = TextDecoration.Underline,
                    ))
                    pushStringAnnotation(tag = "URL", annotation = url)
                    append(linkText)
                    pop()
                    pop()
                }
                value.startsWith("**") -> {
                    val content = value.removePrefix("**").removeSuffix("**")
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                    append(content)
                    pop()
                }
                value.startsWith("*") -> {
                    val content = value.removePrefix("*").removeSuffix("*")
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    append(content)
                    pop()
                }
                value.startsWith("`") -> {
                    val content = value.removePrefix("`").removeSuffix("`")
                    pushStyle(SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        background = codeBackgroundColor,
                        color = codeTextColor,
                    ))
                    append(content)
                    pop()
                }
            }
            currentIndex = match.range.last + 1
        }

        if (currentIndex < text.length) {
            append(text.substring(currentIndex))
        }
    }
}
