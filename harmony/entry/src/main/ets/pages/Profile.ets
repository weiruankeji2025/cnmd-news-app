/**
 * 个人中心：注册/登录（含 Google/GitHub 社交登录）、登录态、网站元素与关于。
 * 登录态（用户名+应用密码）存在应用沙箱 preferences，退出即清除。
 */
import { common, Want } from '@kit.AbilityKit';
import { router } from '@kit.ArkUI';
import { preferences } from '@kit.ArkData';
import { NewsStore } from '../model/News';
import {
  UserInfo, registerAccount, loginAccount, fetchMe,
} from '../utils/AuthApi';
import { socialLoginUrl, exchangeSocialCode } from '../utils/SocialAuth';

class SiteLink {
  titleZh: string = '';
  titleEn: string = '';
  url: string = '';

  constructor(titleZh: string, titleEn: string, url: string) {
    this.titleZh = titleZh;
    this.titleEn = titleEn;
    this.url = url;
  }
}

const FRIEND_LINKS: SiteLink[] = [
  new SiteLink('威软科技', 'WeiRuan Tech', 'https://weiruan.org'),
  new SiteLink('威软导航', 'WeiRuan Nav', 'https://nav.weiruan.org'),
  new SiteLink('YouTube · CNMD NEWS 中文', 'YouTube · CNMD NEWS',
    'https://www.youtube.com/@CNMDNEWS'),
];

const SITE_LINKS: SiteLink[] = [
  new SiteLink('Telegram 新闻频道', 'Telegram Channel',
    'https://t.me/cnmdnewsss'),
  new SiteLink('影视站', 'Movies & TV', 'https://ys.cnmdnews.com'),
  new SiteLink('cnm13 免费下载', 'cnm13 Download',
    'https://github.com/weiruankeji2025/cnm13'),
  new SiteLink('RSS 订阅', 'RSS Feed',
    'https://www.cnmdnews.com/index.php/feed/'),
  new SiteLink('关于我们', 'About',
    'https://www.cnmdnews.com/index.php/about/'),
  new SiteLink('隐私政策', 'Privacy Policy',
    'https://www.cnmdnews.com/index.php/privacy-policy/'),
  new SiteLink('联系我们', 'Contact',
    'https://www.cnmdnews.com/index.php/contact/'),
];

@Entry
@Component
struct Profile {
  @State english: boolean = NewsStore.english;
  @State dark: boolean = NewsStore.dark;
  @State user: UserInfo | null = null;
  @State mode: string = 'login';
  @State username: string = '';
  @State email: string = '';
  @State password: string = '';
  @State busy: boolean = false;
  @State message: string = '';
  @State hintUrl: string = '';

  async aboutToAppear(): Promise<void> {
    await this.restoreSession();
    await this.checkSocialCode();
  }

  async onPageShow(): Promise<void> {
    await this.checkSocialCode();
  }

  async checkSocialCode(): Promise<void> {
    const code: string =
      AppStorage.get<string>('socialCode') ?? '';
    if (code.length === 0 || this.busy) {
      return;
    }
    AppStorage.setOrCreate<string>('socialCode', '');
    this.busy = true;
    this.message = '';
    try {
      const user: UserInfo = await exchangeSocialCode(code);
      this.user = user;
      await this.saveSession(user);
      this.message = this.english ? 'Logged in.' : '登录成功。';
    } catch (err) {
      this.message = this.errorText(err as Object);
    } finally {
      this.busy = false;
    }
  }

  async store(): Promise<preferences.Preferences> {
    const context: common.UIAbilityContext =
      getContext(this) as common.UIAbilityContext;
    return preferences.getPreferences(context, 'cnmdnews');
  }

