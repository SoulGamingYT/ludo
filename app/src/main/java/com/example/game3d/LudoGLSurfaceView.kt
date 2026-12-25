package com.example.game3d

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.ViewConfiguration
import kotlin.math.hypot

/** Touch-enabled GLSurfaceView hosting the 3D Ludo engine with drag-orbit, pinch-zoom, and raycast tap picking. */
@SuppressLint("ViewConstructor")
class LudoGLSurfaceView(
    context: Context,
    val ludoRenderer: LudoRenderer,
) : GLSurfaceView(context) {

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var isDragging = false
    private var isScaling = false

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                isScaling = true
                return true
            }

            override fun onScale(detector: ScaleGestureDetector): Boolean {
                ludoRenderer.zoomBy(detector.scaleFactor)
                return true
            }

            override fun onScaleEnd(detector: ScaleGestureDetector) {
                isScaling = false
            }
        },
    )

    init {
        setEGLContextClientVersion(2)
        preserveEGLContextOnPause = true
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        setRenderer(ludoRenderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                lastX = event.x
                lastY = event.y
                isDragging = false
            }

            MotionEvent.ACTION_MOVE -> {
                if (!isScaling && event.pointerCount == 1) {
                    val dx = event.x - lastX
                    val dy = event.y - lastY
                    val total = hypot(event.x - downX, event.y - downY)
                    if (total > touchSlop) isDragging = true
                    if (isDragging) {
                        queueEvent { ludoRenderer.orbitBy(dx, dy) }
                    }
                    lastX = event.x
                    lastY = event.y
                }
            }

            MotionEvent.ACTION_UP -> {
                if (!isDragging && !isScaling) {
                    val tapX = event.x
                    val tapY = event.y
                    queueEvent { ludoRenderer.handleTap(tapX, tapY) }
                }
                isDragging = false
            }
        }
        return true
    }
}
