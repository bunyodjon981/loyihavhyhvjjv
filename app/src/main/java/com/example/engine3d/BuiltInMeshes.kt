package com.example.engine3d

import com.example.data.model.Mesh3DData
import com.example.data.model.SceneNodeType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object BuiltInMeshes {

    private val cache = HashMap<SceneNodeType, Mesh3DData>()

    fun getMesh(type: SceneNodeType): Mesh3DData {
        return cache.getOrPut(type) { buildMesh(type) }
    }

    private fun buildMesh(type: SceneNodeType): Mesh3DData {
        val b = MeshBuilder()
        when (type) {
            SceneNodeType.MESH_HOUSE -> {
                // Walls
                b.addBox(0f, 0.35f, 0f, 0.88f, 0.7f, 0.88f, 0.94f, 0.84f, 0.68f)
                // Roof (2 sloped halves via pyramid/prism)
                b.addPyramid(0f, 0.7f, 0f, 1.04f, 0.45f, 1.04f, 0.78f, 0.28f, 0.22f)
                // Door
                b.addBox(0f, 0.18f, 0.45f, 0.22f, 0.36f, 0.04f, 0.42f, 0.26f, 0.15f)
                // Windows
                b.addBox(-0.26f, 0.42f, 0.45f, 0.16f, 0.16f, 0.04f, 0.35f, 0.76f, 0.95f)
                b.addBox(0.26f, 0.42f, 0.45f, 0.16f, 0.16f, 0.04f, 0.35f, 0.76f, 0.95f)
            }
            SceneNodeType.MESH_APARTMENT -> {
                b.addBox(0f, 0.5f, 0f, 0.92f, 1.0f, 0.88f, 0.62f, 0.68f, 0.78f)
                b.addBox(0f, 0.98f, 0f, 0.96f, 0.06f, 0.92f, 0.30f, 0.36f, 0.45f)
                for (row in 0..3) {
                    val wy = 0.20f + row * 0.21f
                    b.addBox(-0.26f, wy, 0.45f, 0.16f, 0.12f, 0.04f, 0.98f, 0.82f, 0.36f)
                    b.addBox(0.0f, wy, 0.45f, 0.16f, 0.12f, 0.04f, 0.42f, 0.80f, 0.98f)
                    b.addBox(0.26f, wy, 0.45f, 0.16f, 0.12f, 0.04f, 0.98f, 0.82f, 0.36f)
                }
            }
            SceneNodeType.MESH_TOWER -> {
                b.addBox(0f, 0.44f, 0f, 0.86f, 0.88f, 0.86f, 0.18f, 0.48f, 0.72f)
                b.addBox(0f, 0.92f, 0f, 0.56f, 0.14f, 0.56f, 0.28f, 0.72f, 0.95f)
                b.addBox(0f, 1.04f, 0f, 0.08f, 0.20f, 0.08f, 0.96f, 0.32f, 0.36f)
            }
            SceneNodeType.MESH_SHOP -> {
                b.addBox(0f, 0.38f, 0f, 0.92f, 0.76f, 0.86f, 0.95f, 0.78f, 0.35f)
                b.addBox(0f, 0.56f, 0.50f, 0.96f, 0.10f, 0.24f, 0.90f, 0.25f, 0.25f)
                b.addBox(0f, 0.25f, 0.44f, 0.58f, 0.40f, 0.04f, 0.45f, 0.85f, 0.98f)
            }
            SceneNodeType.MESH_FACTORY -> {
                b.addBox(0f, 0.38f, 0f, 0.95f, 0.76f, 0.90f, 0.45f, 0.50f, 0.58f)
                b.addCylinder(0.28f, 0.65f, -0.22f, 0.12f, 0.55f, 10, 0.35f, 0.38f, 0.42f)
                b.addBox(0f, 0.20f, 0.46f, 0.36f, 0.40f, 0.04f, 0.92f, 0.58f, 0.12f)
            }
            SceneNodeType.MESH_ROAD -> {
                b.addBox(0f, 0.5f, 0f, 1.0f, 1.0f, 1.0f, 0.22f, 0.25f, 0.30f)
                b.addBox(0f, 0.98f, -0.28f, 0.08f, 0.12f, 0.24f, 0.96f, 0.96f, 0.96f)
                b.addBox(0f, 0.98f, 0.28f, 0.08f, 0.12f, 0.24f, 0.96f, 0.96f, 0.96f)
            }
            SceneNodeType.MESH_CROSSROAD -> {
                b.addBox(0f, 0.5f, 0f, 1.0f, 1.0f, 1.0f, 0.24f, 0.27f, 0.32f)
                b.addBox(0f, 0.98f, 0f, 0.22f, 0.12f, 0.22f, 0.95f, 0.80f, 0.25f)
            }
            SceneNodeType.MESH_BRIDGE -> {
                b.addBox(0f, 0.35f, 0f, 0.96f, 0.30f, 1.0f, 0.78f, 0.48f, 0.20f)
                b.addBox(-0.44f, 0.65f, 0f, 0.08f, 0.45f, 1.0f, 0.55f, 0.33f, 0.14f)
                b.addBox(0.44f, 0.65f, 0f, 0.08f, 0.45f, 1.0f, 0.55f, 0.33f, 0.14f)
            }
            SceneNodeType.MESH_TREE -> {
                b.addCylinder(0f, 0f, 0f, 0.12f, 0.42f, 8, 0.48f, 0.30f, 0.16f)
                b.addCone(0f, 0.34f, 0f, 0.42f, 0.42f, 10, 0.14f, 0.62f, 0.26f)
                b.addCone(0f, 0.58f, 0f, 0.32f, 0.42f, 10, 0.18f, 0.74f, 0.32f)
            }
            SceneNodeType.MESH_ROCK -> {
                b.addCone(0f, 0f, 0f, 0.48f, 0.85f, 6, 0.52f, 0.50f, 0.48f)
                b.addBox(0.18f, 0.22f, 0.12f, 0.42f, 0.44f, 0.42f, 0.44f, 0.42f, 0.40f)
            }
            SceneNodeType.MESH_CAR -> {
                b.addBox(0f, 0.34f, 0f, 0.82f, 0.34f, 0.96f, 0.92f, 0.24f, 0.24f)
                b.addBox(0f, 0.64f, -0.05f, 0.66f, 0.30f, 0.52f, 0.65f, 0.90f, 0.98f)
                b.addBox(-0.42f, 0.16f, 0.28f, 0.14f, 0.28f, 0.22f, 0.12f, 0.12f, 0.14f)
                b.addBox(0.42f, 0.16f, 0.28f, 0.14f, 0.28f, 0.22f, 0.12f, 0.12f, 0.14f)
                b.addBox(-0.42f, 0.16f, -0.28f, 0.14f, 0.28f, 0.22f, 0.12f, 0.12f, 0.14f)
                b.addBox(0.42f, 0.16f, -0.28f, 0.14f, 0.28f, 0.22f, 0.12f, 0.12f, 0.14f)
            }
            SceneNodeType.MESH_LAMP -> {
                b.addCylinder(0f, 0f, 0f, 0.10f, 0.88f, 8, 0.26f, 0.30f, 0.36f)
                b.addBox(0f, 0.92f, 0.12f, 0.30f, 0.14f, 0.40f, 0.98f, 0.88f, 0.28f)
            }
            SceneNodeType.MESH_FENCE -> {
                b.addBox(-0.40f, 0.5f, 0f, 0.14f, 1.0f, 0.90f, 0.68f, 0.44f, 0.22f)
                b.addBox(0.40f, 0.5f, 0f, 0.14f, 1.0f, 0.90f, 0.68f, 0.44f, 0.22f)
                b.addBox(0f, 0.70f, 0f, 1.0f, 0.18f, 0.50f, 0.78f, 0.52f, 0.28f)
                b.addBox(0f, 0.32f, 0f, 1.0f, 0.18f, 0.50f, 0.78f, 0.52f, 0.28f)
            }
            SceneNodeType.PLAYER_3D -> {
                b.addBox(-0.18f, 0.22f, 0f, 0.26f, 0.44f, 0.32f, 0.16f, 0.36f, 0.68f)
                b.addBox(0.18f, 0.22f, 0f, 0.26f, 0.44f, 0.32f, 0.16f, 0.36f, 0.68f)
                b.addBox(0f, 0.58f, 0f, 0.62f, 0.38f, 0.38f, 0.22f, 0.74f, 0.96f)
                b.addBox(0f, 0.88f, 0f, 0.42f, 0.28f, 0.40f, 0.96f, 0.80f, 0.64f)
            }
            SceneNodeType.COIN_3D -> {
                b.addCylinder(0f, 0.10f, 0f, 0.44f, 0.80f, 12, 0.98f, 0.80f, 0.16f)
            }
            SceneNodeType.CAMERA_3D -> {
                b.addBox(0f, 0.5f, 0f, 0.62f, 0.52f, 0.72f, 0.65f, 0.55f, 0.98f)
                b.addCone(0f, 0.5f, 0.48f, 0.28f, 0.34f, 8, 0.35f, 0.90f, 0.98f)
            }
            SceneNodeType.LIGHT_SUN -> {
                b.addOctahedron(0f, 0.5f, 0f, 0.46f, 0.99f, 0.88f, 0.24f)
            }
            else -> {
                b.addBox(0f, 0.5f, 0f, 1.0f, 1.0f, 1.0f, 0.88f, 0.90f, 0.94f)
            }
        }
        return b.build(type.name)
    }

    private class MeshBuilder {
        private val verts = ArrayList<Float>()
        private val norms = ArrayList<Float>()
        private val cols = ArrayList<Float>()

        fun addTri(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            r: Float, g: Float, b: Float
        ) {
            val ux = x1 - x0; val uy = y1 - y0; val uz = z1 - z0
            val vx = x2 - x0; val vy = y2 - y0; val vz = z2 - z0
            var nx = uy * vz - uz * vy
            var ny = uz * vx - ux * vz
            var nz = ux * vy - uy * vx
            val len = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(0.0001f)
            nx /= len; ny /= len; nz /= len

            verts.add(x0); verts.add(y0); verts.add(z0)
            verts.add(x1); verts.add(y1); verts.add(z1)
            verts.add(x2); verts.add(y2); verts.add(z2)

            repeat(3) {
                norms.add(nx); norms.add(ny); norms.add(nz)
                cols.add(r); cols.add(g); cols.add(b); cols.add(1.0f)
            }
        }

        fun addQuad(
            x0: Float, y0: Float, z0: Float,
            x1: Float, y1: Float, z1: Float,
            x2: Float, y2: Float, z2: Float,
            x3: Float, y3: Float, z3: Float,
            r: Float, g: Float, b: Float
        ) {
            addTri(x0, y0, z0, x1, y1, z1, x2, y2, z2, r, g, b)
            addTri(x0, y0, z0, x2, y2, z2, x3, y3, z3, r, g, b)
        }

        fun addBox(cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float) {
            val hx = sx * 0.5f; val hy = sy * 0.5f; val hz = sz * 0.5f
            val x0 = cx - hx; val x1 = cx + hx
            val y0 = cy - hy; val y1 = cy + hy
            val z0 = cz - hz; val z1 = cz + hz
            // Front (+Z)
            addQuad(x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b)
            // Back (-Z)
            addQuad(x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, r, g, b)
            // Left (-X)
            addQuad(x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b)
            // Right (+X)
            addQuad(x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r, g, b)
            // Top (+Y)
            addQuad(x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, r, g, b)
            // Bottom (-Y)
            addQuad(x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r, g, b)
        }

        fun addPyramid(cx: Float, baseY: Float, cz: Float, sx: Float, sy: Float, sz: Float, r: Float, g: Float, b: Float) {
            val hx = sx * 0.5f; val hz = sz * 0.5f; val topY = baseY + sy
            val x0 = cx - hx; val x1 = cx + hx
            val z0 = cz - hz; val z1 = cz + hz
            addTri(x0, baseY, z1, x1, baseY, z1, cx, topY, cz, r, g, b)
            addTri(x1, baseY, z1, x1, baseY, z0, cx, topY, cz, r, g, b)
            addTri(x1, baseY, z0, x0, baseY, z0, cx, topY, cz, r, g, b)
            addTri(x0, baseY, z0, x0, baseY, z1, cx, topY, cz, r, g, b)
            addQuad(x0, baseY, z0, x1, baseY, z0, x1, baseY, z1, x0, baseY, z1, r, g, b)
        }

        fun addCone(cx: Float, baseY: Float, cz: Float, radius: Float, height: Float, segs: Int, r: Float, g: Float, b: Float) {
            val topY = baseY + height
            for (i in 0 until segs) {
                val a0 = (2.0 * PI * i / segs).toFloat()
                val a1 = (2.0 * PI * (i + 1) / segs).toFloat()
                val x0 = cx + cos(a0) * radius; val z0 = cz + sin(a0) * radius
                val x1 = cx + cos(a1) * radius; val z1 = cz + sin(a1) * radius
                addTri(x1, baseY, z1, x0, baseY, z0, cx, topY, cz, r, g, b)
                addTri(x0, baseY, z0, x1, baseY, z1, cx, baseY, cz, r, g, b)
            }
        }

        fun addCylinder(cx: Float, baseY: Float, cz: Float, radius: Float, height: Float, segs: Int, r: Float, g: Float, b: Float) {
            val topY = baseY + height
            for (i in 0 until segs) {
                val a0 = (2.0 * PI * i / segs).toFloat()
                val a1 = (2.0 * PI * (i + 1) / segs).toFloat()
                val x0 = cx + cos(a0) * radius; val z0 = cz + sin(a0) * radius
                val x1 = cx + cos(a1) * radius; val z1 = cz + sin(a1) * radius
                addQuad(x1, baseY, z1, x0, baseY, z0, x0, topY, z0, x1, topY, z1, r, g, b)
                addTri(x0, topY, z0, x1, topY, z1, cx, topY, cz, r, g, b)
                addTri(x1, baseY, z1, x0, baseY, z0, cx, baseY, cz, r, g, b)
            }
        }

        fun addOctahedron(cx: Float, cy: Float, cz: Float, rad: Float, r: Float, g: Float, b: Float) {
            val top = floatArrayOf(cx, cy + rad, cz)
            val bot = floatArrayOf(cx, cy - rad, cz)
            val pts = arrayOf(
                floatArrayOf(cx + rad, cy, cz),
                floatArrayOf(cx, cy, cz + rad),
                floatArrayOf(cx - rad, cy, cz),
                floatArrayOf(cx, cy, cz - rad)
            )
            for (i in 0..3) {
                val p0 = pts[i]
                val p1 = pts[(i + 1) % 4]
                addTri(p0[0], p0[1], p0[2], p1[0], p1[1], p1[2], top[0], top[1], top[2], r, g, b)
                addTri(p1[0], p1[1], p1[2], p0[0], p0[1], p0[2], bot[0], bot[1], bot[2], r, g, b)
            }
        }

        fun build(name: String): Mesh3DData {
            return MeshParser.normalizeMesh(
                name,
                verts.toFloatArray(),
                norms.toFloatArray(),
                cols.toFloatArray()
            )
        }
    }
}
