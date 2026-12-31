/**
 * CNMD NEWS 数据模型与栏目定义。
 * 栏目 ID 为 2026-12-31 实测 WP REST categories 返回值：
 * 国内 2 / 国际 3 / 财经 4 / 科技 5。
 */

export class Category {
  id: number = 0;
  nameZh: string = '';
  nameEn: string = '';

  constructor(id: number, nameZh: string, nameEn: string) {
    this.id = id;
    this.nameZh = nameZh;
    this.nameEn = nameEn;
  }
}

export const CATEGORIES: Category[] = [
  new Category(0, '最新', 'Latest'),
  new Category(2, '国内', 'China'),
  new Category(3, '国际', 'World'),
  new Category(4, '财经', 'Finance'),
  new Category(5, '科技', 'Tech'),
];

export function categoryName(id: number, english: boolean): string {
  for (let i = 0; i < CATEGORIES.length; i++) {
    if (CATEGORIES[i].id === id) {
      return english ? CATEGORIES[i].nameEn : CATEGORIES[i].nameZh;
    }
  }
  return english ? 'News' : '新闻';
}

export class NewsPost {
  id: number = 0;
  date: string = '';
  link: string = '';
  categoryId: number = 0;
  titleZh: string = '';
  titleEn: string = '';
  excerptZh: string = '';
  excerptEn: string = '';
  paragraphsZh: string[] = [];
  paragraphsEn: string[] = [];
  imageUrl: string = '';

  title(english: boolean): string {
    if (english && this.titleEn.length > 0) {
      return this.titleEn;
    }
    return this.titleZh;
  }

  excerpt(english: boolean): string {
    if (english && this.excerptEn.length > 0) {
      return this.excerptEn;
    }
    return this.excerptZh;
  }

  paragraphs(english: boolean): string[] {
    if (english && this.paragraphsEn.length > 0) {
      return this.paragraphsEn;
    }
    return this.paragraphsZh;
  }

  dateText(): string {
    // WP date 形如 2026-12-31T15:17:53（站点时区），直接截取展示。
    if (this.date.length >= 16) {
      return this.date.substring(0, 10) + ' ' + this.date.substring(11, 16);
    }
    return this.date;
  }
}

/** 跨页共享状态：选中的文章、语言、夜间模式。 */
export class NewsStore {
  static selected: NewsPost | null = null;
  static english: boolean = false;
  static dark: boolean = false;
}
