package com.cnmdnews.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

/**
 * 设置页(v0.5.0): 夜间模式 / 正文字号 / 无图模式 / 仅 WiFi 加载图 / 清除缓存 /
 * 修改密码(跳网站) / 意见反馈 / 隐私政策 / 关于。
 * 推送通知无 FCM/后端支持, 如实标注暂未开通, 不做假开关。
 */
class SettingsActivity : Activity() {
    private lateinit var col: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Settings.apply(this)
        val root = Ui.rootColumn(this)
        root.addView(Ui.topBar(this, "设置", onBack = { finish() }))
        root.addView(Ui.divider(this))
        val (scroll, c) = Ui.scrollColumn(this)
        col = c
        root.addView(scroll)
        setContentView(root)
        render()
    }

    override fun onResume() {
        super.onResume()
        Settings.apply(this)
        render()
    }

    private fun render() {
        col.removeAllViews()

        col.addView(Ui.sectionTitle(this, "阅读"))
        val nightLabel = listOf("跟随系统", "开", "关")[Settings.nightMode(this)]
        col.addView(Ui.row(this, "夜间模式", nightLabel) {
            val options = arrayOf("跟随系统", "开", "关")
            AlertDialog.Builder(this)
                .setTitle("夜间模式")
                .setSingleChoiceItems(options, Settings.nightMode(this)) { d, which ->
                    Settings.setNightMode(this, which)
                    d.dismiss()
                    recreate() // 全局配色重建; 其他页面返回时 onResume/重建后生效
                }
                .show()
        })
        col.addView(Ui.divider(this))
        col.addView(Ui.row(this, "正文字号",
            Settings.FONT_LABELS[Settings.fontIndex(this)]) {
            AlertDialog.Builder(this)
                .setTitle("正文字号")
                .setSingleChoiceItems(Settings.FONT_LABELS.toTypedArray(),
                    Settings.fontIndex(this)) { d, which ->
                    Settings.setFontIndex(this, which)
                    d.dismiss(); render()
                    Toast.makeText(this, "字号已设为${Settings.FONT_LABELS[which]}，详情页生效",
                        Toast.LENGTH_SHORT).show()
                }
                .show()
        })
        col.addView(Ui.divider(this))
        col.addView(switchRow("无图模式", "不加载新闻图片，省流量",
            Settings.noImage(this)) { Settings.setNoImage(this, it) })
        col.addView(Ui.divider(this))
        col.addView(switchRow("仅 WiFi 加载图片", "移动网络下不加载图片",
            Settings.wifiOnlyImage(this)) { Settings.setWifiOnlyImage(this, it) })

        col.addView(Ui.sectionTitle(this, "账号"))
        col.addView(Ui.row(this, "修改密码", "跳转网站找回/重置密码") {
            // 无改密接口: 跳 WP 找回密码页, 不自制假改密
            Site.open(this, "https://www.cnmdnews.com/wp-login.php?action=lostpassword")
        })
        col.addView(Ui.divider(this))
        col.addView(Ui.row(this, "推送通知", "暂未开通") {
            Toast.makeText(this, "推送通知暂未开通，后续版本再接",
                Toast.LENGTH_SHORT).show()
        })

        col.addView(Ui.sectionTitle(this, "通用"))
        col.addView(Ui.row(this, "清除缓存",
            Settings.formatSize(Settings.cacheSizeBytes(this))) {
            Settings.clearCache(this)
            render()
            Toast.makeText(this, "缓存已清除", Toast.LENGTH_SHORT).show()
        })
        col.addView(Ui.divider(this))
        col.addView(Ui.row(this, "意见反馈", Site.CONTACT_EMAIL) {
            val intent = Intent(Intent.ACTION_SENDTO,
                Uri.parse("mailto:${Site.CONTACT_EMAIL}"))
                .putExtra(Intent.EXTRA_SUBJECT, "CNMD NEWS 安卓版意见反馈")
            try { startActivity(intent) }
            catch (_: Exception) {
                Toast.makeText(this, Site.CONTACT_EMAIL, Toast.LENGTH_LONG).show()
            }
        })
        col.addView(Ui.divider(this))
        col.addView(Ui.row(this, "隐私政策") {
            PageActivity.start(this, "privacy-policy", "隐私政策") })
        col.addView(Ui.divider(this))
        col.addView(Ui.row(this, "用户协议 / 关于我们") {
            PageActivity.start(this, "about", "关于我们") })
        col.addView(Ui.divider(this))
        col.addView(Ui.row(this, "关于", "CNMD NEWS 安卓版 v0.6.0") {
            AlertDialog.Builder(this)
                .setTitle("CNMD NEWS")
                .setMessage("时政新闻 · 每日更新\n安卓版 v0.6.0\nwww.cnmdnews.com")
                .setPositiveButton("知道了", null)
                .show()
        })
        col.addView(TextView(this).apply {
            text = "© 2026 CNMD NEWS"
            textSize = 12f; setTextColor(Ui.MUTED)
            gravity = android.view.Gravity.CENTER
            setPadding(0, Ui.dp(this@SettingsActivity, 24), 0,
                Ui.dp(this@SettingsActivity, 24))
        })
    }

    private fun switchRow(title: String, desc: String, checked: Boolean,
                          onChange: (Boolean) -> Unit): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(Ui.dp(this@SettingsActivity, 16), Ui.dp(this@SettingsActivity, 10),
                Ui.dp(this@SettingsActivity, 16), Ui.dp(this@SettingsActivity, 10))
        }
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        texts.addView(TextView(this).apply {
            text = title; textSize = 16f; setTextColor(Ui.INK)
        })
        texts.addView(TextView(this).apply {
            text = desc; textSize = 13f; setTextColor(Ui.MUTED)
            setPadding(0, Ui.dp(this@SettingsActivity, 2), 0, 0)
        })
        row.addView(texts)
        row.addView(Switch(this).apply {
            isChecked = checked
            setOnCheckedChangeListener { _, v -> onChange(v) }
        })
        return row
    }
}
