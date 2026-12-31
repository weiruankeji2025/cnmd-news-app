package com.cnmdnews.app

import android.content.Context
import android.text.Html
import android.util.Base64
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * 个人中心账号。
 *
 * 后端实测/同步(2026-12-31): 小艺已在 cnmdnews.com 安装 cnmd-app 插件并开启注册,
 * 实际接口与 v0.2.0 原约定({token,user} + me/logout)不同:
 *   POST /wp-json/cnmd-app/v1/register {username,email,password}
 *        -> {username,email}(不带任何凭证)
 *   POST /wp-json/cnmd-app/v1/login    {username,password}
 *        -> {username,display_name,email,app_password}
 *   后续请求用 Basic 认证 username:app_password(WordPress 应用密码);
 *   当前用户 GET /wp-json/wp/v2/users/me?context=edit(Basic 认证, 可取 email/roles)。
 *   无 me/logout 路由: 退出只清本地凭证, 服务端应用密码仍有效
 *   (需在网站后台用户资料里手动撤销)。
 * 客户端适配: 注册成功后自动用刚填的密码调 login 拿 app_password 并保存登录态,
 * 用户无感; login 同时兼容旧 {token,user} 结构以防万一。
 * 插件未装时(404): 登录自动回退 wp-login.php 表单 cookie 登录(已有账号可用),
 * 注册给出明确提示。只存 app_password/token/cookie, 绝不存明文登录密码。
 */
object Auth {
    private const val APP_API = "https://www.cnmdnews.com/index.php/wp-json/cnmd-app/v1"
    private const val WP = "https://www.cnmdnews.com"
    private const val UA = "CNMDNews-Android/0.6.0"

    data class User(
        val id: Int, val name: String, val username: String,
        val email: String, val avatar: String, val roles: String
    )

    class AuthException(message: String) : Exception(message)

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("cnmd_auth", Context.MODE_PRIVATE)

    fun currentUser(ctx: Context): User? {
        val raw = prefs(ctx).getString("user", null) ?: return null
        return try {
            val o = JSONObject(raw)
            User(o.optInt("id"), o.optString("name"), o.optString("username"),
                o.optString("email"), o.optString("avatar"), o.optString("roles"))
        } catch (_: Exception) { null }
    }

    fun isLoggedIn(ctx: Context) = currentUser(ctx) != null &&
        (!prefs(ctx).getString("app_password", "").isNullOrEmpty() ||
            !prefs(ctx).getString("token", "").isNullOrEmpty() ||
            !prefs(ctx).getString("cookies", "").isNullOrEmpty())

    private fun save(ctx: Context, user: User, token: String?, cookies: String?,
                     appPassword: String? = null) {
        val o = JSONObject().put("id", user.id).put("name", user.name)
            .put("username", user.username).put("email", user.email)
            .put("avatar", user.avatar).put("roles", user.roles)
        prefs(ctx).edit().putString("user", o.toString())
            .putString("token", token ?: "").putString("cookies", cookies ?: "")
            .putString("app_password", appPassword ?: "").apply()
    }

    /** 退出只清本地凭证; 无 logout 路由, 服务端应用密码仍有效(后台可手动撤销)。 */
    fun logout(ctx: Context) {
        prefs(ctx).edit().clear().apply()
    }

    // ---------- HTTP helpers ----------

    private data class Resp(val code: Int, val body: String, val setCookies: List<String>, val location: String?)

    private fun basicAuth(username: String, appPassword: String): String =
        "Basic " + Base64.encodeToString(
            "$username:$appPassword".toByteArray(Charsets.UTF_8), Base64.NO_WRAP)

