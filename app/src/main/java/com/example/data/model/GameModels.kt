package com.example.data.model

import java.util.UUID

enum class DimensionMode(val labelUz: String) {
    MODE_3D("3D Dunyo"),
    MODE_2D("2D Sahna")
}

enum class ProjectTemplate(
    val titleUz: String,
    val subtitleUz: String,
    val dimensionMode: DimensionMode
) {
    INFINITE_GRID_3D("Cheksiz 3D Kataklar", "Toza cheksiz katakli dunyo — shahar va binolarni o'zingiz qurasiz", DimensionMode.MODE_3D),
    INFINITE_GRID_2D("Cheksiz 2D Kataklar", "Toza cheksiz 2D sahna — platforma va o'yinni o'zingiz yasaysiz", DimensionMode.MODE_2D)
}

enum class AssetCategory(val labelUz: String) {
    BUILDINGS("Binolar"),
    WORLD("Shahar / Tabiat"),
    GAMEPLAY("O'yin"),
    DOWNLOADED("Yuklangan 3D")
}

enum class SceneNodeType(
    val titleUz: String,
    val godotClass: String,
    val defaultColor: Long,
    val category: AssetCategory,
    val is3D: Boolean,
    val defaultScaleX: Float = 1f,
    val defaultScaleY: Float = 1f,
    val defaultScaleZ: Float = 1f,
    val defaultSolid: Boolean = true
) {
    // 3D Buildings
    MESH_HOUSE("Qishloq uyi", "StaticBody3D", 0xFFE8B878, AssetCategory.BUILDINGS, true, 2.2f, 2.0f, 2.2f),
    MESH_APARTMENT("Ko'p qavatli uy", "StaticBody3D", 0xFF94A3B8, AssetCategory.BUILDINGS, true, 2.8f, 4.8f, 2.4f),
    MESH_TOWER("Osmono'par minora", "StaticBody3D", 0xFF38BDF8, AssetCategory.BUILDINGS, true, 2.5f, 7.5f, 2.5f),
    MESH_SHOP("Do'kon", "StaticBody3D", 0xFFF59E0B, AssetCategory.BUILDINGS, true, 2.4f, 1.8f, 2.0f),
    MESH_FACTORY("Ombor / Zavod", "StaticBody3D", 0xFF64748B, AssetCategory.BUILDINGS, true, 3.6f, 2.4f, 2.8f),
    MESH_BOX("Oddiy blok", "StaticBody3D", 0xFFCBD5E1, AssetCategory.BUILDINGS, true, 1.4f, 1.4f, 1.4f),

    // 3D City & Nature
    MESH_GROUND("O'tloq maydon", "StaticBody3D", 0xFF22C55E, AssetCategory.WORLD, true, 6.0f, 0.25f, 6.0f),
    MESH_ROAD("Asfalt yo'l", "StaticBody3D", 0xFF334155, AssetCategory.WORLD, true, 2.6f, 0.14f, 5.0f),
    MESH_CROSSROAD("Chorraha", "StaticBody3D", 0xFF475569, AssetCategory.WORLD, true, 3.2f, 0.14f, 3.2f),
    MESH_BRIDGE("Ko'prik", "StaticBody3D", 0xFFD97706, AssetCategory.WORLD, true, 2.4f, 0.6f, 4.5f),
    MESH_WATER("Suv havzasi", "Area3D", 0xFF0EA5E9, AssetCategory.WORLD, true, 4.5f, 0.12f, 4.5f, false),
    MESH_TREE("Daraxt", "StaticBody3D", 0xFF16A34A, AssetCategory.WORLD, true, 1.1f, 2.4f, 1.1f),
    MESH_ROCK("Tosh / Qoya", "StaticBody3D", 0xFF78716C, AssetCategory.WORLD, true, 1.3f, 0.9f, 1.2f),
    MESH_CAR("Avtomobil", "RigidBody3D", 0xFFEF4444, AssetCategory.WORLD, true, 1.3f, 0.85f, 2.4f),
    MESH_LAMP("Ko'cha chirog'i", "StaticBody3D", 0xFFFACC15, AssetCategory.WORLD, true, 0.45f, 2.8f, 0.45f),
    MESH_FENCE("Panjara / Devor", "StaticBody3D", 0xFFA16207, AssetCategory.WORLD, true, 2.5f, 0.85f, 0.3f),

    // 3D Gameplay
    PLAYER_3D("O'yinchi 3D", "CharacterBody3D", 0xFF38BDF8, AssetCategory.GAMEPLAY, true, 0.9f, 1.8f, 0.9f),
    COIN_3D("Tanga / Bonus", "Area3D", 0xFFFBBF24, AssetCategory.GAMEPLAY, true, 0.7f, 0.7f, 0.25f, false),
    CAMERA_3D("Kamera 3D", "Camera3D", 0xFFA78BFA, AssetCategory.GAMEPLAY, true, 0.7f, 0.7f, 0.9f, false),
    LIGHT_SUN("Quyosh nuri", "DirectionalLight3D", 0xFFFDE047, AssetCategory.GAMEPLAY, true, 0.9f, 0.9f, 0.9f, false),

    // Downloaded / Imported 3D Model
    CUSTOM_MODEL("3D Model", "MeshInstance3D", 0xFFE2E8F0, AssetCategory.DOWNLOADED, true, 1.6f, 1.6f, 1.6f),

    // 2D Nodes
    SPRITE_2D_PLAYER("O'yinchi 2D", "CharacterBody2D", 0xFF38BDF8, AssetCategory.GAMEPLAY, false, 1.0f, 1.2f, 1.0f),
    SPRITE_2D_PLATFORM("2D Platforma", "StaticBody2D", 0xFF22C55E, AssetCategory.WORLD, false, 3.6f, 0.6f, 1.0f),
    SPRITE_2D_HOUSE("2D Uy", "StaticBody2D", 0xFFF59E0B, AssetCategory.BUILDINGS, false, 2.0f, 2.0f, 1.0f),
    SPRITE_2D_TREE("2D Daraxt", "Sprite2D", 0xFF16A34A, AssetCategory.WORLD, false, 1.1f, 1.8f, 1.0f, false),
    SPRITE_2D_COIN("2D Tanga", "Area2D", 0xFFFBBF24, AssetCategory.GAMEPLAY, false, 0.7f, 0.7f, 1.0f, false),
    SPRITE_2D_ENEMY("2D Dushman", "CharacterBody2D", 0xFFF43F5E, AssetCategory.GAMEPLAY, false, 1.0f, 1.0f, 1.0f),
    CAMERA_2D("Kamera 2D", "Camera2D", 0xFFA78BFA, AssetCategory.GAMEPLAY, false, 1.0f, 1.0f, 1.0f, false)
}

