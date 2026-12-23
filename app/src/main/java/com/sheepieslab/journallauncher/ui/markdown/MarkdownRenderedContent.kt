/*
 * Copyright 2026 SheepiesLab
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.sheepieslab.journallauncher.ui.markdown

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sheepieslab.journallauncher.domain.markdown.ChecklistItemRef
import com.sheepieslab.journallauncher.domain.markdown.ChecklistSummary
import com.sheepieslab.journallauncher.domain.markdown.MarkdownBlock
import com.sheepieslab.journallauncher.domain.markdown.MarkdownDocument
import com.sheepieslab.journallauncher.domain.markdown.MarkdownInline
import com.sheepieslab.journallauncher.domain.markdown.MarkdownParser
import com.sheepieslab.journallauncher.ui.theme.LocalEInkMode
import com.sheepieslab.journallauncher.ui.theme.WallpaperSurfaceDefaults

@Composable
fun ChecklistProgressPill(
    summary: ChecklistSummary,
    expanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isAllDone = summary.isAllCompleted
    val containerColor = if (isAllDone) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.88f)
    }
    val contentColor = if (isAllDone) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }
    val actionWord = if (expanded) "collapse" else "expand"

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        border = WallpaperSurfaceDefaults.chipBorder(selected = isAllDone),
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier.semantics {
            contentDescription = "${summary.completed} of ${summary.total} checklist items completed, $actionWord"
        }
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 32.dp)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (isAllDone) Icons.Rounded.CheckCircle else Icons.Rounded.CheckBox,
                contentDescription = null,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "${summary.completed}/${summary.total}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
            )
            Icon(
                imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun InlineCardChecklist(
    items: List<ChecklistItemRef>,
    onToggleLine: (Int) -> Unit,
    onOpenEditor: () -> Unit,
    modifier: Modifier = Modifier,
    maxVisibleItems: Int = 8,
    dimmed: Boolean = false
) {
    val visibleItems = items.take(maxVisibleItems)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        visibleItems.forEach { item ->
            ChecklistItemRow(
                item = item,
                onToggle = { onToggleLine(item.lineIndex) },
                dimmed = dimmed,
                compact = true
            )
        }
        if (items.size > maxVisibleItems) {
            TextButton(
                onClick = onOpenEditor,
                modifier = Modifier.padding(top = 2.dp)
            ) {
                Text("Open all ${items.size} items in editor")
            }
        }
    }
}

@Composable
fun MarkdownRenderedContent(
    document: MarkdownDocument,
    onToggleChecklistLine: (Int) -> Unit,
    modifier: Modifier = Modifier,
    dimmed: Boolean = false
) {
    val uriHandler = LocalUriHandler.current
    val openUrl: (String) -> Unit = { url ->
        if (MarkdownParser.isSafeUrl(url)) {
            runCatching { uriHandler.openUri(url) }
        }
    }
    val baseColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (dimmed) 0.72f else 1f)
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val codeBg = MaterialTheme.colorScheme.surfaceContainerHighest

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        document.blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        2 -> MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        else -> MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        text = buildInlineAnnotatedString(
                            inlines = block.inlines,
                            linkColor = primaryColor,
                            codeBackground = codeBg,
                            onOpenUrl = openUrl
                        ),
                        style = style,
                        color = baseColor,
                        modifier = Modifier.padding(top = if (block.level == 1) 4.dp else 2.dp)
                    )
                }

                is MarkdownBlock.Paragraph -> {
                    Text(
                        text = buildInlineAnnotatedString(
                            inlines = block.inlines,
                            linkColor = primaryColor,
                            codeBackground = codeBg,
                            onOpenUrl = openUrl
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = baseColor
                    )
                }

                is MarkdownBlock.ChecklistItem -> {
                    ChecklistItemRow(
                        item = block.item,
                        onToggle = { onToggleChecklistLine(block.item.lineIndex) },
                        dimmed = dimmed,
                        compact = false
                    )
                }

                is MarkdownBlock.BulletItem -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = (block.indentLevel * 18).dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "•",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = mutedColor
                        )
                        Text(
                            text = buildInlineAnnotatedString(
                                inlines = block.inlines,
                                linkColor = primaryColor,
                                codeBackground = codeBg,
                                onOpenUrl = openUrl
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = baseColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MarkdownBlock.OrderedItem -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = (block.indentLevel * 18).dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "${block.number}.",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = mutedColor
                        )
                        Text(
                            text = buildInlineAnnotatedString(
                                inlines = block.inlines,
                                linkColor = primaryColor,
                                codeBackground = codeBg,
                                onOpenUrl = openUrl
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = baseColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MarkdownBlock.Blockquote -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.68f))
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .fillMaxHeight()
                                .background(primaryColor)
                        )
                        Text(
                            text = buildInlineAnnotatedString(
                                inlines = block.inlines,
                                linkColor = primaryColor,
                                codeBackground = codeBg,
                                onOpenUrl = openUrl
                            ),
                            style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                            color = mutedColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                is MarkdownBlock.CodeBlock -> {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = codeBg,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            block.language?.let { lang ->
                                Text(
                                    text = lang,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = mutedColor
                                )
                            }
                            Text(
                                text = block.code,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.horizontalScroll(rememberScrollState())
                            )
                        }
                    }
                }

                MarkdownBlock.HorizontalRule -> {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 4.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ChecklistItemRow(
    item: ChecklistItemRef,
    onToggle: () -> Unit,
    dimmed: Boolean,
    compact: Boolean
) {
    val uriHandler = LocalUriHandler.current
    val haptics = LocalHapticFeedback.current
    val isEInk = LocalEInkMode.current
    val openUrl: (String) -> Unit = { url ->
        if (MarkdownParser.isSafeUrl(url)) {
            runCatching { uriHandler.openUri(url) }
        }
    }
    val textColor = MaterialTheme.colorScheme.onSurface.copy(
        alpha = when {
            isEInk -> if (item.checked) 0.9f else 1f
            item.checked -> 0.72f
            dimmed -> 0.78f
            else -> 1f
        }
    )
    val plainLabel = remember(item.inlines) { MarkdownParser.flattenInlines(item.inlines) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = (item.indentLevel * 18).dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(
                role = Role.Checkbox,
                onClick = {
                    haptics.performHapticFeedback(
                        if (item.checked) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn
                    )
                    onToggle()
                }
            )
            .heightIn(min = if (compact) 40.dp else 44.dp)
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .semantics {
                stateDescription = if (item.checked) "Checked" else "Unchecked"
                contentDescription = plainLabel.ifBlank { "Checklist item" }
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (item.checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
            contentDescription = null,
            tint = if (item.checked) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.size(if (compact) 20.dp else 22.dp)
        )
        Text(
            text = buildInlineAnnotatedString(
                inlines = item.inlines,
                linkColor = MaterialTheme.colorScheme.primary,
                codeBackground = MaterialTheme.colorScheme.surfaceContainerHighest,
                onOpenUrl = openUrl
            ),
            style = (if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium).copy(
                textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None
            ),
            color = textColor,
            maxLines = if (compact) 2 else Int.MAX_VALUE,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

fun buildInlineAnnotatedString(
    inlines: List<MarkdownInline>,
    linkColor: Color,
    codeBackground: Color,
    onOpenUrl: (String) -> Unit
): AnnotatedString = buildAnnotatedString {
    fun appendSpan(span: MarkdownInline) {
        when (span) {
            is MarkdownInline.Text -> append(span.value)
            is MarkdownInline.Bold -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                span.children.forEach(::appendSpan)
            }
            is MarkdownInline.Italic -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                span.children.forEach(::appendSpan)
            }
            is MarkdownInline.Strikethrough -> withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                span.children.forEach(::appendSpan)
            }
            is MarkdownInline.Code -> withStyle(
                SpanStyle(
                    fontFamily = FontFamily.Monospace,
                    background = codeBackground
                )
            ) {
                append(span.value)
            }
            is MarkdownInline.Link -> {
                val linkAnnotation = LinkAnnotation.Url(
                    url = span.url,
                    styles = TextLinkStyles(
                        style = SpanStyle(
                            color = linkColor,
                            textDecoration = TextDecoration.Underline
                        )
                    ),
                    linkInteractionListener = { onOpenUrl(span.url) }
                )
                withLink(linkAnnotation) {
                    append(span.label)
                }
            }
        }
    }
    inlines.forEach(::appendSpan)
}

private const val SAMPLE_MARKDOWN = """## Launch Prep
Review **final** *copy* and run `./gradlew :app:assembleRelease`.
- [x] Back up keystore
- [ ] Smoke test on Pixel
  - [ ] Verify `MIGRATION_2_3`
- [ ] Send [release notes](https://example.com)

> Ship calm, ship clean."""

@Preview(name = "Markdown Preview (Light)")
@Composable
private fun MarkdownRenderedLightPreview() {
    val doc = remember { MarkdownParser.parse(SAMPLE_MARKDOWN) }
    MaterialTheme(colorScheme = lightColorScheme()) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, contentColor = MaterialTheme.colorScheme.onSurface) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChecklistProgressPill(summary = doc.checklistSummary, expanded = true, onClick = {})
                MarkdownRenderedContent(document = doc, onToggleChecklistLine = {})
                Spacer(modifier = Modifier.height(2.dp))
            }
        }
    }
}

@Preview(name = "Markdown Preview (Dark)")
@Composable
private fun MarkdownRenderedDarkPreview() {
    val doc = remember { MarkdownParser.parse(SAMPLE_MARKDOWN) }
    MaterialTheme(colorScheme = darkColorScheme()) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, contentColor = MaterialTheme.colorScheme.onSurface) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ChecklistProgressPill(summary = ChecklistSummary(3, 3), expanded = false, onClick = {})
                MarkdownRenderedContent(document = doc, onToggleChecklistLine = {})
            }
        }
    }
}
