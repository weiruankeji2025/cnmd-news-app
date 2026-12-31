# CNMD NEWS 安卓版 v0.6.0

CNMD NEWS（cnmdnews.com）安卓原生客户端，接口版路线：直接调用站点 WordPress REST 接口原生渲染，不是网页套壳。
包名 `com.cnmdnews.app`，应用名 CNMD NEWS。先自用验证，未上架。

## 接口实测结果（2026-12-31 实测）

- **重要**：`https://cnmdnews.com/wp-json/wp/v2/...` 返回 **404**。站点用了带 `index.php` 的固定链接，
  正确基址是 `https://www.cnmdnews.com/index.php/wp-json/wp/v2`
  （`https://www.cnmdnews.com/?rest_route=/wp/v2/...` 同样可用）。
- 分类（`/categories?per_page=100`）：国内 `id=2`（guonei）、国际 `id=3`（guoji）、
  财经 `id=4`（caijing）、科技 `id=5`（keji），另有未分类 `id=1`（0 篇）。实测各栏目约 114–122 篇。
- 文章列表：`/posts?per_page=20&page=N&categories=ID&_embed=1`，支持 `search=关键词` 搜索。
- 特色图：`_embedded["wp:featuredmedia"][0].media_details.sizes`，有自定义尺寸
  `cnmd-card`（640×400）、`cnmd-thumb`（480×300）、`cnmd-lead`（1280×720）等；列表优先用 `cnmd-card`。
- 正文：`content.rendered` 是标准 HTML（`<p>` 分段，文末有来源行），详情页原生渲染，内嵌图片异步加载。
- 摘要：`excerpt.rendered`（HTML，客户端去标签）；时间 `date` 为站点本地时间（Asia/Shanghai）。
- **中英双语**：REST 的 `lang=en` 参数无效（返回仍是中文）。英文版存在文章 `meta` 字段里：
  `_cnmd_title_en`、`_cnmd_excerpt_en`、`_cnmd_content_en`（纯文本，空行分段）。
  APP 的中英切换即读这组字段；某篇没有英文时自动回退中文。网页版 `?lang=en` 用的也是这组数据。

## 功能(v0.6.0)

- 栏目 Tab：最新 / 国内 / 国际 / 财经 / 科技，五栏等宽一屏放下（不横滑）；底部导航 首页 / 发现 / 我的（图标+文字，选中红）
- 新闻列表：第一篇头条大图卡，其余左文右图小卡（标题/摘要各最多 2 行，右侧 110×80dp 圆角缩略图），一屏约 4–5 篇；下拉刷新、上拉分页（每页 20）
- 详情页：原生渲染正文 HTML（含图片），收藏/分享/原文，TG 订阅横幅，评论列表（带头像）+ 发表评论（登录后）
- 搜索：WP `search` 参数（搜中文标题/正文）
- 中英切换：右上角 EN/中文，记住选择；栏目名同步切换
- **个人中心（我的）**：注册/登录/退出，登录后显示头像/昵称/邮箱/角色；
  编辑资料（改昵称同步网站、换本地头像）；本地收藏、浏览历史（可清空）
- **发现**：网站全部元素（友链/TG/YouTube/影视/导航/RSS/访问统计/静态页，见下）
- **我要投稿**（发现/我的入口）：标题/栏目/正文/联系方式，草稿本地自动保存；
  登录后在线提交待审核，接口未上线时邮件投稿兜底（见 v0.6.0 章节）
- 顶栏与应用图标使用网站现有 logo（见下）
- 无第三方网络/图片库：HttpURLConnection + org.json + 自写图片内存缓存，零第三方依赖

### v0.6.0 我要投稿(2026-12-31)

- 入口：「发现」→互动→我要投稿、「我的」→我的内容→我要投稿。
- 投稿页：标题(必填, ≤100 字)、栏目选择(国内/国际/财经/科技)、
  正文(必填, ≤20000 字, 多行)、联系方式(选填, 登录用户预填账号邮箱)、
  投稿须知(原创/授权、审核后发布、编辑可能修改)与字数提示；
  草稿本地自动保存(SharedPreferences), 退出再进恢复, 在线提交成功后清空。
- 在线投稿接口约定(小艺后端, 上线实测中):
  `POST /wp-json/cnmd-app/v1/submissions`, Basic 应用密码认证, 必须登录;
  参数 `title`、`category`(分类 id: 国内 2/国际 3/财经 4/科技 5,
  注意字段名是 `category` 不是 `category_id`)、`content`、`contact`(选填);
  成功返回 `{id, status:"pending"}`, APP 提示「投稿已提交，待审核」。
  同一用户每小时最多 3 篇, 链接过多会被拒收; 限频/防垃圾等非 2xx
  一律显示服务端 `message`, 不吞错误、不假装成功(只有 2xx 才报成功)。