data class SceneObject(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val nodeType: SceneNodeType,
    val godotClass: String = nodeType.godotClass,
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f,
    val rotX: Float = 0f,
    val rotY: Float = 0f,
    val rotZ: Float = 0f,
    val scaleX: Float = nodeType.defaultScaleX,
    val scaleY: Float = nodeType.defaultScaleY,
    val scaleZ: Float = nodeType.defaultScaleZ,
    val colorHex: Long = nodeType.defaultColor,
    val modelId: String? = null,
    val modelFilePath: String? = null,
    val modelThumbPath: String? = null,
    val scriptPath: String? = null,
    val isSolid: Boolean = nodeType.defaultSolid
)

enum class ProjectFileKind {
    GDSCRIPT,
    SCENE_TSCN,
    CONFIG_GODOT,
    EXPORT_CFG,
    MODEL_3D,
    IMAGE,
    OTHER
}

data class ProjectFileEntry(
    val relativePath: String,
    val name: String,
    val kind: ProjectFileKind,
    val sizeBytes: Long
)

data class Mesh3DData(
    val name: String,
    val vertices: FloatArray, // 3 floats per vertex (triangle soup: 9 floats per tri)
    val normals: FloatArray,  // 3 floats per vertex
    val colors: FloatArray,   // 4 floats (RGBA) per vertex
    val minX: Float,
    val maxX: Float,
    val minY: Float,
    val maxY: Float,
    val minZ: Float,
    val maxZ: Float
) {
    val vertexCount: Int get() = vertices.size / 3
    val triangleCount: Int get() = vertexCount / 3
}
