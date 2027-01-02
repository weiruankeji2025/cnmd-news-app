/**
 * 详情页：标题、栏目与时间、特色图、正文段落。
 * 中英切换与夜间模式跟随首页状态；无英文版时回退中文。
 */
import { router } from '@kit.ArkUI';
import { NewsPost, NewsStore, categoryName } from '../model/News';
import { fetchViews } from '../utils/NewsApi';

@Entry
@Component
struct Detail {
  @State post: NewsPost | null = NewsStore.selected;
  @State english: boolean = NewsStore.english;
  @State dark: boolean = NewsStore.dark;
  @State views: number = -1;

  aboutToAppear(): void {
    if (this.post !== null) {
      fetchViews(this.post.id).then((count: number) => {
        this.views = count;
      });
    }
  }

  bg(): string {
    return this.dark ? '#121212' : '#FFFFFF';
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
        Text(this.english ? '中文' : 'EN')
          .fontSize(15)
          .fontColor('#FFFFFF')
          .border({ width: 1, color: '#FFFFFF', radius: 14 })
          .padding({ left: 12, right: 12, top: 4, bottom: 4 })
          .onClick(() => {
            this.english = !this.english;
            NewsStore.english = this.english;
          })
        Text(this.dark ? '☀' : '☾')
          .fontSize(18)
          .fontColor('#FFFFFF')
          .margin({ left: 14 })
          .onClick(() => {
            this.dark = !this.dark;
            NewsStore.dark = this.dark;
          })
      }
      .width('100%')
      .padding({ left: 16, right: 16, top: 12, bottom: 12 })
      .backgroundColor('#EC1C2E')

      if (this.post === null) {
        Column() {
          Text(this.english ? 'No article selected.' : '没有选中的文章。')
            .fontSize(15)
            .fontColor(this.subText())
          Button(this.english ? 'Back' : '返回')
            .margin({ top: 16 })
            .backgroundColor('#EC1C2E')
            .onClick(() => {
              router.back();
            })
        }
        .layoutWeight(1)
        .justifyContent(FlexAlign.Center)
      } else {
        Scroll() {
          Column() {
            Text(this.post.title(this.english))
              .fontSize(24)
              .fontWeight(FontWeight.Bold)
              .fontColor(this.mainText())
              .lineHeight(34)
            Row() {
              Text(categoryName(this.post.categoryId, this.english))
                .fontSize(13)
                .fontColor('#EC1C2E')
              Text(this.post.dateText())
                .fontSize(13)
                .fontColor(this.subText())
                .margin({ left: 10 })
              if (this.views >= 0) {
                Text(this.english
                  ? this.views.toString() + ' views'
                  : '阅读 ' + this.views.toString() + ' 次')
                  .fontSize(13)
                  .fontColor(this.subText())
                  .margin({ left: 10 })
              }
            }
            .margin({ top: 10, bottom: 14 })
            if (this.post.imageUrl.length > 0) {
              Image(this.post.imageUrl)
                .width('100%')
                .height(210)
                .objectFit(ImageFit.Cover)
                .borderRadius(10)
                .margin({ bottom: 16 })
            }
            ForEach(this.post.paragraphs(this.english),
              (paragraph: string, index: number) => {
                Text(paragraph)
                  .fontSize(17)
                  .fontColor(this.mainText())
                  .lineHeight(28)
                  .margin({ bottom: 14 })
              }, (paragraph: string, index: number) => index.toString())
            Text(this.english
              ? 'Source: cnmdnews.com'
              : '来源：cnmdnews.com')
              .fontSize(13)
              .fontColor(this.subText())
              .margin({ top: 8, bottom: 4 })
            Text(this.post.link)
              .fontSize(12)
              .fontColor(this.subText())
              .margin({ bottom: 28 })
          }
          .alignItems(HorizontalAlign.Start)
          .padding({ left: 18, right: 18, top: 18 })
        }
        .layoutWeight(1)
        .width('100%')
        .scrollBar(BarState.Off)
      }
    }
    .width('100%')
    .height('100%')
    .backgroundColor(this.bg())
  }
}