- 邮件兜底: 接口 404/405(未上线)时弹窗说明「在线投稿通道开通中」,
  可一键用邮件投稿(`ACTION_SENDTO` 发到站点联系邮箱, 主题
  「CNMD NEWS 投稿：标题」, 正文拼好栏目/正文/联系方式/投稿账号);
  未登录时提示先登录, 也可走邮件投稿。邮件只是打开邮件应用预填,
  发不发由用户确认, 且不清空本地草稿(邮件可能没发出去)。

### v0.5.1 头像读取修复(2026-12-31)

- 真机反馈选头像后「头像读取失败」: 旧版经 Chooser 转发 ACTION_GET_CONTENT,
  且对同一 Uri 反复 openInputStream 三次(尺寸/解码/EXIF), 部分相册 Uri
  授权短暂或只能读一次即失败。改 ACTION_OPEN_DOCUMENT 直接启动+授权标记,
  拿到 Uri 立刻单次复制到 cache 临时文件(上限 30MB), 后续 EXIF/解码读文件;
  EXIF 失败不阻断、bounds 失败尝试直接解码、错误提示区分读不到/格式不支持
  (含 HEIC)/图片太大; 保存先写临时文件再改名, 成功后「我的」页立即刷新。

### v0.5.0 新闻 APP 必备项(2026-12-31, 含 v0.4.0 三项一并发布)

- **设置页**(我的→设置): 夜间模式(跟随系统/开/关, 全局生效)、正文字号
  (小/中/大/特大, 详情页生效)、无图模式、仅 WiFi 加载图片、清除缓存
  (显示大小)、修改密码(跳网站找回密码页, 无改密接口不自制假改密)、
  意见反馈(邮件)、隐私政策/关于入口。**推送通知暂未开通**(无 FCM/后端),
  设置页如实标注, 无假开关。
- **详情页**: 相关推荐(同栏目最新 5 篇, 接口无推荐算法不编造)、听新闻
  (系统 TTS 朗读标题+正文, 可停止; 无语音引擎时明确提示)、头图点击放大
  (双指缩放/双击/单击关闭)、字号快捷调整(与设置联动)。
- **发现页热门排行**: 接口无阅读量字段, 不编造数据, 按最新文章列前 10。
- **搜索历史**: 本地保存最近 10 条, 点击重搜, 可清空。
- **收藏/历史**: 长按删除单条(收藏即取消收藏), 历史清空保留。

### v0.4.0 编辑资料与评论(2026-12-31)

- **修改昵称**：「我的」→ 编辑资料（或点头像/昵称），
  `POST /wp-json/wp/v2/users/me {name}`（Basic 应用密码认证），
  成功更新本地缓存，**与网站同步**；校验非空/最多 50 字，失败显示服务端错误。
- **发表评论**：详情页评论区输入框+发送，未登录提示先登录（可跳登录页）；
  `POST /wp-json/wp/v2/comments {post, content}`（Basic 认证）。
  站点若开启评论审核（订阅者首评常见），返回 `status=hold` 时提示「已提交，待审核」，
  审核通过前不会出现在评论列表；`approved` 则刷新列表直接可见。
  评论列表补作者头像（`author_avatar_urls`）。
- **头像（本地）**：订阅者角色通常无 `upload_files` 权限，WP 核心也没有头像上传
  接口，网站头像走 Gravatar（按注册邮箱绑定）。APP 内换头像为本地头像：
  系统选图（免存储权限）→ 降采样/EXIF 转正/居中裁方形/缩到 512 →
  存 APP 私有目录（按账号分文件），「我的」页优先显示，可恢复默认。
  **本地头像不同步网站和评论**，不要误以为已同步；要同步需后端插件加
  头像上传接口，或在 Gravatar 用注册邮箱绑定头像。

### v0.3.1 修复(2026-12-31, 按「我的」页真机截图)

- 底栏「发现」图标重画：完整罗盘（even-odd 填充圆环+指针多边形，纯贝塞尔曲线），
  旧版描边圆弧渲染成半圆/马蹄铁；「我的」图标头部同样改贝塞尔圆。
- 「我的」页去掉与顶栏重复的 logo 头像：未登录/无头像时显示灰底圆形人形占位，
  登录后有头像仍正常加载网络头像。
- 列表行高收紧、右侧加 › 箭头；登录/注册/退出按钮改圆角。

### v0.3.0 UI 优化(2026-12-31, 按首页真机截图)