    private fun request(method: String, url: String, json: JSONObject?, token: String?,
                        authHeader: String? = null): Resp {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.requestMethod = method
        conn.connectTimeout = 15000; conn.readTimeout = 20000
        conn.setRequestProperty("User-Agent", UA)
        conn.setRequestProperty("Accept", "application/json")
        if (!authHeader.isNullOrEmpty()) conn.setRequestProperty("Authorization", authHeader)
        else if (!token.isNullOrEmpty()) conn.setRequestProperty("Authorization", "Bearer $token")
        if (json != null) {
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            OutputStreamWriter(conn.outputStream, "UTF-8").use { it.write(json.toString()) }
        }
        return readResp(conn)
    }

    private fun readResp(conn: HttpURLConnection): Resp {
        val code = conn.responseCode
        val stream = if (code in 200..399) conn.inputStream else conn.errorStream
        val body = if (stream != null)
            BufferedReader(InputStreamReader(stream, "UTF-8")).use { it.readText() } else ""
        val cookies = conn.headerFields.entries
            .filter { it.key?.equals("Set-Cookie", true) == true }
            .flatMap { it.value }
        val location = conn.getHeaderField("Location")
        conn.disconnect()
        return Resp(code, body, cookies, location)
    }

    private fun parseUser(o: JSONObject): User {
        val avatars = o.optJSONObject("avatar_urls")
        val avatar = avatars?.optString("96")?.ifEmpty { null }
            ?: avatars?.optString("48") ?: o.optString("avatar")
        val rolesArr = o.optJSONArray("roles")
        val roles = if (rolesArr != null)
            (0 until rolesArr.length()).joinToString(",") { rolesArr.optString(it) } else ""
        return User(o.optInt("id"),
            o.optString("name").ifEmpty { o.optString("display_name") }
                .ifEmpty { o.optString("username") },
            o.optString("username").ifEmpty { o.optString("slug") },
            o.optString("email"), avatar, roles)
    }

    private fun errorMessage(body: String, fallback: String): String {
        return try {
            val o = JSONObject(body)
            val msg = o.optString("message")
            if (msg.isNotEmpty()) Html.fromHtml(msg, Html.FROM_HTML_MODE_LEGACY).toString().trim()
            else fallback
        } catch (_: Exception) { fallback }
    }

    // ---------- cnmd-app/v1 ----------

    fun login(ctx: Context, username: String, password: String): User {
        val resp = request("POST", "$APP_API/login",
            JSONObject().put("username", username).put("password", password), null)
        if (resp.code == 404) return cookieLogin(ctx, username, password) // 插件未装, 回退
        if (resp.code !in 200..299)
            throw AuthException(errorMessage(resp.body, "登录失败(HTTP ${resp.code})"))
        val o = JSONObject(resp.body)
        val appPassword = o.optString("app_password")
        if (appPassword.isNotEmpty()) {
            // 实际接口: {username,display_name,email,app_password}
            val name = o.optString("username").ifEmpty { username }
            val user = User(0,
                o.optString("display_name").ifEmpty { name }, name,
                o.optString("email"), "", "")
            save(ctx, user, null, null, appPassword)
            // 顺带用 Basic 认证拉 users/me 补齐 id/头像/角色; 网络等失败回退缓存不影响登录,
            // 但 401 说明刚拿到的应用密码无效, refreshMe 已清登录态, 应报登录失败
            val refreshed = try { refreshMe(ctx) } catch (_: Exception) { user }
            return refreshed ?: throw AuthException("登录凭证验证失败，请重新登录")
        }
        // 兼容旧约定: {token,user}
        val userObj = o.optJSONObject("user")
        val token = o.optString("token")
        if (userObj != null && token.isNotEmpty()) {
            val user = parseUser(userObj)
            save(ctx, user, token, null)
            return user
        }
        throw AuthException("登录响应异常，请稍后重试")
    }

