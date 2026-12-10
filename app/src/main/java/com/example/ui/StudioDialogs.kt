package com.example.ui

import android.content.Intent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.data.model.DimensionMode
import com.example.data.model.ProjectTemplate
import com.example.godot.ModelDownloadState
import com.example.godot.ZipTaskState
import com.example.ui.theme.GodotAmber
import com.example.ui.theme.GodotCyan
import com.example.ui.theme.GodotEmerald
import com.example.ui.theme.GodotRose
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceBorder
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.io.File

@Composable
fun CreateProjectDialog(
    onDismiss: () -> Unit,
    onCreate: (name: String, packageName: String, godotVersion: String, mode: DimensionMode, template: ProjectTemplate) -> Unit
) {
    var name by remember { mutableStateOf("Mening Shahrim") }
    var packageName by remember { mutableStateOf("com.studio.shahrim") }
    var godotVersion by remember { mutableStateOf("4.3") }
    var selectedMode by remember { mutableStateOf(DimensionMode.MODE_3D) }
    var selectedTemplate by remember { mutableStateOf(ProjectTemplate.INFINITE_GRID_3D) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = StudioSurface,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 560.dp)
                .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier
                    .padding(14.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Yangi Godot Loyiha Yaratish", style = MaterialTheme.typography.titleLarge, color = TextPrimary)

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Loyiha nomi") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("project_name_input")
                    )
                    OutlinedTextField(
                        value = packageName,
                        onValueChange = { packageName = it },
                        label = { Text("Paket (com.biron.nima)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("package_name_input")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("O'yin turi:", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    DimensionMode.entries.forEach { mode ->
                        val active = selectedMode == mode
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) GodotCyan.copy(alpha = 0.2f) else StudioSurfaceElevated)
                                .border(1.dp, if (active) GodotCyan else StudioSurfaceBorder, RoundedCornerShape(10.dp))
                                .clickable {
                                    selectedMode = mode
                                    selectedTemplate = if (mode == DimensionMode.MODE_3D) {
                                        ProjectTemplate.INFINITE_GRID_3D
                                    } else {
                                        ProjectTemplate.INFINITE_GRID_2D
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = mode.labelUz,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) GodotCyan else TextSecondary
                            )
                        }
                    }

                    Spacer(Modifier.weight(1f))
                    Text("Godot:", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    listOf("4.3", "4.2").forEach { ver ->
                        val active = godotVersion == ver
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) GodotAmber.copy(alpha = 0.2f) else StudioSurfaceElevated)
                                .border(1.dp, if (active) GodotAmber else StudioSurfaceBorder, RoundedCornerShape(8.dp))
                                .clickable { godotVersion = ver }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "v$ver",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) GodotAmber else TextSecondary
                            )
                        }
                    }
                }

                Text("Dunyo rejimi:", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProjectTemplate.entries.forEach { tpl ->
                        val active = selectedTemplate == tpl
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) GodotCyan.copy(alpha = 0.14f) else StudioSurfaceElevated)
                                .border(1.dp, if (active) GodotCyan else StudioSurfaceBorder, RoundedCornerShape(10.dp))
                                .clickable {
                                    selectedTemplate = tpl
                                    selectedMode = tpl.dimensionMode
                                }
                                .padding(10.dp)
                        ) {
                            Text(tpl.titleUz, style = MaterialTheme.typography.labelLarge, color = if (active) GodotCyan else TextPrimary)
                            Spacer(Modifier.height(2.dp))
                            Text(tpl.subtitleUz, style = MaterialTheme.typography.bodySmall, color = TextMuted, maxLines = 2)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Bekor qilish")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onCreate(name, packageName, godotVersion, selectedMode, selectedTemplate)
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GodotCyan, contentColor = StudioObsidian),
                        modifier = Modifier.testTag("confirm_create_project_button")
                    ) {
                        Text("Loyiha Yaratish")
                    }
                }
            }
        }
    }
}

