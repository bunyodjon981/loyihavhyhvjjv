package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ProjectFileEntry
import com.example.data.model.ProjectFileKind
import com.example.ui.theme.GodotAmber
import com.example.ui.theme.GodotCyan
import com.example.ui.theme.GodotEmerald
import com.example.ui.theme.GodotRose
import com.example.ui.theme.GodotViolet
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceBorder
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun CodeEditorPane(
    files: List<ProjectFileEntry>,
    selectedFilePath: String?,
    editorContent: String,
    hasUnsavedCode: Boolean,
    onSelectFile: (String) -> Unit,
    onContentChange: (String) -> Unit,
    onSaveFile: () -> Unit,
    onCreateNewScript: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showNewScriptDialog by remember { mutableStateOf(false) }
    var newScriptName by remember { mutableStateOf("custom_logic") }

    val snippets = remember {
        listOf(
            "func _process(delta):" to "func _process(delta):\n\tpass\n",
            "rotate_y()" to "rotate_y(1.5 * delta)",
            "move_and_slide()" to "move_and_slide()",
            "print()" to "print(\"Salom Godot!\")",
            "@export var" to "@export var speed = 6.0"
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(StudioObsidian)
    ) {
        val treeWidth = (maxWidth * 0.30f).coerceIn(165.dp, 230.dp)

        Row(modifier = Modifier.fillMaxSize()) {
            // Left File Tree
            Column(
                modifier = Modifier
                    .width(treeWidth)
                    .fillMaxHeight()
                    .background(StudioSurface)
                    .border(1.dp, StudioSurfaceBorder)
                    .padding(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Fayllar (${files.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(GodotCyan.copy(alpha = 0.16f))
                            .clickable { showNewScriptDialog = true }
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                            .testTag("new_script_button"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Yangi skript", tint = GodotCyan, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(3.dp))
                        Text(".gd", style = MaterialTheme.typography.labelMedium, color = GodotCyan)
                    }
                }

            Spacer(Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(files, key = { it.relativePath }) { entry ->
                    val isSelected = entry.relativePath == selectedFilePath
                    val isBinary = entry.kind == ProjectFileKind.MODEL_3D || entry.kind == ProjectFileKind.IMAGE
                    val icon = when (entry.kind) {
                        ProjectFileKind.GDSCRIPT -> Icons.Default.Code
                        ProjectFileKind.SCENE_TSCN -> Icons.Default.ViewInAr
                        ProjectFileKind.CONFIG_GODOT, ProjectFileKind.EXPORT_CFG -> Icons.Default.Settings
                        ProjectFileKind.MODEL_3D -> Icons.Default.ViewInAr
                        ProjectFileKind.IMAGE -> Icons.Default.Image
                        ProjectFileKind.OTHER -> Icons.Default.Description
                    }
                    val tint = when (entry.kind) {
                        ProjectFileKind.GDSCRIPT -> GodotCyan
                        ProjectFileKind.SCENE_TSCN -> GodotAmber
                        ProjectFileKind.CONFIG_GODOT, ProjectFileKind.EXPORT_CFG -> GodotViolet
                        ProjectFileKind.MODEL_3D -> GodotEmerald
                        else -> TextSecondary
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) GodotCyan.copy(alpha = 0.16f) else Color.Transparent)
                            .border(
                                1.dp,
                                if (isSelected) GodotCyan.copy(alpha = 0.5f) else Color.Transparent,
                                RoundedCornerShape(8.dp)
                            )
                            .clickable(enabled = !isBinary) { onSelectFile(entry.relativePath) }
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(icon, contentDescription = entry.name, tint = tint, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.relativePath,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isBinary) TextMuted else TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${(entry.sizeBytes / 1024f).let { if (it < 1f) "${entry.sizeBytes} B" else String.format("%.1f KB", it) }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                        }
                    }
                }
            }
        }

        // Right Code Editor Area
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(8.dp)
        ) {
            // Code Toolbar + Snippets
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioSurfaceElevated, RoundedCornerShape(10.dp))
                    .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selectedFilePath ?: "Fayl tanlang",
                        style = MaterialTheme.typography.titleSmall,
                        color = GodotCyan
                    )
                    Spacer(Modifier.width(8.dp))
                    snippets.forEach { (label, code) ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(StudioSurface)
                                .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(6.dp))
                                .clickable {
                                    val updated = if (editorContent.endsWith("\n") || editorContent.isEmpty()) {
                                        editorContent + code
                                    } else {
                                        "$editorContent\n$code"
                                    }
                                    onContentChange(updated)
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }

                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onSaveFile,
                    enabled = selectedFilePath != null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (hasUnsavedCode) GodotEmerald else GodotCyan,
                        contentColor = StudioObsidian
                    ),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("save_code_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = "Kodni saqlash", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (hasUnsavedCode) "Saqlash*" else "Saqlandi", style = MaterialTheme.typography.labelMedium)
                }
            }

            Spacer(Modifier.height(8.dp))

            if (selectedFilePath == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(StudioSurface, RoundedCornerShape(10.dp))
                        .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Tahrirlash uchun chap ro'yxatdan .gd, .tscn yoki project.godot faylini tanlang",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            } else {
                val vScroll = rememberScrollState()
                val hScroll = rememberScrollState()
                val lineCount = remember(editorContent) { editorContent.count { it == '\n' } + 1 }

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0B101B), RoundedCornerShape(10.dp))
                        .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(10.dp))
                        .verticalScroll(vScroll)
                        .padding(10.dp)
                ) {
                    // Line numbers
                    Column(
                        modifier = Modifier.padding(end = 10.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        for (line in 1..lineCount) {
                            Text(
                                text = line.toString(),
                                style = TextStyle(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                    color = TextMuted
                                )
                            )
                        }
                    }

                    // Code input
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(hScroll)
                    ) {
                        BasicTextField(
                            value = editorContent,
                            onValueChange = onContentChange,
                            textStyle = TextStyle(
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 12.sp,
                                lineHeight = 18.sp,
                                color = TextPrimary
                            ),
                            cursorBrush = SolidColor(GodotCyan),
                            visualTransformation = GdScriptVisualTransformation,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("code_editor_textfield")
                        )
                    }
                }
            }
        }
        }
    }

    if (showNewScriptDialog) {
        AlertDialog(
            onDismissRequest = { showNewScriptDialog = false },
            containerColor = StudioSurface,
            title = { Text("Yangi GDScript yaratish", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = newScriptName,
                    onValueChange = { newScriptName = it },
                    label = { Text("Skript nomi (.gd)") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onCreateNewScript(newScriptName)
                    showNewScriptDialog = false
                }) {
                    Text("Yaratish")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewScriptDialog = false }) {
                    Text("Bekor qilish")
                }
            }
        )
    }
}