    fun register(ctx: Context, username: String, email: String, password: String): User {
        val resp = request("POST", "$APP_API/register",
            JSONObject().put("username", username).put("email", email)
                .put("password", password), null)
        if (resp.code == 404) throw AuthException(
            "网站尚未开启注册: 后端需安装 cnmd-app 小插件(与鸿蒙版共用同一接口)," +
                "或在 WordPress 设置→常规勾选「任何人都可以注册」。开启后即可在此注册。")
        if (resp.code !in 200..299)
            throw AuthException(errorMessage(resp.body, "注册失败(HTTP ${resp.code})"))
        val o = JSONObject(resp.body)
        // 兼容旧约定: {token,user} 直接带凭证
        val userObj = o.optJSONObject("user")
        val token = o.optString("token")
        if (userObj != null && token.isNotEmpty()) {
            val user = parseUser(userObj)
            save(ctx, user, token, null)
            return user
        }
        // 实际接口只回 {username,email} 不带凭证:
        // 自动用刚填的密码调 login 拿 app_password, 用户无感(密码不落盘)
        val name = o.optString("username").ifEmpty { username }
        return try {
            login(ctx, name, password)
        } catch (e: Exception) {
            throw AuthException("注册成功，但自动登录失败(${e.message ?: "网络异常"})，" +
                "请返回登录页用刚注册的账号手动登录")
        }
    }

    /**
     * Refresh profile from server; returns cached user on any failure except 401
     * (401 = 凭证已失效, 清登录态)。app_password 走 Basic 认证调 wp/v2/users/me;
     * 旧 token 兼容走原约定 /cnmd-app/v1/me; cookie 登录无可刷新凭证, 回缓存。
     */
    fun refreshMe(ctx: Context): User? {
        val cached = currentUser(ctx) ?: return null
        val appPassword = prefs(ctx).getString("app_password", "") ?: ""
        val token = prefs(ctx).getString("token", "") ?: ""
        val cookies = prefs(ctx).getString("cookies", "") ?: ""
        return try {
            when {
                appPassword.isNotEmpty() && cached.username.isNotEmpty() -> {
                    val resp = request("GET",
                        "$WP/index.php/wp-json/wp/v2/users/me?context=edit", null, null,
                        basicAuth(cached.username, appPassword))
                    if (resp.code == 401) { prefs(ctx).edit().clear().apply(); return null }
                    if (resp.code !in 200..299) return cached
                    val parsed = parseUser(JSONObject(resp.body))
                    // username 必须保留登录名(Basic 认证要用), 不能被 slug 覆盖
                    val user = User(
                        if (parsed.id != 0) parsed.id else cached.id,
                        parsed.name.ifEmpty { cached.name }, cached.username,
                        parsed.email.ifEmpty { cached.email },
                        parsed.avatar.ifEmpty { cached.avatar },
                        parsed.roles.ifEmpty { cached.roles })
                    save(ctx, user, null, null, appPassword)
                    user
                }
                token.isNotEmpty() -> {
                    val resp = request("GET", "$APP_API/me", null, token)
                    if (resp.code == 401) { prefs(ctx).edit().clear().apply(); return null }
                    if (resp.code !in 200..299) return cached
                    val o = JSONObject(resp.body)
                    val user = parseUser(o.optJSONObject("user") ?: o)
                    save(ctx, user, token, cookies.ifEmpty { null })
                    user
                }
                else -> cached
            }
        } catch (_: Exception) { currentUser(ctx) }
    }

    // ---------- 修改昵称 / 发表评论(WP 核心 REST, Basic 应用密码认证) ----------

    /** Basic 认证头; 无 app_password(cookie 回退登录)时为 null, 这类操作需重新登录。 */
    private fun appPasswordAuth(ctx: Context): String? {
        val cached = currentUser(ctx) ?: return null
        val appPassword = prefs(ctx).getString("app_password", "") ?: ""
        if (appPassword.isEmpty() || cached.username.isEmpty()) return null
        return basicAuth(cached.username, appPassword)
    }

