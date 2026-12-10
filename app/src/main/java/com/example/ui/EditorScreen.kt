package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material.icons.filled.Water
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.DownloadedModelEntity
import com.example.data.local.ProjectEntity
import com.example.data.model.AssetCategory
import com.example.data.model.DimensionMode
import com.example.data.model.ProjectFileEntry
import com.example.data.model.SceneNodeType
import com.example.data.model.SceneObject
import com.example.engine2d.Editor2DCanvas
import com.example.engine3d.CameraControllerState
import com.example.engine3d.CameraPreset
import com.example.engine3d.GodotViewport3D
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
import java.util.Locale
import kotlin.math.roundToInt

private sealed class DragPayload {
    data class BuiltIn(val type: SceneNodeType) : DragPayload()
    data class Downloaded(val model: DownloadedModelEntity) : DragPayload()
}

@Composable
fun EditorScreen(
    project: ProjectEntity,
    sceneObjects: List<SceneObject>,
    selectedObjectId: String?,
    editorTab: EditorWorkspaceTab,
    dimensionMode: DimensionMode,
    gridSnap: Boolean,
    hasUnsavedScene: Boolean,
    downloadedModels: List<DownloadedModelEntity>,
    projectFiles: List<ProjectFileEntry>,
    selectedFilePath: String?,
    codeContent: String,
    hasUnsavedCode: Boolean,
    cameraState: CameraControllerState,
    onBackHome: () -> Unit,
    onSelectTab: (EditorWorkspaceTab) -> Unit,
    onSwitchDimension: (DimensionMode) -> Unit,
    onToggleGridSnap: () -> Unit,
    onSaveScene: () -> Unit,
    onExportProject: () -> Unit,
    onRunPlaytest: () -> Unit,
    onOpenModelDownloader: () -> Unit,
    onSelectObject: (String?) -> Unit,
    onMoveObject: (String, Float, Float, Float) -> Unit,
    onAddBuiltInNode: (SceneNodeType, Float?, Float?) -> Unit,
    onAddDownloadedModel: (DownloadedModelEntity, Float?, Float?) -> Unit,
    onUpdateSelected: ((SceneObject) -> SceneObject) -> Unit,
    onDuplicateSelected: () -> Unit,
    onDeleteSelected: () -> Unit,
    onSelectCodeFile: (String) -> Unit,
    onCodeChange: (String) -> Unit,
    onSaveCodeFile: () -> Unit,
    onCreateNewScript: (String, Boolean) -> Unit
) {
    BackHandler { onBackHome() }

    var activeDrag by remember { mutableStateOf<DragPayload?>(null) }
    var dragRootPos by remember { mutableStateOf(Offset.Zero) }
    var viewportBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var showLeftPanel by remember { mutableStateOf(true) }
    var showRightPanel by remember { mutableStateOf(true) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioObsidian)
    ) {
        val isCompactPhone = maxWidth < 780.dp
        val leftWidth = if (isCompactPhone) 172.dp else 210.dp
        val rightWidth = if (isCompactPhone) 190.dp else 236.dp

        Column(modifier = Modifier.fillMaxSize()) {
            // Top Studio Toolbar (Always Visible, Compact, Responsive)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .background(StudioSurface)
                    .border(1.dp, StudioSurfaceBorder)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(onClick = onBackHome, modifier = Modifier.size(34.dp).testTag("editor_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Bosh menyu", tint = TextPrimary)
                    }

                    Column {
                        Text(project.name, style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1)
                        Text(project.packageName, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1)
                    }

                    Spacer(Modifier.width(4.dp))

                    ToolbarTabChip(
                        label = "Sahna",
                        icon = Icons.Default.ViewInAr,
                        selected = editorTab == EditorWorkspaceTab.SCENE,
                        onClick = { onSelectTab(EditorWorkspaceTab.SCENE) },
                        testTag = "tab_scene_editor"
                    )
                    ToolbarTabChip(
                        label = "Kodlar",
                        icon = Icons.Default.Code,
                        selected = editorTab == EditorWorkspaceTab.CODE,
                        onClick = { onSelectTab(EditorWorkspaceTab.CODE) },
                        testTag = "tab_code_editor"
                    )

                    // 3D / 2D Toggle
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(StudioSurfaceElevated)
                            .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(8.dp))
                    ) {
                        DimensionMode.entries.forEach { mode ->
                            val active = dimensionMode == mode
                            Box(
                                modifier = Modifier
                                    .background(if (active) GodotCyan.copy(alpha = 0.22f) else Color.Transparent)
                                    .clickable { onSwitchDimension(mode) }
                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                                    .testTag("dim_toggle_${mode.name}")
                            ) {
                                Text(
                                    text = if (mode == DimensionMode.MODE_3D) "3D" else "2D",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) GodotCyan else TextSecondary
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.width(6.dp))

                // Pinned Right Top Actions: Saqlash, Eksport, and Sinov (Top-Right!)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    CompactActionChip(
                        label = if (hasUnsavedScene) "Saqlash*" else "Saqlash",
                        icon = Icons.Default.Save,
                        accent = if (hasUnsavedScene) GodotAmber else TextSecondary,
                        bg = if (hasUnsavedScene) GodotAmber.copy(alpha = 0.2f) else StudioSurfaceElevated,
                        border = if (hasUnsavedScene) GodotAmber else StudioSurfaceBorder,
                        onClick = onSaveScene,
                        testTag = "save_scene_button"
                    )

                    CompactActionChip(
                        label = "Eksport",
                        icon = Icons.Default.Archive,
                        accent = GodotViolet,
                        bg = GodotViolet.copy(alpha = 0.18f),
                        border = GodotViolet.copy(alpha = 0.6f),
                        onClick = onExportProject,
                        testTag = "export_zip_button"
                    )

                    Button(
                        onClick = onRunPlaytest,
                        colors = ButtonDefaults.buttonColors(containerColor = GodotEmerald, contentColor = StudioObsidian),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(32.dp)
                            .testTag("sinov_run_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Sinov", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("Sinov", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // Main Workspace
            if (editorTab == EditorWorkspaceTab.CODE) {
                CodeEditorPane(
                    files = projectFiles,
                    selectedFilePath = selectedFilePath,
                    editorContent = codeContent,
                    hasUnsavedCode = hasUnsavedCode,
                    onSelectFile = onSelectCodeFile,
                    onContentChange = onCodeChange,
                    onSaveFile = onSaveCodeFile,
                    onCreateNewScript = { name -> onCreateNewScript(name, false) },
                    modifier = Modifier.weight(1f)
                )
            } else {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    // Left Asset Palette ("3D Model Qo'shish")
                    if (showLeftPanel) {
                        AssetPalettePanel(
                            dimensionMode = dimensionMode,
                            downloadedModels = downloadedModels,
                            onOpenModelDownloader = onOpenModelDownloader,
                            onTapBuiltIn = { type -> onAddBuiltInNode(type, null, null) },
                            onTapDownloaded = { model -> onAddDownloadedModel(model, null, null) },
                            onDragStart = { payload, rootPos ->
                                activeDrag = payload
                                dragRootPos = rootPos
                            },
                            onDragMove = { rootPos ->
                                dragRootPos = rootPos
                            },
                            onDragEnd = {
                                val payload = activeDrag
                                val bounds = viewportBounds
                                if (payload != null && bounds != null && bounds.contains(dragRootPos)) {
                                    val relX = ((dragRootPos.x - bounds.left) / bounds.width - 0.5f) * 10f
                                    val relZ = ((dragRootPos.y - bounds.top) / bounds.height - 0.5f) * 8f
                                    val wx = cameraState.targetX + relX
                                    val wz = cameraState.targetZ + relZ
                                    when (payload) {
                                        is DragPayload.BuiltIn -> onAddBuiltInNode(payload.type, wx, wz)
                                        is DragPayload.Downloaded -> onAddDownloadedModel(payload.model, wx, wz)
                                    }
                                }
                                activeDrag = null
                            },
                            modifier = Modifier
                                .width(leftWidth)
                                .fillMaxHeight()
                        )
                    }

                    // Center Interactive 3D / 2D Viewport
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .onGloballyPositioned { coords ->
                                viewportBounds = coords.boundsInRoot()
                            }
                    ) {
                        if (dimensionMode == DimensionMode.MODE_3D) {
                            GodotViewport3D(
                                objects = sceneObjects,
                                selectedId = selectedObjectId,
                                gridSnap = gridSnap,
                                cameraState = cameraState,
                                playMode = false,
                                onSelectObject = onSelectObject,
                                onMoveObject = onMoveObject,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Editor2DCanvas(
                                objects = sceneObjects.filter { !it.nodeType.is3D || it.nodeType == SceneNodeType.CUSTOM_MODEL },
                                selectedId = selectedObjectId,
                                gridSnap = gridSnap,
                                onSelectObject = onSelectObject,
                                onMoveObject = onMoveObject,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        // Floating Viewport Controls (Top-Left, compact chips without 48dp bloat)
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(6.dp)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MiniIconChip(
                                icon = if (showLeftPanel) Icons.Default.ChevronLeft else Icons.Default.ChevronRight,
                                desc = "Modellar paneli"
                            ) { showLeftPanel = !showLeftPanel }

                            if (dimensionMode == DimensionMode.MODE_3D) {
                                MiniChip("Izo") { cameraState.applyPreset(CameraPreset.ISOMETRIC) }
                                MiniChip("Tepa") { cameraState.applyPreset(CameraPreset.TOP) }
                                MiniChip("Oldi") { cameraState.applyPreset(CameraPreset.FRONT) }
                                MiniChip("0,0") { cameraState.applyPreset(CameraPreset.ORIGIN) }
                            }

                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(if (gridSnap) GodotCyan.copy(alpha = 0.25f) else StudioSurface.copy(alpha = 0.85f))
                                    .border(1.dp, if (gridSnap) GodotCyan else StudioSurfaceBorder, RoundedCornerShape(7.dp))
                                    .clickable { onToggleGridSnap() }
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.GridOn, contentDescription = "Katak", tint = if (gridSnap) GodotCyan else TextSecondary, modifier = Modifier.size(13.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text("Magnit", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                                }
                            }

                            MiniIconChip(
                                icon = if (showRightPanel) Icons.Default.ChevronRight else Icons.Default.ChevronLeft,
                                desc = "Inspektor paneli"
                            ) { showRightPanel = !showRightPanel }
                        }

                        // Drop Target Highlight while dragging from palette
                        if (activeDrag != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .border(2.dp, GodotCyan.copy(alpha = 0.7f))
                                    .background(GodotCyan.copy(alpha = 0.06f)),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                Surface(
                                    color = StudioSurface.copy(alpha = 0.9f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.padding(10.dp)
                                ) {
                                    Text(
                                        text = "Qo'yish uchun barmoqni bo'shating",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = GodotCyan,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Right Inspector + Scene Tree
                    if (showRightPanel) {
                        InspectorAndTreePanel(
                            objects = sceneObjects,
                            selectedId = selectedObjectId,
                            dimensionMode = dimensionMode,
                            onSelectObject = onSelectObject,
                            onUpdateSelected = onUpdateSelected,
                            onDuplicate = onDuplicateSelected,
                            onDelete = onDeleteSelected,
                            onEditOrAttachScript = { obj ->
                                val existing = obj.scriptPath
                                if (!existing.isNullOrBlank()) {
                                    onSelectCodeFile(existing)
                                    onSelectTab(EditorWorkspaceTab.CODE)
                                } else {
                                    onCreateNewScript(obj.name.lowercase(), true)
                                }
                            },
                            modifier = Modifier
                                .width(rightWidth)
                                .fillMaxHeight()
                        )
                    }
                }
            }
        }

        // Floating Drag Ghost following user's finger
        val drag = activeDrag
        if (drag != null) {
            val label = when (drag) {
                is DragPayload.BuiltIn -> drag.type.titleUz
                is DragPayload.Downloaded -> drag.model.name
            }
            Surface(
                color = GodotCyan,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.offset {
                    IntOffset((dragRootPos.x - 50f).roundToInt(), (dragRootPos.y - 36f).roundToInt())
                }
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = StudioObsidian,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun CompactActionChip(
    label: String,
    icon: ImageVector,
    accent: Color,
    bg: Color,
    border: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = TextPrimary, maxLines = 1)
    }
}

@Composable
private fun MiniIconChip(
    icon: ImageVector,
    desc: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(StudioSurface.copy(alpha = 0.85f))
            .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = desc, tint = TextPrimary, modifier = Modifier.size(15.dp))
    }
}

@Composable
private fun AssetPalettePanel(
    dimensionMode: DimensionMode,
    downloadedModels: List<DownloadedModelEntity>,
    onOpenModelDownloader: () -> Unit,
    onTapBuiltIn: (SceneNodeType) -> Unit,
    onTapDownloaded: (DownloadedModelEntity) -> Unit,
    onDragStart: (DragPayload, Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedCategory by remember { mutableStateOf(AssetCategory.BUILDINGS) }
    val categories = remember(dimensionMode) {
        if (dimensionMode == DimensionMode.MODE_3D) {
            listOf(AssetCategory.BUILDINGS, AssetCategory.WORLD, AssetCategory.GAMEPLAY, AssetCategory.DOWNLOADED)
        } else {
            listOf(AssetCategory.BUILDINGS, AssetCategory.WORLD, AssetCategory.GAMEPLAY)
        }
    }

    val filteredBuiltIns = remember(dimensionMode, selectedCategory) {
        SceneNodeType.entries.filter {
            it != SceneNodeType.CUSTOM_MODEL &&
                it.is3D == (dimensionMode == DimensionMode.MODE_3D) &&
                it.category == selectedCategory
        }
    }

    Column(
        modifier = modifier
            .background(StudioSurface)
            .border(1.dp, StudioSurfaceBorder)
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (dimensionMode == DimensionMode.MODE_3D) "3D Model Qo'shish" else "2D Elementlar",
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (dimensionMode == DimensionMode.MODE_3D) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(GodotViolet.copy(alpha = 0.2f))
                        .clickable { onOpenModelDownloader() }
                        .padding(4.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Sketchfab yuklash", tint = GodotViolet, modifier = Modifier.size(16.dp))
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            categories.forEach { cat ->
                val active = selectedCategory == cat
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (active) GodotCyan.copy(alpha = 0.2f) else StudioSurfaceElevated)
                        .border(1.dp, if (active) GodotCyan else StudioSurfaceBorder, RoundedCornerShape(7.dp))
                        .clickable { selectedCategory = cat }
                        .padding(horizontal = 7.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (cat == AssetCategory.DOWNLOADED) "Yuklangan (${downloadedModels.size})" else cat.labelUz,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active) GodotCyan else TextSecondary
                    )
                }
            }
        }

        if (selectedCategory == AssetCategory.DOWNLOADED) {
            if (downloadedModels.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(StudioSurfaceElevated, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("Yuklangan 3D modellar yo'q", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text("Sketchfab'dan yuklagan modellaringiz bu yerda rasmi bilan chiqadi.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = onOpenModelDownloader, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                        Text("Yuklash", style = MaterialTheme.typography.labelMedium)
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(downloadedModels, key = { it.id }) { model ->
                        var cardCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(StudioSurfaceElevated)
                                .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(8.dp))
                                .onGloballyPositioned { cardCoords = it }
                                .clickable { onTapDownloaded(model) }
                                .pointerInput(model.id) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { local ->
                                            val root = cardCoords?.localToRoot(local) ?: local
                                            onDragStart(DragPayload.Downloaded(model), root)
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            val root = cardCoords?.localToRoot(change.position) ?: change.position
                                            onDragMove(root)
                                        },
                                        onDragEnd = onDragEnd,
                                        onDragCancel = onDragEnd
                                    )
                                }
                                .padding(5.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(46.dp)
                                    .clip(RoundedCornerShape(6.dp))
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
                                    Icon(Icons.Default.ViewInAr, contentDescription = null, tint = GodotViolet)
                                }
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = model.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredBuiltIns, key = { it.name }) { type ->
                    var cardCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(StudioSurfaceElevated)
                            .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(8.dp))
                            .onGloballyPositioned { cardCoords = it }
                            .clickable { onTapBuiltIn(type) }
                            .pointerInput(type) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { local ->
                                        val root = cardCoords?.localToRoot(local) ?: local
                                        onDragStart(DragPayload.BuiltIn(type), root)
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val root = cardCoords?.localToRoot(change.position) ?: change.position
                                        onDragMove(root)
                                    },
                                    onDragEnd = onDragEnd,
                                    onDragCancel = onDragEnd
                                )
                            }
                            .padding(6.dp)
                            .testTag("palette_item_${type.name}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(Color(type.defaultColor).copy(alpha = 0.22f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = iconForNodeType(type),
                                contentDescription = type.titleUz,
                                tint = Color(type.defaultColor),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = type.titleUz,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InspectorAndTreePanel(
    objects: List<SceneObject>,
    selectedId: String?,
    dimensionMode: DimensionMode,
    onSelectObject: (String?) -> Unit,
    onUpdateSelected: ((SceneObject) -> SceneObject) -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onEditOrAttachScript: (SceneObject) -> Unit,
    modifier: Modifier = Modifier
) {
    var rightTab by remember { mutableIntStateOf(0) } // 0 = Inspector, 1 = Scene Tree
    val selected = objects.firstOrNull { it.id == selectedId }

    val colorSwatches = remember {
        listOf(0xFFE8B878, 0xFF38BDF8, 0xFFF59E0B, 0xFF22C55E, 0xFFEF4444, 0xFFA78BFA, 0xFFE2E8F0)
    }

    Column(
        modifier = modifier
            .background(StudioSurface)
            .border(1.dp, StudioSurfaceBorder)
            .padding(6.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (rightTab == 0) GodotCyan.copy(alpha = 0.2f) else StudioSurfaceElevated)
                    .border(1.dp, if (rightTab == 0) GodotCyan else StudioSurfaceBorder, RoundedCornerShape(7.dp))
                    .clickable { rightTab = 0 }
                    .padding(vertical = 5.dp, horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Inspektor", style = MaterialTheme.typography.labelSmall, color = if (rightTab == 0) GodotCyan else TextSecondary, maxLines = 1)
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (rightTab == 1) GodotCyan.copy(alpha = 0.2f) else StudioSurfaceElevated)
                    .border(1.dp, if (rightTab == 1) GodotCyan else StudioSurfaceBorder, RoundedCornerShape(7.dp))
                    .clickable { rightTab = 1 }
                    .padding(vertical = 5.dp, horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Daraxt (${objects.size})", style = MaterialTheme.typography.labelSmall, color = if (rightTab == 1) GodotCyan else TextSecondary, maxLines = 1)
            }
        }

        Spacer(Modifier.height(6.dp))

        if (rightTab == 1) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(objects, key = { it.id }) { obj ->
                    val isSel = obj.id == selectedId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (isSel) GodotCyan.copy(alpha = 0.16f) else StudioSurfaceElevated)
                            .border(1.dp, if (isSel) GodotCyan else Color.Transparent, RoundedCornerShape(7.dp))
                            .clickable { onSelectObject(obj.id) }
                            .padding(horizontal = 7.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(iconForNodeType(obj.nodeType), contentDescription = null, tint = Color(obj.colorHex), modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(obj.name, style = MaterialTheme.typography.labelSmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(obj.godotClass, style = MaterialTheme.typography.labelSmall, color = TextMuted, maxLines = 1)
                        }
                    }
                }
            }
        } else if (selected == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Sahna ustida obyektni bosing", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                OutlinedTextField(
                    value = selected.name,
                    onValueChange = { newName -> onUpdateSelected { it.copy(name = newName) } },
                    label = { Text("Nomi (${selected.godotClass})") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Quick Duplicate / Delete / Script
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(7.dp))
                            .background(GodotCyan.copy(alpha = 0.16f))
                            .clickable { onEditOrAttachScript(selected) }
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Code, contentDescription = null, tint = GodotCyan, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (selected.scriptPath != null) "Skript" else "+Skript", style = MaterialTheme.typography.labelSmall, color = GodotCyan)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(StudioSurfaceElevated)
                            .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(7.dp))
                            .clickable { onDuplicate() }
                            .padding(6.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Nusxalash", tint = TextPrimary, modifier = Modifier.size(15.dp))
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(GodotRose.copy(alpha = 0.18f))
                            .clickable { onDelete() }
                            .padding(6.dp)
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = "O'chirish", tint = GodotRose, modifier = Modifier.size(15.dp))
                    }
                }

                HorizontalDivider(color = StudioSurfaceBorder)

                // Position controls
                Text("Joylashuv (Position)", style = MaterialTheme.typography.labelSmall, color = GodotCyan)
                AxisStepper("X", selected.x, 0.5f) { nv -> onUpdateSelected { it.copy(x = nv) } }
                AxisStepper("Y", selected.y, 0.5f) { nv -> onUpdateSelected { it.copy(y = nv) } }
                if (dimensionMode == DimensionMode.MODE_3D) {
                    AxisStepper("Z", selected.z, 0.5f) { nv -> onUpdateSelected { it.copy(z = nv) } }
                }

                // Scale (Katta-kichik)
                Text("O'lcham (Katta / Kichik)", style = MaterialTheme.typography.labelSmall, color = GodotAmber)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(7.dp))
                            .background(StudioSurfaceElevated)
                            .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(7.dp))
                            .clickable {
                                onUpdateSelected {
                                    it.copy(
                                        scaleX = (it.scaleX * 0.85f).coerceAtLeast(0.2f),
                                        scaleY = (it.scaleY * 0.85f).coerceAtLeast(0.2f),
                                        scaleZ = (it.scaleZ * 0.85f).coerceAtLeast(0.2f)
                                    )
                                }
                            }
                            .padding(vertical = 5.dp, horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Kichraytir -", style = MaterialTheme.typography.labelSmall, color = TextPrimary, maxLines = 1)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(7.dp))
                            .background(StudioSurfaceElevated)
                            .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(7.dp))
                            .clickable {
                                onUpdateSelected {
                                    it.copy(
                                        scaleX = (it.scaleX * 1.18f).coerceAtMost(40f),
                                        scaleY = (it.scaleY * 1.18f).coerceAtMost(40f),
                                        scaleZ = (it.scaleZ * 1.18f).coerceAtMost(40f)
                                    )
                                }
                            }
                            .padding(vertical = 5.dp, horizontal = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Kattalashtir +", style = MaterialTheme.typography.labelSmall, color = TextPrimary, maxLines = 1)
                    }
                }
                AxisStepper("W(X)", selected.scaleX, 0.3f, minVal = 0.2f) { nv -> onUpdateSelected { it.copy(scaleX = nv) } }
                AxisStepper("H(Y)", selected.scaleY, 0.3f, minVal = 0.1f) { nv -> onUpdateSelected { it.copy(scaleY = nv) } }
                if (dimensionMode == DimensionMode.MODE_3D) {
                    AxisStepper("D(Z)", selected.scaleZ, 0.3f, minVal = 0.2f) { nv -> onUpdateSelected { it.copy(scaleZ = nv) } }
                }

                // Rotation
                Text("Burish (Rotation)", style = MaterialTheme.typography.labelSmall, color = GodotViolet)
                if (dimensionMode == DimensionMode.MODE_3D) {
                    AxisStepper("RotY°", selected.rotY, 15f) { nv -> onUpdateSelected { it.copy(rotY = (nv % 360f)) } }
                } else {
                    AxisStepper("RotZ°", selected.rotZ, 15f) { nv -> onUpdateSelected { it.copy(rotZ = (nv % 360f)) } }
                }

                // Color Swatches
                if (selected.nodeType != SceneNodeType.CUSTOM_MODEL) {
                    Text("Rang", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        colorSwatches.forEach { hex ->
                            val isCurr = selected.colorHex == hex
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(if (isCurr) 2.dp else 1.dp, if (isCurr) Color.White else StudioSurfaceBorder, CircleShape)
                                    .clickable { onUpdateSelected { it.copy(colorHex = hex) } }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Qattiq jism (Fizika)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Switch(
                        checked = selected.isSolid,
                        onCheckedChange = { checked -> onUpdateSelected { it.copy(isSolid = checked) } }
                    )
                }
            }
        }
    }
}

