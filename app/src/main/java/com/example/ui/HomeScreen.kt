package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.DownloadedModelEntity
import com.example.data.local.ProjectEntity
import com.example.data.model.DimensionMode
import com.example.ui.theme.GodotAmber
import com.example.ui.theme.GodotCyan
import com.example.ui.theme.GodotEmerald
import com.example.ui.theme.GodotRose
import com.example.ui.theme.GodotViolet
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceBorder
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.io.File

@Composable
fun HomeScreen(
    projects: List<ProjectEntity>,
    downloadedModels: List<DownloadedModelEntity>,
    onNewProjectClick: () -> Unit,
    onImportZipClick: () -> Unit,
    onDownload3DModelClick: () -> Unit,
    onOpenProject: (ProjectEntity) -> Unit,
    onDeleteProject: (ProjectEntity) -> Unit,
    onDeleteModel: (DownloadedModelEntity) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Projects, 1 = Models

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        val sidebarWidth = (maxWidth * 0.34f).coerceIn(220.dp, 285.dp)
        val compactHeight = maxHeight < 340.dp

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Left Sidebar: Scrollable on compact phones so no buttons ever overlap or clip
            Column(
                modifier = Modifier
                    .width(sidebarWidth)
                    .fillMaxHeight()
                    .background(StudioSurface, RoundedCornerShape(14.dp))
                    .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(14.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                // Hero Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (compactHeight) 74.dp else 94.dp)
                        .clip(RoundedCornerShape(10.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_studio_hero_1796894041300),
                        contentDescription = "Godot Craft Studio",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, StudioObsidian.copy(alpha = 0.92f))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = "Godot Craft Studio",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = "2D & 3D O'yin Studiyasi",
                            style = MaterialTheme.typography.bodySmall,
                            color = GodotCyan,
                            maxLines = 1
                        )
                    }
                }

                // Primary Action 1: Yangi Loyiha
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(GodotCyan)
                        .clickable(onClick = onNewProjectClick)
                        .padding(horizontal = 12.dp)
                        .testTag("create_project_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, tint = StudioObsidian, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Yangi Loyiha Yaratish", style = MaterialTheme.typography.labelLarge, color = StudioObsidian, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                // Primary Action 2: Loyiha Yuklash (.zip)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(StudioSurfaceElevated)
                        .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(10.dp))
                        .clickable(onClick = onImportZipClick)
                        .padding(horizontal = 12.dp)
                        .testTag("import_project_zip_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Default.FolderZip, contentDescription = null, tint = GodotAmber, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Loyiha Yuklash (.zip)", style = MaterialTheme.typography.labelLarge, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                // Primary Action 3: 3D Model Yuklash (Sketchfab)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(GodotViolet.copy(alpha = 0.22f))
                        .border(1.dp, GodotViolet.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                        .clickable(onClick = onDownload3DModelClick)
                        .padding(horizontal = 12.dp)
                        .testTag("download_3d_model_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Default.CloudDownload, contentDescription = null, tint = GodotViolet, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("3D Model Yuklash", style = MaterialTheme.typography.labelLarge, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                Spacer(Modifier.height(2.dp))

                // Bottom Stats Pill
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StudioSurfaceElevated, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Loyihalar: ${projects.size}", style = MaterialTheme.typography.labelSmall, color = GodotCyan)
                    Text("3D Modellar: ${downloadedModels.size}", style = MaterialTheme.typography.labelSmall, color = GodotEmerald)
                }
            }

            // Right Workspace: Projects & Downloaded 3D Models Grid
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(StudioSurface, RoundedCornerShape(14.dp))
                    .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(14.dp))
                    .padding(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CompactTabPill(
                            text = "Loyihalarim (${projects.size})",
                            selected = selectedTab == 0,
                            activeColor = GodotCyan,
                            onClick = { selectedTab = 0 },
                            testTag = "tab_my_projects"
                        )
                        CompactTabPill(
                            text = "Yuklangan 3D Modellar (${downloadedModels.size})",
                            selected = selectedTab == 1,
                            activeColor = GodotViolet,
                            onClick = { selectedTab = 1 },
                            testTag = "tab_downloaded_models"
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.OfflinePin, contentDescription = null, tint = GodotEmerald, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Oflayn tayyor", style = MaterialTheme.typography.labelSmall, color = GodotEmerald)
                    }
                }

                Spacer(Modifier.height(10.dp))

                if (selectedTab == 0) {
                    if (projects.isEmpty()) {
                        EmptyStudioState(
                            title = "Hali loyihalar yo'q",
                            subtitle = "Chap tarafdagi \"Yangi Loyiha Yaratish\" tugmasini bosing yoki telefondan tayyor Godot .zip loyihani yuklang."
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 195.dp),
                            contentPadding = PaddingValues(2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(projects, key = { it.id }) { proj ->
                                ProjectCard(
                                    project = proj,
                                    onOpen = { onOpenProject(proj) },
                                    onDelete = { onDeleteProject(proj) }
                                )
                            }
                        }
                    }
                } else {
                    if (downloadedModels.isEmpty()) {
                        EmptyStudioState(
                            title = "Yuklangan 3D modellar yo'q",
                            subtitle = "\"3D Model Yuklash\" tugmasi orqali Sketchfab havolasini kiriting yoki .glb/.obj yuklang. Bir marta yuklagandan so'ng internetsiz ham ishlaydi!"
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 160.dp),
                            contentPadding = PaddingValues(2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(downloadedModels, key = { it.id }) { model ->
                                DownloadedModelCard(
                                    model = model,
                                    onDelete = { onDeleteModel(model) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactTabPill(
    text: String,
    selected: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) activeColor.copy(alpha = 0.18f) else StudioSurfaceElevated)
            .border(1.dp, if (selected) activeColor else StudioSurfaceBorder, RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .testTag(testTag)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = if (selected) activeColor else TextSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun ProjectCard(
    project: ProjectEntity,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val is3D = project.dimensionMode == DimensionMode.MODE_3D.name
    val iconFile = project.iconPath?.let { File(it) }?.takeIf { it.exists() && !it.extension.equals("svg", true) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StudioSurfaceElevated)
            .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onOpen)
            .padding(10.dp)
            .testTag("project_card_${project.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(GodotCyan.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                if (iconFile != null) {
                    AsyncImage(
                        model = iconFile,
                        contentDescription = project.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Default.ViewInAr, contentDescription = null, tint = GodotCyan, modifier = Modifier.size(22.dp))
                }
            }

            Spacer(Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = project.packageName,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "O'chirish", tint = GodotRose.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BadgePill(
                text = if (is3D) "3D" else "2D",
                color = if (is3D) GodotCyan else GodotAmber
            )
            BadgePill(
                text = "Godot ${project.godotVersion}",
                color = GodotViolet
            )
            if (project.isImported) {
                BadgePill(text = "ZIP", color = GodotEmerald)
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = "${project.objectCount} obyekt",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
    }
}

@Composable
private fun DownloadedModelCard(
    model: DownloadedModelEntity,
    onDelete: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(StudioSurfaceElevated)
            .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(12.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(StudioObsidian),
            contentAlignment = Alignment.Center
        ) {
            if (model.localThumbPath != null && File(model.localThumbPath).exists()) {
                AsyncImage(
                    model = File(model.localThumbPath),
                    contentDescription = model.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(Icons.Default.ViewInAr, contentDescription = null, tint = GodotViolet, modifier = Modifier.size(30.dp))
            }

            Surface(
                color = StudioObsidian.copy(alpha = 0.82f),
                shape = RoundedCornerShape(5.dp),
                modifier = Modifier.align(Alignment.TopStart).padding(5.dp)
            ) {
                Text(
                    text = model.format,
                    style = MaterialTheme.typography.labelSmall,
                    color = GodotCyan,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                )
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.align(Alignment.TopEnd).size(26.dp)
            ) {
                Icon(Icons.Default.DeleteOutline, contentDescription = "O'chirish", tint = GodotRose, modifier = Modifier.size(16.dp))
            }
        }

        Text(
            text = model.name,
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "${model.author} • ${model.vertexCount} nuqta",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BadgePill(text: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(5.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun EmptyStudioState(title: String, subtitle: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(Icons.Default.ViewInAr, contentDescription = null, tint = GodotCyan.copy(alpha = 0.6f), modifier = Modifier.size(38.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
    }
}