    /**
     * 修改昵称(显示名): POST /wp/v2/users/me {name}。
     * 成功后用服务端返回资料更新本地缓存(保留登录名与凭证); 失败抛服务端错误信息。
     * 头像不在此列: 订阅者无 upload_files 权限、WP 核心无头像上传接口,
     * 网站头像走 Gravatar(邮箱绑定), APP 内头像为本地头像, 不同步网站(见 MeActivity)。
     */
    fun updateDisplayName(ctx: Context, newName: String): User {
        val name = newName.trim()
        if (name.isEmpty()) throw AuthException("昵称不能为空")
        if (name.length > 50) throw AuthException("昵称太长了(最多 50 字)")
        val cached = currentUser(ctx) ?: throw AuthException("请先登录")
        val auth = appPasswordAuth(ctx)
            ?: throw AuthException("当前登录凭证不支持修改资料，请退出后重新登录再试")
        val resp = request("POST", "$WP/index.php/wp-json/wp/v2/users/me",
            JSONObject().put("name", name), null, auth)
        if (resp.code == 401) {
            prefs(ctx).edit().clear().apply()
            throw AuthException("登录已失效，请重新登录")
        }
        if (resp.code !in 200..299)
            throw AuthException(errorMessage(resp.body, "修改失败(HTTP ${resp.code})"))
        val parsed = try { parseUser(JSONObject(resp.body)) } catch (_: Exception) { cached }
        val appPassword = prefs(ctx).getString("app_password", "") ?: ""
        val user = User(
            if (parsed.id != 0) parsed.id else cached.id,
            parsed.name.ifEmpty { name }, cached.username,
            parsed.email.ifEmpty { cached.email },
            parsed.avatar.ifEmpty { cached.avatar },
            parsed.roles.ifEmpty { cached.roles })
        save(ctx, user, null, null, appPassword)
        return user
    }

    /**
     * 发表评论: POST /wp/v2/comments {post, content}(Basic 认证)。
     * 返回服务端 status: "approved"=已发布, "hold"=待审核(站点可能开启评论审核,
     * 订阅者首评常进待审核), 其他值原样返回。失败抛服务端错误信息。
     */
    fun postComment(ctx: Context, postId: Int, content: String): String {
        val text = content.trim()
        if (text.isEmpty()) throw AuthException("评论不能为空")
        if (text.length > 1000) throw AuthException("评论太长了(最多 1000 字)")
        if (currentUser(ctx) == null) throw AuthException("请先登录")
        val auth = appPasswordAuth(ctx)
            ?: throw AuthException("当前登录凭证不支持发表评论，请退出后重新登录再试")
        val resp = request("POST", "$WP/index.php/wp-json/wp/v2/comments",
            JSONObject().put("post", postId).put("content", text), null, auth)
        if (resp.code == 401) {
            prefs(ctx).edit().clear().apply()
            throw AuthException("登录已失效，请重新登录")
        }
        if (resp.code !in 200..299)
            throw AuthException(errorMessage(resp.body, "评论失败(HTTP ${resp.code})"))
        return try { JSONObject(resp.body).optString("status", "approved") }
            catch (_: Exception) { "approved" }
    }

    /** 在线投稿接口未上线(404/405)或当前凭证不支持时抛此异常, 上层走邮件兜底。 */
    class SubmissionUnavailableException(message: String) : Exception(message)

