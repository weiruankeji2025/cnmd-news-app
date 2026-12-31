/**
 * 首页：栏目页签（最新/国内/国际/财经/科技）+ 新闻列表。
 * 支持搜索、中英切换、夜间模式、刷新与加载更多。
 */
import { router } from '@kit.ArkUI';
import {
  CATEGORIES, Category, NewsPost, NewsStore, categoryName,
} from '../model/News';
import { fetchPosts } from '../utils/NewsApi';

@Entry
@Component
struct Index {
  @State posts: NewsPost[] = [];
  @State categoryId: number = 0;
  @State page: number = 1;
  @State keyword: string = '';
  @State searching: boolean = false;
  @State loading: boolean = false;
  @State errorText: string = '';
  @State english: boolean = NewsStore.english;
  @State dark: boolean = NewsStore.dark;
  @State noMore: boolean = false;

  async aboutToAppear(): Promise<void> {
    await this.reload();
  }

  async reload(): Promise<void> {
    this.page = 1;
    this.noMore = false;
    await this.load(true);
  }

  async load(replace: boolean): Promise<void> {
    if (this.loading) {
      return;
    }
    this.loading = true;
    this.errorText = '';
    try {
      const keyword: string = this.searching ? this.keyword : '';
      const items: NewsPost[] =
        await fetchPosts(this.categoryId, this.page, keyword);
      if (items.length === 0) {
        this.noMore = true;
        if (replace) {
          this.posts = [];
        }
      } else if (replace) {
        this.posts = items;
      } else {
        const merged: NewsPost[] = this.posts.slice();
        for (let i = 0; i < items.length; i++) {
          let exists: boolean = false;
          for (let j = 0; j < merged.length; j++) {
            if (merged[j].id === items[i].id) {
              exists = true;
              break;
            }
          }
          if (!exists) {
            merged.push(items[i]);
          }
        }
        this.posts = merged;
      }
    } catch (err) {
      this.errorText = this.english
        ? 'Failed to load. Check your network and retry.'
        : '加载失败，请检查网络后重试。';
    } finally {
      this.loading = false;
    }
  }

