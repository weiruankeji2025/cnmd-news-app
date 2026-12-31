package com.cnmdnews.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import java.text.NumberFormat
import java.util.concurrent.Executors

/** 发现: 网站全部元素——友链/TG/YouTube/影视/导航/RSS/统计/静态页。 */
class DiscoverActivity : Activity() {
    private val io = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Settings.apply(this)
        val root = Ui.rootColumn(this)
        root.addView(Ui.topBar(this, "发现"))
        root.addView(Ui.divider(this))
        val (scroll, col) = Ui.scrollColumn(this)
        root.addView(scroll)

        col.addView(Ui.sectionTitle(this, "网站数据"))
        val tvStats = TextView(this).apply {
            text = "加载中…"; textSize = 14f; setTextColor(Ui.MUTED)
            setPadding(Ui.dp(this@DiscoverActivity, 16), Ui.dp(this@DiscoverActivity, 4),
                Ui.dp(this@DiscoverActivity, 16), Ui.dp(this@DiscoverActivity, 8))
        }
        col.addView(tvStats)
        io.execute {
            try {
                val s = Api.fetchStats()
                val nf = NumberFormat.getInstance()
                runOnUiThread {
                    tvStats.text = "今日 PV ${nf.format(s.todayPv)} · UV ${nf.format(s.todayUv)}" +
                        " · 在线 ${nf.format(s.online)} 人 · 总访问 ${nf.format(s.total)}"
                }
            } catch (_: Exception) {
                runOnUiThread { tvStats.text = "统计加载失败" }
            }
        }

        // 热门排行: 接口无阅读量字段, 不编造数据, 按最新文章排序展示
        col.addView(Ui.sectionTitle(this, "热门排行"))
        val hotBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        hotBox.addView(TextView(this).apply {
            text = "加载中…"; textSize = 14f; setTextColor(Ui.MUTED)
            setPadding(Ui.dp(this@DiscoverActivity, 16), Ui.dp(this@DiscoverActivity, 4),
                Ui.dp(this@DiscoverActivity, 16), Ui.dp(this@DiscoverActivity, 8))
        })
        col.addView(hotBox)
        io.execute {
            val english = getSharedPreferences("cnmd", MODE_PRIVATE)
                .getBoolean("english", false)
            val posts = try { Api.fetchPosts(0, 1, null, english).take(10) }
                catch (_: Exception) { emptyList() }
            runOnUiThread {
                hotBox.removeAllViews()
                if (posts.isEmpty()) {
                    hotBox.addView(TextView(this).apply {
                        text = "加载失败"; textSize = 14f; setTextColor(Ui.MUTED)
                        setPadding(Ui.dp(this@DiscoverActivity, 16),
                            Ui.dp(this@DiscoverActivity, 4),
                            Ui.dp(this@DiscoverActivity, 16),
                            Ui.dp(this@DiscoverActivity, 8))
                    })
                } else posts.forEachIndexed { i, post ->
                    hotBox.addView(Ui.row(this, "${i + 1}. ${post.title}",
                        listOf(post.categoryName,
                            post.date.replace("T", " ").take(16))
                            .filter { it.isNotEmpty() }.joinToString(" · ")) {
                        startActivity(Intent(this, DetailActivity::class.java)
                            .putExtra("post_id", post.id)
                            .putExtra("english", english)
                            .putExtra("link", post.link)
                            .putExtra("title", post.title)
                            .putExtra("image", post.imageUrl)
                            .putExtra("date", post.date)
                            .putExtra("category", post.categoryName))
                    })
                    if (i < posts.size - 1) hotBox.addView(Ui.divider(this))
                }
            }
        }

        col.addView(Ui.sectionTitle(this, "互动"))
        col.addView(Ui.row(this, "我要投稿", "原创稿件 · 审核后发布") {
            startActivity(Intent(this, SubmitActivity::class.java)) })

        col.addView(Ui.sectionTitle(this, "友情链接 / 频道"))
        Site.FRIEND_LINKS.forEach { link ->
            col.addView(Ui.row(this, link.title, link.desc) { Site.open(this, link.url) })
            col.addView(Ui.divider(this))
        }

        col.addView(Ui.sectionTitle(this, "关于 CNMD NEWS"))
        col.addView(Ui.row(this, "关于我们", "时政新闻 · 每日更新") {
            PageActivity.start(this, "about", "关于我们") })
        col.addView(Ui.divider(this))
        col.addView(Ui.row(this, "联系我们", Site.CONTACT_EMAIL) {
            PageActivity.start(this, "contact", "联系我们") })
        col.addView(Ui.divider(this))
        col.addView(Ui.row(this, "隐私政策") {
            PageActivity.start(this, "privacy-policy", "隐私政策") })
        col.addView(Ui.divider(this))
        col.addView(Ui.row(this, "打开网站首页", "www.cnmdnews.com") {
            Site.open(this, Site.HOME) })
        col.addView(Ui.divider(this))
        col.addView(Ui.row(this, "联系邮箱", Site.CONTACT_EMAIL) {
            Site.open(this, "mailto:${Site.CONTACT_EMAIL}") })

        col.addView(TextView(this).apply {
            text = "© 2026 CNMD NEWS 时政新闻 · 每日更新\n国内 China / 国际 World / 财经 Business / 科技 Tech"
            textSize = 12f; setTextColor(Ui.MUTED); gravity = Gravity.CENTER
            setPadding(Ui.dp(this@DiscoverActivity, 16), Ui.dp(this@DiscoverActivity, 24),
                Ui.dp(this@DiscoverActivity, 16), Ui.dp(this@DiscoverActivity, 24))
        })

        root.addView(Ui.divider(this))
        root.addView(Ui.bottomNav(this, "发现",
            onHome = { startActivity(Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)); finish() },
            onDiscover = {},
            onMe = { startActivity(Intent(this, MeActivity::class.java)); finish() }))
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        if (Settings.isNight(this) != Ui.night) recreate()
    }

    override fun onDestroy() { io.shutdown(); super.onDestroy() }
}