  async restoreSession(): Promise<void> {
    try {
      const prefs: preferences.Preferences = await this.store();
      const username: string =
        await prefs.get('username', '') as string;
      const appPassword: string =
        await prefs.get('appPassword', '') as string;
      if (username.length === 0 || appPassword.length === 0) {
        return;
      }
      const saved: UserInfo = new UserInfo();
      saved.username = username;
      saved.appPassword = appPassword;
      saved.displayName =
        await prefs.get('displayName', username) as string;
      saved.email = await prefs.get('email', '') as string;
      this.user = saved;
      try {
        this.user = await fetchMe(saved);
        await this.saveSession(this.user);
      } catch (err) {
        await this.clearSession();
        this.user = null;
        this.message = this.english
          ? 'Session expired. Please log in again.'
          : '登录已过期，请重新登录。';
      }
    } catch (err) {
      // 本地存储不可用时按未登录处理，不阻塞页面。
    }
  }

  async saveSession(user: UserInfo): Promise<void> {
    const prefs: preferences.Preferences = await this.store();
    await prefs.put('username', user.username);
    await prefs.put('appPassword', user.appPassword);
    await prefs.put('displayName', user.displayName);
    await prefs.put('email', user.email);
    await prefs.flush();
  }

  async clearSession(): Promise<void> {
    const prefs: preferences.Preferences = await this.store();
    await prefs.delete('username');
    await prefs.delete('appPassword');
    await prefs.delete('displayName');
    await prefs.delete('email');
    await prefs.flush();
  }

  errorText(err: Object): string {
    const text: string = (err as Error).message ?? '';
    if (text === 'BACKEND_NOT_ENABLED') {
      return this.english
        ? 'Account service is not enabled on the website yet.'
        : '网站账号服务尚未开启（需站长安装后端插件并开启注册）。';
    }
    if (text.length > 0) {
      return text;
    }
    return this.english ? 'Request failed. Retry later.'
      : '请求失败，请稍后重试。';
  }

  async submit(): Promise<void> {
    if (this.busy) {
      return;
    }
    const username: string = this.username.trim();
    if (username.length === 0 || this.password.length < 8) {
      this.message = this.english
        ? 'Enter a username and a password of at least 8 characters.'
        : '请填写用户名，密码至少 8 位。';
      return;
    }
    if (this.mode === 'register' && this.email.trim().length === 0) {
      this.message = this.english ? 'Enter your email.'
        : '请填写邮箱。';
      return;
    }
    this.busy = true;
    this.message = '';
    try {
      if (this.mode === 'register') {
        await registerAccount(username, this.email.trim(), this.password);
      }
      const user: UserInfo = await loginAccount(username, this.password);
      this.user = user;
      await this.saveSession(user);
      this.password = '';
      this.message = this.english ? 'Logged in.' : '登录成功。';
    } catch (err) {
      this.message = this.errorText(err as Object);
    } finally {
      this.busy = false;
    }
  }

  async logout(): Promise<void> {
    await this.clearSession();
    this.user = null;
    this.message = this.english ? 'Logged out.' : '已退出登录。';
  }

  openLink(url: string): void {
    const context: common.UIAbilityContext =
      getContext(this) as common.UIAbilityContext;
    const want: Want = {
      action: 'ohos.want.action.viewData',
      entities: ['entity.system.browsable'],
      uri: url,
    };
    context.startAbility(want).catch(() => {
      this.hintUrl = url;
    });
  }

  bg(): string {
    return this.dark ? '#121212' : '#F5F5F5';
  }

  cardBg(): string {
    return this.dark ? '#1E1E1E' : '#FFFFFF';
  }

  mainText(): string {
    return this.dark ? '#EEEEEE' : '#1A1A1A';
  }

  subText(): string {
    return this.dark ? '#AAAAAA' : '#777777';
  }

