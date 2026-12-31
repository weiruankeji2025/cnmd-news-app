# CNMD NEWS 鸿蒙接口版

CNMD NEWS（cnmdnews.com）鸿蒙客户端，接口版原生列表 + 详情，先自用验证，不提交商店审核。

## 功能（v0.3.0）

- 栏目页签：最新 / 国内 / 国际 / 财经 / 科技（栏目 ID 2 / 3 / 4 / 5，2026-12-31 实测接口）
- 新闻列表：特色图、标题、摘要、栏目、发布时间；加载更多、刷新
- 详情页：标题、特色图、正文段落、原文链接
- 中英双语切换：英文取文章 meta 的 `_cnmd_title_en` / `_cnmd_excerpt_en` / `_cnmd_content_en`，无英文时回退中文
- 关键词搜索（WP REST `search` 参数，跨栏目）
- 夜间模式
- 个人中心：注册/登录、登录态保持、退出（后端需站长按 `backend/README.md` 安装插件并开启注册，未开启时明确提示）
- 网站现有 logo（logo-v3 红字版）：应用图标与应用内顶栏/关于区
- 投稿：个人中心「我要投稿」，登录后提交标题/栏目/正文/联系方式，服务端待审核（pending），每小时最多 3 篇
- 网站元素：友链（威软科技/威软导航/YouTube）、TG 新闻频道、影视站、cnm13 下载、RSS、关于/隐私/联系页

## 接口

- 基础地址：`https://www.cnmdnews.com/index.php/wp-json/wp/v2`
  （站点固定链接带 `/index.php/`，REST 必须带此前缀）
- 列表：`/posts?per_page=20&page=N&_embed=1&_fields=id,date,link,title,excerpt,content,categories,meta,_embedded`
- 栏目过滤：`&categories=<id>`；搜索：`&search=<关键词>`
- 特色图：`_embedded['wp:featuredmedia']` 的 `medium_large` 等尺寸，
  或 meta `fifu_image_url`
- 只声明 `ohos.permission.INTERNET` 一个权限

## 打开与验证（guo）

1. 解压到无中文路径，DevEco Studio 打开工程根目录。
2. 若提示 modelVersion / SDK 版本不一致，用迁移工具自动升级后同步
   （拍嘚水印相机就是这样跑通的）；升级后的 `oh-package.json5`、
   hvigor 配置保留，不要用包内旧配置覆盖回去。
3. 自动签名，连鸿蒙真机运行。
4. 重点验证：四栏目列表与特色图、详情正文段落、中英切换、
   搜索、加载更多、夜间模式、断网时的失败提示与重试。
5. 有编译或运行报错，把完整报错信息发回再修。

## 说明

- 包名暂定 `org.weiruan.cnmdnews`，版本 0.3.0，自用验证版。
- 本包在无 DevEco 环境下编写，未编译实测；接口字段已于
  2026-12-31 实测 categories / posts 返回结构。
- 推送、收藏持久化、上架材料不在本版范围；后端插件未安装、注册未开启，装与开等站长拍板。
