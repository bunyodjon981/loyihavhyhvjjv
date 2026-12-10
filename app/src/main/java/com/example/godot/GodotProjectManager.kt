package com.example.godot

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.data.local.ProjectEntity
import com.example.data.model.DimensionMode
import com.example.data.model.ProjectFileEntry
import com.example.data.model.ProjectFileKind
import com.example.data.model.ProjectTemplate
import com.example.data.model.SceneNodeType
import com.example.data.model.SceneObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

sealed class ZipTaskState {
    data class Progress(val percent: Int, val messageUz: String) : ZipTaskState()
    data class ImportSuccess(val project: ProjectEntity) : ZipTaskState()
    data class ExportSuccess(val fileName: String, val displayPath: String, val internalZipFile: File) : ZipTaskState()
    data class Error(val messageUz: String) : ZipTaskState()
}

class GodotProjectManager(private val context: Context) {

    private val projectsRoot: File
        get() = File(context.filesDir, "projects").apply { mkdirs() }

    private val exportsRoot: File
        get() = File(context.filesDir, "exports").apply { mkdirs() }

    fun createNewProject(
        name: String,
        packageName: String,
        godotVersion: String,
        dimensionMode: DimensionMode,
        template: ProjectTemplate
    ): Pair<ProjectEntity, List<SceneObject>> {
        val cleanName = name.trim().ifBlank { "Yangi O'yin" }
        val cleanPkg = packageName.trim().ifBlank { "com.studio.oyinim" }
        val id = "proj_${UUID.randomUUID().toString().take(8)}"
        val rootDir = File(projectsRoot, id).apply { mkdirs() }
        File(rootDir, "scenes").mkdirs()
        File(rootDir, "scripts").mkdirs()
        File(rootDir, "assets/models").mkdirs()

        val iconFile = File(rootDir, "icon.svg")
        iconFile.writeText(defaultIconSvg())

        val initialObjects = buildTemplateObjects(template, dimensionMode)
        val mainSceneRel = "scenes/main.tscn"
        val mainScriptRel = "scripts/main.gd"
        val playerScriptRel = "scripts/player.gd"

        File(rootDir, "project.godot").writeText(
            generateProjectGodot(cleanName, mainSceneRel, godotVersion, dimensionMode)
        )
        File(rootDir, "export_presets.cfg").writeText(
            generateExportPresetsCfg(cleanName, cleanPkg)
        )
        File(rootDir, mainScriptRel).writeText(defaultMainScript(cleanName))
        File(rootDir, playerScriptRel).writeText(
            if (dimensionMode == DimensionMode.MODE_3D) defaultPlayer3DScript() else defaultPlayer2DScript()
        )
        saveSceneToTscn(rootDir, mainSceneRel, initialObjects, dimensionMode, mainScriptRel)

        val entity = ProjectEntity(
            id = id,
            name = cleanName,
            packageName = cleanPkg,
            godotVersion = godotVersion,
            dimensionMode = dimensionMode.name,
            templateName = template.titleUz,
            rootDirPath = rootDir.absolutePath,
            iconPath = iconFile.absolutePath,
            mainScenePath = mainSceneRel,
            sceneCount = 1,
            scriptCount = 2,
            objectCount = initialObjects.size,
            isImported = false
        )
        return entity to initialObjects
    }

    fun buildTemplateObjects(template: ProjectTemplate, mode: DimensionMode): List<SceneObject> {
        // Yangi loyihada avtomatik shahar qurilmaydi — foydalanuvchi cheksiz kataklarga o'zi bino va modellarni qo'shadi
        return emptyList()
    }

    fun loadSceneObjects(project: ProjectEntity): List<SceneObject> {
        val rootDir = File(project.rootDirPath)
        val sceneFile = File(rootDir, project.mainScenePath.removePrefix("res://"))
        if (!sceneFile.exists()) {
            val fallbackTscn = rootDir.walkTopDown().firstOrNull { it.extension.equals("tscn", true) }
            if (fallbackTscn == null) {
                return emptyList()
            }
            return parseTscnFile(fallbackTscn, rootDir, DimensionMode.valueOf(project.dimensionMode))
        }
        return parseTscnFile(sceneFile, rootDir, DimensionMode.valueOf(project.dimensionMode))
    }