- 顶栏收紧至 52dp：logo 104→78dp 宽，「时政新闻」单行不换行，EN/搜索靠右对齐（三页顶栏同步）。
- 栏目条五栏等宽一屏放下（去掉横滑，「科技」不再切边），选中红底白字圆角胶囊。
- 列表改密度：第一篇头条大图卡（190dp 图+19sp 标题），其余左文右图小卡
  （16sp 标题/13sp 摘要各最多 2 行省略，110×80dp 圆角缩略图，栏目·时间小字），
  一屏约 4–5 篇；搜索结果/栏目列表同样式，中英模式截断规则一致。
- 日期条只留日期星期，友链从首页移除（发现页友链保留）。
- 底栏加图标（自绘 vector drawable，零第三方依赖）：首页/发现/我的 图标+12sp 文字，
  选中红、未选中灰，三页一致。
- 标题字号略降、行距收紧，卡片间距/分隔线统一。

## 网站元素盘点(2026-12-31 盘点 cnmdnews.com)与 APP 落点

| 网站元素 | 实测 | APP 落点 |
|---|---|---|
| Logo | `logo-v3-cnmd-red-on-white.png`（site_logo=278，红字白底）；站点图标 `cnmdnews-icon-512.png`（site_icon=9341） | 顶栏/登录页用 logo 红字版 `res/drawable-nodpi/logo.png`；应用图标用站点图标 `ic_launcher.png` |
| 导航栏目 | 国内 China / 国际 World / 财经 Business / 科技 Tech + 首页 | 首页栏目 Tab（最新+四栏目） |
| 顶栏 | 日期星期、友链·威软科技、中文/EN | 首页日期条只留日期星期（友链在发现页）、中英切换 |
| 头条/最新报道/各栏目区块 | 首页模块 | 首页最新列表+栏目 Tab |
| 顶部横幅 | cnm13 正式版免费下载 → github.com/weiruankeji2025/cnm13 | 发现页友链 |
| 友链 | 威软科技 weiruan.org、威软导航 nav.weiruan.org、影视 ys.cnmdnews.com | 发现页友情链接（浏览器打开） |
| TG 新闻频道 | t.me/cnmdnewsss（页脚菜单+文章内横幅「订阅 TG 新闻频道」） | 发现页、我的、详情页 TG 横幅 |
| YouTube | youtube.com/@CNMDNEWS「CNMD NEWS 中文 YouTube」 | 发现页友链 |
| 推广卡 | 威软科技 VPS 补货监控·开源工具集群 | 发现页友链 |
| 访问统计 | 今日 PV/UV、在线人数、总访问（wr-traffic/v1/summary 公开接口） | 发现页网站数据（实时接口） |
| 静态页 | 关于我们 /about、联系我们 /contact、隐私政策 /privacy-policy（WP pages 接口） | 发现页+我的，原生渲染；原文可跳网页 |
| 联系邮箱 | your-email@example.com | 发现页/我的联系我们 |
| RSS | /?feed=rss2 | 发现页友链 |
| 页脚 | 栏目/友链/菜单、© 2026 CNMD NEWS 时政新闻·每日更新 | 发现页底部版权行 |
| 评论 | 文章 comment_status=open，comments 接口公开（实测暂无评论） | 详情页评论列表（只读；发表评论待账号接口稳定后加） |
| 标签 | tags 接口为空 | 网站无标签云，APP 不做 |
| 网页推送 | cnmd-push/v1（Web Push/VAPID） | 浏览器推送，安卓原生不适用，未接 |

## 注册登录(个人中心)

后端状态（2026-12-31）：用户已批准「装插件，开注册」，小艺已在 cnmdnews.com
安装 cnmd-app 插件并开启注册。只读探测确认 REST 命名空间含 `cnmd-app/v1`，
且只有 register/login 两条路由（无 me/logout）。

**实际接口与 v0.2.0 原约定不同**：原约定是 `{token,user}` + Bearer token +
`GET /cnmd-app/v1/me` + `POST /cnmd-app/v1/logout`；实际安装的插件返回的是
WordPress 应用密码结构，v0.2.1 已按实际接口适配（同时兼容旧 `{token,user}`
结构以防万一）：

```
POST /wp-json/cnmd-app/v1/register {username,email,password}
     -> {username,email}                      (不带任何凭证)
POST /wp-json/cnmd-app/v1/login    {username,password}
     -> {username,display_name,email,app_password}
后续请求: Authorization: Basic base64(username:app_password)
当前用户: GET /wp-json/wp/v2/users/me?context=edit   (Basic 认证, 可取 email/roles)
(无 me/logout 路由)
```

客户端行为：

- 注册成功后自动用刚填的密码调 login 拿 `app_password` 并保存登录态，
  用户无感（注册页按钮即「注册并登录」）；自动登录失败会明确提示手动登录。
