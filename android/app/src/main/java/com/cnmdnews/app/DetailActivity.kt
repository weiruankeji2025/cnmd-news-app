package com.cnmdnews.app

import android.content.Intent
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.text.Html
import android.view.View
import android.app.AlertDialog
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.app.Activity
import android.speech.tts.TextToSpeech
import java.util.Locale
import java.util.concurrent.Executors

class DetailActivity : Activity() {

    private val io = Executors.newSingleThreadExecutor()
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var speaking = false
    private var plainText: String = ""
    private var heroUrl: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Settings.apply(this)
        setContentView(R.layout.activity_detail)
        Ui.applyNightToTree(findViewById(android.R.id.content))

        val postId = intent.getIntExtra("post_id", 0)
        val english = intent.getBooleanExtra("english", false)
        var link = intent.getStringExtra("link") ?: ""

        val tvTitle = findViewById<TextView>(R.id.tvTitle)
        val tvMeta = findViewById<TextView>(R.id.tvMeta)
        val tvBody = findViewById<TextView>(R.id.tvBody)
        val tvStatus = findViewById<TextView>(R.id.tvStatus)
        val ivHero = findViewById<ImageView>(R.id.ivHero)

        fun applyFont() {
            tvBody.textSize = Settings.fontSp(this)
            tvTitle.textSize = Settings.fontSp(this) + 5f
        }
        applyFont()
        findViewById<Button>(R.id.btnFont).setOnClickListener {
            val next = (Settings.fontIndex(this) + 1) % Settings.FONT_LABELS.size
            Settings.setFontIndex(this, next)
            applyFont()
            Toast.makeText(this, "字号：${Settings.FONT_LABELS[next]}",
                Toast.LENGTH_SHORT).show()
        }
        ivHero.setOnClickListener {
            val url = heroUrl
            if (!url.isNullOrEmpty()) startActivity(
                Intent(this, ImageViewerActivity::class.java).putExtra("url", url))
        }
        setupListen(english)
        findViewById<Button>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<Button>(R.id.btnTg).setOnClickListener { Site.open(this, Site.TG) }

