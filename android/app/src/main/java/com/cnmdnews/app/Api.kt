package com.cnmdnews.app

import android.text.Html
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** One news post, language-resolved at parse time. */
data class Post(
    val id: Int,
    val title: String,
    val excerpt: String,
    val contentHtml: String,
    val date: String,
    val link: String,
    val imageUrl: String?,
    val categoryName: String
)

object Api {
    // 实测(2026-12-31): /wp-json/... 返回 404, 必须带 index.php 前缀;
    // ?rest_route=/wp/v2/... 也可用。分类: 国内=2 国际=3 财经=4 科技=5。
    private const val BASE = "https://www.cnmdnews.com/index.php/wp-json/wp/v2"
    const val PAGE_SIZE = 20

    val CATEGORIES = listOf(
        0 to ("最新" to "Latest"),
        2 to ("国内" to "China"),
        3 to ("国际" to "World"),
        4 to ("财经" to "Business"),
        5 to ("科技" to "Tech")
    )

    private fun get(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15000
        conn.readTimeout = 20000
        conn.setRequestProperty("User-Agent", "CNMDNews-Android/0.6.0")
        conn.setRequestProperty("Accept", "application/json")
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = BufferedReader(InputStreamReader(stream, "UTF-8")).use { it.readText() }
            if (code !in 200..299) throw RuntimeException("HTTP $code")
            return text
        } finally {
            conn.disconnect()
        }
    }

    private fun stripHtml(html: String): String =
        Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY).toString().trim()

    private fun parsePost(obj: JSONObject, english: Boolean): Post {
        val meta = obj.optJSONObject("meta")
        val titleZh = stripHtml(obj.optJSONObject("title")?.optString("rendered") ?: "")
        val excerptZh = stripHtml(obj.optJSONObject("excerpt")?.optString("rendered") ?: "")
        val contentZh = obj.optJSONObject("content")?.optString("rendered") ?: ""

        // 英文版存在 meta 字段(实测): _cnmd_title_en / _cnmd_excerpt_en / _cnmd_content_en(纯文本,空行分段)
        val titleEn = meta?.optString("_cnmd_title_en")?.trim().orEmpty()
        val excerptEn = meta?.optString("_cnmd_excerpt_en")?.trim().orEmpty()
        val contentEn = meta?.optString("_cnmd_content_en")?.trim().orEmpty()

        val useEn = english && titleEn.isNotEmpty()
        val content = if (useEn && contentEn.isNotEmpty()) {
            contentEn.split(Regex("\\n\\s*\\n"))
                .joinToString("") { "<p>${it.trim().replace("\n", "<br/>")}</p>" }
        } else contentZh

        // 特色图: _embedded["wp:featuredmedia"][0].media_details.sizes
        var image: String? = null
        val embedded = obj.optJSONObject("_embedded")
        val mediaArr = embedded?.optJSONArray("wp:featuredmedia")
        if (mediaArr != null && mediaArr.length() > 0) {
            val media = mediaArr.optJSONObject(0)
            val sizes = media?.optJSONObject("media_details")?.optJSONObject("sizes")
            image = sizes?.optJSONObject("cnmd-card")?.optString("source_url")?.takeIf { it.isNotEmpty() }
                ?: sizes?.optJSONObject("medium_large")?.optString("source_url")?.takeIf { it.isNotEmpty() }
                ?: media?.optString("source_url")?.takeIf { it.isNotEmpty() }
        }

        var catName = ""
        val terms = embedded?.optJSONArray("wp:term")
        if (terms != null && terms.length() > 0) {
            val first = terms.optJSONArray(0)
            if (first != null && first.length() > 0) {
                catName = first.optJSONObject(0)?.optString("name") ?: ""
            }
        }

        return Post(
            id = obj.optInt("id"),
            title = if (useEn) titleEn else titleZh,
            excerpt = if (useEn && excerptEn.isNotEmpty()) excerptEn else excerptZh,
            contentHtml = content,
            date = obj.optString("date"),
            link = obj.optString("link"),
            imageUrl = image,
            categoryName = catName
        )
    }

    /** Returns posts; empty list means no more pages. Throws on network/HTTP error. */
    fun fetchPosts(categoryId: Int, page: Int, search: String?, english: Boolean): List<Post> {
        val sb = StringBuilder("$BASE/posts?per_page=$PAGE_SIZE&page=$page&_embed=1")
        sb.append("&_fields=id,date,link,title,excerpt,content,categories,featured_media,meta,_links,_embedded")
        if (categoryId > 0) sb.append("&categories=$categoryId")
        if (!search.isNullOrBlank()) {
            sb.append("&search=").append(URLEncoder.encode(search.trim(), "UTF-8"))
        }
        val arr = org.json.JSONArray(get(sb.toString()))
        return (0 until arr.length()).map { parsePost(arr.getJSONObject(it), english) }
    }

    fun fetchPost(id: Int, english: Boolean): Post {
        val obj = JSONObject(get("$BASE/posts/$id?_embed=1"))
        return parsePost(obj, english)
    }

    data class SitePage(val title: String, val contentHtml: String, val link: String)

    /** 关于我们/联系我们/隐私政策 等静态页(WP pages 接口)。 */
    fun fetchPage(slug: String): SitePage {
        val arr = org.json.JSONArray(get("$BASE/pages?slug=$slug&_fields=title,content,link"))
        if (arr.length() == 0) throw RuntimeException("页面不存在")
        val o = arr.getJSONObject(0)
        return SitePage(
            stripHtml(o.optJSONObject("title")?.optString("rendered") ?: slug),
            o.optJSONObject("content")?.optString("rendered") ?: "",
            o.optString("link"))
    }

    data class Stats(val todayPv: Long, val todayUv: Long, val online: Long, val total: Long)

    /** 网站页脚/悬浮窗的访问统计(wr-traffic 接口, 实测公开)。 */
    fun fetchStats(): Stats {
        val o = JSONObject(get("https://www.cnmdnews.com/index.php/wp-json/wr-traffic/v1/summary"))
        return Stats(o.optLong("today_pv"), o.optLong("today_uv"),
            o.optLong("online"), o.optLong("total"))
    }

    data class Comment(val author: String, val date: String, val text: String,
                       val avatarUrl: String)

    fun fetchComments(postId: Int): List<Comment> {
        val arr = org.json.JSONArray(
            get("$BASE/comments?post=$postId&per_page=50&order=asc" +
                "&_fields=author_name,date,content,author_avatar_urls"))
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            val avatars = o.optJSONObject("author_avatar_urls")
            val avatar = avatars?.optString("96")?.ifEmpty { null }
                ?: avatars?.optString("48") ?: ""
            Comment(o.optString("author_name"), o.optString("date"),
                stripHtml(o.optJSONObject("content")?.optString("rendered") ?: ""),
                avatar)
        }
    }
}
