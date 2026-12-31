# 后端开启说明（账号服务）

2026-12-31 实测 cnmdnews.com：REST 无 JWT/公开注册插件，只有
WordPress 应用密码认证，核心 `/wp/v2/users` 创建用户需管理员权限。
因此 APP 注册/登录需要站长做两步（本包不自动改网站）：

1. 安装并启用本目录插件 `cnmd-app-auth`（把 `cnmd-app-auth`
   文件夹上传到 `wp-content/plugins/`，或后台上传 zip 后启用）。
2. WordPress 后台 → 设置 → 常规 → 勾选「任何人都可以注册」，
   新用户默认角色设为「订阅者」。

插件提供：

- `POST /index.php/wp-json/cnmd-app/v1/register`
  `{username, email, password}`，仅开启注册时可用，角色固定订阅者
- `POST /index.php/wp-json/cnmd-app/v1/login`
  `{username, password}`，成功返回用户信息与新签发的应用密码

- `POST /index.php/wp-json/cnmd-app/v1/submissions`
  Basic 应用密码认证，`{title, category(2/3/4/5), content, contact?}`，
  创建待审核文章返回 `{id, status:"pending"}`，每用户每小时最多 3 篇，
  正文链接超过 3 个拦截，联系方式存文章 meta `_cnmd_submission_contact`

客户端保存应用密码后以 Basic 认证访问 `/wp/v2/users/me` 校验登录态。
安全措施：仅 HTTPS、密码至少 8 位、登录失败统一报错、
同 IP+用户名 15 分钟最多 10 次失败、每次登录吊销同名旧应用密码。

注意：开启公开注册会带来垃圾注册风险，建议同时启用验证码/
反垃圾插件并定期清理异常账号。装不装、开不开由站长拍板；
未开启时 APP 个人中心会提示「网站账号服务尚未开启」，不影响看新闻。
