package com.cnmdnews.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** 本地收藏 + 浏览历史(SharedPreferences 存 JSON, 不依赖后端)。 */
object Store {
    data class Item(
        val id: Int, val title: String, val imageUrl: String?,
        val link: String, val date: String, val category: String
    )

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("cnmd_store", Context.MODE_PRIVATE)

    private fun read(ctx: Context, key: String): MutableList<Item> {
        val raw = prefs(ctx).getString(key, "[]") ?: "[]"
        val arr = try { JSONArray(raw) } catch (_: Exception) { JSONArray() }
        val out = mutableListOf<Item>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(Item(o.optInt("id"), o.optString("title"),
                o.optString("img").ifEmpty { null }, o.optString("link"),
                o.optString("date"), o.optString("cat")))
        }
        return out
    }

    private fun write(ctx: Context, key: String, items: List<Item>) {
        val arr = JSONArray()
        items.forEach {
            arr.put(JSONObject().put("id", it.id).put("title", it.title)
                .put("img", it.imageUrl ?: "").put("link", it.link)
                .put("date", it.date).put("cat", it.category))
        }
        prefs(ctx).edit().putString(key, arr.toString()).apply()
    }

    fun favorites(ctx: Context) = read(ctx, "favorites")
    fun history(ctx: Context) = read(ctx, "history")
    fun isFavorite(ctx: Context, id: Int) = favorites(ctx).any { it.id == id }

    /** Returns true if now favorited. */
    fun toggleFavorite(ctx: Context, item: Item): Boolean {
        val list = favorites(ctx)
        return if (list.any { it.id == item.id }) {
            write(ctx, "favorites", list.filter { it.id != item.id }); false
        } else {
            list.add(0, item); write(ctx, "favorites", list.take(200)); true
        }
    }

    fun addHistory(ctx: Context, item: Item) {
        val list = history(ctx).filter { it.id != item.id }.toMutableList()
        list.add(0, item)
        write(ctx, "history", list.take(100))
    }

    fun clearHistory(ctx: Context) = write(ctx, "history", emptyList())

    /** 删除单条收藏/历史。 */
    fun remove(ctx: Context, kind: String, id: Int) {
        val key = if (kind == "history") "history" else "favorites"
        write(ctx, key, read(ctx, key).filter { it.id != id })
    }

    // ---------- 搜索历史(本地, 最多 10 条) ----------

    fun searchHistory(ctx: Context): List<String> {
        val raw = prefs(ctx).getString("search_history", "[]") ?: "[]"
        val arr = try { JSONArray(raw) } catch (_: Exception) { JSONArray() }
        return (0 until arr.length()).mapNotNull { arr.optString(it).ifEmpty { null } }
    }

    fun addSearchHistory(ctx: Context, query: String) {
        val q = query.trim()
        if (q.isEmpty()) return
        val list = (listOf(q) + searchHistory(ctx).filter { it != q }).take(10)
        prefs(ctx).edit().putString("search_history", JSONArray(list).toString()).apply()
    }

    fun clearSearchHistory(ctx: Context) =
        prefs(ctx).edit().remove("search_history").apply()
}
