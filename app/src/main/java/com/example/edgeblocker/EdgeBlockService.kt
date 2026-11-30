package com.example.edgeblocker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.core.app.NotificationCompat

class EdgeBlockService : Service() {

    private lateinit var windowManager: WindowManager
    private var leftView: View? = null
    private var rightView: View? = null

    companion object {
        var isRunning = false
        const val ACTION_REFRESH = "com.example.edgeblocker.REFRESH"
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        startForegroundNotification()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        initOverlays()
        applySettingsAndOrientation()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_REFRESH) {
            applySettingsAndOrientation()
        }
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applySettingsAndOrientation()
    }

    private fun startForegroundNotification() {
        val channelId = "edge_block_channel"
        val channel = NotificationChannel(
            channelId,
            "Edge Blocker",
            NotificationManager.IMPORTANCE_LOW
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("EdgeBlocker faol")
            .setContentText("O'yin vaqtida chetki sensorlar himoyalangan")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setOngoing(true)
            .build()

        startForeground(1, notification)
    }

    private fun initOverlays() {
        leftView = View(this).apply {
            setOnTouchListener { _, _ -> true }
        }
        rightView = View(this).apply {
            setOnTouchListener { _, _ -> true }
        }
        windowManager.addView(leftView, createLayoutParams(Gravity.START, 55))
        windowManager.addView(rightView, createLayoutParams(Gravity.END, 55))
    }

    private fun applySettingsAndOrientation() {
        val prefs = getSharedPreferences("edge_prefs", Context.MODE_PRIVATE)
        val leftWidth = prefs.getInt("left_width", 55)
        val rightWidth = prefs.getInt("right_width", 55)
        val showTint = prefs.getBoolean("show_tint", true)
        val landscapeOnly = prefs.getBoolean("landscape_only", true)

        val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val shouldBlock = !landscapeOnly || isLandscape

        leftView?.let { view ->
            if (!shouldBlock || leftWidth <= 0) {
                view.visibility = View.GONE
            } else {
                view.visibility = View.VISIBLE
                view.background = createEdgeDrawable(isLeft = true, showTint = showTint)
                windowManager.updateViewLayout(view, createLayoutParams(Gravity.START, leftWidth))
            }
        }

        rightView?.let { view ->
            if (!shouldBlock || rightWidth <= 0) {
                view.visibility = View.GONE
            } else {
                view.visibility = View.VISIBLE
                view.background = createEdgeDrawable(isLeft = false, showTint = showTint)
                windowManager.updateViewLayout(view, createLayoutParams(Gravity.END, rightWidth))
            }
        }
    }

    private fun createEdgeDrawable(isLeft: Boolean, showTint: Boolean): GradientDrawable {
        if (!showTint) {
            return GradientDrawable().apply {
                setColor(Color.TRANSPARENT)
            }
        }
        val colors = if (isLeft) {
            intArrayOf(Color.argb(95, 0, 229, 255), Color.argb(20, 0, 229, 255))
        } else {
            intArrayOf(Color.argb(20, 0, 229, 255), Color.argb(95, 0, 229, 255))
        }
        return GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, colors)
    }

    private fun createLayoutParams(gravity: Int, widthPx: Int): WindowManager.LayoutParams {
        val params = WindowManager.LayoutParams(
            widthPx.coerceAtLeast(1),
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = gravity
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        return params
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        leftView?.let { runCatching { windowManager.removeView(it) } }
        rightView?.let { runCatching { windowManager.removeView(it) } }
    }
}
