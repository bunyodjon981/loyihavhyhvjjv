package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.DimensionMode
import com.example.data.model.ProjectTemplate
import com.example.engine3d.MeshParser
import com.example.godot.GodotProjectManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Godot Craft", appName)
    }

    @Test
    fun `create and reload godot city project preserves scene and config`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = GodotProjectManager(context)
        val (entity, createdObjects) = manager.createNewProject(
            name = "Test Shahar",
            packageName = "com.test.shahar",
            godotVersion = "4.3",
            dimensionMode = DimensionMode.MODE_3D,
            template = ProjectTemplate.INFINITE_GRID_3D
        )

        val root = File(entity.rootDirPath)
        assertTrue(File(root, "project.godot").exists())
        assertTrue(File(root, "export_presets.cfg").exists())
        assertTrue(File(root, "scenes/main.tscn").exists())
        assertTrue(File(root, "scripts/player.gd").exists())
        assertTrue(File(root, "export_presets.cfg").readText().contains("com.test.shahar"))

        val reloaded = manager.loadSceneObjects(entity)
        assertEquals(createdObjects.size, reloaded.size)
        root.deleteRecursively()
    }

    @Test
    fun `obj mesh parser parses valid triangle mesh`() {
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
}
