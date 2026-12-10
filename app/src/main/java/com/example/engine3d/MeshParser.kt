package com.example.engine3d

import com.example.data.model.Mesh3DData
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object MeshParser {

    private const val MAX_TRIANGLES = 45_000

    fun parseFile(file: File, fallbackName: String = file.nameWithoutExtension): Mesh3DData? {
        if (!file.exists() || !file.isFile) return null
        return try {
            when (file.extension.lowercase()) {
                "glb" -> parseGlb(file, fallbackName)
                "gltf" -> parseGltf(file, fallbackName)
                "obj" -> parseObj(file, fallbackName)
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseGlb(file: File, name: String): Mesh3DData? {
        val bytes = file.readBytes()
        if (bytes.size < 12) return null
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val magic = buf.int
        val version = buf.int
        val totalLen = buf.int
        if (magic != 0x46546C67 || version != 2 || totalLen > bytes.size) return null

        var jsonText: String? = null
        var binData: ByteArray? = null

        var offset = 12
        while (offset + 8 <= totalLen) {
            val chunkLen = buf.getInt(offset)
            val chunkType = buf.getInt(offset + 4)
            val dataStart = offset + 8
            val dataEnd = min(totalLen, dataStart + chunkLen)
            when (chunkType) {
                0x4E4F534A -> jsonText = String(bytes, dataStart, dataEnd - dataStart, Charsets.UTF_8)
                0x004E4942 -> binData = bytes.copyOfRange(dataStart, dataEnd)
            }
            offset = dataStart + ((chunkLen + 3) and 3.inv())
        }

        val json = JSONObject(jsonText ?: return null)
        return parseGltfJson(json, listOfNotNull(binData), file.parentFile, name)
    }

    private fun parseGltf(file: File, name: String): Mesh3DData? {
        val json = JSONObject(file.readText(Charsets.UTF_8))
        val buffersJson = json.optJSONArray("buffers") ?: JSONArray()
        val buffers = ArrayList<ByteArray>(buffersJson.length())
        for (i in 0 until buffersJson.length()) {
            val bObj = buffersJson.getJSONObject(i)
            val uri = bObj.optString("uri", "")
            val data = when {
                uri.startsWith("data:") && uri.contains(",") -> {
                    val base64Part = uri.substringAfter(",")
                    android.util.Base64.decode(base64Part, android.util.Base64.DEFAULT)
                }
                uri.isNotBlank() -> {
                    val binFile = File(file.parentFile, uri)
                    if (binFile.exists()) binFile.readBytes() else ByteArray(0)
                }
                else -> ByteArray(0)
            }
            buffers.add(data)
        }
        return parseGltfJson(json, buffers, file.parentFile, name)
    }

    private fun parseGltfJson(
        json: JSONObject,
        embeddedBuffers: List<ByteArray>,
        baseDir: File?,
        name: String
    ): Mesh3DData? {
        val buffersList = if (embeddedBuffers.isNotEmpty()) embeddedBuffers else {
            val arr = json.optJSONArray("buffers") ?: JSONArray()
            List(arr.length()) { idx ->
                val uri = arr.getJSONObject(idx).optString("uri", "")
                if (uri.isNotBlank() && baseDir != null) {
                    val f = File(baseDir, uri)
                    if (f.exists()) f.readBytes() else ByteArray(0)
                } else ByteArray(0)
            }
        }

        val bufferViews = json.optJSONArray("bufferViews") ?: return null
        val accessors = json.optJSONArray("accessors") ?: return null
        val meshes = json.optJSONArray("meshes") ?: return null
        val materials = json.optJSONArray("materials")
        val nodes = json.optJSONArray("nodes")

        val vertOut = ArrayList<Float>(1024)
        val normOut = ArrayList<Float>(1024)
        val colorOut = ArrayList<Float>(1024)

        fun getAccessorFloatArray(accessorIdx: Int, expectedComponents: Int): FloatArray? {
            if (accessorIdx < 0 || accessorIdx >= accessors.length()) return null
            val acc = accessors.getJSONObject(accessorIdx)
            val bvIdx = acc.optInt("bufferView", -1)
            if (bvIdx < 0 || bvIdx >= bufferViews.length()) return null
            val bv = bufferViews.getJSONObject(bvIdx)
            val bufIdx = bv.optInt("buffer", 0)
            val raw = buffersList.getOrNull(bufIdx) ?: return null
            val count = acc.optInt("count", 0)
            val componentType = acc.optInt("componentType", 5126) // 5126 = FLOAT
            val baseOffset = bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
            val defaultStride = when (componentType) {
                5126 -> 4 * expectedComponents
                5121 -> 1 * expectedComponents
                5123 -> 2 * expectedComponents
                else -> 4 * expectedComponents
            }
            val stride = bv.optInt("byteStride", defaultStride).coerceAtLeast(defaultStride)
            val result = FloatArray(count * expectedComponents)
            val bb = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)

            for (i in 0 until count) {
                val p = baseOffset + i * stride
                if (p + defaultStride > raw.size) break
                for (c in 0 until expectedComponents) {
                    result[i * expectedComponents + c] = when (componentType) {
                        5126 -> bb.getFloat(p + c * 4)
                        5121 -> (raw[p + c].toInt() and 0xFF) / 255f
                        5123 -> (bb.getShort(p + c * 2).toInt() and 0xFFFF) / 65535f
                        else -> 0f
                    }
                }
            }
            return result
        }

        fun getIndices(accessorIdx: Int): IntArray? {
            if (accessorIdx < 0 || accessorIdx >= accessors.length()) return null
            val acc = accessors.getJSONObject(accessorIdx)
            val bvIdx = acc.optInt("bufferView", -1)
            if (bvIdx < 0 || bvIdx >= bufferViews.length()) return null
            val bv = bufferViews.getJSONObject(bvIdx)
            val raw = buffersList.getOrNull(bv.optInt("buffer", 0)) ?: return null
            val count = acc.optInt("count", 0)
            val componentType = acc.optInt("componentType", 5123)
            val baseOffset = bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
            val bb = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
            val out = IntArray(count)
            for (i in 0 until count) {
                out[i] = when (componentType) {
                    5121 -> if (baseOffset + i < raw.size) raw[baseOffset + i].toInt() and 0xFF else 0
                    5123 -> if (baseOffset + i * 2 + 2 <= raw.size) bb.getShort(baseOffset + i * 2).toInt() and 0xFFFF else 0
                    5125 -> if (baseOffset + i * 4 + 4 <= raw.size) bb.getInt(baseOffset + i * 4) else 0
                    else -> 0
                }
            }
            return out
        }

        fun appendMesh(meshIdx: Int, matrix: FloatArray) {
            if (meshIdx < 0 || meshIdx >= meshes.length()) return
            val mesh = meshes.getJSONObject(meshIdx)
            val primitives = mesh.optJSONArray("primitives") ?: return
            for (pIdx in 0 until primitives.length()) {
                val prim = primitives.getJSONObject(pIdx)
                val mode = prim.optInt("mode", 4)
                if (mode != 4) continue // Triangles only
                val attrs = prim.optJSONObject("attributes") ?: continue
                val posAcc = attrs.optInt("POSITION", -1)
                val positions = getAccessorFloatArray(posAcc, 3) ?: continue
                val normAcc = attrs.optInt("NORMAL", -1)
                val normals = if (normAcc >= 0) getAccessorFloatArray(normAcc, 3) else null

                var baseR = 0.82f
                var baseG = 0.86f
                var baseB = 0.92f
                var baseA = 1.0f
                val matIdx = prim.optInt("material", -1)
                if (matIdx >= 0 && materials != null && matIdx < materials.length()) {
                    val mat = materials.getJSONObject(matIdx)
                    val pbr = mat.optJSONObject("pbrMetallicRoughness")
                    val factor = pbr?.optJSONArray("baseColorFactor")
                    if (factor != null && factor.length() >= 3) {
                        baseR = factor.optDouble(0, 0.85).toFloat().coerceIn(0f, 1f)
                        baseG = factor.optDouble(1, 0.85).toFloat().coerceIn(0f, 1f)
                        baseB = factor.optDouble(2, 0.85).toFloat().coerceIn(0f, 1f)
                        baseA = factor.optDouble(3, 1.0).toFloat().coerceIn(0.2f, 1f)
                    }
                }

                val indicesIdx = prim.optInt("indices", -1)
                val indices = if (indicesIdx >= 0) getIndices(indicesIdx) else null
                val triCount = if (indices != null) indices.size / 3 else (positions.size / 3) / 3
                if (triCount <= 0) continue

                val remainingBudget = (MAX_TRIANGLES - (vertOut.size / 9)).coerceAtLeast(1)
                val step = max(1, triCount / remainingBudget)

                var t = 0
                while (t < triCount && (vertOut.size / 9) < MAX_TRIANGLES) {
                    val i0 = if (indices != null) indices[t * 3] else t * 3
                    val i1 = if (indices != null) indices[t * 3 + 1] else t * 3 + 1
                    val i2 = if (indices != null) indices[t * 3 + 2] else t * 3 + 2
                    if (i0 * 3 + 2 < positions.size && i1 * 3 + 2 < positions.size && i2 * 3 + 2 < positions.size) {
                        val p0 = transformPoint(matrix, positions[i0 * 3], positions[i0 * 3 + 1], positions[i0 * 3 + 2])
                        val p1 = transformPoint(matrix, positions[i1 * 3], positions[i1 * 3 + 1], positions[i1 * 3 + 2])
                        val p2 = transformPoint(matrix, positions[i2 * 3], positions[i2 * 3 + 1], positions[i2 * 3 + 2])

                        val faceN = computeFaceNormal(p0, p1, p2)
                        val n0 = if (normals != null && i0 * 3 + 2 < normals.size) {
                            transformNormal(matrix, normals[i0 * 3], normals[i0 * 3 + 1], normals[i0 * 3 + 2])
                        } else faceN
                        val n1 = if (normals != null && i1 * 3 + 2 < normals.size) {
                            transformNormal(matrix, normals[i1 * 3], normals[i1 * 3 + 1], normals[i1 * 3 + 2])
                        } else faceN
                        val n2 = if (normals != null && i2 * 3 + 2 < normals.size) {
                            transformNormal(matrix, normals[i2 * 3], normals[i2 * 3 + 1], normals[i2 * 3 + 2])
                        } else faceN

                        vertOut.add(p0[0]); vertOut.add(p0[1]); vertOut.add(p0[2])
                        vertOut.add(p1[0]); vertOut.add(p1[1]); vertOut.add(p1[2])
                        vertOut.add(p2[0]); vertOut.add(p2[1]); vertOut.add(p2[2])

                        normOut.add(n0[0]); normOut.add(n0[1]); normOut.add(n0[2])
                        normOut.add(n1[0]); normOut.add(n1[1]); normOut.add(n1[2])
                        normOut.add(n2[0]); normOut.add(n2[1]); normOut.add(n2[2])

                        repeat(3) {
                            colorOut.add(baseR); colorOut.add(baseG); colorOut.add(baseB); colorOut.add(baseA)
                        }
                    }
                    t += step
                }
            }
        }

        fun traverseNode(nodeIdx: Int, parentMat: FloatArray) {
            if (nodes == null || nodeIdx < 0 || nodeIdx >= nodes.length()) return
            val node = nodes.getJSONObject(nodeIdx)
            val localMat = nodeMatrix(node)
            val worldMat = multiplyMat4(parentMat, localMat)
            val meshIdx = node.optInt("mesh", -1)
            if (meshIdx >= 0) {
                appendMesh(meshIdx, worldMat)
            }
            val children = node.optJSONArray("children")
            if (children != null) {
                for (i in 0 until children.length()) {
                    traverseNode(children.optInt(i, -1), worldMat)
                }
            }
        }

        val identity = identityMat4()
        val scenes = json.optJSONArray("scenes")
        val sceneIdx = json.optInt("scene", 0)
        if (scenes != null && scenes.length() > 0 && nodes != null) {
            val sceneObj = scenes.getJSONObject(sceneIdx.coerceIn(0, scenes.length() - 1))
            val rootNodes = sceneObj.optJSONArray("nodes")
            if (rootNodes != null) {
                for (i in 0 until rootNodes.length()) {
                    traverseNode(rootNodes.optInt(i, -1), identity)
                }
            }
        }

        if (vertOut.isEmpty()) {
            for (m in 0 until meshes.length()) {
                appendMesh(m, identity)
            }
        }

        if (vertOut.isEmpty()) return null
        return normalizeMesh(name, vertOut.toFloatArray(), normOut.toFloatArray(), colorOut.toFloatArray())
    }

    private fun parseObj(file: File, name: String): Mesh3DData? {
        val rawPositions = ArrayList<Float>()
        val rawNormals = ArrayList<Float>()
        val vertOut = ArrayList<Float>()
        val normOut = ArrayList<Float>()
        val colorOut = ArrayList<Float>()

        file.bufferedReader().useLines { lines ->
            for (line in lines) {
                val trimmed = line.trim()
                if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
                val parts = trimmed.split(Regex("\\s+"))
                when (parts[0]) {
                    "v" -> if (parts.size >= 4) {
                        rawPositions.add(parts[1].toFloatOrNull() ?: 0f)
                        rawPositions.add(parts[2].toFloatOrNull() ?: 0f)
                        rawPositions.add(parts[3].toFloatOrNull() ?: 0f)
                    }
                    "vn" -> if (parts.size >= 4) {
                        rawNormals.add(parts[1].toFloatOrNull() ?: 0f)
                        rawNormals.add(parts[2].toFloatOrNull() ?: 1f)
                        rawNormals.add(parts[3].toFloatOrNull() ?: 0f)
                    }
                    "f" -> if (parts.size >= 4 && (vertOut.size / 9) < MAX_TRIANGLES) {
                        val faceVerts = parts.drop(1).mapNotNull { token ->
                            val segs = token.split("/")
                            val vIdxRaw = segs[0].toIntOrNull() ?: return@mapNotNull null
                            val vIdx = if (vIdxRaw > 0) vIdxRaw - 1 else (rawPositions.size / 3) + vIdxRaw
                            val nIdx = if (segs.size >= 3 && segs[2].isNotEmpty()) {
                                val nRaw = segs[2].toIntOrNull() ?: 0
                                if (nRaw > 0) nRaw - 1 else (rawNormals.size / 3) + nRaw
                            } else -1
                            vIdx to nIdx
                        }
                        for (i in 1 until faceVerts.size - 1) {
                            if ((vertOut.size / 9) >= MAX_TRIANGLES) break
                            val (v0, n0) = faceVerts[0]
                            val (v1, n1) = faceVerts[i]
                            val (v2, n2) = faceVerts[i + 1]
                            if (v0 * 3 + 2 < rawPositions.size && v1 * 3 + 2 < rawPositions.size && v2 * 3 + 2 < rawPositions.size) {
                                val p0 = floatArrayOf(rawPositions[v0 * 3], rawPositions[v0 * 3 + 1], rawPositions[v0 * 3 + 2])
                                val p1 = floatArrayOf(rawPositions[v1 * 3], rawPositions[v1 * 3 + 1], rawPositions[v1 * 3 + 2])
                                val p2 = floatArrayOf(rawPositions[v2 * 3], rawPositions[v2 * 3 + 1], rawPositions[v2 * 3 + 2])
                                val fn = computeFaceNormal(p0, p1, p2)

                                val na = if (n0 >= 0 && n0 * 3 + 2 < rawNormals.size) floatArrayOf(rawNormals[n0 * 3], rawNormals[n0 * 3 + 1], rawNormals[n0 * 3 + 2]) else fn
                                val nb = if (n1 >= 0 && n1 * 3 + 2 < rawNormals.size) floatArrayOf(rawNormals[n1 * 3], rawNormals[n1 * 3 + 1], rawNormals[n1 * 3 + 2]) else fn
                                val nc = if (n2 >= 0 && n2 * 3 + 2 < rawNormals.size) floatArrayOf(rawNormals[n2 * 3], rawNormals[n2 * 3 + 1], rawNormals[n2 * 3 + 2]) else fn

                                vertOut.addAll(p0.toList()); vertOut.addAll(p1.toList()); vertOut.addAll(p2.toList())
                                normOut.addAll(na.toList()); normOut.addAll(nb.toList()); normOut.addAll(nc.toList())
                                repeat(3) {
                                    colorOut.add(0.84f); colorOut.add(0.88f); colorOut.add(0.94f); colorOut.add(1.0f)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (vertOut.isEmpty()) return null
        return normalizeMesh(name, vertOut.toFloatArray(), normOut.toFloatArray(), colorOut.toFloatArray())
    }

    fun normalizeMesh(name: String, vertices: FloatArray, normals: FloatArray, colors: FloatArray): Mesh3DData {
        var minX = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
        var minZ = Float.MAX_VALUE; var maxZ = -Float.MAX_VALUE
        var i = 0
        while (i + 2 < vertices.size) {
            val x = vertices[i]; val y = vertices[i + 1]; val z = vertices[i + 2]
            minX = min(minX, x); maxX = max(maxX, x)
            minY = min(minY, y); maxY = max(maxY, y)
            minZ = min(minZ, z); maxZ = max(maxZ, z)
            i += 3
        }
        val sizeX = (maxX - minX).coerceAtLeast(0.0001f)
        val sizeY = (maxY - minY).coerceAtLeast(0.0001f)
        val sizeZ = (maxZ - minZ).coerceAtLeast(0.0001f)
        val maxSpan = max(sizeX, max(sizeY, sizeZ))
        val centerX = (minX + maxX) * 0.5f
        val centerZ = (minZ + maxZ) * 0.5f

        val normVerts = FloatArray(vertices.size)
        i = 0
        while (i + 2 < vertices.size) {
            normVerts[i] = (vertices[i] - centerX) / maxSpan
            normVerts[i + 1] = (vertices[i + 1] - minY) / maxSpan
            normVerts[i + 2] = (vertices[i + 2] - centerZ) / maxSpan
            i += 3
        }

        return Mesh3DData(
            name = name,
            vertices = normVerts,
            normals = normals,
            colors = colors,
            minX = (minX - centerX) / maxSpan,
            maxX = (maxX - centerX) / maxSpan,
            minY = 0f,
            maxY = sizeY / maxSpan,
            minZ = (minZ - centerZ) / maxSpan,
            maxZ = (maxZ - centerZ) / maxSpan
        )
    }

    private fun computeFaceNormal(p0: FloatArray, p1: FloatArray, p2: FloatArray): FloatArray {
        val ux = p1[0] - p0[0]; val uy = p1[1] - p0[1]; val uz = p1[2] - p0[2]
        val vx = p2[0] - p0[0]; val vy = p2[1] - p0[1]; val vz = p2[2] - p0[2]
        var nx = uy * vz - uz * vy
        var ny = uz * vx - ux * vz
        var nz = ux * vy - uy * vx
        val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.00001f)
        nx /= len; ny /= len; nz /= len
        return floatArrayOf(nx, ny, nz)
    }

    private fun identityMat4(): FloatArray = floatArrayOf(
        1f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f,
        0f, 0f, 1f, 0f,
        0f, 0f, 0f, 1f
    )

    private fun nodeMatrix(node: JSONObject): FloatArray {
        val matArr = node.optJSONArray("matrix")
        if (matArr != null && matArr.length() == 16) {
            return FloatArray(16) { matArr.optDouble(it, 0.0).toFloat() }
        }
        val t = node.optJSONArray("translation")
        val r = node.optJSONArray("rotation")
        val s = node.optJSONArray("scale")

        val tx = t?.optDouble(0, 0.0)?.toFloat() ?: 0f
        val ty = t?.optDouble(1, 0.0)?.toFloat() ?: 0f
        val tz = t?.optDouble(2, 0.0)?.toFloat() ?: 0f

        val qx = r?.optDouble(0, 0.0)?.toFloat() ?: 0f
        val qy = r?.optDouble(1, 0.0)?.toFloat() ?: 0f
        val qz = r?.optDouble(2, 0.0)?.toFloat() ?: 0f
        val qw = r?.optDouble(3, 1.0)?.toFloat() ?: 1f

        val sx = s?.optDouble(0, 1.0)?.toFloat() ?: 1f
        val sy = s?.optDouble(1, 1.0)?.toFloat() ?: 1f
        val sz = s?.optDouble(2, 1.0)?.toFloat() ?: 1f

        val xx = qx * qx; val yy = qy * qy; val zz = qz * qz
        val xy = qx * qy; val xz = qx * qz; val yz = qy * qz
        val wx = qw * qx; val wy = qw * qy; val wz = qw * qz

        return floatArrayOf(
            (1f - 2f * (yy + zz)) * sx, (2f * (xy + wz)) * sx, (2f * (xz - wy)) * sx, 0f,
            (2f * (xy - wz)) * sy, (1f - 2f * (xx + zz)) * sy, (2f * (yz + wx)) * sy, 0f,
            (2f * (xz + wy)) * sz, (2f * (yz - wx)) * sz, (1f - 2f * (xx + yy)) * sz, 0f,
            tx, ty, tz, 1f
        )
    }

    private fun multiplyMat4(a: FloatArray, b: FloatArray): FloatArray {
        val out = FloatArray(16)
        for (col in 0..3) {
            for (row in 0..3) {
                var sum = 0f
                for (k in 0..3) {
                    sum += a[k * 4 + row] * b[col * 4 + k]
                }
                out[col * 4 + row] = sum
            }
        }
        return out
    }

    private fun transformPoint(m: FloatArray, x: Float, y: Float, z: Float): FloatArray {
        return floatArrayOf(
            m[0] * x + m[4] * y + m[8] * z + m[12],
            m[1] * x + m[5] * y + m[9] * z + m[13],
            m[2] * x + m[6] * y + m[10] * z + m[14]
        )
    }

    private fun transformNormal(m: FloatArray, nx: Float, ny: Float, nz: Float): FloatArray {
        val tx = m[0] * nx + m[4] * ny + m[8] * nz
        val ty = m[1] * nx + m[5] * ny + m[9] * nz
        val tz = m[2] * nx + m[6] * ny + m[10] * nz
        val len = sqrt(tx * tx + ty * ty + tz * tz).coerceAtLeast(0.0001f)
        return floatArrayOf(tx / len, ty / len, tz / len)
    }
}
