<?php
/**
 * Plugin Name: CNMD App Auth
 * Description: 为 CNMD NEWS APP 提供注册/登录 REST 接口（cnmd-app/v1）。登录成功后签发 WordPress 应用密码，客户端以 Basic 认证访问核心 REST。
 * Version: 0.3.0
 * Author: CNMD NEWS
 *
 * 安全说明：
 * - 注册仅在站点开启「任何人都可以注册」时可用，新用户一律订阅者角色。
 * - 登录失败统一报错，不区分用户名/密码错误；同 IP+用户名 15 分钟最多 10 次失败。
 * - 每次登录吊销同名旧应用密码后签发新的，避免凭据堆积。
 * - 仅 HTTPS 下可用（本地开发环境除外）。
 */

if (!defined('ABSPATH')) {
    exit;
}

add_action('rest_api_init', function () {
    register_rest_route('cnmd-app/v1', '/register', [
        'methods' => 'POST',
        'permission_callback' => '__return_true',
        'callback' => 'cnmd_app_register',
        'args' => [
            'username' => ['required' => true, 'type' => 'string'],
            'email' => ['required' => true, 'type' => 'string'],
            'password' => ['required' => true, 'type' => 'string'],
        ],
    ]);
    register_rest_route('cnmd-app/v1', '/submissions', [
        'methods' => 'POST',
        'permission_callback' => function () {
            return is_user_logged_in();
        },
        'callback' => 'cnmd_app_submission',
        'args' => [
            'title' => ['required' => true, 'type' => 'string'],
            'category' => ['required' => true, 'type' => 'integer'],
            'content' => ['required' => true, 'type' => 'string'],
            'contact' => ['required' => false, 'type' => 'string'],
        ],
    ]);
    register_rest_route('cnmd-app/v1', '/login', [
        'methods' => 'POST',
        'permission_callback' => '__return_true',
        'callback' => 'cnmd_app_login',
        'args' => [
            'username' => ['required' => true, 'type' => 'string'],
            'password' => ['required' => true, 'type' => 'string'],
        ],
    ]);
});

function cnmd_app_require_https() {
    if (is_ssl()) {
        return true;
    }
    $host = isset($_SERVER['HTTP_HOST']) ? sanitize_text_field(wp_unslash($_SERVER['HTTP_HOST'])) : '';
    if (in_array($host, ['localhost', '127.0.0.1'], true)) {
        return true;
    }
    return new WP_Error('cnmd_https_required', '账号接口仅支持 HTTPS。', ['status' => 403]);
}

function cnmd_app_register(WP_REST_Request $request) {
    $https = cnmd_app_require_https();
    if (is_wp_error($https)) {
        return $https;
    }
    if (!get_option('users_can_register')) {
        return new WP_Error('cnmd_register_closed', '网站暂未开启注册。', ['status' => 403]);
    }
    $username = sanitize_user((string) $request->get_param('username'), true);
    $email = sanitize_email((string) $request->get_param('email'));
    $password = (string) $request->get_param('password');
    if (strlen($username) < 3 || strlen($username) > 60) {
        return new WP_Error('cnmd_bad_username', '用户名需 3-60 个字符。', ['status' => 400]);
    }
    if (!is_email($email)) {
        return new WP_Error('cnmd_bad_email', '邮箱格式不正确。', ['status' => 400]);
    }
    if (strlen($password) < 8) {
        return new WP_Error('cnmd_weak_password', '密码至少 8 位。', ['status' => 400]);
    }
    if (username_exists($username) || email_exists($email)) {
        return new WP_Error('cnmd_user_exists', '用户名或邮箱已被注册。', ['status' => 409]);
    }
    $user_id = wp_insert_user([
        'user_login' => $username,
        'user_email' => $email,
        'user_pass' => $password,
        'role' => 'subscriber',
    ]);
    if (is_wp_error($user_id)) {
        return new WP_Error('cnmd_register_failed', '注册失败，请稍后重试。', ['status' => 500]);
    }
    return new WP_REST_Response([
        'username' => $username,
        'email' => $email,
    ], 201);
}