private object GdScriptVisualTransformation : VisualTransformation {
    private val keywords = Regex(
        "\\b(extends|func|var|const|if|elif|else|for|while|return|pass|and|or|not|true|false|null|@export|@onready|class_name|signal)\\b"
    )
    private val types = Regex("\\b(Node|Node3D|Node2D|CharacterBody3D|CharacterBody2D|StaticBody3D|RigidBody3D|Camera3D|Camera2D|Input|Vector3|Vector2|Transform3D|Color|String|float|int|bool)\\b")
    private val strings = Regex("\"[^\"]*\"")
    private val comments = Regex("#[^\n]*")

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        val styled = buildAnnotatedString {
            append(raw)
            keywords.findAll(raw).forEach { m ->
                addStyle(SpanStyle(color = GodotRose, fontWeight = FontWeight.Medium), m.range.first, m.range.last + 1)
            }
            types.findAll(raw).forEach { m ->
                addStyle(SpanStyle(color = GodotCyan), m.range.first, m.range.last + 1)
            }
            strings.findAll(raw).forEach { m ->
                addStyle(SpanStyle(color = GodotAmber), m.range.first, m.range.last + 1)
            }
            comments.findAll(raw).forEach { m ->
                addStyle(SpanStyle(color = Color(0xFF64748B)), m.range.first, m.range.last + 1)
            }
        }
        return TransformedText(styled, OffsetMapping.Identity)
    }
}
