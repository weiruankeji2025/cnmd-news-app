package com.cnmdnews.app

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.Executors

/** 登录 / 注册(对接 cnmd-app/v1, 插件未装时登录回退 cookie)。含 Google/GitHub 社交登录。 */
class AuthActivity : Activity() {
    private val io = Executors.newSingleThreadExecutor()
    private var registerMode = false
    private lateinit var etUser: EditText
    private lateinit var etEmail: EditText
    private lateinit var etPass: EditText
    private lateinit var btnSubmit: Button
    private lateinit var tvSwitch: TextView
    private lateinit var tvTitle: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Settings.apply(this)
        registerMode = intent.getBooleanExtra("register", false)
        val root = Ui.rootColumn(this)
        root.addView(Ui.topBar(this, "个人中心", onBack = { finish() }))
        root.addView(Ui.divider(this))
        val (scroll, col) = Ui.scrollColumn(this)
        root.addView(scroll)
        col.setPadding(Ui.dp(this, 24), Ui.dp(this, 24), Ui.dp(this, 24), Ui.dp(this, 24))

        col.addView(ImageView(this).apply {
            setImageResource(R.drawable.logo)
            adjustViewBounds = true
            layoutParams = LinearLayout.LayoutParams(Ui.dp(this@AuthActivity, 180),
                Ui.dp(this@AuthActivity, 67)).apply { gravity = android.view.Gravity.CENTER_HORIZONTAL }
        })
        tvTitle = TextView(this).apply {
            textSize = 20f; setTextColor(Ui.INK)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            gravity = android.view.Gravity.CENTER
            setPadding(0, Ui.dp(this@AuthActivity, 16), 0, Ui.dp(this@AuthActivity, 16))
        }
        col.addView(tvTitle)

        fun field(hint: String, type: Int): EditText = EditText(this).apply {
            this.hint = hint; inputType = type; maxLines = 1
            setTextColor(Ui.INK); setHintTextColor(Ui.MUTED)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = Ui.dp(this@AuthActivity, 12)
            }
        }
        etUser = field("用户名", InputType.TYPE_CLASS_TEXT)
        etEmail = field("邮箱", InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        etPass = field("密码(至少 8 位)",
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        col.addView(etUser); col.addView(etEmail); col.addView(etPass)

        btnSubmit = Button(this).apply {
            setTextColor(Color.WHITE); setBackgroundColor(Ui.BRAND); isAllCaps = false
            textSize = 16f
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this@AuthActivity, 48))
            setOnClickListener { submit() }
        }
        col.addView(btnSubmit)

        col.addView(TextView(this).apply {
            text = "— 或使用社交账号 —"; setTextColor(Ui.MUTED); textSize = 13f
            gravity = android.view.Gravity.CENTER
            setPadding(0, Ui.dp(this@AuthActivity, 18), 0, Ui.dp(this@AuthActivity, 10))
        })
        fun socialButton(label: String, provider: String): Button = Button(this).apply {
            text = label; isAllCaps = false; textSize = 15f
            setTextColor(Ui.INK); setBackgroundColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this@AuthActivity, 48)).apply {
                bottomMargin = Ui.dp(this@AuthActivity, 10)
            }
            setOnClickListener {
                try { SocialAuth.openBrowser(this@AuthActivity, provider) }
                catch (e: Exception) {
                    Toast.makeText(this@AuthActivity, "未能打开浏览器", Toast.LENGTH_SHORT).show()
                }
            }
        }
        col.addView(socialButton("使用 Google 登录", "google"))
        col.addView(socialButton("使用 GitHub 登录", "github"))
        col.addView(TextView(this).apply {
            text = "没有账号？点下方「去注册」用账号密码注册；使用 Google / GitHub 首次登录会自动建号，无需先注册。"
            setTextColor(Ui.MUTED); textSize = 12f
            gravity = android.view.Gravity.CENTER
            setPadding(0, Ui.dp(this@AuthActivity, 2), 0, 0)
        })

        tvSwitch = TextView(this).apply {
            setTextColor(Ui.BRAND); textSize = 14f
            gravity = android.view.Gravity.CENTER
            setPadding(0, Ui.dp(this@AuthActivity, 18), 0, Ui.dp(this@AuthActivity, 6))
            setOnClickListener { registerMode = !registerMode; updateMode() }
        }
        col.addView(tvSwitch)
        col.addView(TextView(this).apply {
            text = "忘记密码?在网站找回"; setTextColor(Ui.MUTED); textSize = 13f
            gravity = android.view.Gravity.CENTER
            setPadding(0, Ui.dp(this@AuthActivity, 6), 0, 0)
            setOnClickListener {
                Site.open(this@AuthActivity,
                    "https://www.cnmdnews.com/wp-login.php?action=lostpassword")
            }
        })
        col.addView(TextView(this).apply {
            text = "账号与网站 cnmdnews.com 通用。密码只用于登录验证,不保存在手机上。"
            setTextColor(Ui.MUTED); textSize = 12f
            gravity = android.view.Gravity.CENTER
            setPadding(0, Ui.dp(this@AuthActivity, 20), 0, 0)
        })
        setContentView(root)
        updateMode()
        handleSocialDeepLink(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleSocialDeepLink(intent)
    }

    private fun handleSocialDeepLink(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme != "cnmdnews" || data.host != "auth") return
        val code = data.getQueryParameter("code") ?: return
        btnSubmit.isEnabled = false
        btnSubmit.text = "社交登录中…"
        io.execute {
            try {
                val u = SocialAuth.exchange(this, code)
                runOnUiThread {
                    Toast.makeText(this, "欢迎,${u.name}", Toast.LENGTH_SHORT).show()
                    setResult(RESULT_OK); finish()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    btnSubmit.isEnabled = true; updateMode()
                    Toast.makeText(this, e.message ?: "社交登录失败", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun updateMode() {
        tvTitle.text = if (registerMode) "注册账号" else "登录"
        btnSubmit.text = if (registerMode) "注册并登录" else "登录"
        tvSwitch.text = if (registerMode) "已有账号?去登录" else "没有账号?去注册"
        etEmail.visibility = if (registerMode) View.VISIBLE else View.GONE
        etUser.hint = if (registerMode) "用户名(字母/数字/下划线)" else "用户名或邮箱"
    }

    private fun submit() {
        val user = etUser.text.toString().trim()
        val email = etEmail.text.toString().trim()
        val pass = etPass.text.toString()
        if (user.isEmpty() || pass.isEmpty()) {
            Toast.makeText(this, "请填写用户名和密码", Toast.LENGTH_SHORT).show(); return
        }
        if (registerMode && (email.isEmpty() || !email.contains("@"))) {
            Toast.makeText(this, "请填写有效邮箱", Toast.LENGTH_SHORT).show(); return
        }
        if (registerMode && pass.length < 8) {
            Toast.makeText(this, "密码至少 8 位", Toast.LENGTH_SHORT).show(); return
        }
        btnSubmit.isEnabled = false
        btnSubmit.text = "请稍候…"
        val reg = registerMode
        io.execute {
            try {
                val u = if (reg) Auth.register(this, user, email, pass)
                        else Auth.login(this, user, pass)
                runOnUiThread {
                    Toast.makeText(this, "欢迎,${u.name}", Toast.LENGTH_SHORT).show()
                    setResult(RESULT_OK); finish()
                }
            } catch (e: Exception) {
                runOnUiThread {
                    btnSubmit.isEnabled = true; updateMode()
                    Toast.makeText(this, e.message ?: "操作失败", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    override fun onDestroy() { io.shutdown(); super.onDestroy() }
}
