package com.example.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.DownloadedModelEntity
import com.example.data.local.PreferencesRepository
import com.example.data.local.ProjectEntity
import com.example.data.model.DimensionMode
import com.example.data.model.ProjectFileEntry
import com.example.data.model.ProjectFileKind
import com.example.data.model.ProjectTemplate
import com.example.data.model.SceneNodeType
import com.example.data.model.SceneObject
import com.example.engine3d.CameraControllerState
import com.example.godot.GodotProjectManager
import com.example.godot.ModelDownloadState
import com.example.godot.SketchfabDownloader
import com.example.godot.ZipTaskState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.round

enum class EditorWorkspaceTab {
    SCENE, CODE
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val projectDao = db.projectDao()
    private val modelDao = db.downloadedModelDao()
    private val prefs = PreferencesRepository(application)
    private val projectManager = GodotProjectManager(application)
    private val sketchfabDownloader = SketchfabDownloader(application)

    val projects: StateFlow<List<ProjectEntity>> = projectDao.observeAllProjects()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val downloadedModels: StateFlow<List<DownloadedModelEntity>> = modelDao.observeAllModels()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sketchfabToken: StateFlow<String> = prefs.sketchfabToken
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val gridSnap: StateFlow<Boolean> = prefs.gridSnapEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    private val _activeProject = MutableStateFlow<ProjectEntity?>(null)
    val activeProject: StateFlow<ProjectEntity?> = _activeProject.asStateFlow()

    private val _sceneObjects = MutableStateFlow<List<SceneObject>>(emptyList())
    val sceneObjects: StateFlow<List<SceneObject>> = _sceneObjects.asStateFlow()

    private val _selectedObjectId = MutableStateFlow<String?>(null)
    val selectedObjectId: StateFlow<String?> = _selectedObjectId.asStateFlow()

    private val _editorTab = MutableStateFlow(EditorWorkspaceTab.SCENE)
    val editorTab: StateFlow<EditorWorkspaceTab> = _editorTab.asStateFlow()

    private val _dimensionMode = MutableStateFlow(DimensionMode.MODE_3D)
    val dimensionMode: StateFlow<DimensionMode> = _dimensionMode.asStateFlow()

    private val _projectFiles = MutableStateFlow<List<ProjectFileEntry>>(emptyList())
    val projectFiles: StateFlow<List<ProjectFileEntry>> = _projectFiles.asStateFlow()

    private val _selectedFilePath = MutableStateFlow<String?>(null)
    val selectedFilePath: StateFlow<String?> = _selectedFilePath.asStateFlow()

    private val _codeContent = MutableStateFlow("")
    val codeContent: StateFlow<String> = _codeContent.asStateFlow()

    private val _hasUnsavedCode = MutableStateFlow(false)
    val hasUnsavedCode: StateFlow<Boolean> = _hasUnsavedCode.asStateFlow()

    private val _hasUnsavedScene = MutableStateFlow(false)
    val hasUnsavedScene: StateFlow<Boolean> = _hasUnsavedScene.asStateFlow()

    private val _modelDownloadState = MutableStateFlow<ModelDownloadState?>(null)
    val modelDownloadState: StateFlow<ModelDownloadState?> = _modelDownloadState.asStateFlow()

    private val _zipTaskState = MutableStateFlow<ZipTaskState?>(null)
    val zipTaskState: StateFlow<ZipTaskState?> = _zipTaskState.asStateFlow()

    private val _showPlaytest = MutableStateFlow(false)
    val showPlaytest: StateFlow<Boolean> = _showPlaytest.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    val cameraState = CameraControllerState()

    fun clearToast() {
        _toastMessage.value = null
    }

    fun toggleGridSnap() {
        viewModelScope.launch {
            prefs.setGridSnap(!gridSnap.value)
        }
    }

    fun saveSketchfabToken(token: String) {
        viewModelScope.launch {
            prefs.saveSketchfabToken(token)
        }
    }

