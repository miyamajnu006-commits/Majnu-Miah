package com.example.engine

import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView

class GameSurfaceView(
    context: Context,
    val renderer: CityRenderer,
) : GLSurfaceView(context) {

    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var activePointerId = MotionEvent.INVALID_POINTER_ID

    init {
        setEGLContextClientVersion(3)
        preserveEGLContextOnPause = true
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                activePointerId = event.getPointerId(0)
                lastTouchX = event.x
                lastTouchY = event.y
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val idx = event.findPointerIndex(activePointerId)
                if (idx >= 0) {
                    val nx = event.getX(idx)
                    val ny = event.getY(idx)
                    val dx = nx - lastTouchX
                    val dy = ny - lastTouchY
                    lastTouchX = nx
                    lastTouchY = ny
                    renderer.cameraYawOffsetDeg = PhysicsEngine.normalizeAngleDeg(
                        renderer.cameraYawOffsetDeg + dx * 0.24f
                    )
                    renderer.cameraPitchDeg = (renderer.cameraPitchDeg + dy * 0.14f).coerceIn(6f, 45f)
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                activePointerId = MotionEvent.INVALID_POINTER_ID
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}

@Composable
fun LosSantoshViewport(
    renderer: CityRenderer,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val surfaceView = remember(renderer) {
        GameSurfaceView(context, renderer)
    }

    DisposableEffect(surfaceView) {
        surfaceView.onResume()
        onDispose {
            surfaceView.onPause()
        }
    }

    AndroidView(
        factory = { surfaceView },
        modifier = modifier,
    )
}
