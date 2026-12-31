package com.cnmdnews.app

import android.app.Activity
import android.content.res.ColorStateList
import android.text.TextUtils
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Shared programmatic UI pieces (zero-dependency, no AndroidX). */
object Ui {
    /** 夜间模式开关, Settings.apply() 在每个 Activity onCreate 时设置。 */
    var night: Boolean = false

    val BRAND: Int get() = Color.parseColor(if (night) "#EF5350" else "#B71C1C")
    val INK: Int get() = Color.parseColor(if (night) "#E8E8E8" else "#1A1A1A")
    val MUTED: Int get() = Color.parseColor(if (night) "#9E9E9E" else "#757575")
    val DIVIDER: Int get() = Color.parseColor(if (night) "#333333" else "#E0E0E0")
    val CHIP: Int get() = Color.parseColor(if (night) "#2A2A2A" else "#F5F5F5")
    val BG: Int get() = Color.parseColor(if (night) "#121212" else "#FFFFFF")

    /**
     * 把 XML 布局(首页/详情/列表项)按当前夜间状态重染:
     * 白底->BG, chip底->CHIP, 分隔线->DIVIDER, ink/muted 文字->夜间对应色, 品牌红保留。
     */
    fun applyNightToTree(view: View) {
        val bg = view.background
        if (bg is android.graphics.drawable.ColorDrawable) {
            when (bg.color) {
                Color.WHITE -> view.setBackgroundColor(BG)
                Color.parseColor("#F5F5F5") -> view.setBackgroundColor(CHIP)
                Color.parseColor("#E0E0E0") -> view.setBackgroundColor(DIVIDER)
            }
        }
        if (view is TextView) {
            when (view.currentTextColor) {
                Color.parseColor("#1A1A1A") -> view.setTextColor(INK)
                Color.parseColor("#757575") -> view.setTextColor(MUTED)
                Color.parseColor("#B71C1C") -> view.setTextColor(BRAND)
            }
            if (view is android.widget.EditText) {
                view.setHintTextColor(MUTED)
                if (night) view.setTextColor(INK)
            }
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) applyNightToTree(view.getChildAt(i))
        }
    }

    fun dp(ctx: Activity, v: Int) = (v * ctx.resources.displayMetrics.density).toInt()

    /** White top bar with the site logo (logo-v3 red-on-white) + title + optional right button. */
    fun topBar(act: Activity, title: String, rightText: String? = null,
               onRight: (() -> Unit)? = null, onBack: (() -> Unit)? = null): LinearLayout {
        val bar = LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(BG)
            setPadding(dp(act, 12), dp(act, 4), dp(act, 4), dp(act, 4))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 52))
        }
        if (onBack != null) {
            bar.addView(Button(act).apply {
                text = "‹"; textSize = 22f; isAllCaps = false
                setTextColor(BRAND); setBackgroundColor(Color.TRANSPARENT)
                setPadding(dp(act, 4), 0, dp(act, 4), 0)
                setOnClickListener { onBack() }
            })
        }
        bar.addView(ImageView(act).apply {
            setImageResource(R.drawable.logo)
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(dp(act, 78), dp(act, 29))
        })
        bar.addView(TextView(act).apply {
            text = title; textSize = 15f; setTextColor(INK)
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(act, 6), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        if (rightText != null) {
            bar.addView(Button(act).apply {
                text = rightText; isAllCaps = false; setTextColor(BRAND); textSize = 15f
                minWidth = 0; minimumWidth = 0; minHeight = 0; minimumHeight = 0
                setPadding(dp(act, 10), dp(act, 8), dp(act, 12), dp(act, 8))
                setBackgroundColor(Color.TRANSPARENT)
                setOnClickListener { onRight?.invoke() }
            })
        }
        return bar
    }

    fun divider(act: Activity): View = View(act).apply {
        setBackgroundColor(DIVIDER)
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 1))
    }

    fun sectionTitle(act: Activity, text: String): TextView = TextView(act).apply {
        this.text = text; textSize = 15f; setTextColor(BRAND)
        typeface = Typeface.DEFAULT_BOLD
        setPadding(dp(act, 16), dp(act, 18), dp(act, 16), dp(act, 6))
    }

    /** Rounded solid background for buttons. */
    fun roundedBg(act: Activity, color: Int, radiusDp: Int = 8): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(act, radiusDp).toFloat()
            setColor(color)
        }

    fun row(act: Activity, title: String, desc: String? = null,
            onClick: () -> Unit): LinearLayout {
        val row = LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(act, 16), dp(act, 10), dp(act, 12), dp(act, 10))
            isClickable = true
            setBackgroundResource(android.R.drawable.list_selector_background)
            setOnClickListener { onClick() }
        }
        val texts = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        texts.addView(TextView(act).apply {
            text = title; textSize = 16f; setTextColor(INK)
        })
        if (!desc.isNullOrEmpty()) texts.addView(TextView(act).apply {
            text = desc; textSize = 13f; setTextColor(MUTED)
            setPadding(0, dp(act, 2), 0, 0)
        })
        row.addView(texts)
        row.addView(TextView(act).apply {
            text = "›"; textSize = 20f; setTextColor(MUTED)
            setPadding(dp(act, 8), 0, 0, 0)
        })
        return row
    }

    fun scrollColumn(act: Activity): Pair<ScrollView, LinearLayout> {
        val col = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val scroll = ScrollView(act).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            addView(col)
        }
        return scroll to col
    }

    fun rootColumn(act: Activity): LinearLayout = LinearLayout(act).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundColor(BG)
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    }

    /** Bottom navigation: 首页 / 发现 / 我的 (图标+文字, 选中红未选中灰, 与首页一致) */
    fun bottomNav(act: Activity, current: String, onHome: () -> Unit,
                  onDiscover: () -> Unit, onMe: () -> Unit): LinearLayout {
        val nav = LinearLayout(act).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(BG)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(act, 56))
        }
        listOf(
            Triple("首页", R.drawable.ic_home, onHome),
            Triple("发现", R.drawable.ic_discover, onDiscover),
            Triple("我的", R.drawable.ic_me, onMe)
        ).forEach { (label, icon, fn) ->
            val sel = label == current
            val color = if (sel) BRAND else MUTED
            nav.addView(Button(act).apply {
                text = label; isAllCaps = false; textSize = 12f
                gravity = Gravity.CENTER
                compoundDrawablePadding = dp(act, 2)
                setCompoundDrawablesWithIntrinsicBounds(0, icon, 0, 0)
                compoundDrawableTintList = ColorStateList.valueOf(color)
                minWidth = 0; minimumWidth = 0; minHeight = 0; minimumHeight = 0
                setPadding(0, dp(act, 6), 0, dp(act, 4))
                setTextColor(color)
                typeface = if (sel) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                setBackgroundColor(Color.TRANSPARENT)
                layoutParams = LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                setOnClickListener { if (!sel) fn() }
            })
        }
        return nav
    }
}
