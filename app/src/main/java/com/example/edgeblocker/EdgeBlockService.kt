package com.example.edgeblocker

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.google.android.material.materialswitch.MaterialSwitch
import kotlin.math.abs

class EdgeBlockService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var powerManager: PowerManager
    private var usageStatsManager: UsageStatsManager? = null

    private var leftEdgeView: View? = null
    private var rightEdgeView: View? = null

    private var floatingBtnView: FloatingActionBadgeView? = null
    private var edgeHandleView: EdgeDockHandleView? = null
    private var quickPanelView: View? = null

    private var isInSelectedGame = false
    private var isBlockingActive = false
    private var isPreviewTestActive = false
    private var lastForegroundPkg = ""

    private val handler = Handler(Looper.getMainLooper())
    private val idleDimRunnable = Runnable { applyIdleDimState() }
    private val previewStopRunnable = Runnable {
        isPreviewTestActive = false
        syncAllOverlays()
    }

    private val monitorRunnable = object : Runnable {
        override fun run() {
            checkForegroundApp()
            handler.postDelayed(this, 650)
        }
    }

    companion object {
        var isServiceRunning = false
        const val ACTION_REFRESH = "com.example.edgeblocker.ACTION_REFRESH"
        const val ACTION_TEST_PREVIEW = "com.example.edgeblocker.ACTION_TEST_PREVIEW"
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isServiceRunning = true
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        powerManager = getSystemService(POWER_SERVICE) as PowerManager
        usageStatsManager = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager

        startForegroundNotification()
        initEdgeOverlays()
        handler.post(monitorRunnable)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_REFRESH -> {
                syncAllOverlays()
            }
            ACTION_TEST_PREVIEW -> {
                isPreviewTestActive = true
                isBlockingActive = true
                syncAllOverlays()
                resetIdleTimer()
                handler.removeCallbacks(previewStopRunnable)
                handler.postDelayed(previewStopRunnable, 8000)
            }
        }
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        handler.postDelayed({ syncAllOverlays() }, 100)
    }

    private fun startForegroundNotification() {
        val channelId = "edge_block_game_guard"
        val channel = NotificationChannel(
            channelId,
            "EdgeBlocker Game Guard",
            NotificationManager.IMPORTANCE_LOW
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("EdgeBlocker o'yin nazorati faol")
            .setContentText("Tanlangan o'yinlarga kirilganda avtomatik ishga tushadi")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setOngoing(true)
            .build()

        startForeground(101, notification)
    }

    private fun checkForegroundApp() {
        if (!powerManager.isInteractive) return
        if (!PrefsHelper.hasUsageStatsPermission(this)) return

        val usm = usageStatsManager ?: return
        val now = System.currentTimeMillis()
        val events = usm.queryEvents(now - 6000, now)
        val event = UsageEvents.Event()
        var latestPkg: String? = null

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            @Suppress("DEPRECATION")
            if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
            ) {
                latestPkg = event.packageName
            }
        }

        if (!latestPkg.isNullOrEmpty() && latestPkg != lastForegroundPkg) {
            // Ignore transient system permission dialogs or our own overlay context
            if (latestPkg == "com.android.systemui" ||
                latestPkg == "com.google.android.permissioncontroller"
            ) {
                return
            }
            lastForegroundPkg = latestPkg
            val selectedGames = PrefsHelper.getSelectedGames(this)
            val nowInGame = selectedGames.contains(latestPkg)

            if (nowInGame != isInSelectedGame) {
                isInSelectedGame = nowInGame
                if (isInSelectedGame) {
                    // Entered selected game: auto-activate protection and show controller
                    isPreviewTestActive = false
                    isBlockingActive = true
                    syncAllOverlays()
                    resetIdleTimer()
                } else {
                    // Exited game: completely turn off blocker & hide floating controls
                    isBlockingActive = false
                    hideQuickPanel()
                    syncAllOverlays()
                }
            }
        }
    }

    private fun initEdgeOverlays() {
        leftEdgeView = View(this).apply {
            setOnTouchListener { _, _ -> true }
            visibility = View.GONE
        }
        rightEdgeView = View(this).apply {
            setOnTouchListener { _, _ -> true }
            visibility = View.GONE
        }
        windowManager.addView(leftEdgeView, createEdgeParams(Gravity.START, 55))
        windowManager.addView(rightEdgeView, createEdgeParams(Gravity.END, 55))
    }

    private fun syncAllOverlays() {
        val activeSession = isInSelectedGame || isPreviewTestActive

        // 1. Update Left & Right Touch-Blocking Overlays
        val leftW = PrefsHelper.getLeftWidth(this)
        val rightW = PrefsHelper.getRightWidth(this)
        val showTint = PrefsHelper.isShowTint(this)
        val baseColor = PrefsHelper.getEdgeColor(this)
        val alphaPct = PrefsHelper.getEdgeAlpha(this)

        val shouldShowBlocker = activeSession && isBlockingActive

        leftEdgeView?.let { v ->
            if (!shouldShowBlocker || leftW <= 0) {
                v.visibility = View.GONE
            } else {
                v.visibility = View.VISIBLE
                v.background = createEdgeGradient(isLeft = true, showTint, baseColor, alphaPct)
                windowManager.updateViewLayout(v, createEdgeParams(Gravity.START, leftW))
            }
        }

        rightEdgeView?.let { v ->
            if (!shouldShowBlocker || rightW <= 0) {
                v.visibility = View.GONE
            } else {
                v.visibility = View.VISIBLE
                v.background = createEdgeGradient(isLeft = false, showTint, baseColor, alphaPct)
                windowManager.updateViewLayout(v, createEdgeParams(Gravity.END, rightW))
            }
        }

        // 2. Update Floating Controller (Mode 1 vs Mode 2)
        val controllerEnabled = PrefsHelper.isControllerEnabled(this)
        if (!activeSession || !controllerEnabled) {
            removeFloatingButton()
            removeEdgeHandle()
            hideQuickPanel()
            return
        }

        val mode = PrefsHelper.getControllerMode(this)
        if (mode == PrefsHelper.MODE_FLOATING_BUTTON) {
            removeEdgeHandle()
            hideQuickPanel()
            showOrUpdateFloatingButton()
        } else {
            removeFloatingButton()
            showOrUpdateEdgeHandle()
        }
    }

    private fun createEdgeGradient(
        isLeft: Boolean,
        showTint: Boolean,
        baseColor: Int,
        alphaPct: Int
    ): GradientDrawable {
        if (!showTint) {
            return GradientDrawable().apply { setColor(Color.TRANSPARENT) }
        }
        val r = Color.red(baseColor)
        val g = Color.green(baseColor)
        val b = Color.blue(baseColor)
        val maxA = ((alphaPct.coerceIn(5, 90) / 100f) * 255).toInt()
        val minA = (maxA * 0.18f).toInt()

        val colors = if (isLeft) {
            intArrayOf(Color.argb(maxA, r, g, b), Color.argb(minA, r, g, b))
        } else {
            intArrayOf(Color.argb(minA, r, g, b), Color.argb(maxA, r, g, b))
        }
        return GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, colors)
    }

    private fun createEdgeParams(gravity: Int, widthPx: Int): WindowManager.LayoutParams {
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

    // =========================================================================
    // MODE 1: FLOATING SMART BUTTON
    // =========================================================================
    @SuppressLint("ClickableViewAccessibility")
    private fun showOrUpdateFloatingButton() {
        val sizePx = dp(PrefsHelper.getControllerSize(this))
        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels

        val savedX = PrefsHelper.getFloatBtnX(this).coerceIn(0, (screenW - sizePx).coerceAtLeast(0))
        val savedY = PrefsHelper.getFloatBtnY(this).coerceIn(0, (screenH - sizePx).coerceAtLeast(0))

        if (floatingBtnView == null) {
            val btn = FloatingActionBadgeView(this).apply {
                isActiveState = isBlockingActive
            }
            val params = WindowManager.LayoutParams(
                sizePx,
                sizePx,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = savedX
                y = savedY
            }

            val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
            var startX = 0
            var startY = 0
            var downRawX = 0f
            var downRawY = 0f
            var isDragging = false

            btn.setOnTouchListener { v, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        wakeUpController()
                        startX = params.x
                        startY = params.y
                        downRawX = event.rawX
                        downRawY = event.rawY
                        isDragging = false
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (event.rawX - downRawX).toInt()
                        val dy = (event.rawY - downRawY).toInt()
                        if (abs(dx) > touchSlop || abs(dy) > touchSlop) {
                            isDragging = true
                        }
                        if (isDragging) {
                            val curW = resources.displayMetrics.widthPixels
                            val curH = resources.displayMetrics.heightPixels
                            params.x = (startX + dx).coerceIn(0, (curW - v.width).coerceAtLeast(0))
                            params.y = (startY + dy).coerceIn(0, (curH - v.height).coerceAtLeast(0))
                            runCatching { windowManager.updateViewLayout(v, params) }
                        }
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        if (isDragging) {
                            PrefsHelper.setFloatBtnPos(this, params.x, params.y)
                        } else {
                            // Single tap: toggle ON/OFF in place & change color
                            isBlockingActive = !isBlockingActive
                            btn.isActiveState = isBlockingActive
                            btn.invalidate()
                            syncAllOverlays()
                        }
                        resetIdleTimer()
                        true
                    }
                    else -> false
                }
            }

            floatingBtnView = btn
            windowManager.addView(btn, params)
            resetIdleTimer()
        } else {
            val btn = floatingBtnView!!
            btn.isActiveState = isBlockingActive
            btn.invalidate()
            val params = (btn.layoutParams as WindowManager.LayoutParams).apply {
                width = sizePx
                height = sizePx
                x = savedX
                y = savedY
            }
            runCatching { windowManager.updateViewLayout(btn, params) }
        }
    }

    private fun removeFloatingButton() {
        floatingBtnView?.let {
            runCatching { windowManager.removeView(it) }
            floatingBtnView = null
        }
    }

    // =========================================================================
    // MODE 2: 4-EDGE DOCKABLE PILL HANDLE + SWIPE-IN QUICK MINI-PANEL
    // =========================================================================
    @SuppressLint("ClickableViewAccessibility")
    private fun showOrUpdateEdgeHandle() {
        val dockEdge = PrefsHelper.getDockEdge(this)
        val dockRatio = PrefsHelper.getDockRatio(this)
        val sizeScale = PrefsHelper.getControllerSize(this) // 40..84

        val isHorizontalBar = (dockEdge == PrefsHelper.EDGE_TOP || dockEdge == PrefsHelper.EDGE_BOTTOM)
        val barLongPx = dp((sizeScale * 1.45f).toInt())
        val barThickPx = dp(24)

        val viewW = if (isHorizontalBar) barLongPx else barThickPx
        val viewH = if (isHorizontalBar) barThickPx else barLongPx

        val screenW = resources.displayMetrics.widthPixels
        val screenH = resources.displayMetrics.heightPixels

        val targetX: Int
        val targetY: Int
        when (dockEdge) {
            PrefsHelper.EDGE_LEFT -> {
                targetX = 0
                targetY = ((screenH - viewH) * dockRatio).toInt().coerceIn(0, (screenH - viewH).coerceAtLeast(0))
            }
            PrefsHelper.EDGE_RIGHT -> {
                targetX = (screenW - viewW).coerceAtLeast(0)
                targetY = ((screenH - viewH) * dockRatio).toInt().coerceIn(0, (screenH - viewH).coerceAtLeast(0))
            }
            PrefsHelper.EDGE_TOP -> {
                targetX = ((screenW - viewW) * dockRatio).toInt().coerceIn(0, (screenW - viewW).coerceAtLeast(0))
                targetY = 0
            }
            else -> { // EDGE_BOTTOM
                targetX = ((screenW - viewW) * dockRatio).toInt().coerceIn(0, (screenW - viewW).coerceAtLeast(0))
                targetY = (screenH - viewH).coerceAtLeast(0)
            }
        }

        if (edgeHandleView == null) {
            val handle = EdgeDockHandleView(this).apply {
                this.dockEdge = dockEdge
                this.isActiveState = isBlockingActive
            }
            val params = WindowManager.LayoutParams(
                viewW,
                viewH,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = targetX
                y = targetY
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    layoutInDisplayCutoutMode =
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                }
            }

            val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
            var startX = 0
            var startY = 0
            var downRawX = 0f
            var downRawY = 0f
            var isDragging = false

            handle.setOnTouchListener { v, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        wakeUpController()
                        startX = params.x
                        startY = params.y
                        downRawX = event.rawX
                        downRawY = event.rawY
                        isDragging = false
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (event.rawX - downRawX).toInt()
                        val dy = (event.rawY - downRawY).toInt()
                        if (abs(dx) > touchSlop || abs(dy) > touchSlop) {
                            isDragging = true
                        }
                        if (isDragging) {
                            val curW = resources.displayMetrics.widthPixels
                            val curH = resources.displayMetrics.heightPixels
                            params.x = (startX + dx).coerceIn(0, (curW - v.width).coerceAtLeast(0))
                            params.y = (startY + dy).coerceIn(0, (curH - v.height).coerceAtLeast(0))
                            runCatching { windowManager.updateViewLayout(v, params) }
                        }
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        val curDock = PrefsHelper.getDockEdge(this)
                        val dx = event.rawX - downRawX
                        val dy = event.rawY - downRawY
                        val swipeThreshold = dp(34).toFloat()

                        val swipedInward = when (curDock) {
                            PrefsHelper.EDGE_LEFT -> dx > swipeThreshold && abs(dx) > abs(dy) * 1.1f
                            PrefsHelper.EDGE_RIGHT -> dx < -swipeThreshold && abs(dx) > abs(dy) * 1.1f
                            PrefsHelper.EDGE_TOP -> dy > swipeThreshold && abs(dy) > abs(dx) * 1.1f
                            PrefsHelper.EDGE_BOTTOM -> dy < -swipeThreshold && abs(dy) > abs(dx) * 1.1f
                            else -> false
                        }

                        if (!isDragging || swipedInward) {
                            // Snap handle back to its edge & open Quick Control Mini-Panel!
                            showOrUpdateEdgeHandle()
                            showQuickPanel()
                        } else {
                            // Snap to closest of the 4 screen edges & adapt orientation
                            val curW = resources.displayMetrics.widthPixels
                            val curH = resources.displayMetrics.heightPixels
                            val rx = event.rawX
                            val ry = event.rawY

                            val dLeft = rx
                            val dRight = curW - rx
                            val dTop = ry
                            val dBottom = curH - ry

                            val minDist = minOf(dLeft, dRight, dTop, dBottom)
                            val newEdge = when (minDist) {
                                dLeft -> PrefsHelper.EDGE_LEFT
                                dRight -> PrefsHelper.EDGE_RIGHT
                                dTop -> PrefsHelper.EDGE_TOP
                                else -> PrefsHelper.EDGE_BOTTOM
                            }
                            val newRatio = if (newEdge == PrefsHelper.EDGE_LEFT || newEdge == PrefsHelper.EDGE_RIGHT) {
                                (ry / curH.toFloat()).coerceIn(0.05f, 0.95f)
                            } else {
                                (rx / curW.toFloat()).coerceIn(0.05f, 0.95f)
                            }
                            PrefsHelper.setDockPosition(this, newEdge, newRatio)
                            showOrUpdateEdgeHandle()
                        }
                        resetIdleTimer()
                        true
                    }
                    else -> false
                }
            }

            edgeHandleView = handle
            windowManager.addView(handle, params)
            resetIdleTimer()
        } else {
            val handle = edgeHandleView!!
            handle.dockEdge = dockEdge
            handle.isActiveState = isBlockingActive
            handle.invalidate()
            val params = (handle.layoutParams as WindowManager.LayoutParams).apply {
                width = viewW
                height = viewH
                x = targetX
                y = targetY
            }
            runCatching { windowManager.updateViewLayout(handle, params) }
        }
    }

    private fun removeEdgeHandle() {
        edgeHandleView?.let {
            runCatching { windowManager.removeView(it) }
            edgeHandleView = null
        }
    }

    // =========================================================================
    // QUICK CONTROL MINI-PANEL (SWIPE-IN DRAWER)
    // =========================================================================
    @SuppressLint("ClickableViewAccessibility")
    private fun showQuickPanel() {
        if (quickPanelView != null) return

        val bgCard = Color.parseColor("#F2111622")
        val borderCyan = Color.parseColor("#384B66")
        val textWhite = Color.parseColor("#F8FAFC")
        val textMuted = Color.parseColor("#94A3B8")

        val container = object : LinearLayout(this) {
            override fun onTouchEvent(event: MotionEvent): Boolean {
                if (event.action == MotionEvent.ACTION_OUTSIDE) {
                    hideQuickPanel()
                    return true
                }
                return super.onTouchEvent(event)
            }
        }.apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(16))
            background = GradientDrawable().apply {
                setColor(bgCard)
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), borderCyan)
            }
        }

        // Top Header: Title + Power Switch + Close
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(10))
        }

        val titleTv = TextView(this).apply {
            text = "EdgeBlocker"
            setTextColor(textWhite)
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val powerSwitch = MaterialSwitch(this).apply {
            isChecked = isBlockingActive
            thumbTintList = ColorStateList.valueOf(Color.WHITE)
            trackTintList = ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(Color.parseColor("#00E5FF"), Color.parseColor("#2A3548"))
            )
            setOnCheckedChangeListener { _, checked ->
                isBlockingActive = checked
                syncAllOverlays()
            }
        }

        val closeBtn = TextView(this).apply {
            text = "✕"
            setTextColor(textMuted)
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(10), dp(4), dp(4), dp(4))
            setOnClickListener { hideQuickPanel() }
        }

        headerRow.addView(titleTv)
        headerRow.addView(powerSwitch)
        headerRow.addView(closeBtn)
        container.addView(headerRow)

        // Left & Right Edge Width Sliders
        var leftW = PrefsHelper.getLeftWidth(this)
        var rightW = PrefsHelper.getRightWidth(this)

        val leftLabel = TextView(this).apply {
            text = "Chap chet kengligi: ${leftW} px"
            setTextColor(textMuted)
            textSize = 12f
        }
        val leftSeek = SeekBar(this).apply {
            max = 140
            progress = leftW
            progressTintList = ColorStateList.valueOf(Color.parseColor("#00E5FF"))
            thumbTintList = ColorStateList.valueOf(Color.WHITE)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    if (fromUser) {
                        leftW = p
                        leftLabel.text = "Chap chet kengligi: ${p} px"
                        PrefsHelper.setLeftWidth(this@EdgeBlockService, p)
                        syncAllOverlays()
                    }
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }

        val rightLabel = TextView(this).apply {
            text = "O'ng chet kengligi: ${rightW} px"
            setTextColor(textMuted)
            textSize = 12f
            setPadding(0, dp(8), 0, 0)
        }
        val rightSeek = SeekBar(this).apply {
            max = 140
            progress = rightW
            progressTintList = ColorStateList.valueOf(Color.parseColor("#00E5FF"))
            thumbTintList = ColorStateList.valueOf(Color.WHITE)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    if (fromUser) {
                        rightW = p
                        rightLabel.text = "O'ng chet kengligi: ${p} px"
                        PrefsHelper.setRightWidth(this@EdgeBlockService, p)
                        syncAllOverlays()
                    }
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }

        container.addView(leftLabel)
        container.addView(leftSeek)
        container.addView(rightLabel)
        container.addView(rightSeek)

        // Color Picker Row
        val colorTitle = TextView(this).apply {
            text = "Chetki chiziq rangi"
            setTextColor(textMuted)
            textSize = 12f
            setPadding(0, dp(10), 0, dp(6))
        }
        container.addView(colorTitle)

        val colorRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val currentColor = PrefsHelper.getEdgeColor(this)
        val dotViews = mutableListOf<View>()

        PrefsHelper.COLOR_PALETTE.forEachIndexed { idx, col ->
            val dot = View(this).apply {
                val sz = dp(26)
                layoutParams = LinearLayout.LayoutParams(sz, sz).apply {
                    if (idx < PrefsHelper.COLOR_PALETTE.lastIndex) rightMargin = dp(10)
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(col)
                    setStroke(dp(2), if (col == currentColor) Color.WHITE else Color.TRANSPARENT)
                }
                setOnClickListener {
                    PrefsHelper.setEdgeColor(this@EdgeBlockService, col)
                    PrefsHelper.setShowTint(this@EdgeBlockService, true)
                    dotViews.forEachIndexed { i, dv ->
                        val c = PrefsHelper.COLOR_PALETTE[i]
                        (dv.background as GradientDrawable).setStroke(
                            dp(2),
                            if (c == col) Color.WHITE else Color.TRANSPARENT
                        )
                    }
                    syncAllOverlays()
                }
            }
            dotViews.add(dot)
            colorRow.addView(dot)
        }
        container.addView(colorRow)

        // Transparent / Invisible Mode Row
        val transRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(10), 0, 0)
        }
        val transLabel = TextView(this).apply {
            text = "100% Shaffof (Ko'rinmas)"
            setTextColor(textWhite)
            textSize = 13f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val transSwitch = MaterialSwitch(this).apply {
            isChecked = !PrefsHelper.isShowTint(this@EdgeBlockService)
            thumbTintList = ColorStateList.valueOf(Color.WHITE)
            trackTintList = ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(Color.parseColor("#00E676"), Color.parseColor("#2A3548"))
            )
            setOnCheckedChangeListener { _, invisible ->
                PrefsHelper.setShowTint(this@EdgeBlockService, !invisible)
                syncAllOverlays()
            }
        }
        transRow.addView(transLabel)
        transRow.addView(transSwitch)
        container.addView(transRow)

        val panelParams = WindowManager.LayoutParams(
            dp(275),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
        }

        quickPanelView = container
        windowManager.addView(container, panelParams)
    }

    private fun hideQuickPanel() {
        quickPanelView?.let {
            runCatching { windowManager.removeView(it) }
            quickPanelView = null
        }
    }

    // =========================================================================
    // 5-SECOND IDLE AUTO-DIM & SHRINK
    // =========================================================================
    private fun resetIdleTimer() {
        handler.removeCallbacks(idleDimRunnable)
        if (PrefsHelper.isAutoDimEnabled(this)) {
            handler.postDelayed(idleDimRunnable, 5000)
        }
    }

    private fun wakeUpController() {
        handler.removeCallbacks(idleDimRunnable)
        floatingBtnView?.animate()
            ?.alpha(1.0f)
            ?.scaleX(1.0f)
            ?.scaleY(1.0f)
            ?.setDuration(160)
            ?.start()

        edgeHandleView?.animate()
            ?.alpha(1.0f)
            ?.scaleX(1.0f)
            ?.scaleY(1.0f)
            ?.setDuration(160)
            ?.start()
    }

    private fun applyIdleDimState() {
        if (!PrefsHelper.isAutoDimEnabled(this)) return
        floatingBtnView?.animate()
            ?.alpha(0.32f)
            ?.scaleX(0.72f)
            ?.scaleY(0.72f)
            ?.setDuration(350)
            ?.start()

        edgeHandleView?.animate()
            ?.alpha(0.30f)
            ?.scaleX(0.85f)
            ?.scaleY(0.85f)
            ?.setDuration(350)
            ?.start()
    }

    override fun onDestroy() {
        super.onDestroy()
        isServiceRunning = false
        handler.removeCallbacksAndMessages(null)
        leftEdgeView?.let { runCatching { windowManager.removeView(it) } }
        rightEdgeView?.let { runCatching { windowManager.removeView(it) } }
        removeFloatingButton()
        removeEdgeHandle()
        hideQuickPanel()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    // =========================================================================
    // CUSTOM VIEW 1: MODERN FLOATING ACTION BADGE (MODE 1)
    // =========================================================================
    class FloatingActionBadgeView(context: Context) : View(context) {
        var isActiveState: Boolean = true

        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 5f
        }
        private val shieldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val shieldPath = Path()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val radius = (minOf(width, height) / 2f) - 4f

            if (isActiveState) {
                bgPaint.color = Color.parseColor("#E60B1D2A")
                ringPaint.color = Color.parseColor("#00E5FF")
                shieldPaint.color = Color.parseColor("#00E676")
            } else {
                bgPaint.color = Color.parseColor("#E61A1D24")
                ringPaint.color = Color.parseColor("#FF5252")
                shieldPaint.color = Color.parseColor("#94A3B8")
            }

            canvas.drawCircle(cx, cy, radius, bgPaint)
            canvas.drawCircle(cx, cy, radius, ringPaint)

            // Draw crisp Shield icon inside
            val s = radius * 0.46f
            shieldPath.reset()
            shieldPath.moveTo(cx, cy - s)
            shieldPath.lineTo(cx + s * 0.85f, cy - s * 0.55f)
            shieldPath.lineTo(cx + s * 0.85f, cy + s * 0.1f)
            shieldPath.cubicTo(
                cx + s * 0.85f, cy + s * 0.65f,
                cx + s * 0.35f, cy + s * 0.95f,
                cx, cy + s * 1.1f
            )
            shieldPath.cubicTo(
                cx - s * 0.35f, cy + s * 0.95f,
                cx - s * 0.85f, cy + s * 0.65f,
                cx - s * 0.85f, cy + s * 0.1f
            )
            shieldPath.lineTo(cx - s * 0.85f, cy - s * 0.55f)
            shieldPath.close()

            canvas.drawPath(shieldPath, shieldPaint)
        }
    }

    // =========================================================================
    // CUSTOM VIEW 2: SAMSUNG GAME BOOSTER STYLE EDGE HANDLE (MODE 2)
    // =========================================================================
    class EdgeDockHandleView(context: Context) : View(context) {
        var dockEdge: Int = PrefsHelper.EDGE_RIGHT
        var isActiveState: Boolean = true

        private val tabPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        private val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        private val rect = RectF()
        private val pillRect = RectF()

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()

            tabPaint.color = Color.parseColor("#CC141B29")
            borderPaint.color = if (isActiveState) {
                Color.parseColor("#8000E5FF")
            } else {
                Color.parseColor("#6664748B")
            }
            pillPaint.color = if (isActiveState) {
                Color.parseColor("#00E5FF")
            } else {
                Color.parseColor("#94A3B8")
            }

            val corner = minOf(w, h) * 0.55f
            rect.set(2f, 2f, w - 2f, h - 2f)
            canvas.drawRoundRect(rect, corner, corner, tabPaint)
            canvas.drawRoundRect(rect, corner, corner, borderPaint)

            // Inner glowing indicator line (vertical on left/right edges, horizontal on top/bottom)
            if (dockEdge == PrefsHelper.EDGE_LEFT || dockEdge == PrefsHelper.EDGE_RIGHT) {
                val lineW = w * 0.22f
                val lineH = h * 0.54f
                val lx = (w - lineW) / 2f
                val ly = (h - lineH) / 2f
                pillRect.set(lx, ly, lx + lineW, ly + lineH)
                canvas.drawRoundRect(pillRect, lineW / 2f, lineW / 2f, pillPaint)
            } else {
                val lineW = w * 0.54f
                val lineH = h * 0.22f
                val lx = (w - lineW) / 2f
                val ly = (h - lineH) / 2f
                pillRect.set(lx, ly, lx + lineW, ly + lineH)
                canvas.drawRoundRect(pillRect, lineH / 2f, lineH / 2f, pillPaint)
            }
        }
    }
}