    fun createProject(
        name: String,
        packageName: String,
        godotVersion: String,
        mode: DimensionMode,
        template: ProjectTemplate
    ) {
        viewModelScope.launch {
            val (entity, initialObjs) = withContext(Dispatchers.IO) {
                projectManager.createNewProject(name, packageName, godotVersion, mode, template)
            }
            projectDao.upsertProject(entity)
            openProject(entity, preloadedObjects = initialObjs)
        }
    }

    fun openProject(project: ProjectEntity, preloadedObjects: List<SceneObject>? = null) {
        viewModelScope.launch {
            val loaded = preloadedObjects ?: withContext(Dispatchers.IO) {
                projectManager.loadSceneObjects(project)
            }
            val files = withContext(Dispatchers.IO) {
                projectManager.listProjectFiles(File(project.rootDirPath))
            }
            _activeProject.value = project
            _dimensionMode.value = runCatching { DimensionMode.valueOf(project.dimensionMode) }
                .getOrDefault(DimensionMode.MODE_3D)
            _sceneObjects.value = loaded
            _selectedObjectId.value = loaded.firstOrNull()?.id
            _projectFiles.value = files
            _editorTab.value = EditorWorkspaceTab.SCENE
            _hasUnsavedScene.value = false
            _hasUnsavedCode.value = false

            val defaultFile = files.firstOrNull { it.kind == ProjectFileKind.GDSCRIPT }
                ?: files.firstOrNull { it.kind == ProjectFileKind.SCENE_TSCN }
                ?: files.firstOrNull()
            if (defaultFile != null) {
                selectCodeFile(defaultFile.relativePath)
            } else {
                _selectedFilePath.value = null
                _codeContent.value = ""
            }
            cameraState.applyPreset(com.example.engine3d.CameraPreset.ISOMETRIC)
        }
    }

    fun closeProject() {
        if (_hasUnsavedScene.value) {
            saveScene(silent = true)
        }
        _activeProject.value = null
        _showPlaytest.value = false
    }