  @Builder
  linkSection(title: string, links: SiteLink[]) {
    Column() {
      Text(title)
        .fontSize(16)
        .fontWeight(FontWeight.Bold)
        .fontColor(this.mainText())
        .margin({ bottom: 8 })
      ForEach(links, (link: SiteLink) => {
        Row() {
          Text(this.english ? link.titleEn : link.titleZh)
            .fontSize(15)
            .fontColor(this.mainText())
          Blank()
          Text('›')
            .fontSize(18)
            .fontColor(this.subText())
        }
        .width('100%')
        .padding({ top: 11, bottom: 11 })
        .onClick(() => {
          this.openLink(link.url);
        })
      }, (link: SiteLink) => link.url)
    }
    .alignItems(HorizontalAlign.Start)
    .width('100%')
    .backgroundColor(this.cardBg())
    .borderRadius(12)
    .padding(16)
    .margin({ top: 14 })
  }

  build() {
    Column() {
      Row() {
        Text('‹')
          .fontSize(30)
          .fontColor('#FFFFFF')
          .padding({ right: 12 })
          .onClick(() => {
            router.back();
          })
        Image($r('app.media.logo'))
          .width(96)
          .height(36)
          .objectFit(ImageFit.Contain)
        Text('NEWS')
          .fontSize(17)
          .fontWeight(FontWeight.Bold)
          .fontColor('#FFFFFF')
          .margin({ left: 5 })
        Blank()
        Text(this.english ? '个人中心' : 'Profile')
          .fontSize(16)
          .fontColor('#FFFFFF')
      }
      .width('100%')
      .padding({ left: 16, right: 16, top: 12, bottom: 12 })
      .backgroundColor('#EC1C2E')

      Scroll() {
        Column() {
          Column() {
            if (this.user !== null) {
              Text(this.user.displayName)
                .fontSize(21)
                .fontWeight(FontWeight.Bold)
                .fontColor(this.mainText())
              Text('@' + this.user.username +
                (this.user.email.length > 0
                  ? ' · ' + this.user.email : ''))
                .fontSize(14)
                .fontColor(this.subText())
                .margin({ top: 6 })
              Button(this.english ? 'Log out' : '退出登录')
                .margin({ top: 16 })
                .backgroundColor('#EC1C2E')
                .onClick(() => {
                  this.logout();
                })
            } else {
              Row({ space: 10 }) {
                Button(this.english ? 'Log in' : '登录')
                  .layoutWeight(1)
                  .backgroundColor(this.mode === 'login'
                    ? '#EC1C2E' : this.bg())
                  .fontColor(this.mode === 'login'
                    ? '#FFFFFF' : this.mainText())
                  .onClick(() => {
                    this.mode = 'login';
                    this.message = '';
                  })
                Button(this.english ? 'Register' : '注册')
                  .layoutWeight(1)
                  .backgroundColor(this.mode === 'register'
                    ? '#EC1C2E' : this.bg())
                  .fontColor(this.mode === 'register'
                    ? '#FFFFFF' : this.mainText())
                  .onClick(() => {
                    this.mode = 'register';
                    this.message = '';
                  })
              }
              .width('100%')
              TextInput({
                placeholder: this.english ? 'Username' : '用户名',
                text: this.username,
              })
                .width('100%')
                .height(46)
                .margin({ top: 14 })
                .backgroundColor(this.bg())
                .fontColor(this.mainText())
                .onChange((value: string) => {
                  this.username = value;
                })
              if (this.mode === 'register') {
                TextInput({
                  placeholder: this.english ? 'Email' : '邮箱',
                  text: this.email,
                })
                  .width('100%')
                  .height(46)
                  .margin({ top: 10 })
                  .backgroundColor(this.bg())
                  .fontColor(this.mainText())
                  .type(InputType.Email)
                  .onChange((value: string) => {
                    this.email = value;
                  })
              }
              TextInput({
                placeholder: this.english
                  ? 'Password (8+ characters)' : '密码（至少 8 位）',
                text: this.password,
              })
                .width('100%')
                .height(46)
                .margin({ top: 10 })
                .backgroundColor(this.bg())
                .fontColor(this.mainText())
                .type(InputType.Password)
                .onChange((value: string) => {
                  this.password = value;
                })
              Button(this.busy
                ? (this.english ? 'Please wait…' : '请稍候…')
                : (this.mode === 'register'
                  ? (this.english ? 'Register & log in' : '注册并登录')
                  : (this.english ? 'Log in' : '登录')))
                .width('100%')
                .height(48)
                .margin({ top: 16 })
                .backgroundColor('#EC1C2E')
                .onClick(() => {
                  this.submit();
                })
              Text(this.english
                ? '— or use a social account —'
                : '— 或使用社交账号 —')
                .fontSize(13)
                .fontColor(this.subText())
                .margin({ top: 18, bottom: 10 })
                .width('100%')
                .textAlign(TextAlign.Center)
              Button(this.english
                ? 'Log in with Google' : '使用 Google 登录')
                .width('100%')
                .height(48)
                .backgroundColor(this.bg())
                .fontColor(this.mainText())
                .onClick(() => {
                  this.openLink(socialLoginUrl('google'));
                })
              Button(this.english
                ? 'Log in with GitHub' : '使用 GitHub 登录')
                .width('100%')
                .height(48)
                .margin({ top: 10 })
                .backgroundColor(this.bg())
                .fontColor(this.mainText())
                .onClick(() => {
                  this.openLink(socialLoginUrl('github'));
                })
              Text(this.english
                ? 'No account? Tap Register above, or log in with Google / GitHub — first login creates your account automatically.'
                : '没有账号？点上方「注册」用账号密码注册；使用 Google / GitHub 首次登录会自动建号，无需先注册。')
                .fontSize(12)
                .fontColor(this.subText())
                .margin({ top: 10 })
                .width('100%')
                .textAlign(TextAlign.Center)
            }
            if (this.message.length > 0) {
              Text(this.message)
                .fontSize(14)
                .fontColor('#EC1C2E')
                .margin({ top: 12 })
            }
          }
          .alignItems(HorizontalAlign.Start)
          .width('100%')
          .backgroundColor(this.cardBg())
          .borderRadius(12)
          .padding(16)

          Button(this.english ? '✍ Submit a story' : '✍ 我要投稿')
            .width('100%')
            .height(50)
            .margin({ top: 14 })
            .backgroundColor('#EC1C2E')
            .onClick(() => {
              router.pushUrl({ url: 'pages/Submit' });
            })

          this.linkSection(this.english ? 'Partner Links' : '友链',
            FRIEND_LINKS)
          this.linkSection(this.english ? 'CNMD NEWS' : '网站元素',
            SITE_LINKS)

          if (this.hintUrl.length > 0) {
            Text((this.english
              ? 'Could not open the browser. Link: '
              : '未能打开浏览器，链接：') + this.hintUrl)
              .fontSize(13)
              .fontColor(this.subText())
              .copyOption(CopyOptions.LocalDevice)
              .margin({ top: 14 })
          }

          Column() {
            Image($r('app.media.logo_red'))
              .width(150)
              .height(56)
              .objectFit(ImageFit.Contain)
            Text(this.english
              ? 'CNMD NEWS · Current affairs, updated daily\nChina / World / Business / Tech'
              : 'CNMD NEWS · 时政新闻，每日更新\n国内 / 国际 / 财经 / 科技')
              .fontSize(13)
              .fontColor(this.subText())
              .textAlign(TextAlign.Center)
              .margin({ top: 10 })
            Text('cnmdnews.com · v0.4.1')
              .fontSize(12)
              .fontColor(this.subText())
              .margin({ top: 8 })
          }
          .width('100%')
          .padding({ top: 22, bottom: 30 })
        }
        .padding({ left: 14, right: 14, top: 14 })
      }
      .layoutWeight(1)
      .width('100%')
      .scrollBar(BarState.Off)
    }
    .width('100%')
    .height('100%')
    .backgroundColor(this.bg())
  }
}
