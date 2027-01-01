package com.cnmdnews.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.Html
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * Google / GitHub 社交登录（网页 OAuth 回跳）。
 * 点按钮打开系统浏览器走网站 OAuth，成功回跳 cnmdnews://auth?code=一次性码，
 * 再用 HTTPS 把一次性码换成应用密码（与账号密码登录同形），凭据不进 URL。
 */
object SocialAuth {
    private const val START =
        "https://www.cnmdnews.com/wp-admin/admin-post.php?action=cnmd_oauth_start&app=1&provider="
    private const val EXCHANGE =
        "https://www.cnmdnews.com/index.php/wp-json/cnmd-social/v1/app-exchange"

    fun openBrowser(ctx: Context, provider: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(START + provider))
        ctx.startActivity(intent)
    }

    fun exchange(ctx: Context, code: String): Auth.User {
        val conn = URL(EXCHANGE).openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.connectTimeout = 15000; conn.readTimeout = 20000
        conn.setRequestProperty("User-Agent", "CNMDNews-Android/0.7.0")
        conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        conn.setRequestProperty("Accept", "application/json")
        conn.doOutput = true
        OutputStreamWriter(conn.outputStream, "UTF-8").use {
            it.write(JSONObject().put("code", code).toString())
        }
        val status = conn.responseCode
        val stream = if (status in 200..399) conn.inputStream else conn.errorStream
        val body = if (stream != null)
            BufferedReader(InputStreamReader(stream, "UTF-8")).use { it.readText() } else ""
        conn.disconnect()
        val o = try { JSONObject(body) } catch (_: Exception) { JSONObject() }
        if (status !in 200..299) {
            val msg = o.optString("message")
            throw Auth.AuthException(
                if (msg.isNotEmpty())
                    Html.fromHtml(msg, Html.FROM_HTML_MODE_LEGACY).toString().trim()
                else "社交登录失败(HTTP $status)")
        }
        val username = o.optString("username")
        val appPassword = o.optString("app_password")
        if (username.isEmpty() || appPassword.isEmpty())
            throw Auth.AuthException("社交登录响应异常，请重试")
        val user = Auth.User(0,
            o.optString("display_name").ifEmpty { username }, username,
            o.optString("email"), "", "")
        val json = JSONObject().put("id", 0).put("name", user.name)
            .put("username", username).put("email", user.email)
            .put("avatar", "").put("roles", "")
        ctx.getSharedPreferences("cnmd_auth", Context.MODE_PRIVATE).edit()
            .putString("user", json.toString())
            .putString("app_password", appPassword)
            .putString("token", "").putString("cookies", "").apply()
        return try { Auth.refreshMe(ctx) ?: user } catch (_: Exception) { user }
    }
}