    /**
     * 在线投稿(v0.6.0, 接口约定待后端上线):
     * POST /wp-json/cnmd-app/v1/submissions(Basic 应用密码认证)
     * {title, category, content, contact} -> {id, status:"pending"} 表示已收稿待审核。
     * category 是分类 id(国内2/国际3/财经4/科技5), 字段名是 category 不是 category_id;
     * contact 选填; 同一用户每小时最多 3 篇, 链接过多会被拒收——限频/防垃圾等
     * 非 2xx 一律把服务端 message 原样抛给上层显示, 不吞错误。
     * 接口未上线时 WP 返回 404(rest_no_route), 抛 SubmissionUnavailableException,
     * 绝不假装成功; 其他失败抛服务端错误信息; 401 清登录态。
     */
    fun submitArticle(ctx: Context, title: String, categoryId: Int,
                      content: String, contact: String) {
        if (title.trim().isEmpty()) throw AuthException("请填写投稿标题")
        if (content.trim().isEmpty()) throw AuthException("请填写投稿正文")
        if (currentUser(ctx) == null) throw AuthException("请先登录")
        val auth = appPasswordAuth(ctx)
            ?: throw SubmissionUnavailableException(
                "当前登录凭证不支持在线投稿，请退出后重新登录再试")
        val resp = request("POST", "$APP_API/submissions",
            JSONObject().put("title", title.trim())
                .put("category", categoryId)
                .put("content", content.trim())
                .put("contact", contact.trim()), null, auth)
        when {
            resp.code in 200..299 -> return
            resp.code == 404 || resp.code == 405 ->
                throw SubmissionUnavailableException("在线投稿接口未上线(HTTP ${resp.code})")
            resp.code == 401 -> {
                prefs(ctx).edit().clear().apply()
                throw AuthException("登录已失效，请重新登录")
            }
            else -> throw AuthException(
                errorMessage(resp.body, "投稿提交失败(HTTP ${resp.code})"))
        }
    }

    // ---------- wp-login.php cookie 回退(已有账号) ----------

    private fun formPost(url: String, fields: Map<String, String>, cookie: String): Resp {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.instanceFollowRedirects = false
        conn.connectTimeout = 15000; conn.readTimeout = 20000
        conn.setRequestProperty("User-Agent", UA)
        conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        if (cookie.isNotEmpty()) conn.setRequestProperty("Cookie", cookie)
        conn.doOutput = true
        val body = fields.entries.joinToString("&") {
            "${URLEncoder.encode(it.key, "UTF-8")}=${URLEncoder.encode(it.value, "UTF-8")}"
        }
        OutputStreamWriter(conn.outputStream, "UTF-8").use { it.write(body) }
        return readResp(conn)
    }

    private fun getWithCookie(url: String, cookie: String, nonce: String?): Resp {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 15000; conn.readTimeout = 20000
        conn.setRequestProperty("User-Agent", UA)
        if (cookie.isNotEmpty()) conn.setRequestProperty("Cookie", cookie)
        if (!nonce.isNullOrEmpty()) conn.setRequestProperty("X-WP-Nonce", nonce)
        return readResp(conn)
    }

    private fun cookieLogin(ctx: Context, username: String, password: String): User {
        val testCookie = "wordpress_test_cookie=WP%20Cookie%20check"
        val resp = formPost("$WP/wp-login.php", mapOf(
            "log" to username, "pwd" to password, "rememberme" to "forever",
            "redirect_to" to "$WP/wp-admin/", "testcookie" to "1"
        ), testCookie)
        val cookies = resp.setCookies.map { it.substringBefore(";") }
        val loggedIn = cookies.firstOrNull { it.startsWith("wordpress_logged_in_") }
            ?: throw AuthException(parseLoginError(resp.body))
        val cookieHeader = (listOf(testCookie) + cookies).joinToString("; ")
        // REST cookie 认证需要 nonce
        val nonce = getWithCookie("$WP/wp-admin/admin-ajax.php?action=rest-nonce",
            cookieHeader, null).body.trim()
        val me = getWithCookie(
            "$WP/index.php/wp-json/wp/v2/users/me?context=edit", cookieHeader, nonce)
        val user = if (me.code in 200..299) parseUser(JSONObject(me.body))
            else User(0, username, username, "", "", "")
        save(ctx, user, null, cookieHeader)
        return user
    }

    private fun parseLoginError(html: String): String {
        val m = Regex("""id="login_error"[^>]*>(.*?)</div>""", RegexOption.DOT_MATCHES_ALL)
            .find(html)?.groupValues?.get(1)
        if (m != null) {
            val txt = Html.fromHtml(m, Html.FROM_HTML_MODE_LEGACY).toString().trim()
            if (txt.isNotEmpty()) return txt
        }
        return "登录失败，请检查用户名和密码"
    }
}
