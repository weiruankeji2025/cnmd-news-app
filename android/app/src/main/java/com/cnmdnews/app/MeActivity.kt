package com.cnmdnews.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Typeface
import android.media.ExifInterface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors

/**
 * 个人中心: 账号(注册/登录/退出) + 编辑资料 + 收藏 + 历史 + 网站入口。
 *
 * 编辑资料: 昵称走 WP 核心 REST POST /wp/v2/users/me(Basic 应用密码认证), 与网站同步。
 * 头像: 订阅者角色通常无 upload_files 权限, WP 核心也没有头像上传接口, 网站头像
 * 走 Gravatar(按注册邮箱绑定)。所以 APP 内换头像是「本地头像」: 相册选图存私有
 * 目录, 只在本机「我的」页显示, 不同步网站/评论; 要同步需后端插件加头像上传接口。
 */
class MeActivity : Activity() {
    private val io = Executors.newSingleThreadExecutor()
    private lateinit var col: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Settings.apply(this)
        val root = Ui.rootColumn(this)
        root.addView(Ui.topBar(this, "我的"))
        root.addView(Ui.divider(this))
        val (scroll, c) = Ui.scrollColumn(this)
        col = c
        root.addView(scroll)
        root.addView(Ui.divider(this))
        root.addView(Ui.bottomNav(this, "我的",
            onHome = { startActivity(Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)); finish() },
            onDiscover = { startActivity(Intent(this, DiscoverActivity::class.java)); finish() },
            onMe = {}))
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        if (Settings.isNight(this) != Ui.night) { recreate(); return }
        render()
        if (Auth.isLoggedIn(this)) io.execute {
            val u = try { Auth.refreshMe(this) } catch (_: Exception) { null }
            runOnUiThread { if (u != null || !Auth.isLoggedIn(this)) render() }
        }
    }

    private fun render() {
        col.removeAllViews()
        val user = Auth.currentUser(this)
        // 头部
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(Ui.dp(this@MeActivity, 16), Ui.dp(this@MeActivity, 16),
                Ui.dp(this@MeActivity, 16), Ui.dp(this@MeActivity, 16))
        }
        // 头像显示优先级: 本地头像 > 网站头像(Gravatar) > 灰底占位
        val localBmp = if (user != null) loadLocalAvatar(user.username) else null
        val avatar = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(Ui.dp(this@MeActivity, 56),
                Ui.dp(this@MeActivity, 56))
            when {
                localBmp != null -> {
                    setImageBitmap(localBmp)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                }
                user != null && user.avatar.isNotEmpty() ->
                    scaleType = ImageView.ScaleType.CENTER_CROP
                else -> {
                    // grey circle + person glyph (no duplicate site logo)
                    setBackgroundResource(R.drawable.avatar_placeholder)
                    setImageResource(R.drawable.ic_me)
                    imageTintList = android.content.res.ColorStateList.valueOf(Ui.MUTED)
                    scaleType = ImageView.ScaleType.CENTER_INSIDE
                    val pad = Ui.dp(this@MeActivity, 12)
                    setPadding(pad, pad, pad, pad)
                }
            }
            setOnClickListener { onEditProfile() }
        }
        if (localBmp == null && user != null && user.avatar.isNotEmpty())
            ImageLoader.load(user.avatar, avatar)
        header.addView(avatar)
        val info = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(Ui.dp(this@MeActivity, 14), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        info.addView(TextView(this).apply {
            text = user?.name ?: "未登录"
            textSize = 19f; setTextColor(Ui.INK); typeface = Typeface.DEFAULT_BOLD
            setOnClickListener { onEditProfile() }
        })
        info.addView(TextView(this).apply {
            text = when {
                user == null -> "登录后与网站账号通用"
                user.email.isNotEmpty() -> user.email
                else -> "@${user.username}"
            }
            textSize = 13f; setTextColor(Ui.MUTED)
            setPadding(0, Ui.dp(this@MeActivity, 4), 0, 0)
        })
        if (user != null && user.roles.isNotEmpty()) info.addView(TextView(this).apply {
            text = "角色:${user.roles}"; textSize = 12f; setTextColor(Ui.MUTED)
        })
        header.addView(info)
        col.addView(header)

        if (user == null) {
            val btns = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(Ui.dp(this@MeActivity, 16), 0, Ui.dp(this@MeActivity, 16),
                    Ui.dp(this@MeActivity, 8))
            }
            btns.addView(Button(this).apply {
                text = "登录"; isAllCaps = false; textSize = 16f
                setTextColor(Color.WHITE); background = Ui.roundedBg(this@MeActivity, Ui.BRAND)
                layoutParams = LinearLayout.LayoutParams(0, Ui.dp(this@MeActivity, 46), 1f)
                    .apply { marginEnd = Ui.dp(this@MeActivity, 10) }
                setOnClickListener { startActivity(Intent(this@MeActivity, AuthActivity::class.java)) }
            })
            btns.addView(Button(this).apply {
                text = "注册"; isAllCaps = false; textSize = 16f
                setTextColor(Ui.BRAND); background = Ui.roundedBg(this@MeActivity, Ui.CHIP)
                layoutParams = LinearLayout.LayoutParams(0, Ui.dp(this@MeActivity, 46), 1f)
                setOnClickListener {
                    startActivity(Intent(this@MeActivity, AuthActivity::class.java)
                        .putExtra("register", true))
                }
            })
            col.addView(btns)
        }

        col.addView(Ui.row(this, "编辑资料", "改昵称 · 换头像(本地)") { onEditProfile() })
        col.addView(Ui.divider(this))

        col.addView(Ui.sectionTitle(this, "我的内容"))
        col.addView(Ui.row(this, "我要投稿", "原创稿件 · 审核后发布") {
            startActivity(Intent(this, SubmitActivity::class.java)) })
        col.addView(Ui.divider(this))
        col.addView(Ui.row(this, "我的收藏", "共 ${Store.favorites(this).size} 篇") {
            startActivity(Intent(this, SavedListActivity::class.java)
                .putExtra("kind", "favorites")) })
        col.addView(Ui.divider(this))
        col.addView(Ui.row(this, "浏览历史", "共 ${Store.history(this).size} 篇") {
            startActivity(Intent(this, SavedListActivity::class.java)
                .putExtra("kind", "history")) })
        col.addView(Ui.divider(this))
        col.addView(Ui.row(this, "清空浏览历史") {
            Store.clearHistory(this); render()
            Toast.makeText(this, "已清空", Toast.LENGTH_SHORT).show() })

        col.addView(Ui.sectionTitle(this, "设置"))
        col.addView(Ui.row(this, "设置", "夜间模式 · 字号 · 无图 · 缓存") {
            startActivity(Intent(this, SettingsActivity::class.java)) })
        col.addView(Ui.divider(this))
        col.addView(Ui.row(this, "修改密码", "跳转网站找回/重置密码") {
            Site.open(this, "https://www.cnmdnews.com/wp-login.php?action=lostpassword") })

        col.addView(Ui.sectionTitle(this, "网站"))
        col.addView(Ui.row(this, "TG 新闻频道", "实时新闻推送") { Site.open(this, Site.TG) })
        col.addView(Ui.divider(this))
        col.addView(Ui.row(this, "友情链接 / 全部站点", "威软科技 · 影视 · 导航 · YouTube · RSS") {
            startActivity(Intent(this, DiscoverActivity::class.java)) })
        col.addView(Ui.divider(this))
        col.addView(Ui.row(this, "关于我们") { PageActivity.start(this, "about", "关于我们") })
        col.addView(Ui.divider(this))
        col.addView(Ui.row(this, "联系我们", Site.CONTACT_EMAIL) {
            PageActivity.start(this, "contact", "联系我们") })
        col.addView(Ui.divider(this))
        col.addView(Ui.row(this, "隐私政策") {
            PageActivity.start(this, "privacy-policy", "隐私政策") })
        col.addView(Ui.divider(this))
        col.addView(Ui.row(this, "版本", "CNMD NEWS 安卓版 v0.6.0") {})

        if (user != null) {
            col.addView(Button(this).apply {
                text = "退出登录"; isAllCaps = false; textSize = 16f
                setTextColor(Ui.BRAND); background = Ui.roundedBg(this@MeActivity, Ui.CHIP)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this@MeActivity, 46)).apply {
                    setMargins(Ui.dp(this@MeActivity, 16), Ui.dp(this@MeActivity, 24),
                        Ui.dp(this@MeActivity, 16), Ui.dp(this@MeActivity, 24))
                }
                setOnClickListener {
                    Auth.logout(this@MeActivity); render()
                    Toast.makeText(this@MeActivity, "已退出登录", Toast.LENGTH_SHORT).show()
                }
            })
        }
    }

    // ---------- 编辑资料: 改昵称(同步网站) + 本地头像(不同步) ----------

    private fun onEditProfile() {
        val user = Auth.currentUser(this)
        if (user == null || !Auth.isLoggedIn(this)) {
            AlertDialog.Builder(this)
                .setTitle("请先登录")
                .setMessage("登录后才能编辑资料，账号与网站通用。")
                .setPositiveButton("去登录") { _, _ ->
                    startActivity(Intent(this, AuthActivity::class.java))
                }
                .setNegativeButton("取消", null)
                .show()
            return
        }
        val pad = Ui.dp(this, 20)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, Ui.dp(this@MeActivity, 8), pad, 0)
        }
        val etName = EditText(this).apply {
            setText(user.name)
            hint = "昵称(显示名)"
            setSingleLine(true)
            setSelection(text.length)
        }
        box.addView(etName)
        val btnSave = Button(this).apply {
            text = "保存昵称"; isAllCaps = false
            setTextColor(Color.WHITE); background = Ui.roundedBg(this@MeActivity, Ui.BRAND)
        }
        box.addView(btnSave)
        val btnPick = Button(this).apply {
            text = "更换头像(从相册选，本地)"; isAllCaps = false
            setTextColor(Ui.BRAND); background = Ui.roundedBg(this@MeActivity, Ui.CHIP)
        }
        box.addView(btnPick)
        box.addView(Button(this).apply {
            text = "恢复默认头像"; isAllCaps = false
            setTextColor(Ui.BRAND); background = Ui.roundedBg(this@MeActivity, Ui.CHIP)
            setOnClickListener {
                localAvatarFile(user.username).delete()
                render()
                Toast.makeText(this@MeActivity, "已恢复默认头像", Toast.LENGTH_SHORT).show()
            }
        })
        box.addView(TextView(this).apply {
            text = "昵称修改会同步到网站。头像为本地头像，只在本机显示，" +
                "不同步网站和评论；网站头像走 Gravatar(按注册邮箱绑定)，" +
                "同步头像需后端插件支持。"
            textSize = 12f; setTextColor(Ui.MUTED)
            setPadding(0, Ui.dp(this@MeActivity, 10), 0, 0)
        })
        val dialog = AlertDialog.Builder(this)
            .setTitle("编辑资料")
            .setView(box)
            .setNegativeButton("关闭", null)
            .create()
        btnPick.setOnClickListener { dialog.dismiss(); pickAvatar() }
        btnSave.setOnClickListener {
            val name = etName.text.toString().trim()
            if (name.isEmpty()) {
                Toast.makeText(this, "昵称不能为空", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (name.length > 50) {
                Toast.makeText(this, "昵称太长了(最多 50 字)", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            btnSave.isEnabled = false
            btnSave.text = "保存中…"
            io.execute {
                try {
                    Auth.updateDisplayName(this, name)
                    runOnUiThread {
                        dialog.dismiss(); render()
                        Toast.makeText(this, "昵称已修改", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    runOnUiThread {
                        btnSave.isEnabled = true; btnSave.text = "保存昵称"
                        Toast.makeText(this, e.message ?: "修改失败",
                            Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
        dialog.show()
    }

    /**
     * 系统选图: ACTION_OPEN_DOCUMENT 直接启动(不经 Chooser 转发, 避免部分
     * 相册/文件管理器返回的 Uri 授权在转发后丢失), 带读授权标记。
     */
    private fun pickAvatar() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            type = "image/*"
            addCategory(Intent.CATEGORY_OPENABLE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(intent, REQ_PICK_AVATAR)
        } catch (e: Exception) {
            // 个别机型无文档选择器时回退 GET_CONTENT(同样不经 Chooser)
            Log.w(TAG, "OPEN_DOCUMENT unavailable, fallback GET_CONTENT", e)
            try {
                val fallback = Intent(Intent.ACTION_GET_CONTENT).apply {
                    type = "image/*"
                    addCategory(Intent.CATEGORY_OPENABLE)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                @Suppress("DEPRECATION")
                startActivityForResult(fallback, REQ_PICK_AVATAR)
            } catch (e2: Exception) {
                Log.w(TAG, "no picker available", e2)
                Toast.makeText(this, "没有可用的相册应用", Toast.LENGTH_SHORT).show()
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQ_PICK_AVATAR || resultCode != RESULT_OK) return
        val uri = data?.data
        if (uri == null) {
            Toast.makeText(this, "没拿到所选图片，请重试", Toast.LENGTH_SHORT).show()
            return
        }
        // 尽量持久化授权(不支持时忽略, 下面会立刻复制文件, 不依赖长期授权)
        try {
            contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (e: Exception) {
            Log.w(TAG, "takePersistableUriPermission not supported", e)
        }
        val user = Auth.currentUser(this) ?: return
        Toast.makeText(this, "正在处理头像…", Toast.LENGTH_SHORT).show()
        io.execute {
            val result = try {
                saveLocalAvatar(uri, user.username); null
            } catch (e: AvatarException) {
                e.message
            } catch (e: Exception) {
                Log.e(TAG, "save avatar failed", e)
                "头像处理失败，请换一张试试"
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (result == null) {
                    render()
                    Toast.makeText(this, "头像已更新(本地)", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, result, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private class AvatarException(message: String) : Exception(message)

    private fun localAvatarFile(username: String): File {
        val safe = username.replace(Regex("[^A-Za-z0-9_.-]"), "_")
        return File(filesDir, "avatar_local_$safe.jpg")
    }

    private fun loadLocalAvatar(username: String): Bitmap? {
        val f = localAvatarFile(username)
        if (!f.exists()) return null
        return try { BitmapFactory.decodeFile(f.absolutePath) } catch (_: Exception) { null }
    }

    /**
     * 健壮版头像保存:
     * 1) 拿到 Uri 后立刻单次开流复制到 cache 临时文件(上限 30MB),
     *    后续 EXIF/解码全读文件, 不再反复 openInputStream
     *    (部分相册 Uri 只能读一次/授权短暂, 旧版开三次流易失败)。
     * 2) EXIF 失败不阻断; bounds 失败尝试直接解码; inSampleSize 防溢出。
     * 3) 格式不支持(如系统解不了的 HEIC)给出明确提示。
     */
    private fun saveLocalAvatar(uri: Uri, username: String) {
        val mime = try { contentResolver.getType(uri) } catch (_: Exception) { null }
        val tmp = File(cacheDir, "avatar_pick_tmp")
        try {
            // 1) 单次复制
            val input = try {
                contentResolver.openInputStream(uri)
            } catch (e: Exception) {
                Log.e(TAG, "openInputStream failed mime=$mime", e)
                throw AvatarException("读不到所选图片，请换一张或从相册重新选")
            } ?: throw AvatarException("读不到所选图片，请换一张或从相册重新选")
            var total = 0L
            input.use { ins ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = ins.read(buf)
                        if (n <= 0) break
                        total += n
                        if (total > 30L * 1024 * 1024)
                            throw AvatarException("图片太大了，请选 30MB 以内的图片")
                        out.write(buf, 0, n)
                    }
                }
            }
            if (total == 0L) throw AvatarException("所选图片是空文件，请换一张")

            // 2) 尺寸与降采样(文件可反复读, 安全)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(tmp.absolutePath, bounds)
            var sample = 1
            if (bounds.outWidth > 0 && bounds.outHeight > 0) {
                if (bounds.outWidth > 20000 || bounds.outHeight > 20000)
                    throw AvatarException("图片尺寸太大了，请换一张")
                while (sample < 64 &&
                    maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1024) {
                    sample *= 2
                }
            } else {
                Log.w(TAG, "bounds decode failed mime=$mime size=$total, try direct")
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            var bmp = BitmapFactory.decodeFile(tmp.absolutePath, opts)
                ?: throw AvatarException(
                    if (mime != null && (mime.contains("heic") || mime.contains("heif")))
                        "这张是 HEIC 格式，手机系统解不开，请换 JPG/PNG 图片"
                    else "图片格式不支持，请换 JPG/PNG/WebP 图片")

            // 3) EXIF 方向(失败不阻断, 含翻转)
            val orientation = try {
                ExifInterface(tmp.absolutePath).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } catch (e: Exception) {
                Log.w(TAG, "exif read failed, ignore", e)
                ExifInterface.ORIENTATION_NORMAL
            }
            val matrix = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> {
                    matrix.postRotate(90f); matrix.postScale(-1f, 1f)
                }
                ExifInterface.ORIENTATION_TRANSVERSE -> {
                    matrix.postRotate(270f); matrix.postScale(-1f, 1f)
                }
            }
            if (!matrix.isIdentity) {
                val transformed =
                    Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
                if (transformed !== bmp) bmp.recycle()
                bmp = transformed
            }

            // 4) 居中裁方形并缩到 512, 先写临时文件再改名, 避免写坏旧头像
            val side = minOf(bmp.width, bmp.height)
            if (side <= 0) throw AvatarException("图片格式不支持，请换一张")
            val square = Bitmap.createBitmap(
                bmp, (bmp.width - side) / 2, (bmp.height - side) / 2, side, side)
            val scaled = if (side > 512)
                Bitmap.createScaledBitmap(square, 512, 512, true) else square
            val dest = localAvatarFile(username)
            val destTmp = File(filesDir, dest.name + ".tmp")
            val written = FileOutputStream(destTmp).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            if (!written || destTmp.length() == 0L) {
                destTmp.delete()
                throw AvatarException("头像保存失败，请重试")
            }
            if (dest.exists()) dest.delete()
            if (!destTmp.renameTo(dest)) {
                destTmp.copyTo(dest, overwrite = true); destTmp.delete()
            }
        } catch (e: AvatarException) {
            throw e
        } catch (e: OutOfMemoryError) {
            Log.e(TAG, "avatar OOM mime=$mime", e)
            throw AvatarException("图片太大了，请换一张小一点的")
        } catch (e: Exception) {
            Log.e(TAG, "avatar save failed mime=$mime", e)
            throw AvatarException("头像处理失败，请换一张试试")
        } finally {
            try { tmp.delete() } catch (_: Exception) {}
        }
    }

    override fun onDestroy() { io.shutdown(); super.onDestroy() }

    companion object {
        private const val REQ_PICK_AVATAR = 1001
        private const val TAG = "CNMD-Me"
    }
}
