# CNMD NEWS APP（安卓 + 鸿蒙）

CNMD NEWS（https://www.cnmdnews.com）原生客户端，接口版路线：直接调用站点
WordPress REST 接口原生渲染，不是网页套壳。

- `android/`：安卓版 v0.6.0（Kotlin，包名 `com.cnmdnews.app`），已真机验证
- `harmony/`：鸿蒙版 v0.3.0（ArkTS，包名 `org.weiruan.cnmdnews`）
- `backend/`：WordPress 后端插件 CNMD App Auth（注册/登录/投稿接口）

## 功能

- 栏目：最新 / 国内 / 国际 / 财经 / 科技，新闻列表、详情、搜索、加载更多
- 中英双语切换（英文读文章 meta 字段，无英文自动回退中文）
- 个人中心：注册 / 登录 / 退出（WordPress 应用密码认证）
- 我要投稿：登录后提交标题/栏目/正文/联系方式，服务端待审核后发布
- 评论（安卓版）：列表 + 登录后发表；改昵称同步网站
- 夜间模式、收藏/浏览历史（本地）、网站元素全加（友链/TG/YouTube/影视/RSS 等）
- 顶栏与应用图标使用网站现有 logo

如实说明：推送通知暂未开通；头像为本地头像，不同步网站和评论；
收藏/历史为本地存储，换机不跟随账号。

## 接口

站点固定链接带 `index.php`，REST 基址：

```
https://www.cnmdnews.com/index.php/wp-json
```

- 文章：`GET /wp/v2/posts?categories=2|3|4|5&_embed=1`
- 注册：`POST /cnmd-app/v1/register` `{username,email,password}`
- 登录：`POST /cnmd-app/v1/login` `{username,password}`
  返回 `{username,display_name,email,app_password}`
- 后续请求：`Authorization: Basic base64(username:app_password)`
- 当前用户：`GET /wp/v2/users/me?context=edit`
- 投稿：`POST /cnmd-app/v1/submissions`
  `{title, category(2/3/4/5), content, contact?}`，返回 `{id,status:"pending"}`，
  每用户每小时最多 3 篇，正文链接过多拦截

后端开启方法见 `backend/README.md`（安装插件 + 后台开启「任何人都可以注册」，
新用户默认角色订阅者）。公开注册有垃圾注册风险，建议配反垃圾措施。

## 编译

- 安卓：Android Studio 打开 `android/`，或 `./gradlew assembleDebug`
  （JDK 17 + Android SDK 34）。详见 `android/README.md`。
  联系邮箱在 `Site.kt` 的 `CONTACT_EMAIL`，仓库内为占位值，自行改。
- 鸿蒙：DevEco Studio 打开 `harmony/`，等同步完成，连接鸿蒙真机运行。
  详见 `harmony/README.md`。

## 说明

先自用验证，未上架应用商店。新闻类应用上架需确认相关资质、隐私政策与应用备案。
