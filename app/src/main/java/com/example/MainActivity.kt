package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.CreateProjectDialog
import com.example.ui.EditorScreen
import com.example.ui.HomeScreen
import com.example.ui.PlaytestOverlay
import com.example.ui.SketchfabDownloadDialog
import com.example.ui.StudioViewModel
import com.example.ui.ZipStatusOverlay
import com.example.ui.theme.GodotCraftTheme
import com.example.ui.theme.StudioObsidian
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            GodotCraftTheme {
                val vm: StudioViewModel = viewModel()
                val projects by vm.projects.collectAsStateWithLifecycle()
                val downloadedModels by vm.downloadedModels.collectAsStateWithLifecycle()
                val sketchfabToken by vm.sketchfabToken.collectAsStateWithLifecycle()
                val gridSnap by vm.gridSnap.collectAsStateWithLifecycle()

                val activeProject by vm.activeProject.collectAsStateWithLifecycle()
                val sceneObjects by vm.sceneObjects.collectAsStateWithLifecycle()
                val selectedObjectId by vm.selectedObjectId.collectAsStateWithLifecycle()
                val editorTab by vm.editorTab.collectAsStateWithLifecycle()
                val dimensionMode by vm.dimensionMode.collectAsStateWithLifecycle()
                val projectFiles by vm.projectFiles.collectAsStateWithLifecycle()
                val selectedFilePath by vm.selectedFilePath.collectAsStateWithLifecycle()
                val codeContent by vm.codeContent.collectAsStateWithLifecycle()
                val hasUnsavedCode by vm.hasUnsavedCode.collectAsStateWithLifecycle()
                val hasUnsavedScene by vm.hasUnsavedScene.collectAsStateWithLifecycle()

                val modelDownloadState by vm.modelDownloadState.collectAsStateWithLifecycle()
                val zipTaskState by vm.zipTaskState.collectAsStateWithLifecycle()
                val showPlaytest by vm.showPlaytest.collectAsStateWithLifecycle()
                val toastMessage by vm.toastMessage.collectAsStateWithLifecycle()

                var showCreateDialog by remember { mutableStateOf(false) }
                var showSketchfabDialog by remember { mutableStateOf(false) }
                val snackbarHostState = remember { SnackbarHostState() }

                val zipPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        vm.importGodotZip(uri)
                    }
                }

                val localModelPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        vm.importLocalModelUri(uri)
                    }
                }

                LaunchedEffect(toastMessage) {
                    val msg = toastMessage
                    if (msg != null) {
                        snackbarHostState.showSnackbar(msg)
                        vm.clearToast()
                    }
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = StudioObsidian,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) }
                ) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                        val currentProj = activeProject
                        if (currentProj == null) {
                            HomeScreen(
                                projects = projects,
                                downloadedModels = downloadedModels,
                                onNewProjectClick = { showCreateDialog = true },
                                onImportZipClick = {
                                    zipPickerLauncher.launch(
                                        arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream", "*/*")
                                    )
                                },
                                onDownload3DModelClick = {
                                    vm.dismissModelDownloadState()
                                    showSketchfabDialog = true
                                },
                                onOpenProject = { vm.openProject(it) },
                                onDeleteProject = { vm.deleteProject(it) },
                                onDeleteModel = { vm.deleteDownloadedModel(it) }
                            )
                        } else {
                            EditorScreen(
                                project = currentProj,
                                sceneObjects = sceneObjects,
                                selectedObjectId = selectedObjectId,
                                editorTab = editorTab,
                                dimensionMode = dimensionMode,
                                gridSnap = gridSnap,
                                hasUnsavedScene = hasUnsavedScene,
                                downloadedModels = downloadedModels,
                                projectFiles = projectFiles,
                                selectedFilePath = selectedFilePath,
                                codeContent = codeContent,
                                hasUnsavedCode = hasUnsavedCode,
                                cameraState = vm.cameraState,
                                onBackHome = { vm.closeProject() },
                                onSelectTab = { vm.setEditorTab(it) },
                                onSwitchDimension = { vm.switchDimensionMode(it) },
                                onToggleGridSnap = { vm.toggleGridSnap() },
                                onSaveScene = { vm.saveScene() },
                                onExportProject = { vm.exportActiveProject() },
                                onRunPlaytest = { vm.startPlaytest() },
                                onOpenModelDownloader = {
                                    vm.dismissModelDownloadState()
                                    showSketchfabDialog = true
                                },
                                onSelectObject = { vm.selectObject(it) },
                                onMoveObject = { id, x, y, z -> vm.moveObject(id, x, y, z) },
                                onAddBuiltInNode = { type, x, z -> vm.addBuiltInNode(type, x, z) },
                                onAddDownloadedModel = { model, x, z -> vm.addDownloadedModel(model, x, z) },
                                onUpdateSelected = { vm.updateSelectedObject(it) },
                                onDuplicateSelected = { vm.duplicateSelectedObject() },
                                onDeleteSelected = { vm.deleteSelectedObject() },
                                onSelectCodeFile = { vm.selectCodeFile(it) },
                                onCodeChange = { vm.updateCodeContent(it) },
                                onSaveCodeFile = { vm.saveCurrentCodeFile() },
                                onCreateNewScript = { name, attach -> vm.createNewScript(name, attach) }
                            )
                        }
                    }
                }

                if (showCreateDialog) {
                    CreateProjectDialog(
                        onDismiss = { showCreateDialog = false },
                        onCreate = { name, pkg, ver, mode, tpl ->
                            vm.createProject(name, pkg, ver, mode, tpl)
                        }
                    )
                }

                if (showSketchfabDialog) {
                    SketchfabDownloadDialog(
                        savedToken = sketchfabToken,
                        downloadState = modelDownloadState,
                        onSaveToken = { vm.saveSketchfabToken(it) },
                        onStartDownload = { url, token -> vm.downloadModelFromUrl(url, token) },
                        onPickLocalModel = {
                            localModelPickerLauncher.launch(arrayOf("*/*"))
                        },
                        onDismiss = {
                            vm.dismissModelDownloadState()
                            showSketchfabDialog = false
                        }
                    )
                }

                val zState = zipTaskState
                if (zState != null) {
                    ZipStatusOverlay(
                        state = zState,
                        onOpenImportedProject = { vm.openProject(it) },
                        onDismiss = { vm.dismissZipTaskState() }
                    )
                }

                val runningProj = activeProject
                if (showPlaytest && runningProj != null) {
                    PlaytestOverlay(
                        projectName = runningProj.name,
                        projectRootDir = File(runningProj.rootDirPath),
                        dimensionMode = dimensionMode,
                        initialObjects = sceneObjects,
                        onDismiss = { vm.stopPlaytest() }
                    )
                }
            }
        }
    }
}
