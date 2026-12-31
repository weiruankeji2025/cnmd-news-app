/**
 * 投稿页：标题、栏目、正文、联系方式，登录用户提交待审核。
 * 未登录时引导去个人中心登录。
 */
import { common } from '@kit.AbilityKit';
import { router } from '@kit.ArkUI';
import { preferences } from '@kit.ArkData';
import { CATEGORIES, Category, NewsStore } from '../model/News';
import { UserInfo, submitPost } from '../utils/AuthApi';

@Entry
@Component
struct Submit {
  @State english: boolean = NewsStore.english;
  @State dark: boolean = NewsStore.dark;
  @State user: UserInfo | null = null;
  @State title: string = '';
  @State categoryId: number = 2;
  @State content: string = '';
  @State contact: string = '';
  @State busy: boolean = false;
  @State message: string = '';

  async aboutToAppear(): Promise<void> {
    try {
      const context: common.UIAbilityContext =
        getContext(this) as common.UIAbilityContext;
      const prefs: preferences.Preferences =
        await preferences.getPreferences(context, 'cnmdnews');
      const username: string = await prefs.get('username', '') as string;
      const appPassword: string =
        await prefs.get('appPassword', '') as string;
      if (username.length > 0 && appPassword.length > 0) {
        const user: UserInfo = new UserInfo();
        user.username = username;
        user.appPassword = appPassword;
        this.user = user;
      }
    } catch (err) {
      this.user = null;
    }
  }

  async submit(): Promise<void> {
    if (this.busy || this.user === null) {
      return;
    }
    if (this.title.trim().length < 5) {
      this.message = this.english
        ? 'Title needs at least 5 characters.' : '标题至少 5 个字符。';
      return;
    }
    if (this.content.trim().length < 50) {
      this.message = this.english
        ? 'Content needs at least 50 characters.' : '正文至少 50 个字符。';
      return;
    }
    this.busy = true;
    this.message = '';
    try {
      const id: number = await submitPost(this.user, this.title.trim(),
        this.categoryId, this.content.trim(), this.contact.trim());
      this.message = this.english
        ? 'Submitted for review. ID: ' + id.toString()
        : '投稿成功，已提交审核。编号：' + id.toString();
      this.title = '';
      this.content = '';
      this.contact = '';
    } catch (err) {
      const text: string = (err as Error).message ?? '';
      this.message = text.length > 0 ? text
        : (this.english ? 'Submission failed. Retry later.'
          : '投稿失败，请稍后重试。');
    } finally {
      this.busy = false;
    }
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
        Text(this.english ? '投稿' : 'Submit')
          .fontSize(16)
          .fontColor('#FFFFFF')
      }
      .width('100%')
      .padding({ left: 16, right: 16, top: 12, bottom: 12 })
      .backgroundColor('#EC1C2E')

      Scroll() {
        Column() {
          if (this.user === null) {
            Text(this.english
              ? 'Please log in before submitting.'
              : '投稿需要先登录。')
              .fontSize(16)
              .fontColor(this.mainText())
            Button(this.english ? 'Go to Profile' : '去个人中心登录')
              .margin({ top: 16 })
              .backgroundColor('#EC1C2E')
              .onClick(() => {
                router.pushUrl({ url: 'pages/Profile' });
              })
          } else {
            TextInput({
              placeholder: this.english ? 'Title' : '标题（5-120 字）',
              text: this.title,
            })
              .width('100%')
              .height(48)
              .backgroundColor(this.cardBg())
              .fontColor(this.mainText())
              .onChange((value: string) => {
                this.title = value;
              })
            Row({ space: 8 }) {
              ForEach(CATEGORIES.slice(1), (cat: Category) => {
                Text(this.english ? cat.nameEn : cat.nameZh)
                  .fontSize(15)
                  .fontColor(this.categoryId === cat.id
                    ? '#FFFFFF' : this.mainText())
                  .backgroundColor(this.categoryId === cat.id
                    ? '#EC1C2E' : this.cardBg())
                  .borderRadius(16)
                  .padding({ left: 16, right: 16, top: 7, bottom: 7 })
                  .onClick(() => {
                    this.categoryId = cat.id;
                  })
              }, (cat: Category) => cat.id.toString())
            }
            .width('100%')
            .margin({ top: 14 })
            TextArea({
              placeholder: this.english
                ? 'Content (50+ characters)'
                : '正文（至少 50 字，段落之间空一行）',
              text: this.content,
            })
              .width('100%')
              .height(260)
              .margin({ top: 14 })
              .backgroundColor(this.cardBg())
              .fontColor(this.mainText())
              .onChange((value: string) => {
                this.content = value;
              })
            TextInput({
              placeholder: this.english
                ? 'Contact (optional)' : '联系方式（选填）',
              text: this.contact,
            })
              .width('100%')
              .height(48)
              .margin({ top: 14 })
              .backgroundColor(this.cardBg())
              .fontColor(this.mainText())
              .onChange((value: string) => {
                this.contact = value;
              })
            Button(this.busy
              ? (this.english ? 'Submitting…' : '提交中…')
              : (this.english ? 'Submit for review' : '提交审核'))
              .width('100%')
              .height(50)
              .margin({ top: 18 })
              .backgroundColor('#EC1C2E')
              .onClick(() => {
                this.submit();
              })
            Text(this.english
              ? 'Submissions are reviewed before publishing. Max 3 per hour.'
              : '投稿经审核后发布，每小时最多 3 篇。')
              .fontSize(13)
              .fontColor(this.subText())
              .margin({ top: 12 })
          }
          if (this.message.length > 0) {
            Text(this.message)
              .fontSize(15)
              .fontColor('#EC1C2E')
              .margin({ top: 16 })
          }
        }
        .alignItems(HorizontalAlign.Start)
        .padding({ left: 16, right: 16, top: 16, bottom: 30 })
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