@Composable
private fun AxisStepper(
    label: String,
    value: Float,
    step: Float,
    minVal: Float = -500f,
    onValueChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary, modifier = Modifier.width(34.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            MiniChip("−") { onValueChange((value - step).coerceAtLeast(minVal)) }
            Text(
                text = String.format(Locale.US, "%.1f", value),
                style = MaterialTheme.typography.labelSmall,
                color = TextPrimary,
                modifier = Modifier.width(38.dp)
            )
            MiniChip("+") { onValueChange(value + step) }
        }
    }
}

@Composable
private fun MiniChip(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(StudioSurface.copy(alpha = 0.85f))
            .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary
        )
    }
}

@Composable
private fun ToolbarTabChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) GodotCyan.copy(alpha = 0.2f) else StudioSurfaceElevated)
            .border(1.dp, if (selected) GodotCyan else StudioSurfaceBorder, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) GodotCyan else TextSecondary, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) GodotCyan else TextPrimary)
    }
}

private fun iconForNodeType(type: SceneNodeType): ImageVector = when (type) {
    SceneNodeType.MESH_HOUSE, SceneNodeType.SPRITE_2D_HOUSE -> Icons.Default.Home
    SceneNodeType.MESH_APARTMENT, SceneNodeType.MESH_TOWER, SceneNodeType.MESH_FACTORY -> Icons.Default.Apartment
    SceneNodeType.MESH_SHOP -> Icons.Default.Store
    SceneNodeType.MESH_TREE, SceneNodeType.SPRITE_2D_TREE -> Icons.Default.Park
    SceneNodeType.MESH_CAR -> Icons.Default.DirectionsCar
    SceneNodeType.MESH_WATER -> Icons.Default.Water
    SceneNodeType.PLAYER_3D, SceneNodeType.SPRITE_2D_PLAYER, SceneNodeType.SPRITE_2D_ENEMY -> Icons.Default.Person
    SceneNodeType.CAMERA_3D, SceneNodeType.CAMERA_2D -> Icons.Default.Videocam
    SceneNodeType.LIGHT_SUN, SceneNodeType.MESH_LAMP -> Icons.Default.Lightbulb
    SceneNodeType.MESH_GROUND, SceneNodeType.MESH_ROAD, SceneNodeType.MESH_CROSSROAD, SceneNodeType.SPRITE_2D_PLATFORM -> Icons.Default.Layers
    else -> Icons.Default.ViewInAr
}
