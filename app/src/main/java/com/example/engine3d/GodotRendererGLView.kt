package com.example.engine3d

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.GLES20
import android.opengl.Matrix
import android.view.MotionEvent
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.Mesh3DData
import com.example.data.model.SceneNodeType
import com.example.data.model.SceneObject
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.ConcurrentHashMap
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLContext
import javax.microedition.khronos.egl.EGLDisplay
import javax.microedition.khronos.egl.EGLSurface
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

enum class CameraPreset {
    ISOMETRIC, TOP, FRONT, ORIGIN
}

class CameraControllerState {
    @Volatile var yawDeg: Float = 38f
    @Volatile var pitchDeg: Float = 30f
    @Volatile var distance: Float = 18f
    @Volatile var targetX: Float = 0f
    @Volatile var targetY: Float = 0.4f
    @Volatile var targetZ: Float = 0f

    fun applyPreset(preset: CameraPreset) {
        when (preset) {
            CameraPreset.ISOMETRIC -> {
                yawDeg = 38f; pitchDeg = 30f; distance = 18f
            }
            CameraPreset.TOP -> {
                yawDeg = 0f; pitchDeg = 85f; distance = 28f
            }
            CameraPreset.FRONT -> {
                yawDeg = 0f; pitchDeg = 12f; distance = 16f
            }
            CameraPreset.ORIGIN -> {
                yawDeg = 38f; pitchDeg = 30f; distance = 18f; targetX = 0f; targetY = 0.4f; targetZ = 0f
            }
        }
    }
}