        // 收藏 / 分享 / 历史(本地)
        var currentItem = Store.Item(postId, intent.getStringExtra("title") ?: "",
            intent.getStringExtra("image"), link, intent.getStringExtra("date") ?: "",
            intent.getStringExtra("category") ?: "")
        val btnFav = findViewById<Button>(R.id.btnFav)
        fun updateFav() {
            btnFav.text = if (Store.isFavorite(this, postId)) "★ 已收藏" else "☆ 收藏"
        }
        updateFav()
        btnFav.setOnClickListener {
            val now = Store.toggleFavorite(this, currentItem)
            updateFav()
            Toast.makeText(this, if (now) "已收藏" else "已取消收藏", Toast.LENGTH_SHORT).show()
        }
        findViewById<Button>(R.id.btnShare).setOnClickListener {
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, currentItem.title)
                putExtra(Intent.EXTRA_TEXT, currentItem.title + "\n" + link)
            }
            startActivity(Intent.createChooser(share, "分享"))
        }
        if (currentItem.title.isNotEmpty()) Store.addHistory(this, currentItem)
        loadComments(postId)
        setupCommentInput(postId)
        findViewById<Button>(R.id.btnOpenWeb).setOnClickListener {
            if (link.isNotEmpty()) {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)))
            }
        }

        tvStatus.text = if (english) "Loading…" else "加载中…"

        io.execute {
            try {
                val post = Api.fetchPost(postId, english)
                runOnUiThread {
                    link = post.link
                    currentItem = Store.Item(post.id, post.title, post.imageUrl,
                        post.link, post.date, post.categoryName)
                    Store.addHistory(this, currentItem)
                    tvTitle.text = post.title
                    tvMeta.text = listOf(
                        "CNMD NEWS",
                        post.categoryName,
                        post.date.replace("T", " ").take(16)
                    ).filter { it.isNotEmpty() }.joinToString(" · ")
                    heroUrl = post.imageUrl
                    plainText = post.title + "。" +
                        Html.fromHtml(post.contentHtml, Html.FROM_HTML_MODE_LEGACY)
                            .toString()
                    ImageLoader.load(post.imageUrl, ivHero)
                    loadRelated(post)
                    tvStatus.visibility = View.GONE
                    renderBody(tvBody, post.contentHtml)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    tvStatus.text = (if (english) "Load failed: " else "加载失败：") + e.message
                }
            }
        }
    }

    /** Native HTML rendering; inline <img> are downloaded and swapped in when ready. */
    private fun renderBody(tv: TextView, html: String) {
        val width = resources.displayMetrics.widthPixels - (32 * resources.displayMetrics.density).toInt()
        val getter = Html.ImageGetter { source ->
            val placeholder = BitmapDrawable(resources, android.graphics.Bitmap.createBitmap(1, 1, android.graphics.Bitmap.Config.ARGB_8888))
            placeholder.setBounds(0, 0, width, width * 9 / 16)
            if (!source.isNullOrEmpty()) {
                val url = if (source.startsWith("//")) "https:$source" else source
                ImageLoader.fetch(url) { bmp ->
                    if (bmp != null && bmp.width > 0) {
                        val h = width * bmp.height / bmp.width
                        val drawable: Drawable = BitmapDrawable(resources, bmp)
                        drawable.setBounds(0, 0, width, h)
                        // Re-render with the real image in place of the placeholder
                        tv.text = Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY,
                            Html.ImageGetter { src ->
                                if (src == source) drawable else placeholder
                            }, null)
                    }
                }
            }
            placeholder
        }
        tv.text = Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY, getter, null)
    }

    /** 听新闻: 系统 TTS 朗读标题+正文, 再点停止。无 TTS 引擎时明确提示。 */
    private fun setupListen(english: Boolean) {
        val btn = findViewById<Button>(R.id.btnListen)
        btn.setOnClickListener {
            if (speaking) {
                tts?.stop(); speaking = false; btn.text = "🔊 听新闻"
                return@setOnClickListener
            }
            if (plainText.isBlank()) {
                Toast.makeText(this, "文章加载完再听", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            fun speak() {
                val engine = tts ?: return
                engine.language = if (english) Locale.ENGLISH else Locale.CHINESE
                // TTS 单次长度有限, 分段入队
                val chunks = plainText.chunked(800)
                chunks.forEachIndexed { i, chunk ->
                    engine.speak(chunk,
                        if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD,
                        null, "cnmd-$i")
                }
                speaking = true; btn.text = "⏹ 停止"
            }
            if (tts == null) {
                btn.text = "准备中…"
                tts = TextToSpeech(this) { status ->
                    runOnUiThread {
                        ttsReady = status == TextToSpeech.SUCCESS
                        if (ttsReady) speak() else {
                            btn.text = "🔊 听新闻"
                            Toast.makeText(this, "系统语音引擎不可用",
                                Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            } else if (ttsReady) speak()
            else Toast.makeText(this, "系统语音引擎不可用", Toast.LENGTH_SHORT).show()
        }
    }

    /** 相关推荐: 同栏目最新文章(接口无推荐算法, 不编造), 排除本文。 */
    private fun loadRelated(post: Post) {
        val box = findViewById<LinearLayout>(R.id.relatedBox)
        val english = intent.getBooleanExtra("english", false)
        val catId = Api.CATEGORIES.firstOrNull {
            it.second.first == post.categoryName || it.second.second == post.categoryName
        }?.first ?: 0
        io.execute {
            val related = try {
                Api.fetchPosts(catId, 1, null, english)
                    .filter { it.id != post.id }.take(5)
            } catch (_: Exception) { emptyList() }
            runOnUiThread {
                box.removeAllViews()
                if (related.isEmpty()) {
                    findViewById<TextView>(R.id.tvRelatedTitle).visibility = View.GONE
                } else related.forEach { r ->
                    box.addView(Ui.row(this, r.title,
                        listOf(r.categoryName, r.date.replace("T", " ").take(16))
                            .filter { it.isNotEmpty() }.joinToString(" · ")) {
                        startActivity(Intent(this, DetailActivity::class.java)
                            .putExtra("post_id", r.id)
                            .putExtra("english", english)
                            .putExtra("link", r.link)
                            .putExtra("title", r.title)
                            .putExtra("image", r.imageUrl)
                            .putExtra("date", r.date)
                            .putExtra("category", r.categoryName))
                    })
                    box.addView(Ui.divider(this))
                }
            }
        }
    }

    /** 发表评论: 未登录先提示登录; 已登录走 Auth.postComment(Basic 应用密码认证)。 */
    private fun setupCommentInput(postId: Int) {
        val et = findViewById<EditText>(R.id.etComment)
        val btn = findViewById<Button>(R.id.btnSendComment)
        if (!Auth.isLoggedIn(this)) et.hint = "登录后发表评论"
        btn.setOnClickListener {
            if (!Auth.isLoggedIn(this)) {
                AlertDialog.Builder(this)
                    .setTitle("请先登录")
                    .setMessage("登录后才能发表评论，账号与网站通用。")
                    .setPositiveButton("去登录") { _, _ ->
                        startActivity(Intent(this, AuthActivity::class.java))
                    }
                    .setNegativeButton("取消", null)
                    .show()
                return@setOnClickListener
            }
            val text = et.text.toString().trim()
            if (text.isEmpty()) {
                Toast.makeText(this, "评论不能为空", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (text.length > 1000) {
                Toast.makeText(this, "评论太长了(最多 1000 字)", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            btn.isEnabled = false
            btn.text = "发送中…"
            io.execute {
                try {
                    val status = Auth.postComment(this, postId, text)
                    runOnUiThread {
                        btn.isEnabled = true; btn.text = "发送"
                        et.setText("")
                        Toast.makeText(this,
                            if (status == "hold") "已提交，待审核" else "评论已发布",
                            Toast.LENGTH_SHORT).show()
                        loadComments(postId)
                    }
                } catch (e: Exception) {
                    runOnUiThread {
                        btn.isEnabled = true; btn.text = "发送"
                        Toast.makeText(this, e.message ?: "评论失败",
                            Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    private fun loadComments(postId: Int) {
        val box = findViewById<LinearLayout>(R.id.commentsBox)
        io.execute {
            val comments = try { Api.fetchComments(postId) } catch (_: Exception) { emptyList() }
            runOnUiThread {
                box.removeAllViews()
                if (comments.isEmpty()) {
                    box.addView(TextView(this).apply {
                        text = "暂无评论"; setTextColor(Ui.MUTED); textSize = 13f
                        setPadding(0, Ui.dp(this@DetailActivity, 8), 0, 0)
                    })
                } else comments.forEach { c ->
                    val row = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        setPadding(0, Ui.dp(this@DetailActivity, 12), 0, 0)
                    }
                    val iv = ImageView(this).apply {
                        layoutParams = LinearLayout.LayoutParams(
                            Ui.dp(this@DetailActivity, 32), Ui.dp(this@DetailActivity, 32))
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        setBackgroundResource(R.drawable.avatar_placeholder)
                    }
                    if (c.avatarUrl.isNotEmpty()) ImageLoader.load(c.avatarUrl, iv)
                    row.addView(iv)
                    val texts = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(Ui.dp(this@DetailActivity, 10), 0, 0, 0)
                        layoutParams = LinearLayout.LayoutParams(0,
                            LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    texts.addView(TextView(this).apply {
                        text = c.author + " · " + c.date.replace("T", " ").take(16)
                        setTextColor(Ui.BRAND); textSize = 13f
                    })
                    texts.addView(TextView(this).apply {
                        text = c.text; setTextColor(Ui.INK); textSize = 14f
                        setPadding(0, Ui.dp(this@DetailActivity, 3), 0, 0)
                    })
                    row.addView(texts)
                    box.addView(row)
                }
            }
        }
    }

    override fun onDestroy() {
        tts?.stop(); tts?.shutdown()
        io.shutdown()
        super.onDestroy()
    }
}
