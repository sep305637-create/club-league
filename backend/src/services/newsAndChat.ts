import { config } from "../config";
import { pool } from "../db";
import { getTodayJalali } from "../utils/jalali";

const PROFANITY_LIST = [
  "فحش", "بی‌ادب", "احمق", "آشغال", "عوضی", "کثافت", "حرامزاده", "لعنتی",
];

export function containsProfanity(text: string): boolean {
  const lower = text.toLowerCase();
  return PROFANITY_LIST.some((w) => lower.includes(w));
}

export async function createClubNews(clubId: number, titleFa: string, body: string): Promise<void> {
  await pool.query(
    `INSERT INTO news_items (news_type, club_id, title_fa, body, source_name, published_jalali)
     VALUES ('club', $1, $2, $3, 'اخبار باشگاه', $4)`,
    [clubId, titleFa.slice(0, 200), body, getTodayJalali()]
  );
}

/**
 * Fetches verified real football news from an external RSS feed URL configured in FOOTBALL_NEWS_FEED_URL.
 * Never fabricates fake news when unconfigured.
 */
export async function syncRealFootballNews(): Promise<{
  configured: boolean;
  imported: number;
  messageFa: string;
}> {
  if (!config.footballNewsFeedUrl) {
    return {
      configured: false,
      imported: 0,
      messageFa: "نشانی فید اخبار واقعی فوتبال (FOOTBALL_NEWS_FEED_URL) در تنظیمات سرور ثبت نشده است.",
    };
  }

  try {
    const res = await fetch(config.footballNewsFeedUrl);
    if (!res.ok) {
      return {
        configured: true,
        imported: 0,
        messageFa: `خطا در دریافت اخبار واقعی (کد ${res.status}).`,
      };
    }
    const xml = await res.text();
    const items = [...xml.matchAll(/<item>([\s\S]*?)<\/item>/gi)].slice(0, 15);
    let imported = 0;

    for (const match of items) {
      const chunk = match[1];
      const title = (chunk.match(/<title><!\[CDATA\[([\s\S]*?)\]\]><\/title>|<title>([\s\S]*?)<\/title>/i)?.[1] ||
        chunk.match(/<title>([\s\S]*?)<\/title>/i)?.[1] ||
        "").trim();
      const link = (chunk.match(/<link>([\s\S]*?)<\/link>/i)?.[1] || "").trim();
      const desc = (chunk.match(/<description><!\[CDATA\[([\s\S]*?)\]\]><\/description>|<description>([\s\S]*?)<\/description>/i)?.[1] ||
        chunk.match(/<description>([\s\S]*?)<\/description>/i)?.[1] ||
        "").replace(/<[^>]*>/g, "").trim();
      const pubDateRaw = (chunk.match(/<pubDate>([\s\S]*?)<\/pubDate>/i)?.[1] || "").trim();

      if (!title || !pubDateRaw) continue;
      const pubDate = new Date(pubDateRaw);
      if (Number.isNaN(pubDate.getTime())) continue;

      const dup = await pool.query<{ id: string }>(
        `SELECT id FROM news_items WHERE news_type = 'real_football' AND title_fa = $1`,
        [title.slice(0, 200)]
      );
      if (dup.rows.length > 0) continue;

      await pool.query(
        `INSERT INTO news_items (news_type, title_fa, body, source_name, source_url, published_at, published_jalali)
         VALUES ('real_football', $1, $2, 'خبرگزاری رسمی فوتبال', $3, $4, $5)`,
        [title.slice(0, 200), desc || title, link || null, pubDate.toISOString(), getTodayJalali()]
      );
      imported++;
    }

    return {
      configured: true,
      imported,
      messageFa: `${imported} خبر واقعی فوتبال همگام‌سازی شد.`,
    };
  } catch {
    return {
      configured: true,
      imported: 0,
      messageFa: "خطا در خواندن فید اخبار واقعی فوتبال.",
    };
  }
}