    fun deleteProject(project: ProjectEntity) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                File(project.rootDirPath).deleteRecursively()
            }
            projectDao.deleteProjectById(project.id)
            _toastMessage.value = "\"${project.name}\" o'chirildi"
        }
    }

    fun deleteDownloadedModel(model: DownloadedModelEntity) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                File(model.localModelPath).parentFile?.deleteRecursively()
            }
            modelDao.deleteModelById(model.id)
        }
    }

    fun setEditorTab(tab: EditorWorkspaceTab) {
        if (tab == EditorWorkspaceTab.CODE) {
            refreshFileList()
        }
        _editorTab.value = tab
    }

    fun switchDimensionMode(mode: DimensionMode) {
        _dimensionMode.value = mode
        val proj = _activeProject.value ?: return
        val updated = proj.copy(dimensionMode = mode.name, updatedAt = System.currentTimeMillis())
        _activeProject.value = updated
        viewModelScope.launch {
            projectDao.upsertProject(updated)
        }
    }

    fun selectObject(id: String?) {
        _selectedObjectId.value = id
    }

    fun addBuiltInNode(type: SceneNodeType, targetX: Float? = null, targetZ: Float? = null) {
        val list = _sceneObjects.value.toMutableList()
        val count = list.count { it.nodeType == type } + 1
        var x = targetX ?: cameraState.targetX
        var z = targetZ ?: cameraState.targetZ
        val y = 0f

        if (gridSnap.value) {
            x = round(x * 2f) / 2f
            z = round(z * 2f) / 2f
        }
        // Avoid exact stacking if user taps multiple times at the same camera center
        if (targetX == null && targetZ == null) {
            var guard = 0
            while (guard < 25 && list.any { kotlin.math.abs(it.x - x) < 0.4f && kotlin.math.abs(it.z - z) < 0.4f }) {
                x += 2.0f
                guard++
            }
        }

        val obj = SceneObject(
            name = "${type.titleUz.replace(" ", "")}_$count",
            nodeType = type,
            x = x,
            y = y,
            z = z
        )
        list.add(obj)
        _sceneObjects.value = list
        _selectedObjectId.value = obj.id
        _hasUnsavedScene.value = true
    }

    fun addDownloadedModel(model: DownloadedModelEntity, targetX: Float? = null, targetZ: Float? = null) {
        val list = _sceneObjects.value.toMutableList()
        val count = list.count { it.modelId == model.id } + 1
        val safeBase = model.name.replace(Regex("[^a-zA-Z0-9_]"), "_").ifBlank { "Model3D" }
        var x = targetX ?: cameraState.targetX
        var z = targetZ ?: cameraState.targetZ
        if (gridSnap.value) {
            x = round(x * 2f) / 2f
            z = round(z * 2f) / 2f
        }
        if (targetX == null && targetZ == null) {
            var guard = 0
            while (guard < 25 && list.any { kotlin.math.abs(it.x - x) < 0.4f && kotlin.math.abs(it.z - z) < 0.4f }) {
                x += 2.5f
                guard++
            }
        }
        val obj = SceneObject(
            name = "${safeBase}_$count",
            nodeType = SceneNodeType.CUSTOM_MODEL,
            godotClass = "MeshInstance3D",
            x = x,
            y = 0f,
            z = z,
            scaleX = 2.0f,
            scaleY = 2.0f,
            scaleZ = 2.0f,
            modelId = model.id,
            modelFilePath = model.localModelPath,
            modelThumbPath = model.localThumbPath
        )
        list.add(obj)
        _sceneObjects.value = list
        _selectedObjectId.value = obj.id
        _hasUnsavedScene.value = true
    }

    fun moveObject(id: String, x: Float, y: Float, z: Float) {
        val list = _sceneObjects.value.map {
            if (it.id == id) it.copy(x = x, y = y, z = z) else it
        }
        _sceneObjects.value = list
        _hasUnsavedScene.value = true
    }

    fun updateSelectedObject(transform: (SceneObject) -> SceneObject) {
        val sel = _selectedObjectId.value ?: return
        _sceneObjects.value = _sceneObjects.value.map {
            if (it.id == sel) transform(it) else it
        }
        _hasUnsavedScene.value = true
    }

    fun duplicateSelectedObject() {
        val sel = _selectedObjectId.value ?: return
        val orig = _sceneObjects.value.firstOrNull { it.id == sel } ?: return
        val copy = orig.copy(
            id = java.util.UUID.randomUUID().toString(),
            name = "${orig.name}_2",
            x = orig.x + 1.5f
        )
        _sceneObjects.value = _sceneObjects.value + copy
        _selectedObjectId.value = copy.id
        _hasUnsavedScene.value = true
    }

    fun deleteSelectedObject() {
        val sel = _selectedObjectId.value ?: return
        _sceneObjects.value = _sceneObjects.value.filterNot { it.id == sel }
        _selectedObjectId.value = _sceneObjects.value.firstOrNull()?.id
        _hasUnsavedScene.value = true
    }

    fun saveScene(silent: Boolean = false) {
        val proj = _activeProject.value ?: return
        val objs = _sceneObjects.value
        val mode = _dimensionMode.value
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                projectManager.saveSceneToTscn(File(proj.rootDirPath), proj.mainScenePath, objs, mode)
            }
            val updated = proj.copy(objectCount = objs.size, updatedAt = System.currentTimeMillis())
            _activeProject.value = updated
            projectDao.upsertProject(updated)
            _hasUnsavedScene.value = false
            refreshFileList()
            if (!silent) {
                _toastMessage.value = "Sahna Godot formatida saqlandi!"
            }
        }
    }

    fun refreshFileList() {
        val proj = _activeProject.value ?: return
        viewModelScope.launch {
            val files = withContext(Dispatchers.IO) {
                projectManager.listProjectFiles(File(proj.rootDirPath))
            }
            _projectFiles.value = files
        }
    }

    fun selectCodeFile(relativePath: String) {
        val proj = _activeProject.value ?: return
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                projectManager.readProjectFile(File(proj.rootDirPath), relativePath)
            }
            _selectedFilePath.value = relativePath
            _codeContent.value = text
            _hasUnsavedCode.value = false
        }
    }

    fun updateCodeContent(newText: String) {
        _codeContent.value = newText
        _hasUnsavedCode.value = true
    }

    fun saveCurrentCodeFile() {
        val proj = _activeProject.value ?: return
        val rel = _selectedFilePath.value ?: return
        val txt = _codeContent.value
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                projectManager.writeProjectFile(File(proj.rootDirPath), rel, txt)
            }
            _hasUnsavedCode.value = false
            if (rel.endsWith(".tscn", true) && rel == proj.mainScenePath) {
                val reparsed = withContext(Dispatchers.IO) {
                    projectManager.parseTscnFile(File(proj.rootDirPath, rel), File(proj.rootDirPath), _dimensionMode.value)
                }
                _sceneObjects.value = reparsed
            }
            refreshFileList()
            _toastMessage.value = "$rel saqlandi!"
        }
    }

    fun createNewScript(name: String, attachToSelected: Boolean = false) {
        val proj = _activeProject.value ?: return
        viewModelScope.launch {
            val rel = withContext(Dispatchers.IO) {
                projectManager.createNewScript(File(proj.rootDirPath), name)
            }
            if (attachToSelected) {
                updateSelectedObject { it.copy(scriptPath = rel) }
                saveScene(silent = true)
            }
            val files = withContext(Dispatchers.IO) {
                projectManager.listProjectFiles(File(proj.rootDirPath))
            }
            _projectFiles.value = files
            val updated = proj.copy(
                scriptCount = files.count { it.kind == ProjectFileKind.GDSCRIPT },
                updatedAt = System.currentTimeMillis()
            )
            _activeProject.value = updated
            projectDao.upsertProject(updated)
            selectCodeFile(rel)
            _editorTab.value = EditorWorkspaceTab.CODE
        }
    }

    fun startPlaytest() {
        saveScene(silent = true)
        if (_hasUnsavedCode.value) saveCurrentCodeFile()
        _showPlaytest.value = true
    }

    fun stopPlaytest() {
        _showPlaytest.value = false
    }

    fun downloadModelFromUrl(url: String, token: String) {
        viewModelScope.launch {
            if (token.isNotBlank()) prefs.saveSketchfabToken(token)
            sketchfabDownloader.downloadFromUrl(url, token).collect { state ->
                _modelDownloadState.value = state
                if (state is ModelDownloadState.Success) {
                    modelDao.upsertModel(state.model)
                }
            }
        }
    }

    fun importLocalModelUri(uri: Uri) {
        val ctx = getApplication<Application>()
        val name = queryDisplayName(ctx, uri)
        viewModelScope.launch {
            sketchfabDownloader.importLocalModelFromUri(uri, name).collect { state ->
                _modelDownloadState.value = state
                if (state is ModelDownloadState.Success) {
                    modelDao.upsertModel(state.model)
                }
            }
        }
    }

    fun dismissModelDownloadState() {
        _modelDownloadState.value = null
    }

    fun importGodotZip(uri: Uri) {
        viewModelScope.launch {
            projectManager.importGodotZip(uri).collect { state ->
                _zipTaskState.value = state
                if (state is ZipTaskState.ImportSuccess) {
                    projectDao.upsertProject(state.project)
                }
            }
        }
    }

    fun exportActiveProject() {
        val proj = _activeProject.value ?: return
        val objs = _sceneObjects.value
        viewModelScope.launch {
            projectManager.exportProjectZip(proj, objs).collect { state ->
                _zipTaskState.value = state
            }
        }
    }

    fun dismissZipTaskState() {
        _zipTaskState.value = null
    }

    private fun queryDisplayName(ctx: Application, uri: Uri): String? {
        return try {
            ctx.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
            }
        } catch (_: Exception) {
            null
        }
    }
}
