/**
 * 个人中心账号接口。
 * 网站后端现状（2026-12-31 实测）：无 JWT/公开注册插件，
 * 只有 WordPress 应用密码认证。因此注册/登录走包内附带的
 * 后端小插件提供的 cnmd-app/v1 接口（需站长安装并开启注册），
 * 登录成功后服务端发应用密码，客户端用 Basic 认证读 /users/me。
 * 插件未安装时接口返回 404，页面会明确提示后端未开启。
 */
import { http } from '@kit.NetworkKit';

const API_BASE: string = 'https://www.cnmdnews.com/index.php/wp-json';

export class UserInfo {
  username: string = '';
  displayName: string = '';
  email: string = '';
  appPassword: string = '';
}

interface AuthResponse {
  username?: string;
  display_name?: string;
  email?: string;
  app_password?: string;
  message?: string;
  code?: string;
}

interface MeResponse {
  slug?: string;
  name?: string;
  email?: string;
  message?: string;
}

/** ASCII 字符串 Base64（用户名:应用密码），避免依赖平台编码 API。 */
export function base64Encode(text: string): string {
  const chars: string =
    'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/';
  let result: string = '';
  let i: number = 0;
  while (i < text.length) {
    const a: number = text.charCodeAt(i);
    const b: number = i + 1 < text.length ? text.charCodeAt(i + 1) : 0;
    const c: number = i + 2 < text.length ? text.charCodeAt(i + 2) : 0;
    result += chars.charAt(a >> 2);
    result += chars.charAt(((a & 3) << 4) | (b >> 4));
    result += i + 1 < text.length
      ? chars.charAt(((b & 15) << 2) | (c >> 6)) : '=';
    result += i + 2 < text.length ? chars.charAt(c & 63) : '=';
    i += 3;
  }
  return result;
}

async function postJson(path: string,
  body: Record<string, string>): Promise<AuthResponse> {
  const request: http.HttpRequest = http.createHttp();
  try {
    const response: http.HttpResponse = await request.request(
      API_BASE + path, {
        method: http.RequestMethod.POST,
        header: { 'Content-Type': 'application/json' },
        extraData: JSON.stringify(body),
        connectTimeout: 10000,
        readTimeout: 20000,
      });
    const data: AuthResponse =
      JSON.parse(response.result as string) as AuthResponse;
    if (response.responseCode !== 200 && response.responseCode !== 201) {
      if (response.responseCode === 404) {
        throw new Error('BACKEND_NOT_ENABLED');
      }
      throw new Error(data.message ?? ('HTTP ' +
        response.responseCode.toString()));
    }
    return data;
  } finally {
    request.destroy();
  }
}

export async function registerAccount(username: string, email: string,
  password: string): Promise<void> {
  await postJson('/cnmd-app/v1/register', {
    'username': username,
    'email': email,
    'password': password,
  });
}

export async function loginAccount(username: string,
  password: string): Promise<UserInfo> {
  const data: AuthResponse = await postJson('/cnmd-app/v1/login', {
    'username': username,
    'password': password,
  });
  const user: UserInfo = new UserInfo();
  user.username = data.username ?? username;
  user.displayName = data.display_name ?? user.username;
  user.email = data.email ?? '';
  user.appPassword = data.app_password ?? '';
  if (user.appPassword.length === 0) {
    throw new Error('BACKEND_NOT_ENABLED');
  }
  return user;
}

/** 用应用密码校验登录态并刷新用户信息。 */
export async function fetchMe(user: UserInfo): Promise<UserInfo> {
  const request: http.HttpRequest = http.createHttp();
  try {
    const auth: string = 'Basic ' +
      base64Encode(user.username + ':' + user.appPassword);
    const response: http.HttpResponse = await request.request(
      API_BASE + '/wp/v2/users/me?context=edit', {
        method: http.RequestMethod.GET,
        header: { 'Authorization': auth },
        connectTimeout: 10000,
        readTimeout: 20000,
      });
    if (response.responseCode !== 200) {
      throw new Error('SESSION_EXPIRED');
    }
    const data: MeResponse =
      JSON.parse(response.result as string) as MeResponse;
    const refreshed: UserInfo = new UserInfo();
    refreshed.username = user.username;
    refreshed.appPassword = user.appPassword;
    refreshed.displayName = data.name ?? user.displayName;
    refreshed.email = data.email ?? user.email;
    return refreshed;
  } finally {
    request.destroy();
  }
}

/** 投稿：登录用户提交，服务端创建待审核文章，返回文章 id。 */
export async function submitPost(user: UserInfo, title: string,
  category: number, content: string, contact: string): Promise<number> {
  const request: http.HttpRequest = http.createHttp();
  try {
    const auth: string = 'Basic ' +
      base64Encode(user.username + ':' + user.appPassword);
    const response: http.HttpResponse = await request.request(
      API_BASE + '/cnmd-app/v1/submissions', {
        method: http.RequestMethod.POST,
        header: {
          'Content-Type': 'application/json',
          'Authorization': auth,
        },
        extraData: JSON.stringify({
          'title': title,
          'category': category,
          'content': content,
          'contact': contact,
        }),
        connectTimeout: 10000,
        readTimeout: 20000,
      });
    const data: Record<string, Object> =
      JSON.parse(response.result as string) as Record<string, Object>;
    if (response.responseCode !== 201) {
      const message: Object | undefined = data['message'];
      throw new Error(message !== undefined
        ? message.toString()
        : 'HTTP ' + response.responseCode.toString());
    }
    const id: Object | undefined = data['id'];
    return id !== undefined ? Number(id) : 0;
  } finally {
    request.destroy();
  }
}
