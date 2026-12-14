package com.rexizz.rexagent

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var camStatus: TextView
    private lateinit var overlayStatus: TextView
    private lateinit var accStatus: TextView
    private lateinit var launchBtn: Button

    private val cameraLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshPermissionsUI()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUI()
    }

    override fun onResume() {
        super.onResume()
        refreshPermissionsUI()
    }

    private fun buildUI() {
        val rootScroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#070B12"))
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(52, 72, 52, 72)
        }

        val title = TextView(this).apply {
            text = "REX AGENT"
            textSize = 30f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(Color.parseColor("#00E5FF"))
        }

        val subtitle = TextView(this).apply {
            text = "Touchless 3D Hand Control Over Any App"
            textSize = 15f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, 8, 0, 36)
        }

        container.addView(title)
        container.addView(subtitle)

        // Permission cards
        val (camCard, camStat) = createPermissionCard(
            "1. Camera Access",
            "Reads your hand gestures via front camera"
        ) {
            val perms = mutableListOf(Manifest.permission.CAMERA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                perms.add(Manifest.permission.POST_NOTIFICATIONS)
            }
            cameraLauncher.launch(perms.toTypedArray())
        }
        camStatus = camStat
        container.addView(camCard)

        val (ovCard, ovStat) = createPermissionCard(
            "2. Display Over Other Apps",
            "Shows the floating 3D cursor on top of any app"
        ) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }
        overlayStatus = ovStat
        container.addView(ovCard)

        val (accCard, accStat) = createPermissionCard(
            "3. Accessibility Service",
            "Lets Rex Agent tap, scroll, and go back for you"
        ) {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        accStatus = accStat
        container.addView(accCard)

        // Sensitivity slider
        val prefs = getSharedPreferences("rex_prefs", Context.MODE_PRIVATE)
        val savedSens = prefs.getFloat("sensitivity", 1.35f)

        val sensLabel = TextView(this).apply {
            text = "Cursor Reach Sensitivity: ${"%.2f".format(savedSens)}x"
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(0, 24, 0, 8)
        }
        val seekBar = SeekBar(this).apply {
            max = 150
            progress = ((savedSens - 1.0f) * 100).toInt().coerceIn(0, 150)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val v = 1.0f + p / 100f
                    sensLabel.text = "Cursor Reach Sensitivity: ${"%.2f".format(v)}x"
                    prefs.edit().putFloat("sensitivity", v).apply()
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        container.addView(sensLabel)
        container.addView(seekBar)

        // Launch button
        launchBtn = Button(this).apply {
            text = "START REX AGENT"
            textSize = 16f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(Color.parseColor("#04131C"))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#00E5FF"))
                cornerRadius = 28f
            }
            setPadding(32, 32, 32, 32)
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 36
                bottomMargin = 36
            }
            layoutParams = lp
            setOnClickListener { toggleAgent() }
        }
        container.addView(launchBtn)

        // Gesture Guide Card
        val guideCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(36, 32, 36, 32)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0F172A"))
                cornerRadius = 28f
                setStroke(2, Color.parseColor("#1E293B"))
            }
        }
        val guideTitle = TextView(this).apply {
            text = "GESTURE CONTROLS"
            textSize = 14f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(Color.parseColor("#00FF9D"))
            setPadding(0, 0, 0, 14)
        }
        val guideBody = TextView(this).apply {
            text = "• Point Index Finger — Move 3D cursor\n" +
                   "• Quick Pinch (Thumb + Index) — Tap\n" +
                   "• Pinch + Drag — Scroll / Swipe\n" +
                   "• Peace Sign (Hold 0.6s) — Go Back"
            textSize = 14f
            setLineSpacing(10f, 1.15f)
            setTextColor(Color.parseColor("#CBD5E1"))
        }
        guideCard.addView(guideTitle)
        guideCard.addView(guideBody)
        container.addView(guideCard)

        rootScroll.addView(container)
        setContentView(rootScroll)
    }

    private fun createPermissionCard(
        titleText: String,
        descText: String,
        onClick: () -> Unit
    ): Pair<LinearLayout, TextView> {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(32, 28, 32, 28)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#0F172A"))
                cornerRadius = 24f
                setStroke(2, Color.parseColor("#1E293B"))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = 20
            }
            setOnClickListener { onClick() }
        }

        val textCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val title = TextView(this).apply {
            text = titleText
            textSize = 15f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(Color.WHITE)
        }
        val desc = TextView(this).apply {
            text = descText
            textSize = 12.5f
            setTextColor(Color.parseColor("#94A3B8"))
            setPadding(0, 4, 12, 0)
        }
        textCol.addView(title)
        textCol.addView(desc)

        val status = TextView(this).apply {
            text = "REQUIRED"
            textSize = 12f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setTextColor(Color.parseColor("#FFB300"))
        }

        card.addView(textCol)
        card.addView(status)
        return Pair(card, status)
    }

    private fun hasCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

    private fun hasOverlayPermission(): Boolean =
        Settings.canDrawOverlays(this)

    private fun refreshPermissionsUI() {
        val camOk = hasCameraPermission()
        val ovOk = hasOverlayPermission()
        val accOk = RexAccessibilityService.isConnected()

        camStatus.text = if (camOk) "GRANTED" else "TAP TO ALLOW"
        camStatus.setTextColor(Color.parseColor(if (camOk) "#00FF9D" else "#FFB300"))

        overlayStatus.text = if (ovOk) "GRANTED" else "TAP TO ALLOW"
        overlayStatus.setTextColor(Color.parseColor(if (ovOk) "#00FF9D" else "#FFB300"))

        accStatus.text = if (accOk) "ACTIVE" else "TAP TO ENABLE"
        accStatus.setTextColor(Color.parseColor(if (accOk) "#00FF9D" else "#FFB300"))

        if (RexOverlayService.isRunning) {
            launchBtn.text = "STOP REX AGENT"
            (launchBtn.background as GradientDrawable).setColor(Color.parseColor("#FF4081"))
        } else {
            launchBtn.text = "START REX AGENT"
            (launchBtn.background as GradientDrawable).setColor(Color.parseColor("#00E5FF"))
        }
    }

    private fun toggleAgent() {
        if (RexOverlayService.isRunning) {
            stopService(Intent(this, RexOverlayService::class.java))
            launchBtn.postDelayed({ refreshPermissionsUI() }, 200)
            return
        }

        if (!hasCameraPermission() || !hasOverlayPermission()) {
            Toast.makeText(
                this,
                "Please grant Camera and Display Over Other Apps first",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        if (!RexAccessibilityService.isConnected()) {
            Toast.makeText(
                this,
                "Tip: Enable Accessibility Service so gestures can tap other apps",
                Toast.LENGTH_LONG
            ).show()
        }

        val intent = Intent(this, RexOverlayService::class.java)
        ContextCompat.startForegroundService(this, intent)
        launchBtn.postDelayed({ refreshPermissionsUI() }, 250)
    }
}
