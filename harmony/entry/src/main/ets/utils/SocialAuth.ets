/**
 * Google / GitHub 社交登录（网页 OAuth 回跳 cnmdnews://auth?code=一次性码）。
 * 一次性码用 HTTPS 换应用密码，凭据不进 URL。
 */
import { http } from '@kit.NetworkKit';
import { UserInfo } from './AuthApi';

export function socialLoginUrl(provider: string): string {
  return 'https://www.cnmdnews.com/wp-admin/admin-post.php' +
    '?action=cnmd_oauth_start&app=1&provider=' + provider;
}

interface ExchangeResponse {
  username?: string;
  display_name?: string;
  email?: string;
  app_password?: string;
  message?: string;
}

export async function exchangeSocialCode(code: string): Promise<UserInfo> {
  const request: http.HttpRequest = http.createHttp();
  try {
    const response: http.HttpResponse = await request.request(
      'https://www.cnmdnews.com/index.php/wp-json' +
        '/cnmd-social/v1/app-exchange', {
        method: http.RequestMethod.POST,
        header: { 'Content-Type': 'application/json' },
        extraData: JSON.stringify({ 'code': code }),
        connectTimeout: 10000,
        readTimeout: 20000,
      });
    const data: ExchangeResponse =
      JSON.parse(response.result as string) as ExchangeResponse;
    if (response.responseCode !== 200) {
      throw new Error(data.message ?? ('HTTP ' +
        response.responseCode.toString()));
    }
    const user: UserInfo = new UserInfo();
    user.username = data.username ?? '';
    user.displayName = data.display_name ?? user.username;
    user.email = data.email ?? '';
    user.appPassword = data.app_password ?? '';
    if (user.username.length === 0 || user.appPassword.length === 0) {
      throw new Error('社交登录响应异常，请重试');
    }
    return user;
  } finally {
    request.destroy();
  }
}