@Composable
fun GodotViewport3D(
    objects: List<SceneObject>,
    selectedId: String?,
    gridSnap: Boolean,
    cameraState: CameraControllerState,
    playMode: Boolean = false,
    onSelectObject: (String?) -> Unit,
    onMoveObject: (String, Float, Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val glViewRef = remember { arrayOfNulls<GodotGLTextureView>(1) }

    AndroidView(
        factory = { ctx ->
            GodotGLTextureView(ctx, cameraState).also { view ->
                glViewRef[0] = view
            }
        },
        update = { view ->
            view.updateScene(
                newObjects = objects,
                newSelectedId = selectedId,
                newGridSnap = gridSnap,
                isPlayMode = playMode,
                onSelect = onSelectObject,
                onMove = onMoveObject
            )
        },
        modifier = modifier
    )

    DisposableEffect(Unit) {
        onDispose {
            glViewRef[0]?.release()
        }
    }
}

private class GlMeshBuffers(
    val vertexCount: Int,
    val posBuf: FloatBuffer,
    val normBuf: FloatBuffer,
    val colBuf: FloatBuffer
)

private class GodotGLTextureView(
    context: Context,
    private val cameraState: CameraControllerState
) : TextureView(context), TextureView.SurfaceTextureListener {

    private val renderer = GodotGLRenderer(cameraState)
    private var renderThread: GLRenderThread? = null

    private var onSelectCallback: (String?) -> Unit = {}
    private var onMoveCallback: (String, Float, Float, Float) -> Unit = { _, _, _, _ -> }
    private var gridSnapEnabled: Boolean = true
    private var playModeEnabled: Boolean = false

    private var lastX = 0f
    private var lastY = 0f
    private var downX = 0f
    private var downY = 0f
    private var isDraggingObject = false
    private var draggedObjectId: String? = null
    private var dragStartObjX = 0f
    private var dragStartObjZ = 0f
    private var prevPinchDist = 0f
    private var prevMidX = 0f
    private var prevMidY = 0f
    private var multiTouchActive = false

    init {
        isOpaque = true
        surfaceTextureListener = this
    }

    fun updateScene(
        newObjects: List<SceneObject>,
        newSelectedId: String?,
        newGridSnap: Boolean,
        isPlayMode: Boolean,
        onSelect: (String?) -> Unit,
        onMove: (String, Float, Float, Float) -> Unit
    ) {
        gridSnapEnabled = newGridSnap
        playModeEnabled = isPlayMode
        onSelectCallback = onSelect
        onMoveCallback = onMove
        renderer.setSceneState(newObjects, newSelectedId, isPlayMode)
    }

    fun release() {
        renderThread?.stopAndWait()
        renderThread = null
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        renderThread?.stopAndWait()
        renderThread = GLRenderThread(surface, width, height, renderer).also { it.start() }
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        renderThread?.onResize(width, height)
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        renderThread?.stopAndWait()
        renderThread = null
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                lastX = event.x
                lastY = event.y
                downX = event.x
                downY = event.y
                multiTouchActive = false

                if (!playModeEnabled) {
                    val currentSel = renderer.selectedObjectId
                    if (currentSel != null) {
                        val hitId = renderer.pickObjectAt(event.x, event.y)
                        if (hitId == currentSel) {
                            val obj = renderer.currentObjects.firstOrNull { it.id == currentSel }
                            if (obj != null) {
                                isDraggingObject = true
                                draggedObjectId = currentSel
                                dragStartObjX = obj.x
                                dragStartObjZ = obj.z
                            }
                        }
                    }
                }
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                isDraggingObject = false
                draggedObjectId = null
                if (event.pointerCount >= 2) {
                    multiTouchActive = true
                    prevPinchDist = spacing(event)
                    prevMidX = (event.getX(0) + event.getX(1)) * 0.5f
                    prevMidY = (event.getY(0) + event.getY(1)) * 0.5f
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (event.pointerCount >= 2) {
                    val dist = spacing(event)
                    val midX = (event.getX(0) + event.getX(1)) * 0.5f
                    val midY = (event.getY(0) + event.getY(1)) * 0.5f

                    if (prevPinchDist > 10f && dist > 10f) {
                        val ratio = prevPinchDist / dist
                        cameraState.distance = (cameraState.distance * ratio).coerceIn(2.5f, 240f)
                    }

                    val dx = midX - prevMidX
                    val dy = midY - prevMidY
                    val yawRad = Math.toRadians(cameraState.yawDeg.toDouble()).toFloat()
                    val panSpeed = cameraState.distance * 0.0020f
                    val rightX = cos(yawRad)
                    val rightZ = -sin(yawRad)
                    val fwdX = -sin(yawRad)
                    val fwdZ = -cos(yawRad)
                    cameraState.targetX -= (rightX * dx + fwdX * dy) * panSpeed
                    cameraState.targetZ -= (rightZ * dx + fwdZ * dy) * panSpeed

                    prevPinchDist = dist
                    prevMidX = midX
                    prevMidY = midY
                } else if (!multiTouchActive) {
                    val dx = event.x - lastX
                    val dy = event.y - lastY
                    if (isDraggingObject && draggedObjectId != null && !playModeEnabled) {
                        val hitStart = renderer.raycastGround(downX, downY)
                        val hitNow = renderer.raycastGround(event.x, event.y)
                        val obj = renderer.currentObjects.firstOrNull { it.id == draggedObjectId }
                        if (hitStart != null && hitNow != null && obj != null) {
                            var nx = dragStartObjX + (hitNow.first - hitStart.first)
                            var nz = dragStartObjZ + (hitNow.second - hitStart.second)
                            if (gridSnapEnabled) {
                                nx = round(nx * 2f) / 2f
                                nz = round(nz * 2f) / 2f
                            }
                            onMoveCallback(obj.id, nx, obj.y, nz)
                        }
                    } else {
                        cameraState.yawDeg = (cameraState.yawDeg - dx * 0.35f) % 360f
                        cameraState.pitchDeg = (cameraState.pitchDeg + dy * 0.30f).coerceIn(5f, 88f)
                    }
                    lastX = event.x
                    lastY = event.y
                }
            }
            MotionEvent.ACTION_UP -> {
                val moved = sqrt((event.x - downX) * (event.x - downX) + (event.y - downY) * (event.y - downY))
                if (!multiTouchActive && moved < 14f && !playModeEnabled) {
                    val hit = renderer.pickObjectAt(event.x, event.y)
                    onSelectCallback(hit)
                }
                isDraggingObject = false
                draggedObjectId = null
                multiTouchActive = false
            }
            MotionEvent.ACTION_CANCEL -> {
                isDraggingObject = false
                draggedObjectId = null
                multiTouchActive = false
            }
        }
        return true
    }

    private fun spacing(ev: MotionEvent): Float {
        if (ev.pointerCount < 2) return 0f
        val dx = ev.getX(0) - ev.getX(1)
        val dy = ev.getY(0) - ev.getY(1)
        return sqrt(dx * dx + dy * dy)
    }
}

