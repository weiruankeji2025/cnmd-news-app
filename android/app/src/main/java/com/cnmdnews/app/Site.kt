package com.cnmdnews.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

/** 网站元素清单(2026-12-31 盘点 cnmdnews.com 首页/页脚/REST 实测)。 */
object Site {
    const val HOME = "https://www.cnmdnews.com/"
    const val TG = "https://t.me/cnmdnewsss"
    const val YOUTUBE = "https://www.youtube.com/@CNMDNEWS"
    const val WEIRUAN = "https://weiruan.org"
    const val WEIRUAN_NAV = "https://nav.weiruan.org"
    const val MOVIE = "https://ys.cnmdnews.com"
    const val CNM13 = "https://github.com/weiruankeji2025/cnm13"
    const val RSS = "https://www.cnmdnews.com/?feed=rss2"
    const val CONTACT_EMAIL = "your-email@example.com"
    const val PROMO = "https://weiruan.org/index.php/category/dmit-bandwagon-restock/?utm_source=cnmdnews&utm_medium=referral&utm_campaign=home_card"

    data class Link(val title: String, val desc: String, val url: String)

    val FRIEND_LINKS = listOf(
        Link("TG 新闻频道", "订阅 TG 新闻频道，实时新闻推送 · t.me/cnmdnewsss", TG),
        Link("CNMD NEWS 中文 YouTube", "youtube.com/@CNMDNEWS", YOUTUBE),
        Link("威软科技 WEIRUAN.ORG", "友链 · 科技工具与实用教程", WEIRUAN),
        Link("威软导航", "nav.weiruan.org", WEIRUAN_NAV),
        Link("影视", "ys.cnmdnews.com", MOVIE),
        Link("cnm13 正式版免费下载", "网站顶部横幅 · GitHub", CNM13),
        Link("威软科技推广", "VPS 补货监控 · 开源工具集群 70 个开源项目", PROMO),
        Link("RSS 订阅", "cnmdnews.com/?feed=rss2", RSS)
    )

    fun open(ctx: Context, url: String) {
        try {
            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            Toast.makeText(ctx, url, Toast.LENGTH_LONG).show()
        }
    }
}