@Composable
fun SketchfabDownloadDialog(
    savedToken: String,
    downloadState: ModelDownloadState?,
    onSaveToken: (String) -> Unit,
    onStartDownload: (url: String, token: String) -> Unit,
    onPickLocalModel: () -> Unit,
    onDismiss: () -> Unit
) {
    var urlInput by remember { mutableStateOf("") }
    var tokenInput by remember(savedToken) { mutableStateOf(savedToken) }
    var showTokenField by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = {
            if (downloadState !is ModelDownloadState.Progress) onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = StudioSurface,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 540.dp)
                .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier
                    .padding(14.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CloudDownload, contentDescription = null, tint = GodotCyan, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Sketchfab / 3D Model Yuklash", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                }

                Text(
                    "Sketchfab havolasini (yoki to'g'ridan-to'g'ri .glb / .obj havolasini) kiriting. Yuklab olingan 3D model xotiraga saqlanadi va keyin internetsiz ham 3D dunyoda ishlaydi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("Sketchfab havolasi yoki .glb URL") },
                    placeholder = { Text("https://sketchfab.com/3d-models/...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("sketchfab_url_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { showTokenField = !showTokenField }) {
                        Text(if (showTokenField) "Token maydonini yopish" else "Sketchfab API Token kiritish (ixtiyoriy)")
                    }
                    OutlinedButton(
                        onClick = onPickLocalModel,
                        modifier = Modifier.testTag("pick_local_model_button")
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Telefondan .glb/.obj")
                    }
                }

                if (showTokenField || (downloadState is ModelDownloadState.Error && downloadState.needsToken)) {
                    OutlinedTextField(
                        value = tokenInput,
                        onValueChange = { tokenInput = it },
                        label = { Text("Sketchfab API Token (sketchfab.com/settings/password)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("sketchfab_token_input")
                    )
                }

                when (downloadState) {
                    is ModelDownloadState.Progress -> {
                        val inf = rememberInfiniteTransition(label = "dl")
                        val rot by inf.animateFloat(
                            initialValue = 0f,
                            targetValue = 360f,
                            animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
                            label = "rot"
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(StudioSurfaceElevated, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.ViewInAr, contentDescription = null, tint = GodotCyan, modifier = Modifier.size(22.dp).rotate(rot))
                                Spacer(Modifier.width(10.dp))
                                Text("Yuklanmoqda... ${downloadState.percent}%", style = MaterialTheme.typography.titleSmall, color = GodotCyan)
                            }
                            LinearProgressIndicator(
                                progress = { downloadState.percent / 100f },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                                color = GodotCyan
                            )
                            Text(downloadState.statusUz, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                    is ModelDownloadState.Success -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(GodotEmerald.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                                .border(1.dp, GodotEmerald.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (downloadState.model.localThumbPath != null) {
                                AsyncImage(
                                    model = File(downloadState.model.localThumbPath),
                                    contentDescription = downloadState.model.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(54.dp).clip(RoundedCornerShape(8.dp))
                                )
                                Spacer(Modifier.width(10.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("3D Model yuklandi va oflayn saqlandi!", style = MaterialTheme.typography.titleSmall, color = GodotEmerald)
                                Text(
                                    "${downloadState.model.name} • ${downloadState.model.format} (${downloadState.model.vertexCount} nuqta)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary
                                )
                                Text("Endi '3D Model Qo'shish' bo'limida tayyor!", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = GodotEmerald)
                        }
                    }
                    is ModelDownloadState.Error -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(GodotRose.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                                .border(1.dp, GodotRose.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = GodotRose)
                            Spacer(Modifier.width(8.dp))
                            Text(downloadState.messageUz, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                        }
                    }
                    null -> {}
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = downloadState !is ModelDownloadState.Progress
                    ) {
                        Text(if (downloadState is ModelDownloadState.Success) "Yopish" else "Bekor qilish")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (tokenInput.isNotBlank()) onSaveToken(tokenInput)
                            onStartDownload(urlInput, tokenInput)
                        },
                        enabled = downloadState !is ModelDownloadState.Progress && urlInput.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = GodotCyan, contentColor = StudioObsidian),
                        modifier = Modifier.testTag("start_sketchfab_download_button")
                    ) {
                        Text("Yuklash")
                    }
                }
            }
        }
    }
}

@Composable
fun ZipStatusOverlay(
    state: ZipTaskState,
    onOpenImportedProject: (com.example.data.local.ProjectEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    Dialog(
        onDismissRequest = {
            if (state !is ZipTaskState.Progress) onDismiss()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = StudioSurface,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .widthIn(max = 440.dp)
                .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (state) {
                    is ZipTaskState.Progress -> {
                        CircularProgressIndicator(color = GodotCyan, modifier = Modifier.size(44.dp))
                        Text(state.messageUz, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        LinearProgressIndicator(
                            progress = { state.percent / 100f },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                            color = GodotCyan
                        )
                    }
                    is ZipTaskState.ImportSuccess -> {
                        Box(
                            modifier = Modifier.size(50.dp).clip(CircleShape).background(GodotEmerald.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = GodotEmerald, modifier = Modifier.size(30.dp))
                        }
                        Text("Fayl yuklandi!", style = MaterialTheme.typography.titleLarge, color = GodotEmerald)
                        Text(
                            "\"${state.project.name}\" loyihasi bosh menyuga qo'shildi (${state.project.sceneCount} sahna, ${state.project.scriptCount} skript).",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            TextButton(onClick = onDismiss) { Text("Bosh menyu") }
                            Button(
                                onClick = {
                                    onDismiss()
                                    onOpenImportedProject(state.project)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = GodotCyan, contentColor = StudioObsidian)
                            ) {
                                Text("Loyihani Ochish")
                            }
                        }
                    }
                    is ZipTaskState.ExportSuccess -> {
                        Box(
                            modifier = Modifier.size(50.dp).clip(CircleShape).background(GodotEmerald.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = GodotEmerald, modifier = Modifier.size(30.dp))
                        }
                        Text("Godot ZIP Eksport Qilindi!", style = MaterialTheme.typography.titleLarge, color = GodotEmerald)
                        Text(
                            "Fayl saqlandi: ${state.displayPath}\nGodot Engine ilovasida ochib APK ga yig'ishingiz mumkin.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = {
                                runCatching {
                                    val uri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        state.internalZipFile
                                    )
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/zip"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Godot ZIP ulashish"))
                                }
                            }) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Ulashish")
                            }
                            Button(
                                onClick = onDismiss,
                                colors = ButtonDefaults.buttonColors(containerColor = GodotCyan, contentColor = StudioObsidian)
                            ) {
                                Text("Tayyor")
                            }
                        }
                    }
                    is ZipTaskState.Error -> {
                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = GodotRose, modifier = Modifier.size(40.dp))
                        Text("Xatolik", style = MaterialTheme.typography.titleMedium, color = GodotRose)
                        Text(state.messageUz, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        Button(onClick = onDismiss) { Text("Yopish") }
                    }
                }
            }
        }
    }
}