private class GLRenderThread(
    private val surfaceTexture: SurfaceTexture,
    initialWidth: Int,
    initialHeight: Int,
    private val renderer: GodotGLRenderer
) : Thread("GodotGLThread") {

    @Volatile private var running = true
    @Volatile private var width = initialWidth.coerceAtLeast(1)
    @Volatile private var height = initialHeight.coerceAtLeast(1)
    @Volatile private var sizeChanged = true

    fun onResize(w: Int, h: Int) {
        width = w.coerceAtLeast(1)
        height = h.coerceAtLeast(1)
        sizeChanged = true
    }

    fun stopAndWait() {
        running = false
        interrupt()
        if (currentThread() != this) {
            try {
                join(400L)
            } catch (_: InterruptedException) {
            }
        }
    }

    override fun run() {
        val egl = EGLContext.getEGL() as EGL10
        val display: EGLDisplay = egl.eglGetDisplay(EGL10.EGL_DEFAULT_DISPLAY)
        if (display == EGL10.EGL_NO_DISPLAY) return

        val version = IntArray(2)
        if (!egl.eglInitialize(display, version)) return

        val configSpec = intArrayOf(
            EGL10.EGL_RENDERABLE_TYPE, 4, // EGL_OPENGL_ES2_BIT
            EGL10.EGL_RED_SIZE, 8,
            EGL10.EGL_GREEN_SIZE, 8,
            EGL10.EGL_BLUE_SIZE, 8,
            EGL10.EGL_ALPHA_SIZE, 8,
            EGL10.EGL_DEPTH_SIZE, 16,
            EGL10.EGL_NONE
        )
        val fallbackSpec = intArrayOf(
            EGL10.EGL_RENDERABLE_TYPE, 4,
            EGL10.EGL_DEPTH_SIZE, 16,
            EGL10.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfig = IntArray(1)
        if (!egl.eglChooseConfig(display, configSpec, configs, 1, numConfig) || numConfig[0] <= 0) {
            if (!egl.eglChooseConfig(display, fallbackSpec, configs, 1, numConfig) || numConfig[0] <= 0) {
                egl.eglTerminate(display)
                return
            }
        }
        val config = configs[0] ?: return

        val attribList = intArrayOf(0x3098 /* EGL_CONTEXT_CLIENT_VERSION */, 2, EGL10.EGL_NONE)
        val context: EGLContext = egl.eglCreateContext(display, config, EGL10.EGL_NO_CONTEXT, attribList)
        val surface: EGLSurface = egl.eglCreateWindowSurface(display, config, surfaceTexture, null)

        if (surface == null || surface == EGL10.EGL_NO_SURFACE || context == EGL10.EGL_NO_CONTEXT) {
            egl.eglTerminate(display)
            return
        }

        if (!egl.eglMakeCurrent(display, surface, surface, context)) {
            egl.eglDestroySurface(display, surface)
            egl.eglDestroyContext(display, context)
            egl.eglTerminate(display)
            return
        }

        renderer.onSurfaceCreated()

        while (running) {
            if (sizeChanged) {
                sizeChanged = false
                renderer.onSurfaceChanged(width, height)
            }
            renderer.onDrawFrame()
            egl.eglSwapBuffers(display, surface)
            try {
                sleep(16L)
            } catch (_: InterruptedException) {
                if (!running) break
            }
        }

        egl.eglMakeCurrent(display, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_CONTEXT)
        egl.eglDestroySurface(display, surface)
        egl.eglDestroyContext(display, context)
        egl.eglTerminate(display)
    }
}

private class GodotGLRenderer(
    private val cameraState: CameraControllerState
) {

    @Volatile var currentObjects: List<SceneObject> = emptyList()
    @Volatile var selectedObjectId: String? = null
    @Volatile var playMode: Boolean = false

    private val meshBufferCache = ConcurrentHashMap<String, GlMeshBuffers>()
    private val failedModelPaths = ConcurrentHashMap<String, Boolean>()

    private var program = 0
    private var uMvpLoc = 0
    private var uModelLoc = 0
    private var uTintLoc = 0
    private var uUseTintLoc = 0
    private var uUnlitLoc = 0
    private var aPosLoc = 0
    private var aNormLoc = 0
    private var aColLoc = 0

    private var gridProgram = 0
    private var gMvpLoc = 0
    private var gOffsetLoc = 0
    private var gCamPosLoc = 0
    private var gPosLoc = 0

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)

    @Volatile private var viewWidth = 1
    @Volatile private var viewHeight = 1

    private var infinitePlaneBuffer: FloatBuffer? = null
    private var boxWireBuffer: FloatBuffer? = null
    private var gizmoBuffer: FloatBuffer? = null
    private var gizmoColorBuffer: FloatBuffer? = null

    fun setSceneState(objects: List<SceneObject>, selectedId: String?, isPlayMode: Boolean) {
        currentObjects = objects
        selectedObjectId = selectedId
        playMode = isPlayMode
    }

    fun onSurfaceCreated() {
        meshBufferCache.clear()
        GLES20.glClearColor(0.055f, 0.085f, 0.145f, 1.0f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)

        val vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER)
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER)
        program = GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, vs)
            GLES20.glAttachShader(it, fs)
            GLES20.glLinkProgram(it)
        }
        uMvpLoc = GLES20.glGetUniformLocation(program, "uMVP")
        uModelLoc = GLES20.glGetUniformLocation(program, "uModel")
        uTintLoc = GLES20.glGetUniformLocation(program, "uTint")
        uUseTintLoc = GLES20.glGetUniformLocation(program, "uUseTint")
        uUnlitLoc = GLES20.glGetUniformLocation(program, "uUnlit")
        aPosLoc = GLES20.glGetAttribLocation(program, "aPosition")
        aNormLoc = GLES20.glGetAttribLocation(program, "aNormal")
        aColLoc = GLES20.glGetAttribLocation(program, "aColor")

        val gvs = compileShader(GLES20.GL_VERTEX_SHADER, GRID_VERTEX_SHADER)
        val gfs = compileShader(GLES20.GL_FRAGMENT_SHADER, GRID_FRAGMENT_SHADER)
        gridProgram = GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, gvs)
            GLES20.glAttachShader(it, gfs)
            GLES20.glLinkProgram(it)
        }
        gMvpLoc = GLES20.glGetUniformLocation(gridProgram, "uMVP")
        gOffsetLoc = GLES20.glGetUniformLocation(gridProgram, "uPlaneOffset")
        gCamPosLoc = GLES20.glGetUniformLocation(gridProgram, "uCamPos")
        gPosLoc = GLES20.glGetAttribLocation(gridProgram, "aLocalPos")

        val r = 650f
        infinitePlaneBuffer = makeFloatBuffer(
            floatArrayOf(
                -r, 0f, -r,
                -r, 0f, r,
                r, 0f, r,
                -r, 0f, -r,
                r, 0f, r,
                r, 0f, -r
            )
        )
        buildWireBoxAndGizmo()
    }

    fun onSurfaceChanged(width: Int, height: Int) {
        viewWidth = width.coerceAtLeast(1)
        viewHeight = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, viewWidth, viewHeight)
        val aspect = viewWidth.toFloat() / viewHeight.toFloat()
        Matrix.perspectiveM(projMatrix, 0, 48f, aspect, 0.25f, 1400f)
    }

    fun onDrawFrame() {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        val yawRad = Math.toRadians(cameraState.yawDeg.toDouble())
        val pitchRad = Math.toRadians(cameraState.pitchDeg.toDouble())
        val dist = cameraState.distance
        val cosP = cos(pitchRad)
        val eyeX = cameraState.targetX + (dist * cosP * sin(yawRad)).toFloat()
        val eyeY = cameraState.targetY + (dist * sin(pitchRad)).toFloat()
        val eyeZ = cameraState.targetZ + (dist * cosP * cos(yawRad)).toFloat()

        Matrix.setLookAtM(
            viewMatrix, 0,
            eyeX, eyeY, eyeZ,
            cameraState.targetX, cameraState.targetY, cameraState.targetZ,
            0f, 1f, 0f
        )
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        drawInfiniteGrid(eyeX, eyeY, eyeZ)

        GLES20.glUseProgram(program)
        GLES20.glDisable(GLES20.GL_BLEND)

        val objs = currentObjects
        val selId = selectedObjectId
        for (obj in objs) {
            if (!obj.nodeType.is3D) continue
            val meshBuf = resolveMeshBuffers(obj) ?: continue

            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, obj.x, obj.y, obj.z)
            Matrix.rotateM(modelMatrix, 0, obj.rotY, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, obj.rotX, 1f, 0f, 0f)
            Matrix.rotateM(modelMatrix, 0, obj.rotZ, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, obj.scaleX, obj.scaleY, obj.scaleZ)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

            GLES20.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
            GLES20.glUniformMatrix4fv(uModelLoc, 1, false, modelMatrix, 0)
            GLES20.glUniform1i(uUnlitLoc, 0)

            val useTint = obj.nodeType != SceneNodeType.CUSTOM_MODEL && obj.colorHex != obj.nodeType.defaultColor
            GLES20.glUniform1i(uUseTintLoc, if (useTint) 1 else 0)
            if (useTint) {
                val r = ((obj.colorHex shr 16) and 0xFF) / 255f
                val g = ((obj.colorHex shr 8) and 0xFF) / 255f
                val b = (obj.colorHex and 0xFF) / 255f
                GLES20.glUniform3f(uTintLoc, r, g, b)
            }

            meshBuf.posBuf.position(0)
            meshBuf.normBuf.position(0)
            meshBuf.colBuf.position(0)

            GLES20.glEnableVertexAttribArray(aPosLoc)
            GLES20.glVertexAttribPointer(aPosLoc, 3, GLES20.GL_FLOAT, false, 0, meshBuf.posBuf)

            GLES20.glEnableVertexAttribArray(aNormLoc)
            GLES20.glVertexAttribPointer(aNormLoc, 3, GLES20.GL_FLOAT, false, 0, meshBuf.normBuf)

            GLES20.glEnableVertexAttribArray(aColLoc)
            GLES20.glVertexAttribPointer(aColLoc, 4, GLES20.GL_FLOAT, false, 0, meshBuf.colBuf)

            if (obj.nodeType == SceneNodeType.CUSTOM_MODEL) {
                GLES20.glDisable(GLES20.GL_CULL_FACE)
            }
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, meshBuf.vertexCount)
            if (obj.nodeType == SceneNodeType.CUSTOM_MODEL) {
                GLES20.glEnable(GLES20.GL_CULL_FACE)
            }

            if (!playMode && obj.id == selId) {
                drawSelectionWire(obj)
            }
        }
    }

    private fun drawInfiniteGrid(eyeX: Float, eyeY: Float, eyeZ: Float) {
        val pb = infinitePlaneBuffer ?: return
        GLES20.glUseProgram(gridProgram)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        GLES20.glDepthMask(false)

        val ox = round(cameraState.targetX)
        val oz = round(cameraState.targetZ)

        GLES20.glUniformMatrix4fv(gMvpLoc, 1, false, vpMatrix, 0)
        GLES20.glUniform3f(gOffsetLoc, ox, -0.002f, oz)
        GLES20.glUniform3f(gCamPosLoc, eyeX, eyeY, eyeZ)

        pb.position(0)
        GLES20.glEnableVertexAttribArray(gPosLoc)
        GLES20.glVertexAttribPointer(gPosLoc, 3, GLES20.GL_FLOAT, false, 0, pb)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)

        GLES20.glDepthMask(true)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawSelectionWire(obj: SceneObject) {
        val wb = boxWireBuffer ?: return
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, obj.x, obj.y, obj.z)
        Matrix.rotateM(modelMatrix, 0, obj.rotY, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, obj.scaleX * 1.04f, obj.scaleY * 1.04f, obj.scaleZ * 1.04f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
        GLES20.glUniform1i(uUnlitLoc, 1)
        GLES20.glUniform1i(uUseTintLoc, 1)
        GLES20.glUniform3f(uTintLoc, 0.22f, 0.74f, 0.98f)

        wb.position(0)
        GLES20.glEnableVertexAttribArray(aPosLoc)
        GLES20.glVertexAttribPointer(aPosLoc, 3, GLES20.GL_FLOAT, false, 0, wb)
        GLES20.glDisableVertexAttribArray(aNormLoc)
        GLES20.glDisableVertexAttribArray(aColLoc)
        GLES20.glVertexAttrib4f(aColLoc, 0.22f, 0.74f, 0.98f, 1f)

        GLES20.glLineWidth(3.5f)
        GLES20.glDrawArrays(GLES20.GL_LINES, 0, 24)

        val giz = gizmoBuffer ?: return
        val gcol = gizmoColorBuffer ?: return
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, obj.x, obj.y + 0.05f, obj.z)
        Matrix.scaleM(modelMatrix, 0, 1.8f, 1.8f, 1.8f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(uMvpLoc, 1, false, mvpMatrix, 0)
        GLES20.glUniform1i(uUseTintLoc, 0)
        giz.position(0)
        gcol.position(0)
        GLES20.glEnableVertexAttribArray(aPosLoc)
        GLES20.glVertexAttribPointer(aPosLoc, 3, GLES20.GL_FLOAT, false, 0, giz)
        GLES20.glEnableVertexAttribArray(aColLoc)
        GLES20.glVertexAttribPointer(aColLoc, 4, GLES20.GL_FLOAT, false, 0, gcol)
        GLES20.glLineWidth(5f)
        GLES20.glDrawArrays(GLES20.GL_LINES, 0, 6)
    }

    private fun resolveMeshBuffers(obj: SceneObject): GlMeshBuffers? {
        if (obj.nodeType == SceneNodeType.CUSTOM_MODEL && !obj.modelFilePath.isNullOrBlank()) {
            val key = "CUSTOM:${obj.modelFilePath}"
            meshBufferCache[key]?.let { return it }
            if (!failedModelPaths.containsKey(key)) {
                val parsed = MeshParser.parseFile(File(obj.modelFilePath), obj.name)
                if (parsed != null) {
                    val buf = toGlBuffers(parsed)
                    meshBufferCache[key] = buf
                    return buf
                } else {
                    failedModelPaths[key] = true
                }
            }
        }
        val builtInKey = "BUILTIN:${obj.nodeType.name}"
        return meshBufferCache.getOrPut(builtInKey) {
            toGlBuffers(BuiltInMeshes.getMesh(obj.nodeType))
        }
    }

    private fun toGlBuffers(mesh: Mesh3DData): GlMeshBuffers {
        return GlMeshBuffers(
            vertexCount = mesh.vertexCount,
            posBuf = makeFloatBuffer(mesh.vertices),
            normBuf = makeFloatBuffer(mesh.normals),
            colBuf = makeFloatBuffer(mesh.colors)
        )
    }

    fun pickObjectAt(screenX: Float, screenY: Float): String? {
        val ray = computeScreenRay(screenX, screenY) ?: return null
        val (orig, dir) = ray
        var bestId: String? = null
        var bestDist = Float.MAX_VALUE

        for (obj in currentObjects) {
            if (!obj.nodeType.is3D) continue
            val hx = max(0.45f, abs(obj.scaleX) * 0.55f)
            val hy = max(0.45f, abs(obj.scaleY))
            val hz = max(0.45f, abs(obj.scaleZ) * 0.55f)

            val minX = obj.x - hx; val maxX = obj.x + hx
            val minY = obj.y; val maxY = obj.y + hy
            val minZ = obj.z - hz; val maxZ = obj.z + hz

            val hitDist = intersectRayAabb(orig, dir, minX, minY, minZ, maxX, maxY, maxZ)
            if (hitDist != null && hitDist < bestDist) {
                bestDist = hitDist
                bestId = obj.id
            }
        }
        return bestId
    }

    fun raycastGround(screenX: Float, screenY: Float): Pair<Float, Float>? {
        val (orig, dir) = computeScreenRay(screenX, screenY) ?: return null
        if (abs(dir[1]) < 0.001f) return null
        val t = -orig[1] / dir[1]
        if (t <= 0f) return null
        return (orig[0] + dir[0] * t) to (orig[2] + dir[2] * t)
    }

    private fun computeScreenRay(screenX: Float, screenY: Float): Pair<FloatArray, FloatArray>? {
        val w = viewWidth.toFloat()
        val h = viewHeight.toFloat()
        if (w <= 1f || h <= 1f) return null

        val invVp = FloatArray(16)
        if (!Matrix.invertM(invVp, 0, vpMatrix, 0)) return null

        val ndcX = (2f * screenX) / w - 1f
        val ndcY = 1f - (2f * screenY) / h

        val nearNdc = floatArrayOf(ndcX, ndcY, -1f, 1f)
        val farNdc = floatArrayOf(ndcX, ndcY, 1f, 1f)
        val nearWorld = FloatArray(4)
        val farWorld = FloatArray(4)

        Matrix.multiplyMV(nearWorld, 0, invVp, 0, nearNdc, 0)
        Matrix.multiplyMV(farWorld, 0, invVp, 0, farNdc, 0)
        if (abs(nearWorld[3]) < 1e-5f || abs(farWorld[3]) < 1e-5f) return null

        val ox = nearWorld[0] / nearWorld[3]
        val oy = nearWorld[1] / nearWorld[3]
        val oz = nearWorld[2] / nearWorld[3]

        val fx = farWorld[0] / farWorld[3]
        val fy = farWorld[1] / farWorld[3]
        val fz = farWorld[2] / farWorld[3]

        var dx = fx - ox; var dy = fy - oy; var dz = fz - oz
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-5f)
        dx /= len; dy /= len; dz /= len
        return floatArrayOf(ox, oy, oz) to floatArrayOf(dx, dy, dz)
    }

    private fun intersectRayAabb(
        orig: FloatArray,
        dir: FloatArray,
        minX: Float, minY: Float, minZ: Float,
        maxX: Float, maxY: Float, maxZ: Float
    ): Float? {
        var tMin = 0f
        var tMax = 2000f

        val mins = floatArrayOf(minX, minY, minZ)
        val maxs = floatArrayOf(maxX, maxY, maxZ)
        for (i in 0..2) {
            if (abs(dir[i]) < 1e-6f) {
                if (orig[i] < mins[i] || orig[i] > maxs[i]) return null
            } else {
                var t1 = (mins[i] - orig[i]) / dir[i]
                var t2 = (maxs[i] - orig[i]) / dir[i]
                if (t1 > t2) { val tmp = t1; t1 = t2; t2 = tmp }
                tMin = max(tMin, t1)
                tMax = min(tMax, t2)
                if (tMin > tMax) return null
            }
        }
        return tMin
    }

    private fun buildWireBoxAndGizmo() {
        val x0 = -0.5f; val x1 = 0.5f
        val y0 = 0f; val y1 = 1f
        val z0 = -0.5f; val z1 = 0.5f
        val wire = floatArrayOf(
            x0,y0,z0, x1,y0,z0,  x1,y0,z0, x1,y0,z1,  x1,y0,z1, x0,y0,z1,  x0,y0,z1, x0,y0,z0,
            x0,y1,z0, x1,y1,z0,  x1,y1,z0, x1,y1,z1,  x1,y1,z1, x0,y1,z1,  x0,y1,z1, x0,y1,z0,
            x0,y0,z0, x0,y1,z0,  x1,y0,z0, x1,y1,z0,  x1,y0,z1, x1,y1,z1,  x0,y0,z1, x0,y1,z1
        )
        boxWireBuffer = makeFloatBuffer(wire)

        val giz = floatArrayOf(
            0f,0f,0f, 1f,0f,0f,
            0f,0f,0f, 0f,1f,0f,
            0f,0f,0f, 0f,0f,1f
        )
        val gcol = floatArrayOf(
            1f,0.25f,0.35f,1f, 1f,0.25f,0.35f,1f,
            0.25f,0.95f,0.45f,1f, 0.25f,0.95f,0.45f,1f,
            0.22f,0.74f,0.98f,1f, 0.22f,0.74f,0.98f,1f
        )
        gizmoBuffer = makeFloatBuffer(giz)
        gizmoColorBuffer = makeFloatBuffer(gcol)
    }

    private fun makeFloatBuffer(arr: FloatArray): FloatBuffer {
        return ByteBuffer.allocateDirect(arr.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(arr)
                position(0)
            }
    }

    private fun compileShader(type: Int, code: String): Int {
        return GLES20.glCreateShader(type).also { shader ->
            GLES20.glShaderSource(shader, code)
            GLES20.glCompileShader(shader)
        }
    }

    companion object {
        private const val VERTEX_SHADER = """
            uniform mat4 uMVP;
            uniform mat4 uModel;
            attribute vec4 aPosition;
            attribute vec3 aNormal;
            attribute vec4 aColor;
            varying vec3 vNormal;
            varying vec4 vColor;
            void main() {
                gl_Position = uMVP * aPosition;
                vNormal = normalize(mat3(uModel) * aNormal);
                vColor = aColor;
            }
        """

        private const val FRAGMENT_SHADER = """
            precision mediump float;
            uniform vec3 uTint;
            uniform int uUseTint;
            uniform int uUnlit;
            varying vec3 vNormal;
            varying vec4 vColor;
            void main() {
                vec3 base = (uUseTint == 1) ? uTint : vColor.rgb;
                if (uUnlit == 1) {
                    gl_FragColor = vec4(base, vColor.a);
                    return;
                }
                vec3 lightDir = normalize(vec3(0.55, 0.82, 0.42));
                float diff = max(dot(normalize(vNormal), lightDir), 0.0);
                float hemi = 0.36 + 0.16 * max(vNormal.y, -0.5);
                vec3 finalRgb = base * (hemi + 0.64 * diff);
                gl_FragColor = vec4(finalRgb, 1.0);
            }
        """

        private const val GRID_VERTEX_SHADER = """
            uniform mat4 uMVP;
            uniform vec3 uPlaneOffset;
            attribute vec3 aLocalPos;
            varying vec3 vWorldPos;
            void main() {
                vec3 world = aLocalPos + uPlaneOffset;
                vWorldPos = world;
                gl_Position = uMVP * vec4(world, 1.0);
            }
        """

        private const val GRID_FRAGMENT_SHADER = """
            precision highp float;
            uniform vec3 uCamPos;
            varying vec3 vWorldPos;
            void main() {
                float dist = length(vWorldPos.xz - uCamPos.xz);
                float fade = 1.0 - smoothstep(90.0, 520.0, dist);
                if (fade <= 0.01) discard;

                float cx = floor(vWorldPos.x);
                float cz = floor(vWorldPos.z);
                float checker = mod(cx + cz, 2.0);
                vec3 tileColor = mix(vec3(0.075, 0.115, 0.195), vec3(0.095, 0.145, 0.240), checker);

                vec2 m1 = abs(fract(vWorldPos.xz - 0.5) - 0.5);
                float w1 = max(0.020, dist * 0.0018);
                float g1 = 1.0 - smoothstep(0.0, w1, min(m1.x, m1.y));
                float g1Fade = 1.0 - smoothstep(35.0, 140.0, dist);

                vec2 m5 = abs(fract(vWorldPos.xz / 5.0 - 0.5) - 0.5) * 5.0;
                float w5 = max(0.036, dist * 0.0028);
                float g5 = 1.0 - smoothstep(0.0, w5, min(m5.x, m5.y));

                vec2 m25 = abs(fract(vWorldPos.xz / 25.0 - 0.5) - 0.5) * 25.0;
                float w25 = max(0.065, dist * 0.0045);
                float g25 = 1.0 - smoothstep(0.0, w25, min(m25.x, m25.y));

                float axZ = 1.0 - smoothstep(0.0, w5 * 1.6, abs(vWorldPos.x));
                float axX = 1.0 - smoothstep(0.0, w5 * 1.6, abs(vWorldPos.z));

                vec3 col = tileColor;
                col = mix(col, vec3(0.19, 0.28, 0.42), g1 * g1Fade * 0.75);
                col = mix(col, vec3(0.28, 0.44, 0.64), g5 * 0.85);
                col = mix(col, vec3(0.22, 0.68, 0.92), g25 * 0.70);
                col = mix(col, vec3(0.22, 0.74, 0.98), axZ);
                col = mix(col, vec3(0.96, 0.28, 0.38), axX);

                float alpha = clamp((0.68 + g5 * 0.22 + g25 * 0.1 + axZ + axX) * fade, 0.0, 1.0);
                gl_FragColor = vec4(col, alpha);
            }
        """
    }
}
