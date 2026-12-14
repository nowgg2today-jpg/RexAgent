package com.rexizz.rexagent

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.os.SystemClock
import android.util.Log
import androidx.camera.core.ImageProxy
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarker
import com.google.mediapipe.tasks.vision.handlandmarker.HandLandmarkerResult
import kotlin.math.hypot

enum class GestureState {
    SEARCHING,
    TRACKING,
    PINCH_HOLD,
    TAP,
    SWIPE,
    BACK
}

data class HandFrameState(
    val normX: Float,
    val normY: Float,
    val normZ: Float,
    val tiltX: Float,
    val tiltY: Float,
    val gesture: GestureState,
    val handDetected: Boolean
)

class HandGestureEngine(
    context: Context,
    private val sensitivity: Float,
    private val onState: (HandFrameState) -> Unit,
    private val onTap: (normX: Float, normY: Float) -> Unit,
    private val onSwipe: (startX: Float, startY: Float, endX: Float, endY: Float) -> Unit,
    private val onBack: () -> Unit
) {
    private var landmarker: HandLandmarker? = null

    private var smoothX = 0.5f
    private var smoothY = 0.5f
    private var smoothZ = 0f
    private var hasInitialized = false

    private var isPinching = false
    private var pinchStartTime = 0L
    private var pinchStartX = 0.5f
    private var pinchStartY = 0.5f
    private var swipeTriggeredThisPinch = false

    private var peaceStartTime = 0L
    private var lastBackTime = 0L
    private var lastActionTime = 0L

    init {
        try {
            val baseOptions = BaseOptions.builder()
                .setModelAssetPath("hand_landmarker.task")
                .setDelegate(Delegate.CPU)
                .build()

            val options = HandLandmarker.HandLandmarkerOptions.builder()
                .setBaseOptions(baseOptions)
                .setRunningMode(RunningMode.LIVE_STREAM)
                .setNumHands(1)
                .setMinHandDetectionConfidence(0.5f)
                .setMinHandPresenceConfidence(0.5f)
                .setMinTrackingConfidence(0.5f)
                .setResultListener { result, _ -> processResult(result) }
                .setErrorListener { err -> Log.e("RexAgent", "MediaPipe error: ${err.message}") }
                .build()

            landmarker = HandLandmarker.createFromOptions(context, options)
        } catch (e: Exception) {
            Log.e("RexAgent", "Failed to initialize HandLandmarker", e)
        }
    }

    fun analyzeImage(imageProxy: ImageProxy) {
        val currentLandmarker = landmarker
        if (currentLandmarker == null) {
            imageProxy.close()
            return
        }

        try {
            val bitmap = imageProxy.toBitmap()
            val matrix = Matrix().apply {
                postRotate(imageProxy.imageInfo.rotationDegrees.toFloat())
                // Mirror front camera horizontally so moving right moves cursor right
                postScale(-1f, 1f, bitmap.width / 2f, bitmap.height / 2f)
            }
            val rotated = Bitmap.createBitmap(
                bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true
            )
            val mpImage = BitmapImageBuilder(rotated).build()
            currentLandmarker.detectAsync(mpImage, SystemClock.uptimeMillis())
        } catch (e: Exception) {
            Log.e("RexAgent", "Frame analysis error", e)
        } finally {
            imageProxy.close()
        }
    }

    private fun processResult(result: HandLandmarkerResult) {
        val landmarksList = result.landmarks()
        if (landmarksList.isEmpty()) {
            isPinching = false
            peaceStartTime = 0L
            onState(
                HandFrameState(
                    normX = smoothX,
                    normY = smoothY,
                    normZ = smoothZ,
                    tiltX = 0f,
                    tiltY = 0f,
                    gesture = GestureState.SEARCHING,
                    handDetected = false
                )
            )
            return
        }

        val lm = landmarksList[0]
        val wrist = lm[0]
        val thumbTip = lm[4]
        val indexMcp = lm[5]
        val indexTip = lm[8]
        val middlePip = lm[10]
        val middleTip = lm[12]
        val ringPip = lm[14]
        val ringTip = lm[16]
        val pinkyPip = lm[18]
        val pinkyTip = lm[20]

        // Apply sensitivity scaling around center (0.5, 0.5) so user can reach edges easily
        val rawX = ((indexTip.x() - 0.5f) * sensitivity + 0.5f).coerceIn(0.02f, 0.98f)
        val rawY = ((indexTip.y() - 0.5f) * sensitivity + 0.5f).coerceIn(0.02f, 0.98f)
        val rawZ = indexTip.z()

        val alpha = 0.34f
        if (!hasInitialized) {
            smoothX = rawX
            smoothY = rawY
            smoothZ = rawZ
            hasInitialized = true
        } else {
            smoothX += alpha * (rawX - smoothX)
            smoothY += alpha * (rawY - smoothY)
            smoothZ += alpha * (rawZ - smoothZ)
        }

        // 3D tilt angles derived from hand geometry
        val tiltX = ((wrist.y() - indexMcp.y()) * 90f).coerceIn(-35f, 35f)
        val tiltY = ((indexTip.x() - wrist.x()) * 90f).coerceIn(-35f, 35f)

        val now = SystemClock.uptimeMillis()
        val pinchDist = hypot(
            (thumbTip.x() - indexTip.x()).toDouble(),
            (thumbTip.y() - indexTip.y()).toDouble()
        ).toFloat()

        // Detect two-finger "Peace" sign for Back navigation
        val indexUp = indexTip.y() < indexMcp.y()
        val middleUp = middleTip.y() < middlePip.y()
        val ringDown = ringTip.y() > ringPip.y()
        val pinkyDown = pinkyTip.y() > pinkyPip.y()
        val isPeaceSign = indexUp && middleUp && ringDown && pinkyDown && pinchDist > 0.08f

        var currentGesture = GestureState.TRACKING

        if (isPeaceSign) {
            if (peaceStartTime == 0L) {
                peaceStartTime = now
            } else if (now - peaceStartTime > 650L && now - lastBackTime > 1200L) {
                lastBackTime = now
                peaceStartTime = 0L
                currentGesture = GestureState.BACK
                onBack()
            }
        } else {
            peaceStartTime = 0L
        }

        if (pinchDist < 0.058f) {
            if (!isPinching) {
                isPinching = true
                pinchStartTime = now
                pinchStartX = smoothX
                pinchStartY = smoothY
                swipeTriggeredThisPinch = false
                currentGesture = GestureState.PINCH_HOLD
            } else {
                val dragDist = hypot(
                    (smoothX - pinchStartX).toDouble(),
                    (smoothY - pinchStartY).toDouble()
                ).toFloat()
                if (dragDist > 0.12f && !swipeTriggeredThisPinch && now - lastActionTime > 350L) {
                    swipeTriggeredThisPinch = true
                    lastActionTime = now
                    currentGesture = GestureState.SWIPE
                    onSwipe(pinchStartX, pinchStartY, smoothX, smoothY)
                } else {
                    currentGesture = GestureState.PINCH_HOLD
                }
            }
        } else {
            if (isPinching) {
                val holdDuration = now - pinchStartTime
                if (!swipeTriggeredThisPinch && holdDuration < 450L && now - lastActionTime > 280L) {
                    lastActionTime = now
                    currentGesture = GestureState.TAP
                    onTap(smoothX, smoothY)
                }
                isPinching = false
            }
        }

        onState(
            HandFrameState(
                normX = smoothX,
                normY = smoothY,
                normZ = smoothZ,
                tiltX = tiltX,
                tiltY = tiltY,
                gesture = currentGesture,
                handDetected = true
            )
        )
    }

    fun close() {
        landmarker?.close()
        landmarker = null
    }
}