    fun saveSceneToTscn(
        rootDir: File,
        mainSceneRel: String,
        objects: List<SceneObject>,
        mode: DimensionMode,
        rootScriptRel: String? = "scripts/main.gd"
    ) {
        val cleanRel = mainSceneRel.removePrefix("res://").ifBlank { "scenes/main.tscn" }
        val sceneFile = File(rootDir, cleanRel)
        sceneFile.parentFile?.mkdirs()

        // Copy external custom models into project's assets/models/ so Godot project is self-contained
        val extResources = LinkedHashMap<String, Pair<String, String>>() // resPath -> (id, type)
        var extCounter = 1

        fun ensureExtResource(resPath: String, type: String): String {
            return extResources.getOrPut(resPath) {
                val id = "${extCounter++}_${resPath.substringAfterLast("/").replace(Regex("[^a-zA-Z0-9]"), "_")}"
                id to type
            }.first
        }

        if (!rootScriptRel.isNullOrBlank() && File(rootDir, rootScriptRel).exists()) {
            ensureExtResource("res://$rootScriptRel", "Script")
        }

        val objectModelResPaths = HashMap<String, String>()
        val objectScriptResPaths = HashMap<String, String>()

        val modelsDir = File(rootDir, "assets/models").apply { mkdirs() }
        for (obj in objects) {
            if (!obj.scriptPath.isNullOrBlank()) {
                val sp = obj.scriptPath.removePrefix("res://")
                if (File(rootDir, sp).exists()) {
                    val resP = "res://$sp"
                    ensureExtResource(resP, "Script")
                    objectScriptResPaths[obj.id] = resP
                }
            }
            if (obj.nodeType == SceneNodeType.CUSTOM_MODEL && !obj.modelFilePath.isNullOrBlank()) {
                val srcFile = File(obj.modelFilePath)
                if (srcFile.exists()) {
                    val safeFileName = "${obj.modelId ?: obj.id.take(6)}_${srcFile.name.replace(" ", "_")}"
                    val dstFile = File(modelsDir, safeFileName)
                    if (srcFile.absolutePath != dstFile.absolutePath && !dstFile.exists()) {
                        srcFile.copyTo(dstFile, overwrite = true)
                    }
                    val resP = "res://assets/models/$safeFileName"
                    ensureExtResource(resP, "PackedScene")
                    objectModelResPaths[obj.id] = resP
                }
            }
        }

        val subResources = StringBuilder()
        var subCounter = 1
        val nodeBlocks = StringBuilder()

        val rootType = if (mode == DimensionMode.MODE_3D) "Node3D" else "Node2D"
        nodeBlocks.append("[node name=\"Main\" type=\"$rootType\"]\n")
        if (!rootScriptRel.isNullOrBlank() && extResources.containsKey("res://$rootScriptRel")) {
            val sid = extResources["res://$rootScriptRel"]!!.first
            nodeBlocks.append("script = ExtResource(\"$sid\")\n")
        }
        nodeBlocks.append("\n")

        if (mode == DimensionMode.MODE_3D && objects.none { it.nodeType == SceneNodeType.LIGHT_SUN }) {
            nodeBlocks.append("[node name=\"AutoSunLight\" type=\"DirectionalLight3D\" parent=\".\"]\n")
            nodeBlocks.append("transform = Transform3D(0.866, -0.353, 0.353, 0, 0.707, 0.707, -0.5, -0.612, 0.612, 0, 10, 0)\n")
            nodeBlocks.append("shadow_enabled = true\n\n")
        }

        if (mode == DimensionMode.MODE_3D && objects.none { it.nodeType == SceneNodeType.MESH_GROUND }) {
            val floorShapeId = "BoxShape3D_AutoFloor"
            subResources.append("[sub_resource type=\"BoxShape3D\" id=\"$floorShapeId\"]\n")
            subResources.append("size = Vector3(4096, 0.5, 4096)\n\n")
            nodeBlocks.append("[node name=\"AutoWorldFloor\" type=\"StaticBody3D\" parent=\".\"]\n")
            nodeBlocks.append("transform = Transform3D(1, 0, 0, 0, 1, 0, 0, 0, 1, 0, -0.25, 0)\n\n")
            nodeBlocks.append("[node name=\"FloorCollider\" type=\"CollisionShape3D\" parent=\"AutoWorldFloor\"]\n")
            nodeBlocks.append("shape = SubResource(\"$floorShapeId\")\n\n")
        }

        val usedNames = HashSet<String>()
        for (obj in objects) {
            var safeName = obj.name.replace(Regex("[^a-zA-Z0-9_]"), "_").ifBlank { "Node" }
            while (usedNames.contains(safeName)) {
                safeName += "_1"
            }
            usedNames.add(safeName)

            val modelRes = objectModelResPaths[obj.id]
            val scriptRes = objectScriptResPaths[obj.id]

            if (modelRes != null) {
                val resId = extResources[modelRes]!!.first
                nodeBlocks.append("[node name=\"$safeName\" parent=\".\" instance=ExtResource(\"$resId\")]\n")
                nodeBlocks.append("transform = ${formatTransform3D(obj)}\n")
                if (scriptRes != null) {
                    nodeBlocks.append("script = ExtResource(\"${extResources[scriptRes]!!.first}\")\n")
                }
                nodeBlocks.append("\n")
                continue
            }

            if (obj.nodeType.is3D) {
                nodeBlocks.append("[node name=\"$safeName\" type=\"${obj.godotClass}\" parent=\".\"]\n")
                nodeBlocks.append("transform = ${formatTransform3D(obj)}\n")
                if (scriptRes != null) {
                    nodeBlocks.append("script = ExtResource(\"${extResources[scriptRes]!!.first}\")\n")
                }
                nodeBlocks.append("\n")

                if (obj.nodeType != SceneNodeType.CAMERA_3D && obj.nodeType != SceneNodeType.LIGHT_SUN) {
                    val matId = "StandardMaterial3D_${subCounter++}"
                    val r = ((obj.colorHex shr 16) and 0xFF) / 255f
                    val g = ((obj.colorHex shr 8) and 0xFF) / 255f
                    val b = (obj.colorHex and 0xFF) / 255f
                    subResources.append("[sub_resource type=\"StandardMaterial3D\" id=\"$matId\"]\n")
                    subResources.append(String.format(Locale.US, "albedo_color = Color(%.3f, %.3f, %.3f, 1)\n\n", r, g, b))

                    val meshId = "Mesh_${subCounter++}"
                    val meshType = when (obj.nodeType) {
                        SceneNodeType.MESH_TREE, SceneNodeType.MESH_LAMP, SceneNodeType.COIN_3D -> "CylinderMesh"
                        SceneNodeType.PLAYER_3D -> "CapsuleMesh"
                        else -> "BoxMesh"
                    }
                    subResources.append("[sub_resource type=\"$meshType\" id=\"$meshId\"]\n")
                    subResources.append("material = SubResource(\"$matId\")\n\n")

                    nodeBlocks.append("[node name=\"MeshInstance3D\" type=\"MeshInstance3D\" parent=\"$safeName\"]\n")
                    nodeBlocks.append("transform = Transform3D(1, 0, 0, 0, 1, 0, 0, 0, 1, 0, 0.5, 0)\n")
                    nodeBlocks.append("mesh = SubResource(\"$meshId\")\n\n")

                    if (obj.isSolid && obj.godotClass != "MeshInstance3D") {
                        val shapeId = "BoxShape3D_${subCounter++}"
                        subResources.append("[sub_resource type=\"BoxShape3D\" id=\"$shapeId\"]\n\n")
                        nodeBlocks.append("[node name=\"CollisionShape3D\" type=\"CollisionShape3D\" parent=\"$safeName\"]\n")
                        nodeBlocks.append("transform = Transform3D(1, 0, 0, 0, 1, 0, 0, 0, 1, 0, 0.5, 0)\n")
                        nodeBlocks.append("shape = SubResource(\"$shapeId\")\n\n")
                    }
                }
            } else {
                // 2D Node
                nodeBlocks.append("[node name=\"$safeName\" type=\"${obj.godotClass}\" parent=\".\"]\n")
                nodeBlocks.append(String.format(Locale.US, "position = Vector2(%.2f, %.2f)\n", obj.x * 64f, obj.y * 64f))
                nodeBlocks.append(String.format(Locale.US, "rotation = %.4f\n", Math.toRadians(obj.rotZ.toDouble())))
                nodeBlocks.append(String.format(Locale.US, "scale = Vector2(%.3f, %.3f)\n", obj.scaleX, obj.scaleY))
                if (scriptRes != null) {
                    nodeBlocks.append("script = ExtResource(\"${extResources[scriptRes]!!.first}\")\n")
                }
                nodeBlocks.append("\n")

                if (obj.nodeType != SceneNodeType.CAMERA_2D) {
                    val r = ((obj.colorHex shr 16) and 0xFF) / 255f
                    val g = ((obj.colorHex shr 8) and 0xFF) / 255f
                    val b = (obj.colorHex and 0xFF) / 255f
                    nodeBlocks.append("[node name=\"Visual\" type=\"ColorRect\" parent=\"$safeName\"]\n")
                    nodeBlocks.append("offset_left = -32.0\noffset_top = -32.0\noffset_right = 32.0\noffset_bottom = 32.0\n")
                    nodeBlocks.append(String.format(Locale.US, "color = Color(%.3f, %.3f, %.3f, 1)\n\n", r, g, b))

                    if (obj.isSolid) {
                        val shapeId = "RectShape2D_${subCounter++}"
                        subResources.append("[sub_resource type=\"RectangleShape2D\" id=\"$shapeId\"]\n")
                        subResources.append("size = Vector2(64, 64)\n\n")
                        nodeBlocks.append("[node name=\"CollisionShape2D\" type=\"CollisionShape2D\" parent=\"$safeName\"]\n")
                        nodeBlocks.append("shape = SubResource(\"$shapeId\")\n\n")
                    }
                }
            }
        }

        val loadSteps = 1 + extResources.size + (subCounter - 1)
        val header = StringBuilder()
        header.append("[gd_scene load_steps=$loadSteps format=3]\n\n")
        for ((resPath, pair) in extResources) {
            header.append("[ext_resource type=\"${pair.second}\" path=\"$resPath\" id=\"${pair.first}\"]\n")
        }
        if (extResources.isNotEmpty()) header.append("\n")
        header.append(subResources)
        header.append(nodeBlocks)

        sceneFile.writeText(header.toString())
    }

