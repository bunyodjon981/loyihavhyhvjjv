package com.example

import com.example.data.model.DimensionMode
import com.example.data.model.ProjectTemplate
import com.example.engine3d.MeshParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ExampleUnitTest {
    @Test
    fun obj_mesh_parser_parses_valid_triangle_mesh() {
        val tempObj = File.createTempFile("cube", ".obj")
        tempObj.writeText(
            """
            v 0 0 0
            v 1 0 0
            v 0 1 0
            f 1 2 3
            """.trimIndent()
        )
        val mesh = MeshParser.parseFile(tempObj, "TestTri")
        assertNotNull(mesh)
        assertEquals(3, mesh!!.vertexCount)
        assertEquals(1, mesh.triangleCount)
        tempObj.delete()
    }

    @Test
    fun dimension_and_template_enums_cover_2d_and_3d() {
        assertTrue(ProjectTemplate.INFINITE_GRID_3D.dimensionMode == DimensionMode.MODE_3D)
        assertTrue(ProjectTemplate.INFINITE_GRID_2D.dimensionMode == DimensionMode.MODE_2D)
    }
}
