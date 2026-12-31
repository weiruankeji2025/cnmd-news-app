package com.cnmdnews.app

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.io.File

/**
 * 本地设置(v0.5.0): 夜间模式 / 正文字号 / 无图模式 / 仅 WiFi 加载图。
 * 全部本地生效, 不依赖后端。推送无 FCM/后端支持, 暂未开通(设置页如实说明, 无假开关)。
 */
object Settings {
    // 夜间模式: 0=跟随系统 1=开 2=关
    const val NIGHT_SYSTEM = 0
    const val NIGHT_ON = 1
    const val NIGHT_OFF = 2

    val FONT_LABELS = listOf("小", "中", "大", "特大")
    private val FONT_SP = listOf(14f, 16f, 18f, 20f)

    private fun prefs(ctx: Context) =
        ctx.getSharedPreferences("cnmd_settings", Context.MODE_PRIVATE)

    fun nightMode(ctx: Context) = prefs(ctx).getInt("night_mode", NIGHT_SYSTEM)
    fun setNightMode(ctx: Context, v: Int) =
        prefs(ctx).edit().putInt("night_mode", v).apply()

    fun isNight(ctx: Context): Boolean = when (nightMode(ctx)) {
        NIGHT_ON -> true
        NIGHT_OFF -> false
        else -> (ctx.resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }

    /** 每个 Activity onCreate 最前面调用: 定 Ui 配色 + 窗口底色。 */
    fun apply(act: Activity) {
        Ui.night = isNight(act)
        act.window.decorView.setBackgroundColor(Ui.BG)
        act.window.statusBarColor =
            if (Ui.night) Color.parseColor("#3E2723") else Color.parseColor("#7F0000")
    }

    fun fontIndex(ctx: Context) =
        prefs(ctx).getInt("font_index", 1).coerceIn(0, FONT_SP.size - 1)
    fun setFontIndex(ctx: Context, v: Int) =
        prefs(ctx).edit().putInt("font_index", v.coerceIn(0, FONT_SP.size - 1)).apply()
    fun fontSp(ctx: Context) = FONT_SP[fontIndex(ctx)]

    fun noImage(ctx: Context) = prefs(ctx).getBoolean("no_image", false)
    fun setNoImage(ctx: Context, v: Boolean) =
        prefs(ctx).edit().putBoolean("no_image", v).apply()

    fun wifiOnlyImage(ctx: Context) = prefs(ctx).getBoolean("wifi_only_image", false)
    fun setWifiOnlyImage(ctx: Context, v: Boolean) =
        prefs(ctx).edit().putBoolean("wifi_only_image", v).apply()

    /** 当前是否允许加载网络图片(无图模式 / 仅 WiFi)。本地头像不走这里。 */
    fun imagesAllowed(ctx: Context): Boolean {
        if (noImage(ctx)) return false
        if (!wifiOnlyImage(ctx)) return true
        return try {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE)
                as ConnectivityManager
            val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        } catch (_: Exception) { true }
    }

    // ---------- 缓存(图片内存缓存 + cacheDir) ----------

    fun cacheSizeBytes(ctx: Context): Long =
        ImageLoader.cacheBytes() + dirSize(ctx.cacheDir)

    fun clearCache(ctx: Context) {
        ImageLoader.clearCache()
        deleteChildren(ctx.cacheDir)
    }

    private fun dirSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0
        if (dir.isFile) return dir.length()
        return dir.listFiles()?.sumOf { dirSize(it) } ?: 0
    }

    private fun deleteChildren(dir: File?) {
        dir?.listFiles()?.forEach { f ->
            if (f.isDirectory) { deleteChildren(f); f.delete() } else f.delete()
        }
    }

    fun formatSize(bytes: Long): String = when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "%.1f KB".format(bytes / 1024.0)
        else -> "%.1f MB".format(bytes / 1024.0 / 1024.0)
    }
}
