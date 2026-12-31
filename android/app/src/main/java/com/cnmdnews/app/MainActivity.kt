package com.cnmdnews.app

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.abs

class MainActivity : Activity() {

    private val io = Executors.newSingleThreadExecutor()
    private val posts = mutableListOf<Post>()
    private lateinit var adapter: NewsAdapter
    private lateinit var listView: ListView
    private lateinit var tvStatus: TextView
    private lateinit var tabBar: LinearLayout
    private lateinit var btnLang: Button

    private var categoryId = 0
    private var page = 1
    private var loading = false
    private var endReached = false
    private var searchQuery: String? = null
    private var english = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Settings.apply(this)
        setContentView(R.layout.activity_main)
        Ui.applyNightToTree(findViewById(android.R.id.content))

        english = getSharedPreferences("cnmd", MODE_PRIVATE).getBoolean("english", false)

        listView = findViewById(R.id.listView)
        tvStatus = findViewById(R.id.tvStatus)
        tabBar = findViewById(R.id.tabBar)
        btnLang = findViewById(R.id.btnLang)

        adapter = NewsAdapter()
        listView.adapter = adapter
        listView.setOnItemClickListener { _, _, position, _ ->
            val post = posts.getOrNull(position) ?: return@setOnItemClickListener
            startActivity(
                Intent(this, DetailActivity::class.java)
                    .putExtra("post_id", post.id)
                    .putExtra("english", english)
                    .putExtra("link", post.link)
                    .putExtra("title", post.title)
                    .putExtra("image", post.imageUrl)
                    .putExtra("date", post.date)
                    .putExtra("category", post.categoryName)
            )
        }
        listView.setOnScrollListener(object : AbsListView.OnScrollListener {
            override fun onScrollStateChanged(view: AbsListView?, scrollState: Int) {}
            override fun onScroll(
                view: AbsListView?, firstVisible: Int, visibleCount: Int, totalCount: Int
            ) {
                if (!loading && !endReached && totalCount > 0 &&
                    firstVisible + visibleCount >= totalCount - 5
                ) loadMore()
            }
        })
        setupPullToRefresh()

        btnLang.setOnClickListener {
            english = !english
            getSharedPreferences("cnmd", MODE_PRIVATE).edit()
                .putBoolean("english", english).apply()
            buildTabs()
            updateLangButton()
            refresh()
        }
        updateLangButton()