    private fun formatTransform3D(obj: SceneObject): String {
        val radY = Math.toRadians(obj.rotY.toDouble())
        val cy = cos(radY).toFloat()
        val sy = sin(radY).toFloat()
        val sx = obj.scaleX
        val syScale = obj.scaleY
        val sz = obj.scaleZ
        return String.format(
            Locale.US,
            "Transform3D(%.4f, 0, %.4f, 0, %.4f, 0, %.4f, 0, %.4f, %.3f, %.3f, %.3f)",
            cy * sx, sy * sz, syScale, -sy * sx, cy * sz, obj.x, obj.y, obj.z
        )
    }

    fun parseTscnFile(tscnFile: File, projectRoot: File, fallbackMode: DimensionMode): List<SceneObject> {
        val text = tscnFile.readText()
        val extResources = HashMap<String, String>() // id -> res://path
        val subColors = HashMap<String, Long>() // id -> colorHex

        val extRegex = Regex("""\[ext_resource\s+[^\]]*path="([^"]+)"[^\]]*id="([^"]+)"""")
        extRegex.findAll(text).forEach { m ->
            extResources[m.groupValues[2]] = m.groupValues[1]
        }

        val blocks = text.split(Regex("""(?=\[sub_resource|\[node)"""))
        for (block in blocks) {
            if (block.startsWith("[sub_resource")) {
                val idMatch = Regex("""id="([^"]+)"""").find(block)
                val colMatch = Regex("""albedo_color\s*=\s*Color\(\s*([0-9.]+)\s*,\s*([0-9.]+)\s*,\s*([0-9.]+)""").find(block)
                if (idMatch != null && colMatch != null) {
                    val r = (colMatch.groupValues[1].toFloatOrNull()?.times(255)?.toInt() ?: 200).coerceIn(0, 255)
                    val g = (colMatch.groupValues[2].toFloatOrNull()?.times(255)?.toInt() ?: 200).coerceIn(0, 255)
                    val b = (colMatch.groupValues[3].toFloatOrNull()?.times(255)?.toInt() ?: 200).coerceIn(0, 255)
                    val hex = 0xFF000000L or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
                    subColors[idMatch.groupValues[1]] = hex
                }
            }
        }

        val result = ArrayList<SceneObject>()
        var currentObjIndex = -1
        for (block in blocks) {
            if (!block.startsWith("[node ")) continue
            val nameMatch = Regex("""name="([^"]+)"""").find(block)
            val typeMatch = Regex("""type="([^"]+)"""").find(block)
            val parentMatch = Regex("""parent="([^"]+)"""").find(block)
            val instanceMatch = Regex("""instance=ExtResource\("([^"]+)"\)""").find(block)

            val nodeName = nameMatch?.groupValues?.get(1) ?: "Node"
            val nodeTypeStr = typeMatch?.groupValues?.get(1) ?: ""
            val parentStr = parentMatch?.groupValues?.get(1) ?: ""

            // Root node
            if (parentStr.isEmpty() && (nodeTypeStr == "Node3D" || nodeTypeStr == "Node2D" || nodeTypeStr == "Node" || nodeTypeStr == "Control")) {
                continue
            }

            // Child helper nodes (CollisionShape / MeshInstance / Visual)
            if (parentStr != "." && parentStr.isNotEmpty()) {
                if (currentObjIndex in result.indices) {
                    val matMatch = Regex("""SubResource\("([^"]+)"\)""").find(block)
                    val colMatch = Regex("""color\s*=\s*Color\(\s*([0-9.]+)\s*,\s*([0-9.]+)\s*,\s*([0-9.]+)""").find(block)
                    if (matMatch != null && subColors.containsKey(matMatch.groupValues[1])) {
                        result[currentObjIndex] = result[currentObjIndex].copy(colorHex = subColors[matMatch.groupValues[1]]!!)
                    } else if (colMatch != null) {
                        val r = (colMatch.groupValues[1].toFloatOrNull()?.times(255)?.toInt() ?: 200).coerceIn(0, 255)
                        val g = (colMatch.groupValues[2].toFloatOrNull()?.times(255)?.toInt() ?: 200).coerceIn(0, 255)
                        val b = (colMatch.groupValues[3].toFloatOrNull()?.times(255)?.toInt() ?: 200).coerceIn(0, 255)
                        val hex = 0xFF000000L or (r.toLong() shl 16) or (g.toLong() shl 8) or b.toLong()
                        result[currentObjIndex] = result[currentObjIndex].copy(colorHex = hex)
                    }
                }
                continue
            }

            if (nodeName == "AutoSunLight" || nodeName == "AutoWorldFloor") continue

            val scriptMatch = Regex("""script\s*=\s*ExtResource\("([^"]+)"\)""").find(block)
            val scriptRes = scriptMatch?.groupValues?.get(1)?.let { extResources[it] }?.removePrefix("res://")

            val instRes = instanceMatch?.groupValues?.get(1)?.let { extResources[it] }
            val modelFile = instRes?.removePrefix("res://")?.let { File(projectRoot, it) }
                ?.takeIf { it.exists() && it.extension.lowercase() in listOf("glb", "gltf", "obj") }

            var x = 0f; var y = 0f; var z = 0f
            var rotY = 0f; var rotZ = 0f
            var sx = 1f; var sy = 1f; var sz = 1f

            val t3d = Regex("""Transform3D\(([^)]+)\)""").find(block)
            if (t3d != null) {
                val nums = t3d.groupValues[1].split(",").mapNotNull { it.trim().toFloatOrNull() }
                if (nums.size >= 12) {
                    sx = sqrt(nums[0] * nums[0] + nums[3] * nums[3] + nums[6] * nums[6]).coerceAtLeast(0.1f)
                    sy = sqrt(nums[1] * nums[1] + nums[4] * nums[4] + nums[7] * nums[7]).coerceAtLeast(0.1f)
                    sz = sqrt(nums[2] * nums[2] + nums[5] * nums[5] + nums[8] * nums[8]).coerceAtLeast(0.1f)
                    rotY = Math.toDegrees(atan2(nums[2].toDouble(), nums[0].toDouble())).toFloat()
                    x = nums[9]; y = nums[10]; z = nums[11]
                }
            } else {
                val pos2d = Regex("""position\s*=\s*Vector2\(\s*([-0-9.]+)\s*,\s*([-0-9.]+)\s*\)""").find(block)
                if (pos2d != null) {
                    x = (pos2d.groupValues[1].toFloatOrNull() ?: 0f) / 64f
                    y = (pos2d.groupValues[2].toFloatOrNull() ?: 0f) / 64f
                }
                val sc2d = Regex("""scale\s*=\s*Vector2\(\s*([-0-9.]+)\s*,\s*([-0-9.]+)\s*\)""").find(block)
                if (sc2d != null) {
                    sx = sc2d.groupValues[1].toFloatOrNull() ?: 1f
                    sy = sc2d.groupValues[2].toFloatOrNull() ?: 1f
                }
                val rotMatch = Regex("""rotation\s*=\s*([-0-9.]+)""").find(block)
                if (rotMatch != null) {
                    rotZ = Math.toDegrees((rotMatch.groupValues[1].toDoubleOrNull() ?: 0.0)).toFloat()
                }
            }

            val inferredType = inferNodeType(nodeName, nodeTypeStr, modelFile != null, fallbackMode)
            val obj = SceneObject(
                name = nodeName,
                nodeType = inferredType,
                godotClass = nodeTypeStr.ifBlank { inferredType.godotClass },
                x = x, y = y, z = z,
                rotY = rotY, rotZ = rotZ,
                scaleX = if (t3d != null || !inferredType.is3D) sx else inferredType.defaultScaleX,
                scaleY = if (t3d != null || !inferredType.is3D) sy else inferredType.defaultScaleY,
                scaleZ = if (t3d != null || !inferredType.is3D) sz else inferredType.defaultScaleZ,
                modelFilePath = modelFile?.absolutePath,
                scriptPath = scriptRes
            )
            result.add(obj)
            currentObjIndex = result.lastIndex
        }
        return result
    }

    private fun inferNodeType(name: String, godotClass: String, hasModel: Boolean, mode: DimensionMode): SceneNodeType {
        if (hasModel) return SceneNodeType.CUSTOM_MODEL
        val lower = name.lowercase()
        return when {
            godotClass == "CharacterBody3D" || (lower.contains("player") || lower.contains("oyinchi")) && mode == DimensionMode.MODE_3D -> SceneNodeType.PLAYER_3D
            godotClass == "Camera3D" -> SceneNodeType.CAMERA_3D
            godotClass == "DirectionalLight3D" -> SceneNodeType.LIGHT_SUN
            godotClass == "CharacterBody2D" -> if (lower.contains("enemy") || lower.contains("dushman")) SceneNodeType.SPRITE_2D_ENEMY else SceneNodeType.SPRITE_2D_PLAYER
            godotClass == "Camera2D" -> SceneNodeType.CAMERA_2D
            godotClass == "StaticBody2D" -> if (lower.contains("uy") || lower.contains("house")) SceneNodeType.SPRITE_2D_HOUSE else SceneNodeType.SPRITE_2D_PLATFORM
            godotClass == "Sprite2D" -> SceneNodeType.SPRITE_2D_TREE
            godotClass == "Area2D" -> SceneNodeType.SPRITE_2D_COIN
            lower.contains("uy") || lower.contains("house") -> SceneNodeType.MESH_HOUSE
            lower.contains("qavat") || lower.contains("apart") -> SceneNodeType.MESH_APARTMENT
            lower.contains("minora") || lower.contains("tower") -> SceneNodeType.MESH_TOWER
            lower.contains("dokon") || lower.contains("shop") -> SceneNodeType.MESH_SHOP
            lower.contains("yol") || lower.contains("road") -> SceneNodeType.MESH_ROAD
            lower.contains("chorraha") -> SceneNodeType.MESH_CROSSROAD
            lower.contains("koprik") || lower.contains("bridge") -> SceneNodeType.MESH_BRIDGE
            lower.contains("suv") || lower.contains("water") -> SceneNodeType.MESH_WATER
            lower.contains("daraxt") || lower.contains("tree") -> SceneNodeType.MESH_TREE
            lower.contains("avto") || lower.contains("car") -> SceneNodeType.MESH_CAR
            lower.contains("tanga") || lower.contains("coin") -> SceneNodeType.COIN_3D
            lower.contains("chiroq") || lower.contains("lamp") -> SceneNodeType.MESH_LAMP
            lower.contains("maydon") || lower.contains("yer") || lower.contains("ground") -> SceneNodeType.MESH_GROUND
            mode == DimensionMode.MODE_2D -> SceneNodeType.SPRITE_2D_PLATFORM
            else -> SceneNodeType.MESH_BOX
        }
    }

    fun importGodotZip(uri: Uri): Flow<ZipTaskState> = flow {
        emit(ZipTaskState.Progress(15, "Fayl yuklanmoqda..."))
        val id = "imp_${UUID.randomUUID().toString().take(8)}"
        val extractRoot = File(projectsRoot, id).apply { mkdirs() }

        context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input.buffered()).use { zis ->
                var count = 0
                while (true) {
                    val entry = zis.nextEntry ?: break
                    val cleanName = entry.name.replace("\\", "/").trimStart('/')
                    if (cleanName.contains("..") || cleanName.isBlank()) {
                        zis.closeEntry()
                        continue
                    }
                    val target = File(extractRoot, cleanName)
                    if (entry.isDirectory) {
                        target.mkdirs()
                    } else {
                        target.parentFile?.mkdirs()
                        FileOutputStream(target).use { fos -> zis.copyTo(fos) }
                        count++
                        if (count % 5 == 0) {
                            emit(ZipTaskState.Progress((20 + (count % 55)).coerceAtMost(75), "Fayl yuklanmoqda ($count ta fayl)..."))
                        }
                    }
                    zis.closeEntry()
                }
            }
        } ?: run {
            emit(ZipTaskState.Error("ZIP faylni ochib bo'lmadi."))
            return@flow
        }

        emit(ZipTaskState.Progress(82, "Godot loyihasi tahlil qilinmoqda..."))
        val projectGodotFile = extractRoot.walkTopDown()
            .filter { it.isFile && it.name.equals("project.godot", ignoreCase = true) }
            .minByOrNull { it.absolutePath.length }

        val projectRoot = projectGodotFile?.parentFile ?: extractRoot
        val cfgText = projectGodotFile?.readText() ?: ""

        val parsedName = Regex("""config/name="([^"]+)"""").find(cfgText)?.groupValues?.get(1)
            ?.ifBlank { null } ?: projectRoot.name
        val parsedMainScene = Regex("""run/main_scene="([^"]+)"""").find(cfgText)?.groupValues?.get(1)
            ?.removePrefix("res://")
            ?: projectRoot.walkTopDown().firstOrNull { it.extension.equals("tscn", true) }
                ?.relativeTo(projectRoot)?.path?.replace("\\", "/")
            ?: "scenes/main.tscn"
        val parsedIconRel = Regex("""config/icon="([^"]+)"""").find(cfgText)?.groupValues?.get(1)
            ?.removePrefix("res://")

        val iconFile = parsedIconRel?.let { File(projectRoot, it) }?.takeIf { it.exists() }
            ?: projectRoot.walkTopDown().firstOrNull {
                it.isFile && it.nameWithoutExtension.equals("icon", true) &&
                    it.extension.lowercase() in listOf("png", "jpg", "jpeg", "webp", "svg")
            }

        val exportCfg = File(projectRoot, "export_presets.cfg").takeIf { it.exists() }?.readText() ?: ""
        val parsedPkg = Regex("""package/unique_name="([^"]+)"""").find(exportCfg)?.groupValues?.get(1)
            ?: "com.godot.imported"

        val allFiles = listProjectFiles(projectRoot)
        val sceneCount = allFiles.count { it.kind == ProjectFileKind.SCENE_TSCN }
        val scriptCount = allFiles.count { it.kind == ProjectFileKind.GDSCRIPT }

        val mainTscnFile = File(projectRoot, parsedMainScene)
        val tscnText = if (mainTscnFile.exists()) mainTscnFile.readText() else ""
        val is3D = tscnText.contains("Node3D") || tscnText.contains("MeshInstance3D") ||
            tscnText.contains("Camera3D") || !tscnText.contains("Node2D")
        val mode = if (is3D) DimensionMode.MODE_3D else DimensionMode.MODE_2D

        val sceneObjects = if (mainTscnFile.exists()) parseTscnFile(mainTscnFile, projectRoot, mode) else emptyList()

        emit(ZipTaskState.Progress(100, "Fayl yuklandi!"))
        val entity = ProjectEntity(
            id = id,
            name = parsedName,
            packageName = parsedPkg,
            godotVersion = "4.3",
            dimensionMode = mode.name,
            templateName = "Yuklangan Godot Loyiha",
            rootDirPath = projectRoot.absolutePath,
            iconPath = iconFile?.absolutePath,
            mainScenePath = parsedMainScene,
            sceneCount = sceneCount.coerceAtLeast(1),
            scriptCount = scriptCount,
            objectCount = sceneObjects.size,
            isImported = true
        )
        emit(ZipTaskState.ImportSuccess(entity))
    }.flowOn(Dispatchers.IO)

    fun exportProjectZip(
        project: ProjectEntity,
        objects: List<SceneObject>
    ): Flow<ZipTaskState> = flow {
        emit(ZipTaskState.Progress(15, "Sahna va Godot fayllari tayyorlanmoqda..."))
        val rootDir = File(project.rootDirPath)
        val mode = DimensionMode.valueOf(project.dimensionMode)
        if (!File(rootDir, "project.godot").exists()) {
            File(rootDir, "project.godot").writeText(
                generateProjectGodot(project.name, project.mainScenePath, project.godotVersion, mode)
            )
        }
        if (!File(rootDir, "export_presets.cfg").exists()) {
            File(rootDir, "export_presets.cfg").writeText(
                generateExportPresetsCfg(project.name, project.packageName)
            )
        }
        saveSceneToTscn(rootDir, project.mainScenePath, objects, mode)

        emit(ZipTaskState.Progress(45, "Godot ZIP arxivi yig'ilmoqda..."))
        val safeZipName = project.name.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "GodotGame" } + ".zip"
        val internalZip = File(exportsRoot, safeZipName)
        ZipOutputStream(FileOutputStream(internalZip).buffered()).use { zos ->
            rootDir.walkTopDown().filter { it.isFile }.forEach { file ->
                val rel = file.relativeTo(rootDir).path.replace("\\", "/")
                if (!rel.startsWith(".godot/")) {
                    zos.putNextEntry(ZipEntry(rel))
                    file.inputStream().use { it.copyTo(zos) }
                    zos.closeEntry()
                }
            }
        }

        emit(ZipTaskState.Progress(80, "GodotCraft papkasiga saqlanmoqda..."))
        var publicPathLabel = "Download/GodotCraft/$safeZipName"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, safeZipName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/zip")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/GodotCraft")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val itemUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (itemUri != null) {
                    resolver.openOutputStream(itemUri)?.use { out ->
                        internalZip.inputStream().use { inp -> inp.copyTo(out) }
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(itemUri, values, null, null)
                }
            } catch (_: Exception) {
                publicPathLabel = internalZip.absolutePath
            }
        } else {
            publicPathLabel = internalZip.absolutePath
        }

        emit(ZipTaskState.Progress(100, "Eksport yakunlandi!"))
        emit(ZipTaskState.ExportSuccess(safeZipName, publicPathLabel, internalZip))
    }.flowOn(Dispatchers.IO)

    fun listProjectFiles(rootDir: File): List<ProjectFileEntry> {
        if (!rootDir.exists()) return emptyList()
        return rootDir.walkTopDown()
            .filter { it.isFile && !it.relativeTo(rootDir).path.startsWith(".godot") }
            .map { file ->
                val rel = file.relativeTo(rootDir).path.replace("\\", "/")
                val kind = when (file.extension.lowercase()) {
                    "gd" -> ProjectFileKind.GDSCRIPT
                    "tscn" -> ProjectFileKind.SCENE_TSCN
                    "godot" -> ProjectFileKind.CONFIG_GODOT
                    "cfg" -> ProjectFileKind.EXPORT_CFG
                    "glb", "gltf", "obj" -> ProjectFileKind.MODEL_3D
                    "png", "jpg", "jpeg", "webp", "svg" -> ProjectFileKind.IMAGE
                    else -> ProjectFileKind.OTHER
                }
                ProjectFileEntry(rel, file.name, kind, file.length())
            }
            .sortedWith(compareBy<ProjectFileEntry> { it.kind.ordinal }.thenBy { it.relativePath })
            .toList()
    }

    fun readProjectFile(rootDir: File, relativePath: String): String {
        val file = File(rootDir, relativePath)
        return if (file.exists() && file.isFile) file.readText() else ""
    }

    fun writeProjectFile(rootDir: File, relativePath: String, content: String) {
        val file = File(rootDir, relativePath)
        file.parentFile?.mkdirs()
        file.writeText(content)
    }

    fun createNewScript(rootDir: File, scriptName: String): String {
        val clean = scriptName.trim().replace(Regex("[^a-zA-Z0-9_]"), "_").ifBlank { "new_script" }
        val rel = "scripts/$clean.gd"
        val file = File(rootDir, rel)
        file.parentFile?.mkdirs()
        if (!file.exists()) {
            file.writeText(defaultCustomScript(clean))
        }
        return rel
    }

    private fun generateProjectGodot(
        appName: String,
        mainScene: String,
        godotVersion: String,
        mode: DimensionMode
    ): String {
        val cleanScene = if (mainScene.startsWith("res://")) mainScene else "res://$mainScene"
        return """
            ; Engine configuration file.
            ; Generated by Godot Craft Studio
            
            config_version=5
            
            [application]
            
            config/name="$appName"
            run/main_scene="$cleanScene"
            config/features=PackedStringArray("$godotVersion", "Mobile")
            config/icon="res://icon.svg"
            
            [display]
            
            window/size/viewport_width=1280
            window/size/viewport_height=720
            window/handheld/orientation=0
            
            [rendering]
            
            renderer/rendering_method="mobile"
        """.trimIndent() + "\n"
    }

    private fun generateExportPresetsCfg(appName: String, packageName: String): String {
        return """
            [preset.0]

            name="Android"
            platform="Android"
            runnable=true
            dedicated_server=false
            custom_features=""
            export_filter="all_resources"
            include_filter=""
            exclude_filter=""
            export_path="build/${appName.replace(" ", "_")}.apk"

            [preset.0.options]

            package/unique_name="$packageName"
            package/name="$appName"
            version/code=1
            version/name="1.0"
            gradle_build/use_gradle_build=true
            architectures/arm64-v8a=true
            architectures/armeabi-v7a=true
        """.trimIndent() + "\n"
    }

    private fun defaultMainScript(projectName: String): String = """
        extends Node
        
        func _ready():
        	print("$projectName ishga tushdi!")
        
        func _process(delta):
        	pass
    """.trimIndent() + "\n"

    private fun defaultPlayer3DScript(): String = """
        extends CharacterBody3D
        
        @export var speed = 6.5
        @export var jump_velocity = 5.5
        var gravity = 14.0
        
        func _ready():
        	print("3D O'yinchi tayyor!")
        
        func _physics_process(delta):
        	if not is_on_floor():
        		velocity.y -= gravity * delta
        
        	if Input.is_action_just_pressed("ui_accept") and is_on_floor():
        		velocity.y = jump_velocity
        
        	var input_dir = Input.get_vector("ui_left", "ui_right", "ui_up", "ui_down")
        	velocity.x = input_dir.x * speed
        	velocity.z = input_dir.y * speed
        	move_and_slide()
    """.trimIndent() + "\n"

    private fun defaultPlayer2DScript(): String = """
        extends CharacterBody2D
        
        @export var speed = 260.0
        @export var jump_velocity = -420.0
        var gravity = 980.0
        
        func _ready():
        	print("2D O'yinchi tayyor!")
        
        func _physics_process(delta):
        	if not is_on_floor():
        		velocity.y += gravity * delta
        
        	if Input.is_action_just_pressed("ui_accept") and is_on_floor():
        		velocity.y = jump_velocity
        
        	var direction = Input.get_axis("ui_left", "ui_right")
        	velocity.x = direction * speed
        	move_and_slide()
    """.trimIndent() + "\n"

    private fun defaultCustomScript(name: String): String = """
        extends Node3D
        
        @export var rotation_speed = 1.5
        
        func _ready():
        	print("$name skripti faollashdi")
        
        func _process(delta):
        	rotate_y(rotation_speed * delta)
    """.trimIndent() + "\n"

    private fun defaultIconSvg(): String = """
        <svg height="128" width="128" xmlns="http://www.w3.org/2000/svg">
          <rect x="4" y="4" width="120" height="120" rx="22" fill="#101726" stroke="#38BDF8" stroke-width="6"/>
          <polygon points="64,24 100,45 100,85 64,106 28,85 28,45" fill="#38BDF8" opacity="0.9"/>
          <polygon points="64,24 100,45 64,65 28,45" fill="#F59E0B" opacity="0.95"/>
        </svg>
    """.trimIndent()
}
