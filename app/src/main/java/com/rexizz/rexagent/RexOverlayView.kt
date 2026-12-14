package com.rexizz.rexagent

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.view.View

class RexOverlayView(context: Context) : View(context) {

    private var cursorX = 540f
    private var cursorY = 960f
    private var gestureState = GestureState.SEARCHING
    private var handDetected = false

    private var rippleStartTime = 0L
    private var rippleX = 0f
    private var rippleY = 0f
    private var rippleColor = Color.parseColor("#00FF9D")

    private val pillRect = RectF()

    private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 5f
    }

    private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val ripplePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4.5f
    }

    private val hudBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(185, 10, 16, 28)
        style = Paint.Style.FILL
    }

    private val hudBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
    }

    private val hudTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 30f
        isFakeBoldText = true
    }

    fun updateHandState(state: HandFrameState, screenW: Int, screenH: Int) {
        cursorX = state.normX * screenW
        cursorY = state.normY * screenH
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
        postInvalidate()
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

        val label = when (gestureState) {
            GestureState.SEARCHING -> "REX • SHOW HAND"
            GestureState.TRACKING -> "REX • TRACKING"
            GestureState.PINCH_HOLD -> "REX • PINCH"
            GestureState.TAP -> "REX • TAP!"
            GestureState.SWIPE -> "REX • SWIPE!"
            GestureState.BACK -> "REX • BACK!"
        }
        val textW = hudTextPaint.measureText(label)
        val pillW = textW + 52f
        val pillLeft = (width - pillW) / 2f
        pillRect.set(pillLeft, 96f, pillLeft + pillW, 156f)
        hudBorderPaint.color = accentColor
        canvas.drawRoundRect(pillRect, 30f, 30f, hudBgPaint)
        canvas.drawRoundRect(pillRect, 30f, 30f, hudBorderPaint)
        canvas.drawText(label, pillLeft + 26f, 137f, hudTextPaint)

        val now = SystemClock.uptimeMillis()
        val rippleElapsed = now - rippleStartTime
        if (rippleStartTime > 0L && rippleElapsed in 0..380) {
            val progress = rippleElapsed / 380f
            ripplePaint.color = rippleColor
            ripplePaint.alpha = ((1f - progress) * 220).toInt()
            canvas.drawCircle(rippleX, rippleY, 30f + progress * 80f, ripplePaint)
            postInvalidateOnAnimation()
        }

        if (!handDetected) return

        haloPaint.color = accentColor
        haloPaint.alpha = 55
        canvas.drawCircle(cursorX, cursorY, 34f, haloPaint)

        ringPaint.color = accentColor
        ringPaint.alpha = 230
        canvas.drawCircle(cursorX, cursorY, 26f, ringPaint)

        corePaint.color = accentColor
        canvas.drawCircle(cursorX, cursorY, 10f, corePaint)
    }
}