function cnmd_app_login(WP_REST_Request $request) {
    $https = cnmd_app_require_https();
    if (is_wp_error($https)) {
        return $https;
    }
    $username = sanitize_user((string) $request->get_param('username'));
    $password = (string) $request->get_param('password');
    $ip = isset($_SERVER['REMOTE_ADDR']) ? sanitize_text_field(wp_unslash($_SERVER['REMOTE_ADDR'])) : '';
    $rate_key = 'cnmd_login_' . md5($ip . '|' . strtolower($username));
    $failures = (int) get_transient($rate_key);
    if ($failures >= 10) {
        return new WP_Error('cnmd_rate_limited', '登录尝试过多，请 15 分钟后再试。', ['status' => 429]);
    }
    $user = wp_authenticate($username, $password);
    if (is_wp_error($user)) {
        set_transient($rate_key, $failures + 1, 15 * MINUTE_IN_SECONDS);
        return new WP_Error('cnmd_bad_credentials', '用户名或密码不正确。', ['status' => 401]);
    }
    delete_transient($rate_key);
    if (!class_exists('WP_Application_Passwords')) {
        return new WP_Error('cnmd_no_app_passwords', '站点未启用应用密码。', ['status' => 500]);
    }
    $app_name = 'CNMD NEWS App';
    $existing = WP_Application_Passwords::get_user_application_passwords($user->ID);
    foreach ((array) $existing as $item) {
        if (isset($item['name'], $item['uuid']) && $item['name'] === $app_name) {
            WP_Application_Passwords::delete_application_password($user->ID, $item['uuid']);
        }
    }
    $created = WP_Application_Passwords::create_new_application_password($user->ID, ['name' => $app_name]);
    if (is_wp_error($created) || empty($created[0])) {
        return new WP_Error('cnmd_token_failed', '登录凭据签发失败，请稍后重试。', ['status' => 500]);
    }
    return new WP_REST_Response([
        'username' => $user->user_login,
        'display_name' => $user->display_name,
        'email' => $user->user_email,
        'app_password' => $created[0],
    ], 200);
}


function cnmd_app_submission(WP_REST_Request $request) {
    $https = cnmd_app_require_https();
    if (is_wp_error($https)) {
        return $https;
    }
    $user_id = get_current_user_id();
    if (!$user_id) {
        return new WP_Error('cnmd_login_required', '请先登录再投稿。', ['status' => 401]);
    }
    $title = sanitize_text_field((string) $request->get_param('title'));
    $category = (int) $request->get_param('category');
    $content = sanitize_textarea_field((string) $request->get_param('content'));
    $contact = sanitize_text_field((string) $request->get_param('contact'));
    if (mb_strlen($title) < 5 || mb_strlen($title) > 120) {
        return new WP_Error('cnmd_bad_title', '标题需 5-120 个字符。', ['status' => 400]);
    }
    if (!in_array($category, [2, 3, 4, 5], true)) {
        return new WP_Error('cnmd_bad_category', '栏目不正确，请选择国内/国际/财经/科技。', ['status' => 400]);
    }
    if (mb_strlen($content) < 50 || mb_strlen($content) > 20000) {
        return new WP_Error('cnmd_bad_content', '正文需 50-20000 个字符。', ['status' => 400]);
    }
    if (mb_strlen($contact) > 100) {
        return new WP_Error('cnmd_bad_contact', '联系方式过长。', ['status' => 400]);
    }
    if (preg_match_all('#https?://#i', $content) > 3) {
        return new WP_Error('cnmd_too_many_links', '正文链接过多，已拦截。', ['status' => 400]);
    }
    $rate_key = 'cnmd_submit_' . $user_id;
    $count = (int) get_transient($rate_key);
    if ($count >= 3) {
        return new WP_Error('cnmd_submit_rate_limited', '投稿太频繁，请 1 小时后再试。', ['status' => 429]);
    }
    $paragraphs = array_filter(array_map('trim', preg_split('/\n\s*\n/', $content)));
    $html = '';
    foreach ($paragraphs as $paragraph) {
        $html .= '<p>' . esc_html($paragraph) . '</p>' . "\n";
    }
    $post_id = wp_insert_post([
        'post_title' => $title,
        'post_content' => $html,
        'post_status' => 'pending',
        'post_type' => 'post',
        'post_author' => $user_id,
        'post_category' => [$category],
    ], true);
    if (is_wp_error($post_id) || !$post_id) {
        return new WP_Error('cnmd_submit_failed', '投稿失败，请稍后重试。', ['status' => 500]);
    }
    update_post_meta($post_id, '_cnmd_submission_contact', $contact);
    update_post_meta($post_id, '_cnmd_submission_source', 'app');
    set_transient($rate_key, $count + 1, HOUR_IN_SECONDS);
    return new WP_REST_Response([
        'id' => (int) $post_id,
        'status' => 'pending',
    ], 201);
}
