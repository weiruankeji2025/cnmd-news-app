package com.cnmdnews.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.ListView
import android.widget.TextView

/** 我的收藏 / 浏览历史(本地)。 */
class SavedListActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Settings.apply(this)
        val kind = intent.getStringExtra("kind") ?: "favorites"
        val title = if (kind == "history") "浏览历史" else "我的收藏"
        val items = (if (kind == "history") Store.history(this) else Store.favorites(this)).toMutableList()
        val english = getSharedPreferences("cnmd", MODE_PRIVATE).getBoolean("english", false)

        val root = Ui.rootColumn(this)
        root.addView(Ui.topBar(this, title, onBack = { finish() }))
        root.addView(Ui.divider(this))
        if (items.isEmpty()) {
            root.addView(TextView(this).apply {
                text = if (kind == "history") "暂无浏览记录" else "暂无收藏,在文章页点 ☆ 收藏"
                setTextColor(Ui.MUTED); gravity = Gravity.CENTER
                layoutParams = android.widget.LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            })
        } else {
            val list = ListView(this).apply {
                divider = null; dividerHeight = 0
                layoutParams = android.widget.LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
                adapter = object : BaseAdapter() {
                    override fun getCount() = items.size
                    override fun getItem(p: Int) = items[p]
                    override fun getItemId(p: Int) = items[p].id.toLong()
                    override fun getView(p: Int, convertView: View?, parent: ViewGroup): View {
                        val v = convertView ?: LayoutInflater.from(parent.context)
                            .inflate(R.layout.item_news, parent, false)
                        Ui.applyNightToTree(v)
                        val item = items[p]
                        v.findViewById<TextView>(R.id.tvTitle).text = item.title
                        v.findViewById<TextView>(R.id.tvExcerpt).visibility = View.GONE
                        v.findViewById<TextView>(R.id.tvMeta).text =
                            listOf(item.category, item.date.replace("T", " ").take(16))
                                .filter { it.isNotEmpty() }.joinToString(" · ")
                        ImageLoader.load(item.imageUrl, v.findViewById<ImageView>(R.id.ivThumb))
                        return v
                    }
                }
                setOnItemLongClickListener { _, _, pos, _ ->
                    val item = items[pos]
                    android.app.AlertDialog.Builder(this@SavedListActivity)
                        .setTitle(if (kind == "history") "删除这条历史？" else "取消收藏？")
                        .setMessage(item.title)
                        .setPositiveButton("删除") { _, _ ->
                            Store.remove(this@SavedListActivity, kind, item.id)
                            recreate()
                        }
                        .setNegativeButton("取消", null)
                        .show()
                    true
                }
                setOnItemClickListener { _, _, pos, _ ->
                    val item = items[pos]
                    startActivity(Intent(this@SavedListActivity, DetailActivity::class.java)
                        .putExtra("post_id", item.id).putExtra("english", english)
                        .putExtra("link", item.link).putExtra("title", item.title)
                        .putExtra("image", item.imageUrl).putExtra("date", item.date)
                        .putExtra("category", item.category))
                }
            }
            root.addView(list)
        }
        setContentView(root)
    }
}
