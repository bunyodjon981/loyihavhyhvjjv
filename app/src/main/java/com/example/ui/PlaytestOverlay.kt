package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.DimensionMode
import com.example.data.model.SceneNodeType
import com.example.data.model.SceneObject
import com.example.engine2d.draw2DObjectShape
import com.example.engine3d.CameraControllerState
import com.example.engine3d.GodotViewport3D
import com.example.ui.theme.GodotAmber
import com.example.ui.theme.GodotCyan
import com.example.ui.theme.GodotEmerald
import com.example.ui.theme.GodotRose
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private data class ScriptRuntimeParams(
    val speed: Float = 6.5f,
    val jumpVelocity: Float = 6.0f,
    val gravity: Float = 16.0f,
    val rotSpeed: Float = 0f,
    val readyPrints: List<String> = emptyList()
)

@Composable
fun PlaytestOverlay(
    projectName: String,
    projectRootDir: File,
    dimensionMode: DimensionMode,
    initialObjects: List<SceneObject>,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        var resetTick by remember { mutableIntStateOf(0) }
        var showConsole by remember { mutableStateOf(false) }
        var thirdPersonCam by remember { mutableStateOf(true) }
        val logs = remember { mutableStateListOf<String>() }

        var simObjects by remember(resetTick) {
            mutableStateOf(
                if (dimensionMode == DimensionMode.MODE_3D && initialObjects.none { it.nodeType == SceneNodeType.PLAYER_3D }) {
                    initialObjects + SceneObject(name = "SinovOyinchi", nodeType = SceneNodeType.PLAYER_3D, x = 0f, y = 0.2f, z = 2f)
                } else if (dimensionMode == DimensionMode.MODE_2D && initialObjects.none { it.nodeType == SceneNodeType.SPRITE_2D_PLAYER }) {
                    initialObjects + SceneObject(name = "SinovOyinchi2D", nodeType = SceneNodeType.SPRITE_2D_PLAYER, x = 0f, y = 0f)
                } else {
                    initialObjects
                }
            )
        }

        var score by remember(resetTick) { mutableIntStateOf(0) }
        var joyX by remember { mutableFloatStateOf(0f) }
        var joyY by remember { mutableFloatStateOf(0f) }
        var jumpRequested by remember { mutableStateOf(false) }

        val playCamera = remember(resetTick) {
            CameraControllerState().apply {
                yawDeg = 0f
                pitchDeg = 22f
                distance = 8.5f
            }
        }

        // Parse GDScript parameters from project files
        val scriptParamsMap = remember(resetTick, projectRootDir) {
            val map = HashMap<String, ScriptRuntimeParams>()
            if (projectRootDir.exists()) {
                projectRootDir.walkTopDown().filter { it.isFile && it.extension.equals("gd", true) }.forEach { gdFile ->
                    val rel = gdFile.relativeTo(projectRootDir).path.replace("\\", "/")
                    val txt = gdFile.readText()
                    val speed = Regex("""speed\s*=\s*([-0-9.]+)""").find(txt)?.groupValues?.get(1)?.toFloatOrNull() ?: 6.5f
                    val jump = Regex("""jump_velocity\s*=\s*([-0-9.]+)""").find(txt)?.groupValues?.get(1)?.toFloatOrNull() ?: 6.0f
                    val grav = Regex("""gravity\s*=\s*([-0-9.]+)""").find(txt)?.groupValues?.get(1)?.toFloatOrNull() ?: 16.0f
                    val rot = Regex("""rotate_y\(\s*([0-9.]+)""").find(txt)?.groupValues?.get(1)?.toFloatOrNull()
                        ?: Regex("""rotation_speed\s*=\s*([-0-9.]+)""").find(txt)?.groupValues?.get(1)?.toFloatOrNull() ?: 0f
                    val prints = Regex("""print\("([^"]+)"\)""").findAll(txt).map { it.groupValues[1] }.toList()
                    map[rel] = ScriptRuntimeParams(abs(speed), abs(jump), abs(grav), rot, prints)
                }
            }
            map
        }

        // Simulation Loop (Godot _physics_process + _process)
        LaunchedEffect(resetTick, dimensionMode) {
            logs.clear()
            logs.add("[Godot Runtime] \"$projectName\" ishga tushirildi (${dimensionMode.labelUz})")
            scriptParamsMap.values.flatMap { it.readyPrints }.distinct().forEach { msg ->
                logs.add("[GDScript] $msg")
            }

            var velY = 0f
            var onFloor = false
            val dt = 0.025f

            while (true) {
                val list = simObjects.toMutableList()

                if (dimensionMode == DimensionMode.MODE_3D) {
                    val pIdx = list.indexOfFirst { it.nodeType == SceneNodeType.PLAYER_3D }
                    if (pIdx >= 0) {
                        var player = list[pIdx]
                        val pParams = player.scriptPath?.let { scriptParamsMap[it] }
                            ?: scriptParamsMap["scripts/player.gd"]
                            ?: ScriptRuntimeParams()

                        val yawRad = Math.toRadians(playCamera.yawDeg.toDouble()).toFloat()
                        val fwdX = -sin(yawRad)
                        val fwdZ = -cos(yawRad)
                        val rightX = cos(yawRad)
                        val rightZ = -sin(yawRad)

                        val moveX = (rightX * joyX + fwdX * (-joyY)) * pParams.speed * dt
                        val moveZ = (rightZ * joyX + fwdZ * (-joyY)) * pParams.speed * dt

                        var nextX = player.x + moveX
                        var nextZ = player.z + moveZ

                        // Horizontal AABB collision with solid buildings/walls/trees
                        for (other in list) {
                            if (other.id == player.id || !other.isSolid || !other.nodeType.is3D) continue
                            if (other.nodeType == SceneNodeType.MESH_GROUND || other.nodeType == SceneNodeType.MESH_ROAD || other.nodeType == SceneNodeType.MESH_CROSSROAD) continue
                            val minDistX = other.scaleX * 0.48f + player.scaleX * 0.4f
                            val minDistZ = other.scaleZ * 0.48f + player.scaleZ * 0.4f
                            val withinY = player.y < other.y + other.scaleY * 0.85f && player.y + player.scaleY > other.y
                            if (withinY && abs(nextX - other.x) < minDistX && abs(nextZ - other.z) < minDistZ) {
                                // Slide cleanly
                                if (abs(player.x - other.x) >= minDistX) nextX = player.x
                                if (abs(player.z - other.z) >= minDistZ) nextZ = player.z
                            }
                        }

                        if (jumpRequested && onFloor) {
                            velY = pParams.jumpVelocity
                            onFloor = false
                            jumpRequested = false
                        }
                        velY -= pParams.gravity * dt
                        var nextY = player.y + velY * dt

                        // Floor & platform support check
                        var supportY = 0f
                        for (other in list) {
                            if (other.id == player.id || !other.isSolid || !other.nodeType.is3D) continue
                            val hx = other.scaleX * 0.5f + 0.35f
                            val hz = other.scaleZ * 0.5f + 0.35f
                            if (abs(nextX - other.x) <= hx && abs(nextZ - other.z) <= hz) {
                                val topY = other.y + other.scaleY
                                if (player.y >= topY - 0.35f && topY > supportY) {
                                    supportY = topY
                                }
                            }
                        }

                        if (nextY <= supportY) {
                            nextY = supportY
                            velY = 0f
                            onFloor = true
                        } else {
                            onFloor = false
                        }

                        val newRotY = if (abs(joyX) > 0.1f || abs(joyY) > 0.1f) {
                            Math.toDegrees(kotlin.math.atan2((moveX).toDouble(), (moveZ).toDouble())).toFloat()
                        } else player.rotY

                        player = player.copy(x = nextX, y = nextY, z = nextZ, rotY = newRotY)
                        list[pIdx] = player

                        // Camera follow
                        playCamera.targetX = player.x
                        playCamera.targetY = player.y + if (thirdPersonCam) 1.2f else 1.6f
                        playCamera.targetZ = player.z
                        playCamera.distance = if (thirdPersonCam) 8.5f else 0.8f
                    }

                    // Coins rotation + pickup + custom script rotation
                    val playerObj = list.firstOrNull { it.nodeType == SceneNodeType.PLAYER_3D }
                    val iter = list.listIterator()
                    while (iter.hasNext()) {
                        val o = iter.next()
                        if (o.nodeType == SceneNodeType.COIN_3D) {
                            val d = if (playerObj != null) {
                                val dx = o.x - playerObj.x; val dy = o.y - (playerObj.y + 0.8f); val dz = o.z - playerObj.z
                                sqrt(dx * dx + dy * dy + dz * dz)
                            } else 99f
                            if (d < 1.25f) {
                                iter.remove()
                                score += 10
                                logs.add("[O'yin] Tanga olindi! Ball: $score")
                            } else {
                                iter.set(o.copy(rotY = (o.rotY + 120f * dt) % 360f))
                            }
                        } else if (o.scriptPath != null && o.nodeType != SceneNodeType.PLAYER_3D) {
                            val sp = scriptParamsMap[o.scriptPath]
                            if (sp != null && sp.rotSpeed != 0f) {
                                iter.set(o.copy(rotY = (o.rotY + Math.toDegrees(sp.rotSpeed.toDouble()).toFloat() * dt) % 360f))
                            }
                        }
                    }
                } else {
                    // 2D Platformer simulation
                    val pIdx = list.indexOfFirst { it.nodeType == SceneNodeType.SPRITE_2D_PLAYER }
                    if (pIdx >= 0) {
                        var player = list[pIdx]
                        val pParams = player.scriptPath?.let { scriptParamsMap[it] }
                            ?: scriptParamsMap["scripts/player.gd"]
                            ?: ScriptRuntimeParams(speed = 5.5f, jumpVelocity = 8.5f, gravity = 18f)

                        val speed2d = if (pParams.speed > 30f) pParams.speed / 50f else pParams.speed
                        val jump2d = if (pParams.jumpVelocity > 30f) pParams.jumpVelocity / 50f else pParams.jumpVelocity
                        val grav2d = if (pParams.gravity > 50f) pParams.gravity / 60f else pParams.gravity

                        var nextX = player.x + joyX * speed2d * dt
                        if (jumpRequested && onFloor) {
                            velY = -jump2d
                            onFloor = false
                            jumpRequested = false
                        }
                        velY += grav2d * dt
                        var nextY = player.y + velY * dt

                        var landed = false
                        for (other in list) {
                            if (other.id == player.id || !other.isSolid) continue
                            val overlapX = abs(nextX - other.x) < (player.scaleX * 0.45f + other.scaleX * 0.48f)
                            val prevBottom = player.y + player.scaleY * 0.5f
                            val nextBottom = nextY + player.scaleY * 0.5f
                            val platTop = other.y - other.scaleY * 0.5f
                            if (overlapX && velY >= 0f && prevBottom <= platTop + 0.35f && nextBottom >= platTop) {
                                nextY = platTop - player.scaleY * 0.5f
                                velY = 0f
                                landed = true
                            }
                        }
                        if (nextY > 9f) {
                            nextX = 0f; nextY = 0f; velY = 0f
                            logs.add("[O'yin] Qayta boshlandi")
                        }
                        onFloor = landed
                        list[pIdx] = player.copy(x = nextX, y = nextY)
                    }

                    // 2D Coins & Enemies
                    val playerObj = list.firstOrNull { it.nodeType == SceneNodeType.SPRITE_2D_PLAYER }
                    val iter = list.listIterator()
                    while (iter.hasNext()) {
                        val o = iter.next()
                        if (o.nodeType == SceneNodeType.SPRITE_2D_COIN && playerObj != null) {
                            val d = sqrt((o.x - playerObj.x) * (o.x - playerObj.x) + (o.y - playerObj.y) * (o.y - playerObj.y))
                            if (d < 0.9f) {
                                iter.remove()
                                score += 10
                                logs.add("[O'yin] Tanga olindi! Ball: $score")
                            }
                        }
                    }
                }

                simObjects = list
                delay(25L)
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(StudioObsidian)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            if (dimensionMode == DimensionMode.MODE_3D) {
                GodotViewport3D(
                    objects = simObjects,
                    selectedId = null,
                    gridSnap = false,
                    cameraState = playCamera,
                    playMode = true,
                    onSelectObject = {},
                    onMoveObject = { _, _, _, _ -> },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val player = simObjects.firstOrNull { it.nodeType == SceneNodeType.SPRITE_2D_PLAYER }
                Canvas(modifier = Modifier.fillMaxSize().background(Color(0xFF0E1728))) {
                    val zoom = 62f
                    val camX = player?.x ?: 0f
                    val camY = player?.y ?: 0f
                    val cx = size.width * 0.5f - camX * zoom
                    val cy = size.height * 0.5f - camY * zoom

                    var gxIndex = kotlin.math.floor(-cx / zoom).toInt()
                    while (cx + gxIndex * zoom < size.width) {
                        val xPos = cx + gxIndex * zoom
                        drawLine(
                            color = if (gxIndex % 5 == 0) Color(0xFF25354D) else Color(0xFF162133),
                            start = Offset(xPos, 0f),
                            end = Offset(xPos, size.height),
                            strokeWidth = if (gxIndex % 5 == 0) 2f else 1f
                        )
                        gxIndex++
                    }
                    var gyIndex = kotlin.math.floor(-cy / zoom).toInt()
                    while (cy + gyIndex * zoom < size.height) {
                        val yPos = cy + gyIndex * zoom
                        drawLine(
                            color = if (gyIndex % 5 == 0) Color(0xFF25354D) else Color(0xFF162133),
                            start = Offset(0f, yPos),
                            end = Offset(size.width, yPos),
                            strokeWidth = if (gyIndex % 5 == 0) 2f else 1f
                        )
                        gyIndex++
                    }

                    for (obj in simObjects) {
                        draw2DObjectShape(
                            obj.nodeType,
                            cx + obj.x * zoom,
                            cy + obj.y * zoom,
                            obj.scaleX * zoom,
                            obj.scaleY * zoom,
                            Color(obj.colorHex)
                        )
                    }
                }
            }

            // Top Runtime HUD Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = StudioSurface.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.border(1.dp, GodotEmerald.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(8.dp).clip(CircleShape).background(GodotEmerald))
                            Spacer(Modifier.width(8.dp))
                            Text("SINOV REJIMI • $projectName", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        }
                    }

                    Surface(
                        color = StudioSurface.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.border(1.dp, GodotAmber.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                    ) {
                        Text(
                            text = "Ball: $score",
                            style = MaterialTheme.typography.titleSmall,
                            color = GodotAmber,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (dimensionMode == DimensionMode.MODE_3D) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(StudioSurface.copy(alpha = 0.88f))
                                .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(10.dp))
                                .clickable { thirdPersonCam = !thirdPersonCam }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Videocam, contentDescription = "Kamera", tint = GodotCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (thirdPersonCam) "3-shaxs" else "1-shaxs", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(StudioSurface.copy(alpha = 0.88f))
                            .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(10.dp))
                            .clickable { showConsole = !showConsole }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Terminal, contentDescription = "Konsol", tint = GodotAmber, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Konsol", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(StudioSurface.copy(alpha = 0.88f))
                            .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(10.dp))
                            .clickable { resetTick++ }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Qayta", tint = TextPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Qayta", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                    }

                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(containerColor = GodotRose, contentColor = TextPrimary),
                        modifier = Modifier.height(34.dp).testTag("stop_playtest_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "To'xtatish", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("To'xtatish", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            // Optional GDScript Console Overlay
            if (showConsole) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 52.dp, end = 14.dp)
                        .fillMaxWidth(0.42f)
                        .widthIn(min = 220.dp, max = 340.dp)
                        .heightIn(max = 160.dp)
                        .background(StudioSurface.copy(alpha = 0.92f), RoundedCornerShape(12.dp))
                        .border(1.dp, StudioSurfaceBorder, RoundedCornerShape(12.dp))
                        .padding(10.dp)
                ) {
                    Text("GDScript Konsol", style = MaterialTheme.typography.labelLarge, color = GodotCyan)
                    Spacer(Modifier.height(6.dp))
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(logs) { line ->
                            Text(line, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                }
            }

            // Virtual Joystick (Bottom-Left)
            VirtualJoystick(
                onMove = { x, y -> joyX = x; joyY = y },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 24.dp, bottom = 20.dp)
            )

            // Jump / Action Button (Bottom-Right)
            Surface(
                onClick = { jumpRequested = true },
                color = GodotCyan.copy(alpha = 0.85f),
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 28.dp, bottom = 24.dp)
                    .size(72.dp)
                    .border(2.dp, Color.White.copy(alpha = 0.4f), CircleShape)
                    .testTag("playtest_jump_button")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Default.ArrowUpward, contentDescription = "Sakrash", tint = StudioObsidian, modifier = Modifier.size(28.dp))
                    Text("SAKRASH", style = MaterialTheme.typography.labelSmall, color = StudioObsidian)
                }
            }
        }
    }
}

@Composable
private fun VirtualJoystick(
    onMove: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    val maxRadiusPx = 95f

    Box(
        modifier = modifier
            .size(116.dp)
            .clip(CircleShape)
            .background(StudioSurface.copy(alpha = 0.65f))
            .border(2.dp, GodotCyan.copy(alpha = 0.45f), CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDragCancel = {
                        knobOffset = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val raw = knobOffset + dragAmount
                        val dist = sqrt(raw.x * raw.x + raw.y * raw.y)
                        val clamped = if (dist > maxRadiusPx) {
                            Offset(raw.x / dist * maxRadiusPx, raw.y / dist * maxRadiusPx)
                        } else raw
                        knobOffset = clamped
                        onMove((clamped.x / maxRadiusPx).coerceIn(-1f, 1f), (clamped.y / maxRadiusPx).coerceIn(-1f, 1f))
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = GodotCyan.copy(alpha = 0.9f),
            shape = CircleShape,
            modifier = Modifier
                .offset { IntOffset(knobOffset.x.roundToInt(), knobOffset.y.roundToInt()) }
                .size(46.dp)
        ) {}
    }
}