- 登录后顺带用 Basic 认证调 `users/me?context=edit` 补齐 id/头像/角色；
  之后每次进个人中心刷新资料，401（凭证失效）清登录态，其他失败回退本地缓存。
- **退出只清本地凭证**：没有 logout 路由，服务端的应用密码在退出后**仍有效**，
  如需彻底撤销，要到网站后台该用户的资料页手动删除应用密码。
- 手机只存 `app_password`/旧 token/cookie，**绝不存明文登录密码**。
- 插件未装（接口 404）时的回退保留：登录走 wp-login.php 表单 cookie 登录
  （已有账号可用），注册给出开启说明。

注：工程 `backend/cnmd-app/` 是 v0.2.0 时按原约定写的参考插件代码，
与线上实际安装的插件结构不同，仅留作参考，不必再上传。

## 工程结构

```
cnmdnews-android/
├── settings.gradle.kts / build.gradle.kts / gradle.properties
├── gradle/wrapper/            Gradle 8.7
├── app/
│   ├── build.gradle.kts       compileSdk/targetSdk 34, minSdk 24, Kotlin 2.0.20, AGP 8.5.2
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/cnmdnews/app/
│       │   ├── MainActivity.kt    首页列表/栏目/搜索/语言切换
│       │   ├── DetailActivity.kt  详情/收藏/分享/TG/评论(列表+发表)
│       │   ├── DiscoverActivity.kt 发现: 友链/TG/统计/静态页
│       │   ├── MeActivity.kt      个人中心/编辑资料(昵称/本地头像)
│       │   ├── AuthActivity.kt    登录/注册
│       │   ├── PageActivity.kt    关于/联系/隐私
│       │   ├── SavedListActivity.kt 收藏/历史列表
│       │   ├── SettingsActivity.kt 设置(夜间/字号/无图/缓存)
│       │   ├── SubmitActivity.kt   我要投稿(在线提交+邮件兜底/草稿)
│       │   ├── Settings.kt        本地设置存储
│       │   ├── ImageViewerActivity.kt 图片放大查看
│       │   ├── Auth.kt            cnmd-app/v1(应用密码)+ cookie 回退/改昵称/评论/投稿
│       │   ├── Store.kt           本地收藏/历史
│       │   ├── Site.kt            网站元素/友链清单
│       │   ├── Ui.kt              公共 UI(顶栏 logo/底栏)
│       │   ├── Api.kt             WP REST 调用与解析（含英文 meta）
│       │   └── ImageLoader.kt     图片下载+LRU 缓存
├── backend/cnmd-app/          后端小插件(与鸿蒙共用, cnmd-app.zip 可直接上传)
│       └── res/                   布局/主题/图标
└── README.md
```

## 编译与安装

### 方式一：Android Studio（推荐，Windows 上）

1. 装 Android Studio（自带 JDK 17 和 SDK），打开本工程根目录。
2. 等 Gradle Sync 完成（首次会下载 AGP/Kotlin/AndroidX 依赖）。
3. 手机开 USB 调试连电脑，点 Run ▶ 直接装到手机；
   或菜单 Build → Build App Bundle(s)/APK(s) → Build APK(s)，
   产物在 `app/build/outputs/apk/debug/app-debug.apk`，拷到手机点开安装（需允许未知来源）。

### 方式二：命令行

需要 JDK 17 + Android SDK（platforms;android-34、build-tools;34.0.0），并设 `ANDROID_HOME`：

```bash
./gradlew assembleDebug
# 产物 app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

debug 包是调试签名，只能自用/内测；正式发布要生成自己的签名密钥打 release 包。

注：随包附带的 `cnmdnews-android-v0.6.0.apk` 已在本机实际编译验证（aapt2 + kotlinc + d8 + apksigner
手动流水线，调试签名），可直接拷到安卓手机安装自用；源码工程同时是标准 Gradle 工程，
Android Studio 打开即可继续开发。

## 已知限制 / 待办

- 推送未接（后续可接极光/个推或 FCM，国内上架一般用厂商推送聚合）。
- 无离线缓存；图片只有内存缓存，杀进程后重新下载。收藏/历史/本地头像/设置为本地存储，换机不跟随账号。
- 英文搜索搜的是中文字段（WP search 不索引 meta 英文字段），英文模式下搜英文词可能无结果。
- 详情正文图片逐张加载后重排，图多时会有轻微跳动。
- 头像为本地头像，不同步网站/评论（见 v0.4.0 章节）；评论可能进待审核。
- 推送未接（网站 cnmd-push 是 Web Push，安卓需另接厂商推送）。
- 上架前需确认：新闻类应用资质（互联网新闻信息服务许可等）、隐私政策、应用备案。
