package com.example.render3d

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import kotlin.math.abs

enum class CatTouchZone {
    HEAD,
    BELLY,
    POKE,
}

@SuppressLint("ClickableViewAccessibility")
@Composable
fun Cat3DViewport(
    sceneState: CatSceneState,
    onTouchZone: (CatTouchZone) -> Unit,
    modifier: Modifier = Modifier,
) {
    val glHolder = remember { arrayOfNulls<GLSurfaceView>(1) }

    DisposableEffect(Unit) {
        onDispose {
            glHolder[0]?.onPause()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx: Context ->
            var downX = 0f
            var downY = 0f
            var lastX = 0f
            var lastY = 0f
            var movedDist = 0f

            GLSurfaceView(ctx).apply {
                setEGLContextClientVersion(2)
                preserveEGLContextOnPause = true
                setRenderer(RoomAndCatRenderer(sceneState))
                renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY

                setOnTouchListener { view, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            downX = event.x
                            downY = event.y
                            lastX = event.x
                            lastY = event.y
                            movedDist = 0f
                            true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val dx = event.x - lastX
                            val dy = event.y - lastY
                            movedDist += abs(dx) + abs(dy)
                            sceneState.userYawOffsetDeg = (sceneState.userYawOffsetDeg + dx * 0.22f).coerceIn(-65f, 65f)
                            sceneState.userPitchOffsetDeg = (sceneState.userPitchOffsetDeg + dy * 0.10f).coerceIn(-12f, 22f)
                            lastX = event.x
                            lastY = event.y
                            true
                        }
                        MotionEvent.ACTION_UP -> {
                            if (movedDist < 24f && view.width > 0 && view.height > 0) {
                                val nx = event.x / view.width.toFloat()
                                val ny = event.y / view.height.toFloat()
                                // Center column hit-test mapped to 3D cat projection
                                val inCenterX = nx in 0.25f..0.75f
                                if (inCenterX) {
                                    when {
                                        ny in 0.22f..0.44f -> onTouchZone(CatTouchZone.HEAD)
                                        ny in 0.44f..0.64f -> onTouchZone(CatTouchZone.BELLY)
                                        ny in 0.64f..0.82f -> onTouchZone(CatTouchZone.POKE)
                                    }
                                }
                            }
                            true
                        }
                        else -> false
                    }
                }
                glHolder[0] = this
            }
        },
        update = { glView ->
            glHolder[0] = glView
        },
    )
}
