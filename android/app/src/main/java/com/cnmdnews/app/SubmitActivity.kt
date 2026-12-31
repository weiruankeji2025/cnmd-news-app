package com.cnmdnews.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.Executors

/**
 * 我要投稿(v0.6.0)。
 *
 * 已登录: POST /wp-json/cnmd-app/v1/submissions(Basic 应用密码认证)
 * {title, category, content, contact}, 只有接口 2xx 才报「投稿已提交，待审核」。
 * 接口 404/405(后端未上线)或未登录: 不假装成功, 弹窗说明后可一键邮件投稿
 * (ACTION_SENDTO 打开邮件应用, 主题/正文预填好, 发不发由用户在邮件应用里确认)。
 * 草稿本地自动保存(SharedPreferences), 退出再进恢复, 提交成功后清空;
 * 邮件投稿不清空草稿(邮件可能没发出去)。
 */
class SubmitActivity : Activity() {
    private val io = Executors.newSingleThreadExecutor()

    private lateinit var etTitle: EditText
    private lateinit var etContent: EditText
    private lateinit var etContact: EditText
    private lateinit var tvCount: TextView
    private lateinit var btnSubmit: Button
    private val catButtons = mutableListOf<Button>()
    private var categoryId = CATEGORIES[0].second
    private var submitting = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Settings.apply(this)
        val root = Ui.rootColumn(this)
        root.addView(Ui.topBar(this, "我要投稿", onBack = { finish() }))
        root.addView(Ui.divider(this))
        val (scroll, col) = Ui.scrollColumn(this)
        root.addView(scroll)

        val pad = Ui.dp(this, 16)
        col.setPadding(pad, Ui.dp(this, 8), pad, Ui.dp(this, 24))