  async loadMore(): Promise<void> {
    if (this.loading || this.noMore) {
      return;
    }
    this.page += 1;
    await this.load(false);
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
  categoryBar() {
    Scroll() {
      Row({ space: 8 }) {
        ForEach(CATEGORIES, (cat: Category) => {
          Text(this.english ? cat.nameEn : cat.nameZh)
            .fontSize(15)
            .fontColor(this.categoryId === cat.id && !this.searching
              ? '#FFFFFF' : this.mainText())
            .backgroundColor(this.categoryId === cat.id && !this.searching
              ? '#EC1C2E' : this.cardBg())
            .borderRadius(16)
            .padding({ left: 16, right: 16, top: 7, bottom: 7 })
            .onClick(() => {
              this.categoryId = cat.id;
              this.searching = false;
              this.keyword = '';
              this.reload();
            })
        }, (cat: Category) => cat.id.toString())
      }
      .padding({ left: 12, right: 12 })
    }
    .scrollable(ScrollDirection.Horizontal)
    .scrollBar(BarState.Off)
    .width('100%')
  }

  @Builder
  newsCard(post: NewsPost) {
    Column() {
      if (post.imageUrl.length > 0) {
        Image(post.imageUrl)
          .width('100%')
          .height(180)
          .objectFit(ImageFit.Cover)
          .borderRadius({ topLeft: 12, topRight: 12 })
      }
      Column() {
        Text(post.title(this.english))
          .fontSize(18)
          .fontWeight(FontWeight.Bold)
          .fontColor(this.mainText())
          .maxLines(2)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
        Text(post.excerpt(this.english))
          .fontSize(14)
          .fontColor(this.subText())
          .maxLines(2)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
          .margin({ top: 6 })
        Row() {
          Text(categoryName(post.categoryId, this.english))
            .fontSize(12)
            .fontColor('#EC1C2E')
          Text(post.dateText())
            .fontSize(12)
            .fontColor(this.subText())
            .margin({ left: 10 })
        }
        .margin({ top: 8 })
      }
      .alignItems(HorizontalAlign.Start)
      .padding(14)
    }
    .width('100%')
    .backgroundColor(this.cardBg())
    .borderRadius(12)
    .onClick(() => {
      NewsStore.selected = post;
      NewsStore.english = this.english;
      NewsStore.dark = this.dark;
      router.pushUrl({ url: 'pages/Detail' });
    })
  }

  build() {
    Column() {
      // 顶栏
      Row() {
        Image($r('app.media.logo'))
          .width(118)
          .height(44)
          .objectFit(ImageFit.Contain)
        Text('NEWS')
          .fontSize(20)
          .fontWeight(FontWeight.Bold)
          .fontColor('#FFFFFF')
          .margin({ left: 6 })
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
        Text('👤')
          .fontSize(18)
          .margin({ left: 14 })
          .onClick(() => {
            NewsStore.english = this.english;
            NewsStore.dark = this.dark;
            router.pushUrl({ url: 'pages/Profile' });
          })
      }
      .width('100%')
      .padding({ left: 16, right: 16, top: 14, bottom: 14 })
      .backgroundColor('#EC1C2E')

      // 搜索
      Row({ space: 8 }) {
        TextInput({ placeholder: this.english ? 'Search news' : '搜索新闻',
          text: this.keyword })
          .layoutWeight(1)
          .height(40)
          .backgroundColor(this.cardBg())
          .fontColor(this.mainText())
          .onChange((value: string) => {
            this.keyword = value;
          })
          .onSubmit(() => {
            this.searching = this.keyword.trim().length > 0;
            this.reload();
          })
        Button(this.english ? 'Search' : '搜索')
          .height(40)
          .backgroundColor('#EC1C2E')
          .onClick(() => {
            this.searching = this.keyword.trim().length > 0;
            this.reload();
          })
        if (this.searching) {
          Button(this.english ? 'Clear' : '清除')
            .height(40)
            .backgroundColor(this.cardBg())
            .fontColor(this.mainText())
            .onClick(() => {
              this.keyword = '';
              this.searching = false;
              this.reload();
            })
        }
      }
      .width('100%')
      .padding({ left: 12, right: 12, top: 10, bottom: 4 })

      this.categoryBar()

      if (this.loading && this.posts.length === 0) {
        Column() {
          LoadingProgress()
            .width(44)
            .height(44)
            .color('#EC1C2E')
          Text(this.english ? 'Loading…' : '加载中…')
            .fontSize(14)
            .fontColor(this.subText())
            .margin({ top: 10 })
        }
        .layoutWeight(1)
        .justifyContent(FlexAlign.Center)
      } else if (this.errorText.length > 0 && this.posts.length === 0) {
        Column() {
          Text(this.errorText)
            .fontSize(15)
            .fontColor(this.mainText())
          Button(this.english ? 'Retry' : '重试')
            .margin({ top: 16 })
            .backgroundColor('#EC1C2E')
            .onClick(() => {
              this.reload();
            })
        }
        .layoutWeight(1)
        .justifyContent(FlexAlign.Center)
        .padding(24)
      } else if (this.posts.length === 0) {
        Column() {
          Text(this.english ? 'No news found.' : '没有找到新闻。')
            .fontSize(15)
            .fontColor(this.subText())
        }
        .layoutWeight(1)
        .justifyContent(FlexAlign.Center)
      } else {
        List({ space: 12 }) {
          ForEach(this.posts, (post: NewsPost) => {
            ListItem() {
              this.newsCard(post)
            }
          }, (post: NewsPost) => post.id.toString())
          ListItem() {
            Column() {
              if (this.noMore) {
                Text(this.english ? 'No more news.' : '没有更多了。')
                  .fontSize(13)
                  .fontColor(this.subText())
              } else {
                Button(this.loading
                  ? (this.english ? 'Loading…' : '加载中…')
                  : (this.english ? 'Load more' : '加载更多'))
                  .backgroundColor(this.cardBg())
                  .fontColor(this.mainText())
                  .onClick(() => {
                    this.loadMore();
                  })
              }
              Button(this.english ? 'Refresh' : '刷新')
                .margin({ top: 10 })
                .backgroundColor('#EC1C2E')
                .onClick(() => {
                  this.reload();
                })
            }
            .width('100%')
            .padding({ top: 6, bottom: 20 })
          }
        }
        .layoutWeight(1)
        .width('100%')
        .padding({ left: 12, right: 12, top: 10 })
        .scrollBar(BarState.Off)
      }
    }
    .width('100%')
    .height('100%')
    .backgroundColor(this.bg())
  }
}
