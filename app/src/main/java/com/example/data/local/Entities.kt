package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val packageName: String,
    val godotVersion: String,
    val dimensionMode: String, // "MODE_3D" or "MODE_2D"
    val templateName: String,
    val rootDirPath: String,
    val iconPath: String?,
    val mainScenePath: String,
    val sceneCount: Int,
    val scriptCount: Int,
    val objectCount: Int,
    val isImported: Boolean,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "downloaded_models")
data class DownloadedModelEntity(
    @PrimaryKey val id: String,
    val sketchfabUid: String,
    val name: String,
    val author: String,
    val sourceUrl: String,
    val localModelPath: String,
    val localThumbPath: String?,
    val format: String, // "GLB", "GLTF", "OBJ"
    val vertexCount: Int,
    val fileSizeBytes: Long,
    val downloadedAt: Long = System.currentTimeMillis()
)