        fun label(text: String) = TextView(this).apply {
            this.text = text; textSize = 15f; setTextColor(Ui.INK)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, Ui.dp(this@SubmitActivity, 14), 0, Ui.dp(this@SubmitActivity, 6))
        }
        fun field(hint: String, singleLine: Boolean, minLines: Int = 1) = EditText(this).apply {
            this.hint = hint; textSize = 16f
            setTextColor(Ui.INK); setHintTextColor(Ui.MUTED)
            background = Ui.roundedBg(this@SubmitActivity, Ui.CHIP)
            setPadding(Ui.dp(this@SubmitActivity, 12), Ui.dp(this@SubmitActivity, 10),
                Ui.dp(this@SubmitActivity, 12), Ui.dp(this@SubmitActivity, 10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            if (singleLine) {
                setSingleLine(true)
                inputType = InputType.TYPE_CLASS_TEXT
            } else {
                gravity = Gravity.TOP or Gravity.START
                inputType = InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                    InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                this.minLines = minLines
            }
        }

        col.addView(label("标题 *"))
        etTitle = field("请输入投稿标题", singleLine = true)
        col.addView(etTitle)

        col.addView(label("栏目"))
        val catRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        CATEGORIES.forEachIndexed { i, (name, id) ->
            val btn = Button(this).apply {
                text = name; isAllCaps = false; textSize = 15f
                minWidth = 0; minimumWidth = 0
                layoutParams = LinearLayout.LayoutParams(0, Ui.dp(this@SubmitActivity, 40), 1f)
                    .apply { if (i > 0) marginStart = Ui.dp(this@SubmitActivity, 8) }
                setOnClickListener {
                    categoryId = id
                    refreshCategoryButtons()
                    saveDraft()
                }
            }
            catButtons.add(btn)
            catRow.addView(btn)
        }
        col.addView(catRow)

        col.addView(label("正文 *"))
        etContent = field("请输入投稿正文，建议 300 字以上，事实、时间、地点尽量写清",
            singleLine = false, minLines = 10)
        col.addView(etContent)

        tvCount = TextView(this).apply {
            textSize = 12f; setTextColor(Ui.MUTED); gravity = Gravity.END
            setPadding(0, Ui.dp(this@SubmitActivity, 4), 0, 0)
        }
        col.addView(tvCount)

        col.addView(label("联系方式（选填）"))
        etContact = field("邮箱 / 电话 / 微信，方便编辑联系你", singleLine = true)
        col.addView(etContact)

        col.addView(TextView(this).apply {
            text = "投稿须知\n" +
                "· 请投原创稿件，或已取得作者授权的稿件，并注明来源；\n" +
                "· 投稿经编辑审核后发布，未通过的不另行通知；\n" +
                "· 编辑可能对标题、正文做修改、删节；\n" +
                "· 请勿投送虚假信息、广告软文或侵犯他人权益的内容。"
            textSize = 13f; setTextColor(Ui.MUTED)
            setLineSpacing(0f, 1.25f)
            setPadding(0, Ui.dp(this@SubmitActivity, 18), 0, Ui.dp(this@SubmitActivity, 18))
        })

        btnSubmit = Button(this).apply {
            text = "提交投稿"; isAllCaps = false; textSize = 16f
            setTextColor(Color.WHITE); background = Ui.roundedBg(this@SubmitActivity, Ui.BRAND)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this@SubmitActivity, 48))
            setOnClickListener { onSubmit() }
        }
        col.addView(btnSubmit)
        col.addView(Button(this).apply {
            text = "用邮件投稿"; isAllCaps = false; textSize = 15f
            setTextColor(Ui.BRAND); background = Ui.roundedBg(this@SubmitActivity, Ui.CHIP)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this@SubmitActivity, 44))
                .apply { topMargin = Ui.dp(this@SubmitActivity, 10) }
            setOnClickListener { if (validate()) openMail() }
        })

        restoreDraft()
        refreshCategoryButtons()
        updateCount()

        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                updateCount()
                saveDraft()
            }
        }
        etTitle.addTextChangedListener(watcher)
        etContent.addTextChangedListener(watcher)
        etContact.addTextChangedListener(watcher)

        setContentView(root)
    }

    override fun onPause() {
        super.onPause()
        if (::etTitle.isInitialized) saveDraft()
    }

    override fun onDestroy() { io.shutdown(); super.onDestroy() }

    // ---------- 草稿(本地自动保存) ----------

    private fun draftPrefs() = getSharedPreferences("cnmd_submit_draft", MODE_PRIVATE)

    private fun saveDraft() {
        if (submitting) return
        draftPrefs().edit()
            .putString("title", etTitle.text.toString())
            .putInt("category_id", categoryId)
            .putString("content", etContent.text.toString())
            .putString("contact", etContact.text.toString())
            .apply()
    }

    private fun restoreDraft() {
        val p = draftPrefs()
        val title = p.getString("title", "") ?: ""
        val content = p.getString("content", "") ?: ""
        var contact = p.getString("contact", "") ?: ""
        categoryId = p.getInt("category_id", CATEGORIES[0].second)
        if (CATEGORIES.none { it.second == categoryId }) categoryId = CATEGORIES[0].second
        etTitle.setText(title)
        etContent.setText(content)
        if (contact.isEmpty()) {
            // 登录用户预填账号邮箱, 方便编辑联系
            contact = Auth.currentUser(this)?.email ?: ""
        }
        etContact.setText(contact)
        if (title.isNotEmpty() || content.isNotEmpty()) {
            Toast.makeText(this, "已恢复上次草稿", Toast.LENGTH_SHORT).show()
        }
    }

    private fun clearDraft() {
        draftPrefs().edit().clear().apply()
    }

    // ---------- UI 辅助 ----------

    private fun refreshCategoryButtons() {
        CATEGORIES.forEachIndexed { i, (_, id) ->
            val sel = id == categoryId
            catButtons[i].apply {
                setTextColor(if (sel) Color.WHITE else Ui.INK)
                background = Ui.roundedBg(this@SubmitActivity,
                    if (sel) Ui.BRAND else Ui.CHIP, 20)
                typeface = if (sel) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            }
        }
    }

    private fun categoryName(): String =
        CATEGORIES.firstOrNull { it.second == categoryId }?.first ?: CATEGORIES[0].first

    private fun updateCount() {
        tvCount.text = "标题 ${etTitle.text.length} 字 · 正文 ${etContent.text.length} 字"
    }

    private fun validate(): Boolean {
        val title = etTitle.text.toString().trim()
        val content = etContent.text.toString().trim()
        when {
            title.isEmpty() -> {
                Toast.makeText(this, "请填写投稿标题", Toast.LENGTH_SHORT).show()
                etTitle.requestFocus(); return false
            }
            title.length > 100 -> {
                Toast.makeText(this, "标题太长了（最多 100 字）", Toast.LENGTH_SHORT).show()
                etTitle.requestFocus(); return false
            }
            content.isEmpty() -> {
                Toast.makeText(this, "请填写投稿正文", Toast.LENGTH_SHORT).show()
                etContent.requestFocus(); return false
            }
            content.length > 20000 -> {
                Toast.makeText(this, "正文太长了（最多 20000 字）", Toast.LENGTH_SHORT).show()
                etContent.requestFocus(); return false
            }
        }
        return true
    }

    // ---------- 提交 ----------

    private fun onSubmit() {
        if (submitting || !validate()) return
        if (!Auth.isLoggedIn(this)) {
            AlertDialog.Builder(this)
                .setTitle("请先登录")
                .setMessage("在线投稿需要登录网站账号。也可以直接用邮件投稿，" +
                    "草稿已保存在本机，不会丢失。")
                .setPositiveButton("去登录") { _, _ ->
                    startActivity(Intent(this, AuthActivity::class.java))
                }
                .setNeutralButton("邮件投稿") { _, _ -> openMail() }
                .setNegativeButton("取消", null)
                .show()
            return
        }
        val title = etTitle.text.toString().trim()
        val content = etContent.text.toString().trim()
        val contact = etContact.text.toString().trim()
        submitting = true
        btnSubmit.isEnabled = false
        btnSubmit.text = "提交中…"
        io.execute {
            try {
                Auth.submitArticle(this, title, categoryId, content, contact)
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    // 只有接口 2xx 才走到这里
                    clearDraft()
                    AlertDialog.Builder(this)
                        .setTitle("投稿已提交，待审核")
                        .setMessage("编辑审核通过后发布，感谢投稿。")
                        .setPositiveButton("知道了") { _, _ -> finish() }
                        .setCancelable(false)
                        .show()
                }
            } catch (e: Auth.SubmissionUnavailableException) {
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    resetSubmitButton()
                    AlertDialog.Builder(this)
                        .setTitle("在线投稿通道开通中")
                        .setMessage("在线投稿接口还没上线，这次没有提交成功。" +
                            "可以改用邮件投稿，标题、正文和联系方式已帮你填好；" +
                            "草稿也保存在本机。")
                        .setPositiveButton("用邮件投稿") { _, _ -> openMail() }
                        .setNegativeButton("稍后再说", null)
                        .show()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    resetSubmitButton()
                    AlertDialog.Builder(this)
                        .setTitle("投稿提交失败")
                        .setMessage("${e.message ?: "网络异常"}。草稿已保存在本机，" +
                            "可以重试，或改用邮件投稿。")
                        .setPositiveButton("用邮件投稿") { _, _ -> openMail() }
                        .setNegativeButton("稍后再说", null)
                        .show()
                }
            }
        }
    }

    private fun resetSubmitButton() {
        submitting = false
        btnSubmit.isEnabled = true
        btnSubmit.text = "提交投稿"
        saveDraft()
    }

    /** 邮件投稿兜底: 打开邮件应用并预填, 不代表已发送, 不清空草稿。 */
    private fun openMail() {
        val title = etTitle.text.toString().trim()
        val content = etContent.text.toString().trim()
        val contact = etContact.text.toString().trim()
        val body = buildString {
            append("栏目：").append(categoryName()).append("\n\n")
            append(content).append("\n\n")
            if (contact.isNotEmpty()) append("联系方式：").append(contact).append("\n")
            val user = Auth.currentUser(this@SubmitActivity)
            if (user != null) append("投稿账号：").append(user.username).append("\n")
        }
        val intent = Intent(Intent.ACTION_SENDTO,
            Uri.parse("mailto:${Site.CONTACT_EMAIL}"))
            .putExtra(Intent.EXTRA_SUBJECT, "CNMD NEWS 投稿：$title")
            .putExtra(Intent.EXTRA_TEXT, body)
        try {
            startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(this, "没有可用的邮件应用，请发到 ${Site.CONTACT_EMAIL}",
                Toast.LENGTH_LONG).show()
        }
    }

    companion object {
        /** 栏目与站点分类 id(2026-12-31 实测: 国内2/国际3/财经4/科技5)。 */
        val CATEGORIES = listOf(
            "国内" to 2, "国际" to 3, "财经" to 4, "科技" to 5)
    }
}
