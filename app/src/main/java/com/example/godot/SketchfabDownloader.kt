package com.example.godot

import android.content.Context
import android.net.Uri
import com.example.data.local.DownloadedModelEntity
import com.example.engine3d.MeshParser
import com.example.engine3d.MeshThumbnailGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

sealed class ModelDownloadState {
    data class Progress(val percent: Int, val statusUz: String) : ModelDownloadState()
    data class Success(val model: DownloadedModelEntity) : ModelDownloadState()
    data class Error(val messageUz: String, val needsToken: Boolean = false) : ModelDownloadState()
}

class SketchfabDownloader(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun extractSketchfabUid(inputUrl: String): String? {
        val trimmed = inputUrl.trim()
        val regex32 = Regex("([a-fA-F0-9]{32})")
        val match = regex32.find(trimmed)
        if (match != null) return match.groupValues[1].lowercase()
        return null
    }

    fun downloadFromUrl(
        rawUrl: String,
        apiToken: String
    ): Flow<ModelDownloadState> = flow {
        val url = rawUrl.trim()
        if (url.isBlank()) {
            emit(ModelDownloadState.Error("Havola bo'sh! Sketchfab havolasini yoki .glb manzilini kiriting."))
            return@flow
        }

        val modelsRoot = File(context.filesDir, "models").apply { mkdirs() }
        val lower = url.lowercase()

        // Direct GLB / GLTF / OBJ / ZIP model link
        if (lower.endsWith(".glb") || lower.endsWith(".obj") || lower.endsWith(".gltf") ||
            (lower.startsWith("http") && !lower.contains("sketchfab.com"))
        ) {
            emit(ModelDownloadState.Progress(15, "3D model serverdan yuklanmoqda..."))
            val id = UUID.randomUUID().toString()
            val dir = File(modelsRoot, id).apply { mkdirs() }
            val ext = when {
                lower.contains(".obj") -> "obj"
                lower.contains(".gltf") -> "gltf"
                lower.contains(".zip") -> "zip"
                else -> "glb"
            }
            val downloadedFile = File(dir, "model.$ext")
            val ok = downloadBinary(url, downloadedFile, null) { pct ->
                // progress handled via outer emit after download
            }
            if (!ok || !downloadedFile.exists() || downloadedFile.length() == 0L) {
                emit(ModelDownloadState.Error("Faylni yuklab bo'lmadi. Havolani va internetni tekshiring."))
                return@flow
            }
            emit(ModelDownloadState.Progress(72, "3D geometriya tahlil qilinmoqda..."))
            val modelFile = if (ext == "zip") extractBestModelFromZip(downloadedFile, dir) else downloadedFile
            if (modelFile == null) {
                emit(ModelDownloadState.Error("Arxiv ichida .glb, .gltf yoki .obj fayl topilmadi."))
                return@flow
            }
            val parsed = MeshParser.parseFile(modelFile)
            if (parsed == null) {
                emit(ModelDownloadState.Error("3D model formati o'qilmadi. GLB yoki OBJ formatini sinab ko'ring."))
                return@flow
            }
            emit(ModelDownloadState.Progress(90, "3D rasm (preview) yaratilmoqda..."))
            val thumbFile = File(dir, "thumb.png")
            MeshThumbnailGenerator.generateAndSaveThumbnail(parsed, thumbFile)

            val entity = DownloadedModelEntity(
                id = id,
                sketchfabUid = id.take(12),
                name = url.substringAfterLast("/").substringBefore("?").substringBefore(".")
                    .ifBlank { "3D Model" },
                author = "Tashqi havola",
                sourceUrl = url,
                localModelPath = modelFile.absolutePath,
                localThumbPath = if (thumbFile.exists()) thumbFile.absolutePath else null,
                format = modelFile.extension.uppercase(),
                vertexCount = parsed.vertexCount,
                fileSizeBytes = modelFile.length()
            )
            emit(ModelDownloadState.Success(entity))
            return@flow
        }

        // Sketchfab URL handling
        val uid = extractSketchfabUid(url)
        if (uid == null) {
            emit(ModelDownloadState.Error("Sketchfab model ID topilmadi. Masalan: https://sketchfab.com/3d-models/...-32belgi"))
            return@flow
        }

        emit(ModelDownloadState.Progress(12, "Sketchfab ma'lumotlari olinmoqda..."))
        val metaReq = Request.Builder()
            .url("https://api.sketchfab.com/v3/models/$uid")
            .header("Accept", "application/json")
            .build()

        val metaJson = try {
            client.newCall(metaReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    emit(ModelDownloadState.Error("Sketchfab model topilmadi (Kod: ${resp.code})."))
                    return@flow
                }
                JSONObject(resp.body?.string() ?: "")
            }
        } catch (e: Exception) {
            emit(ModelDownloadState.Error("Internet aloqasi xatosi: ${e.localizedMessage ?: "ulanib bo'lmadi"}"))
            return@flow
        }

        val modelName = metaJson.optString("name", "Sketchfab Model").ifBlank { "Sketchfab Model" }
        val author = metaJson.optJSONObject("user")?.optString("displayName", "Sketchfab") ?: "Sketchfab"
        val isDownloadable = metaJson.optBoolean("isDownloadable", false)

        val thumbUrl = selectBestThumbnailUrl(metaJson)
        val modelDir = File(modelsRoot, "sf_$uid").apply { mkdirs() }
        val thumbFile = File(modelDir, "thumb.jpg")
        if (thumbUrl != null) {
            emit(ModelDownloadState.Progress(28, "\"$modelName\" rasmi yuklanmoqda..."))
            downloadBinary(thumbUrl, thumbFile, null) {}
        }

        if (!isDownloadable) {
            emit(ModelDownloadState.Error("\"$modelName\" modeli Sketchfab muallifi tomonidan yuklab olish (Download) uchun yopiq qo'yilgan. Bepul 'Downloadable' model havolasini kiriting."))
            return@flow
        }

        emit(ModelDownloadState.Progress(42, "Sketchfab 3D fayli so'ralmoqda..."))
        val dlReqBuilder = Request.Builder()
            .url("https://api.sketchfab.com/v3/models/$uid/download")
            .header("Accept", "application/json")
        if (apiToken.isNotBlank()) {
            dlReqBuilder.header("Authorization", "Token ${apiToken.trim()}")
        }

        val dlJson = try {
            client.newCall(dlReqBuilder.build()).execute().use { resp ->
                if (resp.code == 401 || resp.code == 403) {
                    emit(
                        ModelDownloadState.Error(
                            messageUz = "Sketchfab API yuklab olish uchun bepul API Token talab qiladi. Quyidagi maydonga Sketchfab API Tokeningizni kiriting (sketchfab.com/settings/password) yoki telefondan .glb/.obj fayl yuklang.",
                            needsToken = true
                        )
                    )
                    return@flow
                }
                if (!resp.isSuccessful) {
                    emit(ModelDownloadState.Error("Sketchfab yuklab olish xatosi (Kod: ${resp.code})."))
                    return@flow
                }
                JSONObject(resp.body?.string() ?: "")
            }
        } catch (e: Exception) {
            emit(ModelDownloadState.Error("Yuklab olishda tarmoq xatosi: ${e.localizedMessage ?: "xato"}"))
            return@flow
        }

        val glbUrl = dlJson.optJSONObject("glb")?.optString("url", "")?.takeIf { it.isNotBlank() }
        val gltfZipUrl = dlJson.optJSONObject("gltf")?.optString("url", "")?.takeIf { it.isNotBlank() }

        val targetUrl = glbUrl ?: gltfZipUrl
        if (targetUrl == null) {
            emit(ModelDownloadState.Error("Ushbu modelda GLB yoki GLTF formati topilmadi."))
            return@flow
        }

        val isGlbDirect = glbUrl != null
        val archiveFile = File(modelDir, if (isGlbDirect) "model.glb" else "model_archive.zip")
        emit(ModelDownloadState.Progress(58, "\"$modelName\" 3D modeli yuklanmoqda..."))
        val downloaded = downloadBinary(targetUrl, archiveFile, null) {}
        if (!downloaded || !archiveFile.exists() || archiveFile.length() == 0L) {
            emit(ModelDownloadState.Error("3D model faylini yuklash yakunlanmadi."))
            return@flow
        }

        emit(ModelDownloadState.Progress(82, "Model xotiraga saqlanmoqda (oflayn foydalanish uchun)..."))
        val finalModelFile = if (isGlbDirect) {
            archiveFile
        } else {
            extractBestModelFromZip(archiveFile, modelDir)?.also {
                archiveFile.delete()
            }
        }

        if (finalModelFile == null || !finalModelFile.exists()) {
            emit(ModelDownloadState.Error("Arxiv ichidan 3D model (.glb/.gltf) chiqarib bo'lmadi."))
            return@flow
        }

        val parsed = MeshParser.parseFile(finalModelFile, modelName)
        if (!thumbFile.exists() && parsed != null) {
            MeshThumbnailGenerator.generateAndSaveThumbnail(parsed, File(modelDir, "thumb.png"))
        }

        val finalThumb = when {
            thumbFile.exists() -> thumbFile.absolutePath
            File(modelDir, "thumb.png").exists() -> File(modelDir, "thumb.png").absolutePath
            else -> null
        }

        emit(ModelDownloadState.Progress(98, "Tayyor!"))
        val entity = DownloadedModelEntity(
            id = "sf_$uid",
            sketchfabUid = uid,
            name = modelName,
            author = author,
            sourceUrl = url,
            localModelPath = finalModelFile.absolutePath,
            localThumbPath = finalThumb,
            format = finalModelFile.extension.uppercase(),
            vertexCount = parsed?.vertexCount ?: metaJson.optInt("vertexCount", 0),
            fileSizeBytes = finalModelFile.length()
        )
        emit(ModelDownloadState.Success(entity))
    }.flowOn(Dispatchers.IO)

    fun importLocalModelFromUri(uri: Uri, displayName: String?): Flow<ModelDownloadState> = flow {
        emit(ModelDownloadState.Progress(20, "Qurilmadan 3D model o'qilmoqda..."))
        val id = "loc_${UUID.randomUUID().toString().take(8)}"
        val modelsRoot = File(context.filesDir, "models").apply { mkdirs() }
        val modelDir = File(modelsRoot, id).apply { mkdirs() }

        val cleanName = (displayName ?: "model.glb").substringAfterLast("/")
        val ext = cleanName.substringAfterLast(".", "glb").lowercase()
        val tempFile = File(modelDir, "source.$ext")

        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(tempFile).use { output ->
                input.copyTo(output)
            }
        } ?: run {
            emit(ModelDownloadState.Error("Tanlangan faylni ochib bo'lmadi."))
            return@flow
        }

        emit(ModelDownloadState.Progress(55, "3D geometriya tekshirilmoqda..."))
        val finalModel = if (ext == "zip") {
            extractBestModelFromZip(tempFile, modelDir)?.also { tempFile.delete() }
        } else {
            val renamed = File(modelDir, "model.$ext")
            tempFile.renameTo(renamed)
            renamed
        }

        if (finalModel == null || !finalModel.exists()) {
            emit(ModelDownloadState.Error("Fayl ichida .glb, .gltf yoki .obj model topilmadi."))
            return@flow
        }

        val parsed = MeshParser.parseFile(finalModel, cleanName.substringBeforeLast("."))
        if (parsed == null) {
            emit(ModelDownloadState.Error("3D modelni o'qishda xatolik. Yaroqli .glb yoki .obj fayl tanlang."))
            return@flow
        }

        emit(ModelDownloadState.Progress(85, "Avtomatik 3D rasm yaratilmoqda..."))
        val thumbFile = File(modelDir, "thumb.png")
        MeshThumbnailGenerator.generateAndSaveThumbnail(parsed, thumbFile)

        val entity = DownloadedModelEntity(
            id = id,
            sketchfabUid = id,
            name = cleanName.substringBeforeLast("."),
            author = "Mahalliy fayl",
            sourceUrl = "local://$cleanName",
            localModelPath = finalModel.absolutePath,
            localThumbPath = if (thumbFile.exists()) thumbFile.absolutePath else null,
            format = finalModel.extension.uppercase(),
            vertexCount = parsed.vertexCount,
            fileSizeBytes = finalModel.length()
        )
        emit(ModelDownloadState.Success(entity))
    }.flowOn(Dispatchers.IO)

    private fun selectBestThumbnailUrl(metaJson: JSONObject): String? {
        val images = metaJson.optJSONObject("thumbnails")?.optJSONArray("images") ?: return null
        var bestUrl: String? = null
        var bestDiff = Int.MAX_VALUE
        for (i in 0 until images.length()) {
            val img = images.getJSONObject(i)
            val width = img.optInt("width", 0)
            val diff = kotlin.math.abs(width - 480)
            if (diff < bestDiff) {
                bestDiff = diff
                bestUrl = img.optString("url", null)
            }
        }
        return bestUrl
    }

    private fun downloadBinary(
        url: String,
        destFile: File,
        authHeader: String?,
        onProgress: (Int) -> Unit
    ): Boolean {
        return try {
            val req = Request.Builder().url(url).apply {
                if (!authHeader.isNullOrBlank()) header("Authorization", authHeader)
            }.build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return false
                val body = resp.body ?: return false
                val total = body.contentLength()
                destFile.parentFile?.mkdirs()
                body.byteStream().use { input ->
                    FileOutputStream(destFile).use { output ->
                        val buf = ByteArray(16 * 1024)
                        var readTotal = 0L
                        while (true) {
                            val r = input.read(buf)
                            if (r <= 0) break
                            output.write(buf, 0, r)
                            readTotal += r
                            if (total > 0) {
                                onProgress(((readTotal * 100) / total).toInt().coerceIn(0, 100))
                            }
                        }
                    }
                }
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun extractBestModelFromZip(zipFile: File, targetDir: File): File? {
        var foundGlb: File? = null
        var foundGltf: File? = null
        var foundObj: File? = null

        ZipInputStream(zipFile.inputStream().buffered()).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                if (entry.isDirectory) continue
                val cleanPath = entry.name.replace("\\", "/").trimStart('/')
                if (cleanPath.contains("..")) continue
                val outFile = File(targetDir, cleanPath)
                outFile.parentFile?.mkdirs()
                FileOutputStream(outFile).use { fos ->
                    zis.copyTo(fos)
                }
                when (outFile.extension.lowercase()) {
                    "glb" -> if (foundGlb == null) foundGlb = outFile
                    "gltf" -> if (foundGltf == null) foundGltf = outFile
                    "obj" -> if (foundObj == null) foundObj = outFile
                }
                zis.closeEntry()
            }
        }
        return foundGlb ?: foundGltf ?: foundObj
    }
}
