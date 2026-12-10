package com.example.engine3d

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import com.example.data.model.Mesh3DData
import java.io.File
import java.io.FileOutputStream
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

object MeshThumbnailGenerator {

    private data class ProjectedTri(
        val x0: Float, val y0: Float,
        val x1: Float, val y1: Float,
        val x2: Float, val y2: Float,
        val depth: Float,
        val color: Int
    )

    fun generateAndSaveThumbnail(mesh: Mesh3DData, outFile: File, size: Int = 256): Boolean {
        return try {
            val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, size.toFloat(), size.toFloat(),
                    Color.rgb(20, 30, 48),
                    Color.rgb(12, 18, 30),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bgPaint)

            // Subtle floor grid accent
            val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(40, 56, 189, 248)
                strokeWidth = 1.5f
                style = Paint.Style.STROKE
            }
            canvas.drawLine(size * 0.15f, size * 0.78f, size * 0.85f, size * 0.78f, gridPaint)

            val yaw = 0.65f
            val pitch = 0.45f
            val cosY = cos(yaw); val sinY = sin(yaw)
            val cosP = cos(pitch); val sinP = sin(pitch)

            val triCount = mesh.triangleCount
            val step = max(1, triCount / 2200)
            val projected = ArrayList<ProjectedTri>(minOf(triCount, 2200))

            val scale = size * 0.65f
            val cx = size * 0.5f
            val cy = size * 0.75f

            val lx = 0.5f; val ly = 0.78f; val lz = 0.38f

            var t = 0
            while (t < triCount) {
                val vIdx = t * 9
                val cIdx = t * 12

                fun proj(offset: Int): Triple<Float, Float, Float> {
                    val x = mesh.vertices[vIdx + offset]
                    val y = mesh.vertices[vIdx + offset + 1]
                    val z = mesh.vertices[vIdx + offset + 2]
                    val rx = x * cosY - z * sinY
                    val rz = x * sinY + z * cosY
                    val ry = y * cosP - rz * sinP
                    val fz = y * sinP + rz * cosP
                    return Triple(cx + rx * scale, cy - ry * scale, fz)
                }

                val p0 = proj(0)
                val p1 = proj(3)
                val p2 = proj(6)

                val nx = mesh.normals[vIdx]
                val ny = mesh.normals[vIdx + 1]
                val nz = mesh.normals[vIdx + 2]
                val dot = (nx * lx + ny * ly + nz * lz).coerceIn(0f, 1f)
                val shade = 0.35f + 0.65f * dot

                val r = ((mesh.colors[cIdx] * shade).coerceIn(0f, 1f) * 255).toInt()
                val g = ((mesh.colors[cIdx + 1] * shade).coerceIn(0f, 1f) * 255).toInt()
                val b = ((mesh.colors[cIdx + 2] * shade).coerceIn(0f, 1f) * 255).toInt()

                projected.add(
                    ProjectedTri(
                        p0.first, p0.second,
                        p1.first, p1.second,
                        p2.first, p2.second,
                        (p0.third + p1.third + p2.third) / 3f,
                        Color.rgb(r, g, b)
                    )
                )
                t += step
            }

            projected.sortBy { it.depth }
            val triPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
            val path = Path()
            for (tri in projected) {
                triPaint.color = tri.color
                path.reset()
                path.moveTo(tri.x0, tri.y0)
                path.lineTo(tri.x1, tri.y1)
                path.lineTo(tri.x2, tri.y2)
                path.close()
                canvas.drawPath(path, triPaint)
            }

            outFile.parentFile?.mkdirs()
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 92, fos)
            }
            bitmap.recycle()
            true
        } catch (_: Exception) {
            false
        }
    }
}
