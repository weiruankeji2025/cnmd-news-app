package com.cnmdnews.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.text.Html
import android.text.method.LinkMovementMethod
import android.widget.TextView
import java.util.concurrent.Executors

/** 静态页: 关于我们 / 联系我们 / 隐私政策(WP pages 接口原生渲染)。 */
class PageActivity : Activity() {
    private val io = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Settings.apply(this)
        val slug = intent.getStringExtra("slug") ?: "about"
        val title = intent.getStringExtra("title") ?: ""
        var link = ""
        val root = Ui.rootColumn(this)
        root.addView(Ui.topBar(this, title, rightText = "原文",
            onRight = { if (link.isNotEmpty()) Site.open(this, link) },
            onBack = { finish() }))
        root.addView(Ui.divider(this))
        val (scroll, col) = Ui.scrollColumn(this)
        root.addView(scroll)
        col.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 24))
        val tv = TextView(this).apply {
            textSize = 16f; setTextColor(Ui.INK); setLineSpacing(0f, 1.45f)
            movementMethod = LinkMovementMethod.getInstance()
            text = "加载中…"
        }
        col.addView(tv)
        setContentView(root)
        io.execute {
            try {
                val page = Api.fetchPage(slug)
                runOnUiThread {
                    link = page.link
                    tv.text = Html.fromHtml(page.contentHtml, Html.FROM_HTML_MODE_LEGACY)
                }
            } catch (e: Exception) {
                runOnUiThread { tv.text = "加载失败:${e.message}" }
            }
        }
    }

    override fun onDestroy() { io.shutdown(); super.onDestroy() }

    companion object {
        fun start(act: Activity, slug: String, title: String) {
            act.startActivity(Intent(act, PageActivity::class.java)
                .putExtra("slug", slug).putExtra("title", title))
        }
    }
}
