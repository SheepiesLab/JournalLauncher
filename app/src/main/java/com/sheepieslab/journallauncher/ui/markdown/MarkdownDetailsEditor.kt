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

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatIndentDecrease
import androidx.compose.material.icons.automirrored.rounded.FormatIndentIncrease
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatStrikethrough
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sheepieslab.journallauncher.domain.markdown.MarkdownChecklistMutator
import com.sheepieslab.journallauncher.domain.markdown.MarkdownEditorController
import com.sheepieslab.journallauncher.domain.markdown.MarkdownParser

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarkdownDetailsEditor(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
    initialPreviewMode: Boolean = false
) {
    var isPreviewMode by remember { mutableStateOf(initialPreviewMode) }
    var isFullScreen by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        EditorHeaderRow(
            text = value.text,
            isPreviewMode = isPreviewMode,
            onSelectPreviewMode = { isPreviewMode = it },
            onMoveCompletedToBottom = {
                val updated = MarkdownChecklistMutator.moveCompletedToBottom(value.text)
                onValueChange(TextFieldValue(updated, TextRange(updated.length)))
            },
            onClearCompleted = {
                val updated = MarkdownChecklistMutator.clearCompleted(value.text).orEmpty()
                onValueChange(TextFieldValue(updated, TextRange(updated.length)))
            },
            onExpandFullScreen = { isFullScreen = true }
        )

        if (!isPreviewMode) {
            MarkdownToolbarRow(
                onAction = { transform -> onValueChange(transform(value)) }
            )
            OutlinedTextField(
                value = value,
                onValueChange = { incoming ->
                    onValueChange(MarkdownEditorController.onTextChanged(value, incoming))
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                label = { Text("Details (Markdown)") },
                placeholder = { Text("Write notes or checklists (- [ ] item)") },
                minLines = 4,
                maxLines = 10,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences
                )
            )
        } else {
            MarkdownPreviewPane(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (isFullScreen) {
        val dialogFocusRequester = remember { FocusRequester() }
        LaunchedEffect(isPreviewMode) {
            if (!isPreviewMode) {
                runCatching { dialogFocusRequester.requestFocus() }
            }
        }
        Dialog(
            onDismissRequest = { isFullScreen = false },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        navigationIcon = {
                            IconButton(onClick = { isFullScreen = false }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close full-screen editor"
                                )
                            }
                        },
                        title = { Text("Edit details") },
                        actions = {
                            TextButton(onClick = { isFullScreen = false }) {
                                Text("Done")
                            }
                        }
                    )
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .imePadding()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EditorHeaderRow(
                        text = value.text,
                        isPreviewMode = isPreviewMode,
                        onSelectPreviewMode = { isPreviewMode = it },
                        onMoveCompletedToBottom = {
                            val updated = MarkdownChecklistMutator.moveCompletedToBottom(value.text)
                            onValueChange(TextFieldValue(updated, TextRange(updated.length)))
                        },
                        onClearCompleted = {
                            val updated = MarkdownChecklistMutator.clearCompleted(value.text).orEmpty()
                            onValueChange(TextFieldValue(updated, TextRange(updated.length)))
                        },
                        onExpandFullScreen = null
                    )

                    if (!isPreviewMode) {
                        MarkdownToolbarRow(
                            onAction = { transform -> onValueChange(transform(value)) }
                        )
                        OutlinedTextField(
                            value = value,
                            onValueChange = { incoming ->
                                onValueChange(MarkdownEditorController.onTextChanged(value, incoming))
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .focusRequester(dialogFocusRequester),
                            placeholder = { Text("Write Markdown or checklists (- [ ] item)...") },
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences
                            )
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                        ) {
                            MarkdownPreviewPane(
                                value = value,
                                onValueChange = onValueChange,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorHeaderRow(
    text: String,
    isPreviewMode: Boolean,
    onSelectPreviewMode: (Boolean) -> Unit,
    onMoveCompletedToBottom: () -> Unit,
    onClearCompleted: () -> Unit,
    onExpandFullScreen: (() -> Unit)?
) {
    val doc = remember(text) { MarkdownParser.parse(text) }
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier.weight(1f)
        ) {
            val colors = SegmentedButtonDefaults.colors(
                activeContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                activeContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                inactiveContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SegmentedButton(
                selected = !isPreviewMode,
                onClick = { onSelectPreviewMode(false) },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                colors = colors,
                icon = {}
            ) {
                Text("Write")
            }
            SegmentedButton(
                selected = isPreviewMode,
                onClick = { onSelectPreviewMode(true) },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                colors = colors,
                icon = {}
            ) {
                val suffix = if (doc.checklistSummary.hasItems) {
                    " (${doc.checklistSummary.completed}/${doc.checklistSummary.total})"
                } else {
                    ""
                }
                Text("Preview$suffix")
            }
        }

        if (doc.checklistSummary.completed > 0) {
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Checklist actions"
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Move completed to bottom") },
                        leadingIcon = { Icon(Icons.Rounded.ArrowDownward, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onMoveCompletedToBottom()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Clear completed") },
                        leadingIcon = { Icon(Icons.Rounded.DeleteSweep, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onClearCompleted()
                        }
                    )
                }
            }
        }

        if (onExpandFullScreen != null) {
            IconButton(
                onClick = onExpandFullScreen,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.OpenInFull,
                    contentDescription = "Expand Markdown editor"
                )
            }
        }
    }
}

@Composable
private fun MarkdownToolbarRow(
    onAction: ((TextFieldValue) -> TextFieldValue) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToolbarIconButton(Icons.Rounded.Checklist, "Toggle checklist") {
                onAction(MarkdownEditorController::toggleChecklist)
            }
            ToolbarIconButton(Icons.AutoMirrored.Rounded.FormatIndentIncrease, "Indent line") {
                onAction(MarkdownEditorController::indentLines)
            }
            ToolbarIconButton(Icons.AutoMirrored.Rounded.FormatIndentDecrease, "Outdent line") {
                onAction(MarkdownEditorController::outdentLines)
            }
            ToolbarIconButton(Icons.Rounded.FormatBold, "Bold") {
                onAction { MarkdownEditorController.wrapInline(it, "**", "**", "bold") }
            }
            ToolbarIconButton(Icons.Rounded.FormatItalic, "Italic") {
                onAction { MarkdownEditorController.wrapInline(it, "*", "*", "italic") }
            }
            ToolbarIconButton(Icons.Rounded.FormatStrikethrough, "Strikethrough") {
                onAction { MarkdownEditorController.wrapInline(it, "~~", "~~", "text") }
            }
            ToolbarIconButton(Icons.AutoMirrored.Rounded.FormatListBulleted, "Bullet list") {
                onAction(MarkdownEditorController::toggleBullet)
            }
            ToolbarIconButton(Icons.Rounded.Title, "Cycle heading") {
                onAction(MarkdownEditorController::cycleHeading)
            }
            ToolbarIconButton(Icons.Rounded.Code, "Inline code") {
                onAction { MarkdownEditorController.wrapInline(it, "`", "`", "code") }
            }
            ToolbarIconButton(Icons.Rounded.Link, "Insert link") {
                onAction(MarkdownEditorController::insertLink)
            }
        }
    }
}

@Composable
private fun ToolbarIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.size(48.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun MarkdownPreviewPane(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier
) {
    val doc = remember(value.text) { MarkdownParser.parse(value.text) }
    var quickAddText by remember { mutableStateOf("") }

    val appendQuickItem = {
        val trimmed = quickAddText.trim()
        if (trimmed.isNotEmpty()) {
            val updated = MarkdownChecklistMutator.appendChecklistItem(value.text, trimmed)
            onValueChange(TextFieldValue(updated, TextRange(updated.length)))
            quickAddText = ""
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 96.dp)
        ) {
            if (doc.isEmpty) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = "Nothing to preview yet. Switch to Write or add a checklist item below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                MarkdownRenderedContent(
                    document = doc,
                    onToggleChecklistLine = { lineIdx ->
                        val result = MarkdownChecklistMutator.toggleChecklistItem(value.text, lineIdx)
                        onValueChange(
                            TextFieldValue(
                                text = result.updatedMarkdown,
                                selection = TextRange(result.updatedMarkdown.length)
                            )
                        )
                    },
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedTextField(
                value = quickAddText,
                onValueChange = { quickAddText = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Add checklist item") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { appendQuickItem() })
            )
            IconButton(
                onClick = appendQuickItem,
                enabled = quickAddText.isNotBlank(),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Add checklist item"
                )
            }
        }
    }
}

@Preview(name = "Markdown Editor (Write)")
@Composable
private fun MarkdownEditorWritePreview() {
    var valState by remember {
        mutableStateOf(
            TextFieldValue("- [x] Pack passport\n- [ ] Check in online\n  - [ ] Seat selection")
        )
    }
    val fr = remember { FocusRequester() }
    MaterialTheme(colorScheme = lightColorScheme()) {
        Surface(color = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface) {
            MarkdownDetailsEditor(
                value = valState,
                onValueChange = { valState = it },
                focusRequester = fr,
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}

@Preview(name = "Markdown Editor (Preview)")
@Composable
private fun MarkdownEditorPreviewModePreview() {
    var valState by remember {
        mutableStateOf(
            TextFieldValue("## Trip Prep\n- [x] Book hotel\n- [ ] Call [airline](https://example.com)")
        )
    }
    val fr = remember { FocusRequester() }
    MaterialTheme(colorScheme = darkColorScheme()) {
        Surface(color = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface) {
            Column(modifier = Modifier.padding(16.dp)) {
                MarkdownDetailsEditor(
                    value = valState,
                    onValueChange = { valState = it },
                    focusRequester = fr,
                    initialPreviewMode = true
                )
                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}
