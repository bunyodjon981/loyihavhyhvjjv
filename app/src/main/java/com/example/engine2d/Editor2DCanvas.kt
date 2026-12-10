package com.example.engine2d

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import com.example.data.model.SceneNodeType
import com.example.data.model.SceneObject
import kotlin.math.abs
import kotlin.math.round

@Composable
fun Editor2DCanvas(
    objects: List<SceneObject>,
    selectedId: String?,
    gridSnap: Boolean,
    onSelectObject: (String?) -> Unit,
    onMoveObject: (String, Float, Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var zoom by remember { mutableFloatStateOf(56f) } // pixels per Godot unit
    var draggingObjId by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0E1523))
            .pointerInput(objects, selectedId, panX, panY, zoom) {
                detectTapGestures { tap ->
                    val cx = size.width * 0.5f + panX
                    val cy = size.height * 0.5f + panY
                    val worldX = (tap.x - cx) / zoom
                    val worldY = (tap.y - cy) / zoom

                    val hit = objects.lastOrNull { obj ->
                        val hw = (obj.scaleX * 0.55f).coerceAtLeast(0.45f)
                        val hh = (obj.scaleY * 0.55f).coerceAtLeast(0.45f)
                        abs(worldX - obj.x) <= hw && abs(worldY - obj.y) <= hh
                    }
                    onSelectObject(hit?.id)
                }
            }
            .pointerInput(objects, selectedId, gridSnap, panX, panY, zoom) {
                detectDragGestures(
                    onDragStart = { offset ->
                        val cx = size.width * 0.5f + panX
                        val cy = size.height * 0.5f + panY
                        val wx = (offset.x - cx) / zoom
                        val wy = (offset.y - cy) / zoom
                        val hit = objects.lastOrNull { obj ->
                            val hw = (obj.scaleX * 0.55f).coerceAtLeast(0.45f)
                            val hh = (obj.scaleY * 0.55f).coerceAtLeast(0.45f)
                            abs(wx - obj.x) <= hw && abs(wy - obj.y) <= hh
                        }
                        if (hit != null) {
                            onSelectObject(hit.id)
                            draggingObjId = hit.id
                        } else {
                            draggingObjId = null
                        }
                    },
                    onDragEnd = { draggingObjId = null },
                    onDragCancel = { draggingObjId = null },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val id = draggingObjId
                        if (id != null) {
                            val obj = objects.firstOrNull { it.id == id }
                            if (obj != null) {
                                var nx = obj.x + dragAmount.x / zoom
                                var ny = obj.y + dragAmount.y / zoom
                                if (gridSnap) {
                                    nx = round(nx * 4f) / 4f
                                    ny = round(ny * 4f) / 4f
                                }
                                onMoveObject(id, nx, ny, obj.z)
                            }
                        } else {
                            panX += dragAmount.x
                            panY += dragAmount.y
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoomChange, _ ->
                    if (draggingObjId == null) {
                        zoom = (zoom * zoomChange).coerceIn(10f, 180f)
                        panX += pan.x
                        panY += pan.y
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width * 0.5f + panX
            val cy = size.height * 0.5f + panY

            // Infinite minor + major (5x5) katak grid
            val step = zoom
            var gxIndex = kotlin.math.floor(-cx / step).toInt()
            while (cx + gxIndex * step < size.width) {
                val xPos = cx + gxIndex * step
                val isMajor = gxIndex % 5 == 0
                drawLine(
                    color = if (isMajor) Color(0xFF283A56) else Color(0xFF172234),
                    start = Offset(xPos, 0f),
                    end = Offset(xPos, size.height),
                    strokeWidth = if (isMajor) 2f else 1f
                )
                gxIndex++
            }
            var gyIndex = kotlin.math.floor(-cy / step).toInt()
            while (cy + gyIndex * step < size.height) {
                val yPos = cy + gyIndex * step
                val isMajor = gyIndex % 5 == 0
                drawLine(
                    color = if (isMajor) Color(0xFF283A56) else Color(0xFF172234),
                    start = Offset(0f, yPos),
                    end = Offset(size.width, yPos),
                    strokeWidth = if (isMajor) 2f else 1f
                )
                gyIndex++
            }

            // Origin axes
            drawLine(Color(0x66F43F5E), Offset(0f, cy), Offset(size.width, cy), strokeWidth = 2f)
            drawLine(Color(0x6638BDF8), Offset(cx, 0f), Offset(cx, size.height), strokeWidth = 2f)

            // Godot Camera2D 16:9 viewport guide around (0,0)
            drawRect(
                color = Color(0x44A78BFA),
                topLeft = Offset(cx - 6f * zoom, cy - 3.3f * zoom),
                size = Size(12f * zoom, 6.6f * zoom),
                style = Stroke(width = 2f)
            )

            for (obj in objects) {
                val px = cx + obj.x * zoom
                val py = cy + obj.y * zoom
                val w = obj.scaleX * zoom
                val h = obj.scaleY * zoom
                val baseColor = Color(obj.colorHex)

                rotate(degrees = obj.rotZ, pivot = Offset(px, py)) {
                    draw2DObjectShape(obj.nodeType, px, py, w, h, baseColor)
                    if (obj.id == selectedId) {
                        drawRect(
                            color = Color(0xFF38BDF8),
                            topLeft = Offset(px - w * 0.54f, py - h * 0.54f),
                            size = Size(w * 1.08f, h * 1.08f),
                            style = Stroke(width = 3f)
                        )
                    }
                }
            }
        }
    }
}

fun DrawScope.draw2DObjectShape(
    type: SceneNodeType,
    px: Float,
    py: Float,
    w: Float,
    h: Float,
    color: Color
) {
    val left = px - w * 0.5f
    val top = py - h * 0.5f
    when (type) {
        SceneNodeType.SPRITE_2D_COIN, SceneNodeType.COIN_3D -> {
            drawCircle(color, radius = minOf(w, h) * 0.45f, center = Offset(px, py))
            drawCircle(Color.White.copy(alpha = 0.4f), radius = minOf(w, h) * 0.28f, center = Offset(px, py), style = Stroke(2f))
        }
        SceneNodeType.SPRITE_2D_HOUSE, SceneNodeType.MESH_HOUSE -> {
            drawRect(color, topLeft = Offset(left, top + h * 0.35f), size = Size(w, h * 0.65f))
            val roof = Path().apply {
                moveTo(left - w * 0.08f, top + h * 0.35f)
                lineTo(px, top)
                lineTo(left + w * 1.08f, top + h * 0.35f)
                close()
            }
            drawPath(roof, Color(0xFFD9483B))
        }
        SceneNodeType.SPRITE_2D_TREE, SceneNodeType.MESH_TREE -> {
            drawRect(Color(0xFF784523), topLeft = Offset(px - w * 0.14f, py + h * 0.05f), size = Size(w * 0.28f, h * 0.45f))
            drawCircle(color, radius = w * 0.45f, center = Offset(px, py - h * 0.12f))
        }
        SceneNodeType.SPRITE_2D_PLAYER, SceneNodeType.PLAYER_3D -> {
            drawRoundRect(color, topLeft = Offset(left, top), size = Size(w, h), cornerRadius = CornerRadius(w * 0.25f, w * 0.25f))
            drawCircle(Color.White, radius = w * 0.12f, center = Offset(px - w * 0.16f, py - h * 0.15f))
            drawCircle(Color.White, radius = w * 0.12f, center = Offset(px + w * 0.16f, py - h * 0.15f))
        }
        SceneNodeType.CAMERA_2D, SceneNodeType.CAMERA_3D -> {
            drawRect(color.copy(alpha = 0.35f), topLeft = Offset(left, top), size = Size(w, h), style = Stroke(3f))
            drawCircle(color, radius = w * 0.2f, center = Offset(px, py))
        }
        else -> {
            drawRoundRect(color, topLeft = Offset(left, top), size = Size(w, h), cornerRadius = CornerRadius(8f, 8f))
            drawRoundRect(Color.White.copy(alpha = 0.2f), topLeft = Offset(left, top), size = Size(w, h), cornerRadius = CornerRadius(8f, 8f), style = Stroke(2f))
        }
    }
}
