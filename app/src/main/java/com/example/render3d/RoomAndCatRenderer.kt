package com.example.render3d

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.model.CatAction
import com.example.model.CatExpression
import com.example.model.CatStatsUi
import com.example.model.GraphicsQuality
import com.example.model.RoomType
import com.example.model.WardrobeCatalog
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

class CatSceneState {
    @Volatile var stats: CatStatsUi = CatStatsUi()
    @Volatile var expression: CatExpression = CatExpression.HAPPY
    @Volatile var action: CatAction = CatAction.IDLE
    @Volatile var actionStartedMs: Long = 0L
    @Volatile var mouthOpen: Float = 0f
    @Volatile var micLevel: Float = 0f
    @Volatile var userYawOffsetDeg: Float = 0f
    @Volatile var userPitchOffsetDeg: Float = 0f
    @Volatile var cameraZoomOffset: Float = 0f
}

class RoomAndCatRenderer(
    val sceneState: CatSceneState,
) : GLSurfaceView.Renderer {

    private lateinit var shader: CatShaderProgram
    private lateinit var sphere: Mesh
    private lateinit var cylinder: Mesh
    private lateinit var cone: Mesh
    private lateinit var torus: Mesh
    private lateinit var box: Mesh

    private var currentQuality: GraphicsQuality = GraphicsQuality.HIGH

    private val viewMatrix = FloatArray(16)
    private val projMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val tempMatrix = FloatArray(16)
    private val cameraPos = floatArrayOf(0f, 1.45f, 4.4f)

    private var startTimeMs = System.currentTimeMillis()
    private var blinkTimer = 0f
    private var blinkAmount = 0f
    private var lastFrameMs = System.currentTimeMillis()

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        shader = CatShaderProgram()
        rebuildMeshes(sceneState.stats.graphicsQuality)
    }

    private fun rebuildMeshes(quality: GraphicsQuality) {
        currentQuality = quality
        val segs = quality.segments
        sphere = MeshPrimitives.createSphere(stacks = (segs * 0.75f).toInt().coerceAtLeast(8), slices = segs)
        cylinder = MeshPrimitives.createCylinder(slices = segs)
        cone = MeshPrimitives.createCone(slices = segs)
        torus = MeshPrimitives.createTorus(majorSegs = segs, minorSegs = (segs / 2).coerceAtLeast(6))
        box = MeshPrimitives.createBox()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        val ratio = width.toFloat() / maxOf(height, 1).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 42f, ratio, 0.3f, 35f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.currentTimeMillis()
        val dt = ((now - lastFrameMs).coerceIn(1L, 60L)) / 1000f
        lastFrameMs = now

        val stats = sceneState.stats
        if (stats.graphicsQuality != currentQuality) {
            rebuildMeshes(stats.graphicsQuality)
        }

        // Gentle spring-back for camera orbit
        if (abs(sceneState.userYawOffsetDeg) > 0.05f) {
            sceneState.userYawOffsetDeg *= (1f - dt * 1.4f).coerceIn(0f, 1f)
        }
        if (abs(sceneState.userPitchOffsetDeg) > 0.05f) {
            sceneState.userPitchOffsetDeg *= (1f - dt * 1.8f).coerceIn(0f, 1f)
        }

        val t = (now - startTimeMs) / 1000f
        updateBlink(dt)

        val bgColor = roomSkyClearColor(stats.currentRoom, stats.isSleeping)
        GLES20.glClearColor(bgColor[0], bgColor[1], bgColor[2], 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // Third-person camera with subtle breathing sway + user orbit
        val yawRad = Math.toRadians(sceneState.userYawOffsetDeg.toDouble()).toFloat()
        val pitchRad = Math.toRadians((12f + sceneState.userPitchOffsetDeg).toDouble()).toFloat()
        val camDist = (4.35f + sceneState.cameraZoomOffset).coerceIn(2.8f, 6.0f)
        val camX = sin(yawRad) * camDist * cos(pitchRad) + sin(t * 0.45f) * 0.04f
        val camY = 1.25f + sin(pitchRad) * camDist * 0.55f
        val camZ = cos(yawRad) * camDist * cos(pitchRad)

        cameraPos[0] = camX; cameraPos[1] = camY; cameraPos[2] = camZ
        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, 0f, 0.85f, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        shader.use()
        val ambient = roomAmbientTint(stats.currentRoom, stats.isSleeping)
        GLES20.glUniform3f(shader.uAmbientTint, ambient[0], ambient[1], ambient[2])
        GLES20.glUniform3f(shader.uLightDir, 0.45f, 0.85f, 0.65f)
        GLES20.glUniform3f(shader.uCameraPos, cameraPos[0], cameraPos[1], cameraPos[2])

        renderRoomEnvironment(stats.currentRoom, stats.isSleeping, t)
        renderCatCharacter(stats, t, now)
        renderEffectsAndProps(stats, t, now)
    }

    private fun updateBlink(dt: Float) {
        blinkTimer += dt
        if (blinkTimer > 3.2f) {
            val phase = blinkTimer - 3.2f
            if (phase < 0.16f) {
                blinkAmount = sin((phase / 0.16f) * PI).toFloat()
            } else {
                blinkAmount = 0f
                blinkTimer = 0f
            }
        }
    }

    private fun drawPart(
        mesh: Mesh,
        tx: Float = 0f, ty: Float = 0f, tz: Float = 0f,
        rx: Float = 0f, ry: Float = 0f, rz: Float = 0f,
        sx: Float = 1f, sy: Float = 1f, sz: Float = 1f,
        color: FloatArray,
        alpha: Float = 1f,
        specular: Float = 0.25f,
        emission: Float = 0f,
        parentMatrix: FloatArray? = null,
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        if (parentMatrix != null) {
            System.arraycopy(parentMatrix, 0, modelMatrix, 0, 16)
        }
        Matrix.translateM(modelMatrix, 0, tx, ty, tz)
        if (ry != 0f) Matrix.rotateM(modelMatrix, 0, ry, 0f, 1f, 0f)
        if (rx != 0f) Matrix.rotateM(modelMatrix, 0, rx, 1f, 0f, 0f)
        if (rz != 0f) Matrix.rotateM(modelMatrix, 0, rz, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)

        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uMvpMatrix, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(shader.uModelMatrix, 1, false, modelMatrix, 0)
        GLES20.glUniform4f(shader.uColor, color[0], color[1], color[2], alpha)
        GLES20.glUniform1f(shader.uSpecular, specular)
        GLES20.glUniform1f(shader.uEmission, emission)
        mesh.draw(shader.aPosition, shader.aNormal)
    }

    private fun roomSkyClearColor(room: RoomType, sleeping: Boolean): FloatArray {
        if (sleeping && room == RoomType.BEDROOM) return floatArrayOf(0.08f, 0.09f, 0.18f)
        return when (room) {
            RoomType.LIVING_ROOM -> floatArrayOf(0.98f, 0.91f, 0.83f)
            RoomType.BEDROOM -> floatArrayOf(0.86f, 0.84f, 0.97f)
            RoomType.BATHROOM -> floatArrayOf(0.80f, 0.95f, 0.97f)
            RoomType.KITCHEN -> floatArrayOf(0.99f, 0.93f, 0.80f)
            RoomType.GARDEN -> floatArrayOf(0.55f, 0.84f, 0.99f)
        }
    }

    private fun roomAmbientTint(room: RoomType, sleeping: Boolean): FloatArray {
        if (sleeping && room == RoomType.BEDROOM) return floatArrayOf(0.52f, 0.56f, 0.82f)
        return when (room) {
            RoomType.LIVING_ROOM -> floatArrayOf(1.0f, 0.96f, 0.91f)
            RoomType.BEDROOM -> floatArrayOf(0.92f, 0.90f, 1.0f)
            RoomType.BATHROOM -> floatArrayOf(0.92f, 0.99f, 1.0f)
            RoomType.KITCHEN -> floatArrayOf(1.0f, 0.98f, 0.90f)
            RoomType.GARDEN -> floatArrayOf(1.0f, 0.99f, 0.94f)
        }
    }

    private fun renderRoomEnvironment(room: RoomType, sleeping: Boolean, t: Float) {
        when (room) {
            RoomType.LIVING_ROOM -> {
                // Warm wood floor + cream back wall
                drawPart(box, ty = -0.05f, sx = 9f, sy = 0.1f, sz = 9f, color = floatArrayOf(0.76f, 0.56f, 0.39f), specular = 0.15f)
                drawPart(box, ty = 2.6f, tz = -2.6f, sx = 9f, sy = 5.4f, sz = 0.2f, color = floatArrayOf(0.98f, 0.92f, 0.85f), specular = 0.04f)
                // Cozy circular coral-cream rug
                drawPart(cylinder, ty = 0.01f, tz = 0.1f, sx = 1.65f, sy = 0.03f, sz = 1.25f, color = floatArrayOf(0.98f, 0.62f, 0.45f), specular = 0.05f)
                drawPart(cylinder, ty = 0.015f, tz = 0.1f, sx = 1.25f, sy = 0.03f, sz = 0.95f, color = floatArrayOf(1.0f, 0.89f, 0.78f), specular = 0.05f)
                // Plush sofa behind cat
                drawPart(box, ty = 0.42f, tz = -1.65f, sx = 2.9f, sy = 0.52f, sz = 0.95f, color = floatArrayOf(0.24f, 0.62f, 0.62f))
                drawPart(box, ty = 0.85f, tz = -2.02f, sx = 2.9f, sy = 0.78f, sz = 0.28f, color = floatArrayOf(0.20f, 0.54f, 0.54f))
                drawPart(box, tx = -1.35f, ty = 0.62f, tz = -1.65f, sx = 0.30f, sy = 0.56f, sz = 0.95f, color = floatArrayOf(0.18f, 0.48f, 0.48f))
                drawPart(box, tx = 1.35f, ty = 0.62f, tz = -1.65f, sx = 0.30f, sy = 0.56f, sz = 0.95f, color = floatArrayOf(0.18f, 0.48f, 0.48f))
                // Standing lamp on right
                drawPart(cylinder, tx = 1.85f, ty = 0.88f, tz = -1.35f, sx = 0.05f, sy = 1.75f, sz = 0.05f, color = floatArrayOf(0.35f, 0.28f, 0.24f), specular = 0.5f)
                drawPart(cylinder, tx = 1.85f, ty = 1.78f, tz = -1.35f, sx = 0.32f, sy = 0.38f, sz = 0.32f, color = floatArrayOf(1.0f, 0.86f, 0.55f), emission = 0.45f)
                // Window frame on wall
                drawPart(box, tx = -1.1f, ty = 1.95f, tz = -2.47f, sx = 1.35f, sy = 1.15f, sz = 0.06f, color = floatArrayOf(0.68f, 0.89f, 0.98f), emission = 0.25f)
            }

            RoomType.BEDROOM -> {
                val wallCol = if (sleeping) floatArrayOf(0.20f, 0.22f, 0.38f) else floatArrayOf(0.87f, 0.83f, 0.96f)
                drawPart(box, ty = -0.05f, sx = 9f, sy = 0.1f, sz = 9f, color = floatArrayOf(0.65f, 0.52f, 0.46f))
                drawPart(box, ty = 2.6f, tz = -2.6f, sx = 9f, sy = 5.4f, sz = 0.2f, color = wallCol)
                // Cozy pet bed cushion
                drawPart(cylinder, ty = 0.05f, tz = 0.0f, sx = 1.45f, sy = 0.16f, sz = 1.15f, color = floatArrayOf(0.45f, 0.36f, 0.78f))
                drawPart(cylinder, ty = 0.09f, tz = 0.0f, sx = 1.15f, sy = 0.12f, sz = 0.88f, color = floatArrayOf(0.99f, 0.88f, 0.72f))
                // Starry window
                val winCol = if (sleeping) floatArrayOf(0.09f, 0.12f, 0.28f) else floatArrayOf(0.58f, 0.78f, 0.98f)
                drawPart(box, tx = 0f, ty = 2.05f, tz = -2.47f, sx = 1.55f, sy = 1.25f, sz = 0.06f, color = winCol, emission = 0.2f)
                drawPart(sphere, tx = 0.32f, ty = 2.25f, tz = -2.42f, sx = 0.18f, sy = 0.18f, sz = 0.05f, color = floatArrayOf(1.0f, 0.93f, 0.55f), emission = 0.7f)
                // Nightstand & lamp
                drawPart(box, tx = -1.65f, ty = 0.35f, tz = -1.55f, sx = 0.75f, sy = 0.70f, sz = 0.65f, color = floatArrayOf(0.49f, 0.34f, 0.28f))
                drawPart(sphere, tx = -1.65f, ty = 0.86f, tz = -1.55f, sx = 0.20f, sy = 0.22f, sz = 0.20f, color = floatArrayOf(1.0f, 0.80f, 0.42f), emission = if (sleeping) 0.25f else 0.55f)
            }

            RoomType.BATHROOM -> {
                // Aqua tiles
                drawPart(box, ty = -0.05f, sx = 9f, sy = 0.1f, sz = 9f, color = floatArrayOf(0.75f, 0.94f, 0.96f), specular = 0.45f)
                drawPart(box, ty = 2.6f, tz = -2.6f, sx = 9f, sy = 5.4f, sz = 0.2f, color = floatArrayOf(0.86f, 0.97f, 0.99f), specular = 0.2f)
                // Fluffy bathmat
                drawPart(cylinder, ty = 0.02f, tz = 0.05f, sx = 1.25f, sy = 0.04f, sz = 0.95f, color = floatArrayOf(1.0f, 0.58f, 0.68f))
                // White bathtub in background
                drawPart(box, ty = 0.42f, tz = -1.70f, sx = 2.35f, sy = 0.65f, sz = 0.95f, color = floatArrayOf(0.98f, 0.99f, 1.0f), specular = 0.65f)
                drawPart(box, ty = 0.72f, tz = -1.70f, sx = 2.05f, sy = 0.14f, sz = 0.72f, color = floatArrayOf(0.42f, 0.84f, 0.96f), specular = 0.7f)
                // Mirror
                drawPart(cylinder, ty = 1.95f, tz = -2.47f, rx = 90f, sx = 0.75f, sy = 0.06f, sz = 0.75f, color = floatArrayOf(0.78f, 0.94f, 0.99f), specular = 0.85f, emission = 0.15f)
            }

            RoomType.KITCHEN -> {
                // Checkerboard warm tiles
                drawPart(box, ty = -0.05f, sx = 9f, sy = 0.1f, sz = 9f, color = floatArrayOf(0.98f, 0.90f, 0.74f), specular = 0.35f)
                for (gx in -3..3) {
                    for (gz in -2..2) {
                        if ((gx + gz) and 1 == 0) {
                            drawPart(box, tx = gx * 0.9f, ty = 0.002f, tz = gz * 0.9f, sx = 0.88f, sy = 0.01f, sz = 0.88f, color = floatArrayOf(0.94f, 0.70f, 0.48f))
                        }
                    }
                }
                drawPart(box, ty = 2.6f, tz = -2.6f, sx = 9f, sy = 5.4f, sz = 0.2f, color = floatArrayOf(1.0f, 0.95f, 0.86f))
                // Mint kitchen counter
                drawPart(box, ty = 0.55f, tz = -1.85f, sx = 3.6f, sy = 1.1f, sz = 0.95f, color = floatArrayOf(0.28f, 0.78f, 0.72f))
                drawPart(box, ty = 1.12f, tz = -1.85f, sx = 3.7f, sy = 0.10f, sz = 1.0f, color = floatArrayOf(0.98f, 0.97f, 0.95f), specular = 0.5f)
                // Food & milk bowls near cat
                drawPart(cylinder, tx = -0.78f, ty = 0.08f, tz = 0.55f, sx = 0.28f, sy = 0.14f, sz = 0.28f, color = floatArrayOf(1.0f, 0.44f, 0.24f), specular = 0.4f)
                drawPart(cylinder, tx = 0.78f, ty = 0.06f, tz = 0.55f, sx = 0.28f, sy = 0.10f, sz = 0.28f, color = floatArrayOf(0.24f, 0.68f, 0.95f), specular = 0.4f)
                drawPart(cylinder, tx = 0.78f, ty = 0.10f, tz = 0.55f, sx = 0.23f, sy = 0.03f, sz = 0.23f, color = floatArrayOf(0.99f, 0.99f, 0.98f), specular = 0.6f)
            }

            RoomType.GARDEN -> {
                // Lush green grass lawn
                drawPart(box, ty = -0.05f, sx = 12f, sy = 0.1f, sz = 12f, color = floatArrayOf(0.32f, 0.78f, 0.36f), specular = 0.08f)
                // Garden stone circle
                drawPart(cylinder, ty = 0.01f, tz = 0.05f, sx = 1.45f, sy = 0.03f, sz = 1.15f, color = floatArrayOf(0.86f, 0.82f, 0.75f))
                // Wooden fence posts
                for (i in -4..4) {
                    drawPart(box, tx = i * 0.75f, ty = 0.52f, tz = -2.25f, sx = 0.22f, sy = 1.05f, sz = 0.10f, color = floatArrayOf(0.76f, 0.54f, 0.34f))
                }
                drawPart(box, ty = 0.65f, tz = -2.28f, sx = 7.0f, sy = 0.12f, sz = 0.06f, color = floatArrayOf(0.70f, 0.48f, 0.29f))
                // Warm sun in sky
                drawPart(sphere, tx = 1.9f, ty = 2.85f, tz = -4.2f, sx = 0.45f, sy = 0.45f, sz = 0.45f, color = floatArrayOf(1.0f, 0.88f, 0.28f), emission = 0.85f)
                // Colorful garden flowers
                val flowerCols = arrayOf(
                    floatArrayOf(1.0f, 0.32f, 0.52f),
                    floatArrayOf(1.0f, 0.82f, 0.18f),
                    floatArrayOf(0.68f, 0.40f, 0.98f),
                )
                for (k in 0..5) {
                    val fx = if (k < 3) -1.6f - k * 0.45f else 1.5f + (k - 3) * 0.45f
                    val fz = -0.6f + (k % 2) * 0.8f
                    drawPart(cylinder, tx = fx, ty = 0.16f, tz = fz, sx = 0.03f, sy = 0.32f, sz = 0.03f, color = floatArrayOf(0.18f, 0.62f, 0.25f))
                    drawPart(sphere, tx = fx, ty = 0.34f + sin(t * 2f + k) * 0.02f, tz = fz, sx = 0.11f, sy = 0.08f, sz = 0.11f, color = flowerCols[k % 3], emission = 0.15f)
                }
            }
        }
    }

    private fun renderCatCharacter(stats: CatStatsUi, t: Float, now: Long) {
        val furItem = WardrobeCatalog.byId(stats.furId) ?: WardrobeCatalog.items.first()
        val furPrimary = furItem.primaryColorRgb
        val furSecondary = furItem.secondaryColorRgb
        val outfitItem = WardrobeCatalog.byId(stats.outfitId)
        val hatItem = WardrobeCatalog.byId(stats.hatId)
        val glassItem = WardrobeCatalog.byId(stats.glassesId)
        val shoeItem = WardrobeCatalog.byId(stats.shoesId)

        val actionElapsed = (now - sceneState.actionStartedMs) / 1000f
        val activeAction = if (stats.isSleeping) CatAction.SLEEP else sceneState.action

        // Compute root animation offsets
        var rootX = 0f
        var rootY = 0f
        var rootZ = 0f
        var rootRotY = 0f
        var rootRotZ = 0f
        var rootRotX = 0f
        var headPitch = sin(t * 1.8f) * 3f
        var headYaw = sin(t * 0.9f) * 5f
        var headRoll = 0f
        var earWiggle = 0f
        var legSwing = 0f
        var armRaise = 0f
        var tailWagSpeed = 2.4f

        when (activeAction) {
            CatAction.IDLE -> {
                rootY = sin(t * 2.2f) * 0.025f
            }
            CatAction.WALK -> {
                rootX = sin(t * 1.8f) * 0.85f
                rootZ = cos(t * 1.8f) * 0.35f
                rootRotY = cos(t * 1.8f) * 38f
                rootY = abs(sin(t * 7.5f)) * 0.06f
                legSwing = sin(t * 7.5f) * 28f
                tailWagSpeed = 5.0f
            }
            CatAction.JUMP -> {
                val p = (actionElapsed / 0.85f).coerceIn(0f, 1f)
                rootY = sin(p * PI.toFloat()) * 0.85f
                armRaise = sin(p * PI.toFloat()) * 55f
                headPitch = -sin(p * PI.toFloat()) * 14f
            }
            CatAction.DANCE -> {
                rootX = sin(t * 4.5f) * 0.24f
                rootY = abs(sin(t * 9.0f)) * 0.16f
                rootRotZ = sin(t * 4.5f) * 12f
                rootRotY = sin(t * 2.25f) * 26f
                armRaise = 40f + sin(t * 9f) * 30f
                legSwing = sin(t * 9f) * 24f
                headRoll = sin(t * 4.5f) * 14f
                tailWagSpeed = 7.5f
            }
            CatAction.LAUGH -> {
                rootY = abs(sin(t * 14f)) * 0.05f
                headPitch = -10f + sin(t * 16f) * 8f
                armRaise = 24f
                tailWagSpeed = 6.5f
            }
            CatAction.SLEEP -> {
                rootY = -0.14f + sin(t * 1.2f) * 0.015f
                rootRotX = 8f
                headPitch = 16f + sin(t * 1.2f) * 3f
                headRoll = 12f
                tailWagSpeed = 0.8f
            }
            CatAction.POKE -> {
                val p = (actionElapsed / 0.65f).coerceIn(0f, 1f)
                rootY = sin(p * PI.toFloat()) * 0.28f
                rootRotZ = sin(t * 28f) * (1f - p) * 14f
                earWiggle = (1f - p) * 18f
            }
            CatAction.PET_HEAD -> {
                headRoll = sin(t * 6f) * 10f
                headPitch = -6f
                earWiggle = sin(t * 10f) * 10f
                tailWagSpeed = 5.5f
            }
            CatAction.PET_BELLY -> {
                rootRotZ = sin(t * 12f) * 10f
                armRaise = 35f + sin(t * 12f) * 14f
                headRoll = sin(t * 9f) * 12f
                tailWagSpeed = 6.0f
            }
            CatAction.EAT, CatAction.DRINK -> {
                headPitch = 22f + sin(t * 10f) * 12f
                rootY = abs(sin(t * 6f)) * 0.02f
            }
            CatAction.BATH, CatAction.BRUSH -> {
                rootRotY = sin(t * 4f) * 16f
                headRoll = sin(t * 5f) * 8f
                tailWagSpeed = 4.5f
            }
            CatAction.TALK, CatAction.MIMIC -> {
                headYaw = sin(t * 3.8f) * 9f
                headPitch = -4f + sin(t * 6.5f) * 5f
                armRaise = 14f + sceneState.mouthOpen * 16f
                tailWagSpeed = 4.2f
            }
        }

        // Mic listening ear perk
        if (sceneState.micLevel > 0.05f) {
            earWiggle += sceneState.micLevel * 12f
            headRoll = 8f
        }

        // Ground shadow under cat
        val shadowScale = (1f - rootY * 0.45f).coerceIn(0.45f, 1f)
        drawPart(
            cylinder,
            tx = rootX, ty = 0.025f, tz = rootZ,
            sx = 0.68f * shadowScale, sy = 0.01f, sz = 0.56f * shadowScale,
            color = floatArrayOf(0.08f, 0.06f, 0.08f),
            alpha = 0.25f * shadowScale,
            specular = 0f,
        )

        // Root matrix
        val rootMat = FloatArray(16)
        Matrix.setIdentityM(rootMat, 0)
        Matrix.translateM(rootMat, 0, rootX, rootY, rootZ)
        Matrix.rotateM(rootMat, 0, rootRotY, 0f, 1f, 0f)
        Matrix.rotateM(rootMat, 0, rootRotX, 1f, 0f, 0f)
        Matrix.rotateM(rootMat, 0, rootRotZ, 0f, 0f, 1f)

        // --- TORSO ---
        drawPart(sphere, ty = 0.68f, sx = 0.44f, sy = 0.48f, sz = 0.39f, color = furPrimary, parentMatrix = rootMat)
        // Soft belly patch
        drawPart(sphere, ty = 0.65f, tz = 0.14f, sx = 0.30f, sy = 0.36f, sz = 0.28f, color = furSecondary, parentMatrix = rootMat)

        // --- CLOTHES ---
        if (outfitItem != null && outfitItem.styleKey != "none") {
            drawPart(sphere, ty = 0.70f, sx = 0.46f, sy = 0.39f, sz = 0.41f, color = outfitItem.primaryColorRgb, specular = 0.18f, parentMatrix = rootMat)
            // Collar trim / chest badge
            drawPart(torus, ty = 0.98f, tz = 0.02f, rx = 8f, sx = 0.27f, sy = 0.18f, sz = 0.25f, color = outfitItem.secondaryColorRgb, parentMatrix = rootMat)
            if (outfitItem.id == "cloth_royal") {
                // Flowing cape on back
                drawPart(box, ty = 0.62f, tz = -0.34f, rx = 18f, sx = 0.62f, sy = 0.68f, sz = 0.06f, color = outfitItem.primaryColorRgb, parentMatrix = rootMat)
            }
        } else {
            // Cute pet collar + golden bell
            drawPart(torus, ty = 1.00f, tz = 0.02f, sx = 0.26f, sy = 0.18f, sz = 0.25f, color = floatArrayOf(0.95f, 0.26f, 0.34f), parentMatrix = rootMat)
            drawPart(sphere, ty = 0.96f, tz = 0.29f, sx = 0.065f, sy = 0.065f, sz = 0.065f, color = floatArrayOf(1.0f, 0.82f, 0.16f), specular = 0.85f, parentMatrix = rootMat)
        }

        // --- LEGS & SHOES ---
        val hasShoes = shoeItem != null && shoeItem.styleKey != "none"
        val legPositions = arrayOf(
            floatArrayOf(-0.20f, 0.22f, 0.10f, legSwing),
            floatArrayOf(0.20f, 0.22f, 0.10f, -legSwing),
        )
        for (lp in legPositions) {
            drawPart(cylinder, tx = lp[0], ty = lp[1], tz = lp[2], rx = lp[3], sx = 0.12f, sy = 0.34f, sz = 0.12f, color = furPrimary, parentMatrix = rootMat)
            if (hasShoes && shoeItem != null) {
                val glow = if (shoeItem.id == "shoe_cyber") 0.35f else 0f
                drawPart(sphere, tx = lp[0], ty = 0.08f, tz = lp[2] + 0.05f, sx = 0.13f, sy = 0.09f, sz = 0.18f, color = shoeItem.primaryColorRgb, emission = glow, parentMatrix = rootMat)
                drawPart(cylinder, tx = lp[0], ty = 0.04f, tz = lp[2] + 0.05f, sx = 0.13f, sy = 0.04f, sz = 0.18f, color = shoeItem.secondaryColorRgb, parentMatrix = rootMat)
            } else {
                drawPart(sphere, tx = lp[0], ty = 0.07f, tz = lp[2] + 0.04f, sx = 0.11f, sy = 0.07f, sz = 0.14f, color = furSecondary, parentMatrix = rootMat)
            }
        }

        // --- ARMS / FRONT PAWS ---
        val armCol = if (outfitItem != null && outfitItem.id == "cloth_hoodie" || outfitItem?.id == "cloth_astronaut") {
            outfitItem.primaryColorRgb
        } else {
            furPrimary
        }
        drawPart(cylinder, tx = -0.39f, ty = 0.72f + armRaise * 0.002f, tz = 0.06f, rx = -armRaise, rz = 26f + armRaise * 0.4f, sx = 0.095f, sy = 0.36f, sz = 0.095f, color = armCol, parentMatrix = rootMat)
        drawPart(sphere, tx = -0.47f, ty = 0.56f + armRaise * 0.004f, tz = 0.10f, sx = 0.09f, sy = 0.08f, sz = 0.09f, color = furSecondary, parentMatrix = rootMat)

        drawPart(cylinder, tx = 0.39f, ty = 0.72f + armRaise * 0.002f, tz = 0.06f, rx = -armRaise, rz = -(26f + armRaise * 0.4f), sx = 0.095f, sy = 0.36f, sz = 0.095f, color = armCol, parentMatrix = rootMat)
        drawPart(sphere, tx = 0.47f, ty = 0.56f + armRaise * 0.004f, tz = 0.10f, sx = 0.09f, sy = 0.08f, sz = 0.09f, color = furSecondary, parentMatrix = rootMat)

        // --- ARTICULATED TAIL ---
        for (seg in 0 until 6) {
            val f = seg / 5f
            val sway = sin(t * tailWagSpeed - seg * 0.6f) * (0.06f + f * 0.16f)
            val tx = sway
            val ty = 0.44f + f * 0.44f
            val tz = -0.36f - f * 0.32f
            val r = 0.072f - f * 0.014f
            val col = if (seg >= 4) furSecondary else furPrimary
            drawPart(sphere, tx = tx, ty = ty, tz = tz, sx = r, sy = r, sz = r, color = col, parentMatrix = rootMat)
        }

        // --- ARTICULATED HEAD ---
        val headMat = FloatArray(16)
        System.arraycopy(rootMat, 0, headMat, 0, 16)
        Matrix.translateM(headMat, 0, 0f, 1.34f, 0.04f)
        Matrix.rotateM(headMat, 0, headYaw, 0f, 1f, 0f)
        Matrix.rotateM(headMat, 0, headPitch, 1f, 0f, 0f)
        Matrix.rotateM(headMat, 0, headRoll, 0f, 0f, 1f)

        // Main chubby cartoon head
        drawPart(sphere, sx = 0.48f, sy = 0.43f, sz = 0.44f, color = furPrimary, parentMatrix = headMat)
        // Fluffy cheeks
        drawPart(sphere, tx = -0.22f, ty = -0.10f, tz = 0.24f, sx = 0.20f, sy = 0.16f, sz = 0.16f, color = furSecondary, parentMatrix = headMat)
        drawPart(sphere, tx = 0.22f, ty = -0.10f, tz = 0.24f, sx = 0.20f, sy = 0.16f, sz = 0.16f, color = furSecondary, parentMatrix = headMat)
        // Rosy blush
        drawPart(sphere, tx = -0.28f, ty = -0.07f, tz = 0.33f, sx = 0.075f, sy = 0.045f, sz = 0.04f, color = floatArrayOf(1.0f, 0.52f, 0.58f), alpha = 0.72f, parentMatrix = headMat)
        drawPart(sphere, tx = 0.28f, ty = -0.07f, tz = 0.33f, sx = 0.075f, sy = 0.045f, sz = 0.04f, color = floatArrayOf(1.0f, 0.52f, 0.58f), alpha = 0.72f, parentMatrix = headMat)
        // Forehead tabby stripes
        drawPart(box, tx = 0f, ty = 0.32f, tz = 0.24f, rx = -35f, sx = 0.05f, sy = 0.18f, sz = 0.04f, color = furSecondary, parentMatrix = headMat)
        drawPart(box, tx = -0.10f, ty = 0.30f, tz = 0.23f, rx = -35f, rz = 16f, sx = 0.04f, sy = 0.15f, sz = 0.04f, color = furSecondary, parentMatrix = headMat)
        drawPart(box, tx = 0.10f, ty = 0.30f, tz = 0.23f, rx = -35f, rz = -16f, sx = 0.04f, sy = 0.15f, sz = 0.04f, color = furSecondary, parentMatrix = headMat)

        // Ears + Pink Inner Ears
        drawPart(cone, tx = -0.31f, ty = 0.42f, tz = 0.0f, rz = 22f + earWiggle, sx = 0.17f, sy = 0.34f, sz = 0.13f, color = furPrimary, parentMatrix = headMat)
        drawPart(cone, tx = -0.30f, ty = 0.41f, tz = 0.06f, rz = 22f + earWiggle, sx = 0.10f, sy = 0.23f, sz = 0.06f, color = floatArrayOf(1.0f, 0.62f, 0.70f), parentMatrix = headMat)

        drawPart(cone, tx = 0.31f, ty = 0.42f, tz = 0.0f, rz = -22f - earWiggle, sx = 0.17f, sy = 0.34f, sz = 0.13f, color = furPrimary, parentMatrix = headMat)
        drawPart(cone, tx = 0.30f, ty = 0.41f, tz = 0.06f, rz = -22f - earWiggle, sx = 0.10f, sy = 0.23f, sz = 0.06f, color = floatArrayOf(1.0f, 0.62f, 0.70f), parentMatrix = headMat)

        // --- EXPRESSIVE EYES ---
        val expr = if (stats.isSleeping) CatExpression.SLEEPY else sceneState.expression
        val eyesClosed = expr == CatExpression.SLEEPY || blinkAmount > 0.65f
        val happySquint = expr == CatExpression.LAUGHING || expr == CatExpression.LOVING
        val wideSurprise = expr == CatExpression.SURPRISED

        val eyeScaleY = when {
            eyesClosed -> 0.025f
            happySquint -> 0.055f
            wideSurprise -> 0.135f
            else -> 0.115f * (1f - blinkAmount * 0.85f)
        }
        val eyeScaleX = if (wideSurprise) 0.125f else 0.105f

        for (side in floatArrayOf(-1f, 1f)) {
            val ex = side * 0.18f
            if (eyesClosed || happySquint) {
                // Cute closed / happy arc eyes
                drawPart(
                    torus,
                    tx = ex, ty = 0.06f, tz = 0.39f,
                    rx = if (happySquint) -20f else 20f,
                    sx = 0.09f, sy = 0.04f, sz = 0.04f,
                    color = floatArrayOf(0.14f, 0.11f, 0.12f),
                    parentMatrix = headMat,
                )
            } else {
                // Glossy sclera + emerald-amber iris + pupil + specular catchlight
                drawPart(sphere, tx = ex, ty = 0.07f, tz = 0.35f, sx = eyeScaleX, sy = eyeScaleY, sz = 0.07f, color = floatArrayOf(0.99f, 0.99f, 1.0f), specular = 0.8f, parentMatrix = headMat)
                drawPart(sphere, tx = ex, ty = 0.07f, tz = 0.385f, sx = eyeScaleX * 0.76f, sy = eyeScaleY * 0.78f, sz = 0.05f, color = floatArrayOf(0.16f, 0.70f, 0.52f), specular = 0.9f, parentMatrix = headMat)
                drawPart(sphere, tx = ex, ty = 0.07f, tz = 0.405f, sx = eyeScaleX * 0.48f, sy = eyeScaleY * 0.56f, sz = 0.04f, color = floatArrayOf(0.06f, 0.06f, 0.08f), specular = 0.95f, parentMatrix = headMat)
                drawPart(sphere, tx = ex + 0.028f, ty = 0.10f, tz = 0.43f, sx = 0.025f, sy = 0.025f, sz = 0.02f, color = floatArrayOf(1f, 1f, 1f), emission = 0.8f, parentMatrix = headMat)
            }
        }

        // Cute pink triangle-ish nose
        drawPart(sphere, ty = -0.04f, tz = 0.43f, sx = 0.055f, sy = 0.042f, sz = 0.045f, color = floatArrayOf(1.0f, 0.44f, 0.54f), specular = 0.6f, parentMatrix = headMat)

        // --- LIP-SYNCED MOUTH & JAW ---
        val actionMouth = when (activeAction) {
            CatAction.LAUGH -> 0.55f + abs(sin(t * 14f)) * 0.35f
            CatAction.EAT, CatAction.DRINK -> 0.45f + sin(t * 12f) * 0.35f
            CatAction.POKE -> 0.50f
            CatAction.TALK, CatAction.MIMIC -> sceneState.mouthOpen
            else -> sceneState.mouthOpen
        }.coerceIn(0f, 1f)

        // Upper muzzle puffs
        drawPart(sphere, tx = -0.055f, ty = -0.105f, tz = 0.40f, sx = 0.075f, sy = 0.055f, sz = 0.065f, color = furSecondary, parentMatrix = headMat)
        drawPart(sphere, tx = 0.055f, ty = -0.105f, tz = 0.40f, sx = 0.075f, sy = 0.055f, sz = 0.065f, color = furSecondary, parentMatrix = headMat)

        // Mouth cavity + tongue + moving lower jaw
        if (actionMouth > 0.04f) {
            drawPart(sphere, ty = -0.145f - actionMouth * 0.03f, tz = 0.385f, sx = 0.085f, sy = 0.03f + actionMouth * 0.08f, sz = 0.05f, color = floatArrayOf(0.45f, 0.09f, 0.16f), parentMatrix = headMat)
            drawPart(sphere, ty = -0.17f - actionMouth * 0.045f, tz = 0.405f, sx = 0.055f, sy = 0.025f, sz = 0.04f, color = floatArrayOf(1.0f, 0.48f, 0.58f), parentMatrix = headMat)
        }
        drawPart(sphere, ty = -0.175f - actionMouth * 0.075f, tz = 0.37f, sx = 0.095f, sy = 0.05f, sz = 0.075f, color = furSecondary, parentMatrix = headMat)

        // Whiskers (3 per side)
        for (side in floatArrayOf(-1f, 1f)) {
            for (w in -1..1) {
                drawPart(
                    cylinder,
                    tx = side * 0.29f, ty = -0.09f + w * 0.035f, tz = 0.35f,
                    rz = 90f + side * (w * 11f),
                    sx = 0.008f, sy = 0.24f, sz = 0.008f,
                    color = floatArrayOf(0.98f, 0.98f, 0.98f),
                    parentMatrix = headMat,
                )
            }
        }

        // --- GLASSES ---
        if (glassItem != null && glassItem.styleKey != "none") {
            val gCol = glassItem.primaryColorRgb
            val lensCol = glassItem.secondaryColorRgb
            drawPart(box, ty = 0.08f, tz = 0.43f, sx = 0.11f, sy = 0.022f, sz = 0.025f, color = gCol, specular = 0.8f, parentMatrix = headMat)
            for (side in floatArrayOf(-1f, 1f)) {
                drawPart(torus, tx = side * 0.18f, ty = 0.07f, tz = 0.435f, rx = 90f, sx = 0.11f, sy = 0.11f, sz = 0.11f, color = gCol, specular = 0.8f, parentMatrix = headMat)
                drawPart(cylinder, tx = side * 0.18f, ty = 0.07f, tz = 0.432f, rx = 90f, sx = 0.095f, sy = 0.02f, sz = 0.095f, color = lensCol, alpha = 0.65f, specular = 0.9f, parentMatrix = headMat)
            }
        }

        // --- HATS ---
        if (hatItem != null && hatItem.styleKey != "none") {
            when (hatItem.id) {
                "hat_crown" -> {
                    drawPart(cylinder, ty = 0.42f, tz = 0.03f, sx = 0.20f, sy = 0.10f, sz = 0.20f, color = hatItem.primaryColorRgb, specular = 0.9f, parentMatrix = headMat)
                    for (p in 0..3) {
                        val a = p * 90f * (PI.toFloat() / 180f)
                        drawPart(cone, tx = cos(a) * 0.14f, ty = 0.52f, tz = 0.03f + sin(a) * 0.14f, sx = 0.055f, sy = 0.13f, sz = 0.055f, color = hatItem.primaryColorRgb, specular = 0.9f, parentMatrix = headMat)
                    }
                    drawPart(sphere, ty = 0.44f, tz = 0.22f, sx = 0.045f, sy = 0.045f, sz = 0.04f, color = hatItem.secondaryColorRgb, emission = 0.45f, parentMatrix = headMat)
                }
                "hat_wizard" -> {
                    drawPart(cylinder, ty = 0.39f, tz = 0.02f, sx = 0.36f, sy = 0.04f, sz = 0.36f, color = hatItem.primaryColorRgb, parentMatrix = headMat)
                    drawPart(cone, ty = 0.66f, tz = 0.0f, rz = -8f, sx = 0.24f, sy = 0.52f, sz = 0.24f, color = hatItem.primaryColorRgb, parentMatrix = headMat)
                    drawPart(sphere, tx = 0.08f, ty = 0.92f, tz = 0.0f, sx = 0.06f, sy = 0.06f, sz = 0.06f, color = hatItem.secondaryColorRgb, emission = 0.6f, parentMatrix = headMat)
                }
                "hat_cap" -> {
                    drawPart(sphere, ty = 0.34f, tz = 0.0f, sx = 0.33f, sy = 0.20f, sz = 0.33f, color = hatItem.primaryColorRgb, parentMatrix = headMat)
                    drawPart(cylinder, ty = 0.30f, tz = 0.28f, rx = 10f, sx = 0.26f, sy = 0.03f, sz = 0.22f, color = hatItem.secondaryColorRgb, parentMatrix = headMat)
                }
                else -> {
                    // Cozy beanie
                    drawPart(sphere, ty = 0.35f, tz = 0.0f, sx = 0.34f, sy = 0.24f, sz = 0.34f, color = hatItem.primaryColorRgb, parentMatrix = headMat)
                    drawPart(sphere, ty = 0.58f, tz = 0.0f, sx = 0.09f, sy = 0.09f, sz = 0.09f, color = hatItem.secondaryColorRgb, parentMatrix = headMat)
                }
            }
        }
    }

    private fun renderEffectsAndProps(stats: CatStatsUi, t: Float, now: Long) {
        val elapsed = (now - sceneState.actionStartedMs) / 1000f
        if (elapsed > 3.5f && sceneState.action !in listOf(CatAction.SLEEP, CatAction.DANCE, CatAction.WALK, CatAction.TALK, CatAction.MIMIC)) {
            if (sceneState.action != CatAction.IDLE) {
                sceneState.action = CatAction.IDLE
                sceneState.expression = CatExpression.HAPPY
            }
        }

        val countScale = stats.graphicsQuality.particleMultiplier
        val maxParticles = (8 * countScale).toInt().coerceAtLeast(3)

        when {
            stats.isSleeping || sceneState.action == CatAction.SLEEP -> {
                // Floating dreamy sleep spheres
                for (i in 0 until maxParticles) {
                    val phase = (t * 0.7f + i * 0.45f) % 2.0f
                    drawPart(
                        sphere,
                        tx = 0.35f + sin(t * 2f + i) * 0.12f,
                        ty = 1.45f + phase * 0.55f,
                        tz = 0.2f,
                        sx = 0.055f, sy = 0.055f, sz = 0.055f,
                        color = floatArrayOf(0.66f, 0.78f, 1.0f),
                        alpha = (1f - phase / 2.0f).coerceIn(0f, 0.85f),
                        emission = 0.5f,
                    )
                }
            }
            sceneState.action == CatAction.BATH || stats.currentRoom == RoomType.BATHROOM && sceneState.action == CatAction.BRUSH -> {
                for (i in 0 until maxParticles) {
                    val phase = (t * 0.9f + i * 0.37f) % 2.0f
                    drawPart(
                        sphere,
                        tx = cos(i * 1.9f + t) * 0.75f,
                        ty = 0.25f + phase * 0.95f,
                        tz = sin(i * 1.7f) * 0.55f,
                        sx = 0.09f, sy = 0.09f, sz = 0.09f,
                        color = floatArrayOf(0.76f, 0.96f, 1.0f),
                        alpha = 0.58f,
                        specular = 0.95f,
                        emission = 0.25f,
                    )
                }
            }
            sceneState.action == CatAction.PET_HEAD || sceneState.action == CatAction.PET_BELLY -> {
                for (i in 0 until maxParticles) {
                    val phase = (t * 1.1f + i * 0.42f) % 1.6f
                    drawPart(
                        sphere,
                        tx = sin(i * 2.1f) * 0.55f,
                        ty = 1.25f + phase * 0.65f,
                        tz = 0.35f,
                        sx = 0.06f, sy = 0.07f, sz = 0.04f,
                        color = floatArrayOf(1.0f, 0.34f, 0.54f),
                        alpha = (1f - phase / 1.6f).coerceIn(0f, 0.9f),
                        emission = 0.45f,
                    )
                }
            }
            sceneState.action == CatAction.DANCE || sceneState.action == CatAction.LAUGH -> {
                for (i in 0 until maxParticles) {
                    val phase = (t * 1.3f + i * 0.5f) % 1.8f
                    drawPart(
                        sphere,
                        tx = cos(t * 2.5f + i) * 0.85f,
                        ty = 0.85f + phase * 0.6f,
                        tz = sin(t * 2.5f + i) * 0.45f,
                        sx = 0.055f, sy = 0.055f, sz = 0.055f,
                        color = floatArrayOf(1.0f, 0.82f, 0.22f),
                        alpha = (1f - phase / 1.8f).coerceIn(0f, 0.9f),
                        emission = 0.65f,
                    )
                }
            }
        }
    }
}
