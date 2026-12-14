package com.rexizz.rexagent

import android.content.Context
import android.graphics.Camera
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.SystemClock
import android.view.View
import kotlin.math.max
import kotlin.math.min

class RexOverlayView(context: Context) : View(context) {

    private var cursorX = 540f
    private var cursorY = 960f
    private var cursorZ = 0f
    private var tiltX = 0f
    private var tiltY = 0f
    private var gestureState = GestureState.SEARCHING
    private var handDetected = false

    private var rippleStartTime = 0L
    private var rippleX = 0f
    private var rippleY = 0f
    private var rippleColor = Color.parseColor("#00FF9D")

    private var spinAngle = 0f
    private val camera3D = Camera()
    private val matrix3D = Matrix()

    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
    }

    private val dashRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
    }

    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 5f
    }

    private val hudBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(190, 10, 16, 28)
        style = Paint.Style.FILL
    }

    private val hudBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
    }

    private val hudTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 32f
        isFakeBoldText = true
    }

    fun updateHandState(state: HandFrameState, screenW: Int, screenH: Int) {
        cursorX = state.normX * screenW
        cursorY = state.normY * screenH
        cursorZ = state.normZ
        tiltX = state.tiltX
        tiltY = state.tiltY
        gestureState = state.gesture
        handDetected = state.handDetected

        if (state.gesture == GestureState.TAP || state.gesture == GestureState.SWIPE || state.gesture == GestureState.BACK) {
            rippleStartTime = SystemClock.uptimeMillis()
            rippleX = cursorX
            rippleY = cursorY
            rippleColor = when (state.gesture) {
                GestureState.TAP -> Color.parseColor("#00FF9D")
                GestureState.SWIPE -> Color.parseColor("#FFB300")
                GestureState.BACK -> Color.parseColor("#FF4081")
                else -> Color.parseColor("#00E5FF")
            }
        }
        postInvalidateOnAnimation()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val accentColor = when (gestureState) {
            GestureState.SEARCHING -> Color.parseColor("#64748B")
            GestureState.TRACKING -> Color.parseColor("#00E5FF")
            GestureState.PINCH_HOLD -> Color.parseColor("#38BDF8")
            GestureState.TAP -> Color.parseColor("#00FF9D")
            GestureState.SWIPE -> Color.parseColor("#FFB300")
            GestureState.BACK -> Color.parseColor("#FF4081")
        }

        // Top-center compact status pill
        val label = when (gestureState) {
            GestureState.SEARCHING -> "REX • SHOW HAND"
            GestureState.TRACKING -> "REX • TRACKING"
            GestureState.PINCH_HOLD -> "REX • PINCH"
            GestureState.TAP -> "REX • TAP!"
            GestureState.SWIPE -> "REX • SWIPE!"
            GestureState.BACK -> "REX • BACK!"
        }
        val textW = hudTextPaint.measureText(label)
        val pillW = textW + 56f
        val pillH = 64f
        val pillLeft = (width - pillW) / 2f
        val pillTop = 100f
        val pillRect = RectF(pillLeft, pillTop, pillLeft + pillW, pillTop + pillH)
        hudBorderPaint.color = accentColor
        canvas.drawRoundRect(pillRect, 32f, 32f, hudBgPaint)
        canvas.drawRoundRect(pillRect, 32f, 32f, hudBorderPaint)
        canvas.drawText(label, pillLeft + 28f, pillTop + 43f, hudTextPaint)

        // Draw expanding shockwave ripple on action
        val now = SystemClock.uptimeMillis()
        val rippleElapsed = now - rippleStartTime
        if (rippleStartTime > 0L && rippleElapsed in 0..420) {
            val progress = rippleElapsed / 420f
            ripplePaint.color = rippleColor
            ripplePaint.alpha = ((1f - progress) * 230).toInt()
            canvas.drawCircle(rippleX, rippleY, 34f + progress * 90f, ripplePaint)
        }

        if (!handDetected) return

        // 3D depth scale from z-coordinate
        val depthScale = (1f - cursorZ * 2.5f).coerceIn(0.75f, 1.35f)
        val outerRadius = 42f * depthScale
        val innerRadius = 16f * depthScale

        spinAngle = (spinAngle + 2.4f) % 360f

        // Apply real 3D perspective tilt around cursor center
        canvas.save()
        camera3D.save()
        camera3D.rotateX(tiltX)
        camera3D.rotateY(tiltY)
        camera3D.getMatrix(matrix3D)
        camera3D.restore()

        matrix3D.preTranslate(-cursorX, -cursorY)
        matrix3D.postTranslate(cursorX, cursorY)
        canvas.concat(matrix3D)

        // Outer 3D gyro ring
        ringPaint.color = accentColor
        ringPaint.alpha = 220
        val ringRect = RectF(
            cursorX - outerRadius,
            cursorY - outerRadius,
            cursorX + outerRadius,
            cursorY + outerRadius
        )
        canvas.drawArc(ringRect, spinAngle, 120f, false, ringPaint)
        canvas.drawArc(ringRect, spinAngle + 180f, 120f, false, ringPaint)

        // Inner orbital ring
        dashRingPaint.color = Color.WHITE
        dashRingPaint.alpha = 150
        canvas.drawCircle(cursorX, cursorY, outerRadius * 0.72f, dashRingPaint)

        // 3D shaded glowing core orb
        corePaint.shader = RadialGradient(
            cursorX - innerRadius * 0.3f,
            cursorY - innerRadius * 0.3f,
            max(8f, innerRadius * 1.4f),
            intArrayOf(Color.WHITE, accentColor, Color.argb(40, 0, 229, 255)),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cursorX, cursorY, innerRadius, corePaint)

        canvas.restore()
    }
}