        val searchBar = findViewById<LinearLayout>(R.id.searchBar)
        val etSearch = findViewById<EditText>(R.id.etSearch)
        val historyBox = findViewById<LinearLayout>(R.id.searchHistoryBox)
        fun renderSearchHistory() {
            historyBox.removeAllViews()
            val history = Store.searchHistory(this)
            if (searchBar.visibility != View.VISIBLE || history.isEmpty()) {
                historyBox.visibility = View.GONE
                return
            }
            historyBox.visibility = View.VISIBLE
            val head = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
            }
            head.addView(TextView(this).apply {
                text = "搜索历史"; textSize = 13f; setTextColor(Ui.MUTED)
                layoutParams = LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            head.addView(Button(this).apply {
                text = "清空"; isAllCaps = false; textSize = 13f
                setTextColor(Ui.BRAND); setBackgroundColor(0)
                minWidth = 0; minimumWidth = 0
                setOnClickListener {
                    Store.clearSearchHistory(this@MainActivity)
                    renderSearchHistory()
                }
            })
            historyBox.addView(head)
            history.forEach { q ->
                historyBox.addView(TextView(this).apply {
                    text = q; textSize = 15f; setTextColor(Ui.INK)
                    setPadding(0, dp(8), 0, dp(8))
                    isClickable = true
                    setOnClickListener {
                        etSearch.setText(q)
                        searchQuery = q
                        buildTabs()
                        refresh()
                    }
                })
            }
        }
        findViewById<Button>(R.id.btnSearch).setOnClickListener {
            searchBar.visibility =
                if (searchBar.visibility == View.VISIBLE) View.GONE else View.VISIBLE
            renderSearchHistory()
            if (searchBar.visibility == View.GONE && searchQuery != null) {
                searchQuery = null
                buildTabs()
                refresh()
            }
        }
        fun doSearch() {
            val q = etSearch.text.toString().trim()
            searchQuery = q.ifEmpty { null }
            if (q.isNotEmpty()) Store.addSearchHistory(this, q)
            renderSearchHistory()
            buildTabs()
            refresh()
        }
        findViewById<Button>(R.id.btnDoSearch).setOnClickListener { doSearch() }
        etSearch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) { doSearch(); true } else false
        }

        // 顶栏下日期条(只留日期星期, 友链在发现页)
        val now = java.util.Calendar.getInstance()
        val week = arrayOf("星期日","星期一","星期二","星期三","星期四","星期五","星期六")
        findViewById<TextView>(R.id.tvDate).text =
            "%d年%d月%d日 %s".format(now.get(java.util.Calendar.YEAR),
                now.get(java.util.Calendar.MONTH) + 1,
                now.get(java.util.Calendar.DAY_OF_MONTH),
                week[now.get(java.util.Calendar.DAY_OF_WEEK) - 1])
        findViewById<Button>(R.id.btnDiscover).setOnClickListener {
            startActivity(Intent(this, DiscoverActivity::class.java)) }
        findViewById<Button>(R.id.btnMe).setOnClickListener {
            startActivity(Intent(this, MeActivity::class.java)) }

        buildTabs()
        refresh()
    }

    /** Simple pull-to-refresh: drag down while already at the top. */
    private fun setupPullToRefresh() {
        var startY = 0f
        var pulling = false
        listView.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startY = event.y
                    pulling = listView.firstVisiblePosition == 0 &&
                        (listView.getChildAt(0)?.top ?: 0) >= 0
                }
                MotionEvent.ACTION_MOVE -> {
                    if (pulling && !loading && event.y - startY > 220) {
                        showStatus(if (english) "Release to refresh" else "松开刷新")
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (pulling && !loading && abs(event.y - startY) > 220 &&
                        event.y > startY
                    ) {
                        refresh()
                    }
                    pulling = false
                }
            }
            false
        }
    }

    private fun updateLangButton() {
        btnLang.text = if (english) "中文" else "EN"
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    /** 五栏等宽一屏放下(不横滑), 选中红底白字圆角胶囊。 */
    private fun buildTabs() {
        tabBar.removeAllViews()
        for ((id, names) in Api.CATEGORIES) {
            val selected = id == categoryId && searchQuery == null
            val btn = Button(this).apply {
                text = if (english) names.second else names.first
                isAllCaps = false
                textSize = 15f
                maxLines = 1
                minWidth = 0
                minimumWidth = 0
                minHeight = 0
                minimumHeight = 0
                setPadding(0, 0, 0, 0)
                setTextColor(if (selected) 0xFFFFFFFF.toInt() else Ui.INK)
                background = GradientDrawable().apply {
                    cornerRadius = dp(20).toFloat()
                    setColor(if (selected) Ui.BRAND else Ui.CHIP)
                }
                typeface = if (selected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f).apply {
                    marginStart = dp(3); marginEnd = dp(3)
                }
                setOnClickListener {
                    categoryId = id
                    searchQuery = null
                    buildTabs()
                    refresh()
                }
            }
            tabBar.addView(btn)
        }
    }

    private fun refresh() {
        page = 1
        endReached = false
        loadPage(replace = true)
    }

    private fun loadMore() {
        page++
        loadPage(replace = false)
    }

    private fun loadPage(replace: Boolean) {
        if (loading) return
        loading = true
        if (replace) showStatus(if (english) "Loading…" else "加载中…")
        val cat = categoryId
        val p = page
        val q = searchQuery
        val en = english
        io.execute {
            try {
                val result = Api.fetchPosts(cat, p, q, en)
                runOnUiThread {
                    loading = false
                    if (replace) posts.clear()
                    if (result.isEmpty()) {
                        endReached = true
                        if (posts.isEmpty()) showStatus(if (en) "No articles" else "暂无内容")
                        else showStatus(null)
                    } else {
                        posts.addAll(result)
                        if (result.size < Api.PAGE_SIZE) endReached = true
                        showStatus(null)
                    }
                    adapter.notifyDataSetChanged()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    loading = false
                    if (!replace && page > 1) page--
                    val msg = if (en) "Load failed, pull to retry" else "加载失败，下拉重试"
                    if (posts.isEmpty()) showStatus(msg)
                    Toast.makeText(this, "$msg (${e.message})", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun showStatus(text: String?) {
        if (text == null) tvStatus.visibility = View.GONE
        else {
            tvStatus.text = text
            tvStatus.visibility = View.VISIBLE
        }
    }

    override fun onResume() {
        super.onResume()
        if (Settings.isNight(this) != Ui.night) { recreate(); return }
        if (::adapter.isInitialized) adapter.notifyDataSetChanged()
    }

    override fun onDestroy() {
        io.shutdown()
        super.onDestroy()
    }

    inner class NewsAdapter : BaseAdapter() {
        override fun getCount() = posts.size
        override fun getItem(position: Int) = posts[position]
        override fun getItemId(position: Int) = posts[position].id.toLong()
        override fun getViewTypeCount() = 2
        // 第一篇头条大图卡, 其余左文右图小卡(搜索/栏目列表同样式)
        override fun getItemViewType(position: Int) = if (position == 0) 0 else 1

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val layout = if (getItemViewType(position) == 0)
                R.layout.item_news_headline else R.layout.item_news
            val view = convertView ?: LayoutInflater.from(parent.context)
                .inflate(layout, parent, false)
            Ui.applyNightToTree(view)
            val post = posts[position]
            view.findViewById<TextView>(R.id.tvTitle).text = post.title
            val excerpt = view.findViewById<TextView>(R.id.tvExcerpt)
            excerpt.text = post.excerpt
            excerpt.visibility = if (post.excerpt.isEmpty()) View.GONE else View.VISIBLE
            view.findViewById<TextView>(R.id.tvMeta).text =
                listOf(post.categoryName, formatDate(post.date))
                    .filter { it.isNotEmpty() }.joinToString(" · ")
            ImageLoader.load(post.imageUrl, view.findViewById<ImageView>(R.id.ivThumb))
            return view
        }

        private fun formatDate(raw: String): String {
            // WP date 是站点本地时间(Asia/Shanghai), 形如 2026-12-31T15:17:53
            return try {
                val input = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
                val date = input.parse(raw) ?: return raw
                val diffMin = (System.currentTimeMillis() - date.time) / 60000
                when {
                    diffMin < 1 -> "刚刚"
                    diffMin < 60 -> "${diffMin} 分钟前"
                    diffMin < 60 * 24 -> "${diffMin / 60} 小时前"
                    else -> SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(date)
                }
            } catch (_: Exception) {
                raw.replace("T", " ").take(16)
            }
        }
    }
}
