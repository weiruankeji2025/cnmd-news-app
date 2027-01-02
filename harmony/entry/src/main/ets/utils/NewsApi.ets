/**
 * CNMD NEWS 接口层：WordPress REST。
 * 站点固定链接带 /index.php/，REST 走 /index.php/wp-json/...。
 * 英文标题/摘要/正文在 post meta 的 _cnmd_title_en 等字段
 * （2026-12-31 实测接口返回），无英文时回退中文。
 */
import { http } from '@kit.NetworkKit';
import { NewsPost } from '../model/News';

const API_BASE: string = 'https://www.cnmdnews.com/index.php/wp-json/wp/v2';
const VIEWS_BASE: string =
  'https://www.cnmdnews.com/index.php/wp-json/weiruan-stats/v1/views';
const PAGE_SIZE: number = 20;

interface RenderedText {
  rendered: string;
}

interface PostMeta {
  _cnmd_title_en?: string;
  _cnmd_excerpt_en?: string;
  _cnmd_content_en?: string;
  fifu_image_url?: string;
}

interface MediaSize {
  source_url: string;
}

interface MediaDetails {
  sizes?: Record<string, MediaSize>;
}

interface FeaturedMedia {
  source_url?: string;
  media_details?: MediaDetails;
}

interface EmbeddedData {
  'wp:featuredmedia'?: FeaturedMedia[];
}

interface WpPost {
  id: number;
  date: string;
  link: string;
  title: RenderedText;
  excerpt: RenderedText;
  content: RenderedText;
  categories: number[];
  meta?: PostMeta;
  _embedded?: EmbeddedData;
}

/** 去 HTML 标签并解码常见实体，得到纯文本。 */
export function stripHtml(html: string): string {
  let text: string = html.replace(/<[^>]*>/g, '');
  text = text.replace(/&nbsp;/g, ' ');
  text = text.replace(/&amp;/g, '&');
  text = text.replace(/&lt;/g, '<');
  text = text.replace(/&gt;/g, '>');
  text = text.replace(/&quot;/g, '"');
  text = text.replace(/&#0?39;/g, "'");
  text = text.replace(/&hellip;/g, '…');
  text = text.replace(/&mdash;/g, '—');
  text = text.replace(/&ndash;/g, '–');
  return text.trim();
}

/** 正文 HTML 按段落拆成纯文本数组；英文正文是纯文本按空行拆。 */
export function splitParagraphs(content: string, isHtml: boolean): string[] {
  const result: string[] = [];
  if (isHtml) {
    const parts: string[] = content.split(/<\/p>/i);
    for (let i = 0; i < parts.length; i++) {
      const text: string = stripHtml(parts[i]);
      if (text.length > 0) {
        result.push(text);
      }
    }
  } else {
    const parts: string[] = content.split(/\n\s*\n/);
    for (let i = 0; i < parts.length; i++) {
      const text: string = parts[i].trim();
      if (text.length > 0) {
        result.push(text);
      }
    }
  }
  return result;
}

function featuredImage(post: WpPost): string {
  if (post.meta !== undefined && post.meta.fifu_image_url !== undefined &&
    post.meta.fifu_image_url.length > 0) {
    return post.meta.fifu_image_url;
  }
  if (post._embedded !== undefined) {
    const media: FeaturedMedia[] | undefined =
      post._embedded['wp:featuredmedia'];
    if (media !== undefined && media.length > 0) {
      const first: FeaturedMedia = media[0];
      if (first.media_details !== undefined &&
        first.media_details.sizes !== undefined) {
        const sizes: Record<string, MediaSize> = first.media_details.sizes;
        const preferred: string[] = ['medium_large', 'cnmd-card', 'large', 'medium'];
        for (let i = 0; i < preferred.length; i++) {
          const size: MediaSize | undefined = sizes[preferred[i]];
          if (size !== undefined && size.source_url.length > 0) {
            return size.source_url;
          }
        }
      }
      if (first.source_url !== undefined) {
        return first.source_url;
      }
    }
  }
  return '';
}

function convert(post: WpPost): NewsPost {
  const item: NewsPost = new NewsPost();
  item.id = post.id;
  item.date = post.date;
  item.link = post.link;
  item.categoryId = post.categories.length > 0 ? post.categories[0] : 0;
  item.titleZh = stripHtml(post.title.rendered);
  item.excerptZh = stripHtml(post.excerpt.rendered);
  item.paragraphsZh = splitParagraphs(post.content.rendered, true);
  if (post.meta !== undefined) {
    item.titleEn = (post.meta._cnmd_title_en ?? '').trim();
    item.excerptEn = (post.meta._cnmd_excerpt_en ?? '').trim();
    item.paragraphsEn =
      splitParagraphs(post.meta._cnmd_content_en ?? '', false);
  }
  item.imageUrl = featuredImage(post);
  return item;
}

/**
 * 拉取一页新闻。categoryId 为 0 表示全部最新；
 * keyword 非空时按关键词搜索（跨栏目）。
 * 失败时抛错，页面负责提示与重试。
 */
export async function fetchPosts(categoryId: number, page: number,
  keyword: string): Promise<NewsPost[]> {
  let url: string = API_BASE + '/posts?per_page=' + PAGE_SIZE.toString() +
    '&page=' + page.toString() +
    '&_embed=1&_fields=id,date,link,title,excerpt,content,categories,meta,_embedded';
  if (categoryId > 0) {
    url += '&categories=' + categoryId.toString();
  }
  if (keyword.trim().length > 0) {
    url += '&search=' + encodeURIComponent(keyword.trim());
  }
  const request: http.HttpRequest = http.createHttp();
  try {
    const response: http.HttpResponse = await request.request(url, {
      method: http.RequestMethod.GET,
      header: { 'Accept': 'application/json' },
      connectTimeout: 10000,
      readTimeout: 20000,
    });
    if (response.responseCode !== 200) {
      throw new Error('HTTP ' + response.responseCode.toString());
    }
    const posts: WpPost[] = JSON.parse(response.result as string) as WpPost[];
    const result: NewsPost[] = [];
    for (let i = 0; i < posts.length; i++) {
      result.push(convert(posts[i]));
    }
    return result;
  } finally {
    request.destroy();
  }
}

interface ViewsResponse {
  post_id: number;
  views: number;
}

/**
 * 取单篇文章阅读次数（统计插件 weiruan-stats 只读接口，匿名可达，
 * 2027-01-02 实测：GET .../weiruan-stats/v1/views?post_id=11117
 * 返回 {"post_id":11117,"views":5}）。
 * 失败返回 -1，页面不显示，不影响正文。
 */
export async function fetchViews(postId: number): Promise<number> {
  const request: http.HttpRequest = http.createHttp();
  try {
    const response: http.HttpResponse = await request.request(
      VIEWS_BASE + '?post_id=' + postId.toString(), {
        method: http.RequestMethod.GET,
        header: { 'Accept': 'application/json' },
        connectTimeout: 8000,
        readTimeout: 12000,
      });
    if (response.responseCode !== 200) {
      return -1;
    }
    const data: ViewsResponse =
      JSON.parse(response.result as string) as ViewsResponse;
    return data.views;
  } catch (err) {
    return -1;
  } finally {
    request.destroy();
  }
}
