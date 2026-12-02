package com.example.edgeblocker

import android.app.AppOpsManager
import android.content.Context
import android.graphics.Color
import android.os.Build
import android.os.Process
import android.provider.Settings

object PrefsHelper {
    private const val PREFS_NAME = "edge_prefs_v3"

    const val MODE_FLOATING_BUTTON = 0
    const val MODE_EDGE_HANDLE = 1

    const val EDGE_LEFT = 0
    const val EDGE_RIGHT = 1
    const val EDGE_TOP = 2
    const val EDGE_BOTTOM = 3

    val COLOR_PALETTE = listOf(
        Color.parseColor("#00E5FF"), // Cyan
        Color.parseColor("#FF3D57"), // Crimson Red
        Color.parseColor("#00E676"), // Neon Green
        Color.parseColor("#D500F9"), // Electric Purple
        Color.parseColor("#FFAB00"), // Amber Gold
        Color.parseColor("#FFFFFF")  // Pure White
    )

    fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getLeftWidth(context: Context): Int = prefs(context).getInt("left_width", 55)
    fun setLeftWidth(context: Context, px: Int) = prefs(context).edit().putInt("left_width", px).apply()

    fun getRightWidth(context: Context): Int = prefs(context).getInt("right_width", 55)
    fun setRightWidth(context: Context, px: Int) = prefs(context).edit().putInt("right_width", px).apply()

    fun getEdgeColor(context: Context): Int = prefs(context).getInt("edge_color", COLOR_PALETTE[0])
    fun setEdgeColor(context: Context, color: Int) = prefs(context).edit().putInt("edge_color", color).apply()

    fun getEdgeAlpha(context: Context): Int = prefs(context).getInt("edge_alpha", 40) // 10..85%
    fun setEdgeAlpha(context: Context, alphaPct: Int) = prefs(context).edit().putInt("edge_alpha", alphaPct).apply()

    fun isShowTint(context: Context): Boolean = prefs(context).getBoolean("show_tint", true)
    fun setShowTint(context: Context, show: Boolean) = prefs(context).edit().putBoolean("show_tint", show).apply()

    fun isControllerEnabled(context: Context): Boolean = prefs(context).getBoolean("controller_enabled", true)
    fun setControllerEnabled(context: Context, enabled: Boolean) = prefs(context).edit().putBoolean("controller_enabled", enabled).apply()

    fun getControllerMode(context: Context): Int = prefs(context).getInt("controller_mode", MODE_FLOATING_BUTTON)
    fun setControllerMode(context: Context, mode: Int) = prefs(context).edit().putInt("controller_mode", mode).apply()

    fun getControllerSize(context: Context): Int = prefs(context).getInt("controller_size", 54) // dp
    fun setControllerSize(context: Context, sizeDp: Int) = prefs(context).edit().putInt("controller_size", sizeDp).apply()

    fun isAutoDimEnabled(context: Context): Boolean = prefs(context).getBoolean("auto_dim", true)
    fun setAutoDimEnabled(context: Context, enabled: Boolean) = prefs(context).edit().putBoolean("auto_dim", enabled).apply()

    fun getFloatBtnX(context: Context): Int = prefs(context).getInt("float_btn_x", 60)
    fun getFloatBtnY(context: Context): Int = prefs(context).getInt("float_btn_y", 140)
    fun setFloatBtnPos(context: Context, x: Int, y: Int) {
        prefs(context).edit().putInt("float_btn_x", x).putInt("float_btn_y", y).apply()
    }

    fun getDockEdge(context: Context): Int = prefs(context).getInt("dock_edge", EDGE_RIGHT)
    fun getDockRatio(context: Context): Float = prefs(context).getFloat("dock_ratio", 0.25f)
    fun setDockPosition(context: Context, edge: Int, ratio: Float) {
        prefs(context).edit().putInt("dock_edge", edge).putFloat("dock_ratio", ratio.coerceIn(0.05f, 0.95f)).apply()
    }

    fun getSelectedGames(context: Context): Set<String> {
        return prefs(context).getStringSet("selected_games", emptySet()) ?: emptySet()
    }

    fun setSelectedGames(context: Context, packages: Set<String>) {
        prefs(context).edit().putStringSet("selected_games", HashSet(packages)).apply()
    }

    fun hasOverlayPermission(context: Context): Boolean {
        return Settings.canDrawOverlays(context)
    }

    fun hasUsageStatsPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }
}
