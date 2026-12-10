import { Router } from "express";
import { z } from "zod";
import { pool, query } from "../db";
import { requireAuth } from "../middleware/auth";
import { containsProfanity, syncRealFootballNews } from "../services/newsAndChat";

export const newsRouter = Router();

newsRouter.get("/", requireAuth, async (req, res) => {
  const newsType = req.query.type === "real_football" ? "real_football" : "club";
  const rows = await query(
    `SELECT n.*, c.name_fa AS club_name_fa
     FROM news_items n
     LEFT JOIN clubs c ON c.id = n.club_id
     WHERE n.news_type = $1
     ORDER BY n.published_at DESC LIMIT 60`,
    [newsType]
  );
  res.json({ news: rows.rows });
});

newsRouter.post("/sync-real", requireAuth, async (_req, res) => {
  const result = await syncRealFootballNews();
  res.json(result);
});

newsRouter.post("/:newsId/like", requireAuth, async (req, res) => {
  const client = await pool.connect();
  try {
    await client.query("BEGIN");
    const existsRes = await client.query(
      `SELECT 1 FROM news_likes WHERE news_id = $1 AND user_id = $2`,
      [req.params.newsId, req.user!.id]
    );
    if (existsRes.rows.length > 0) {
      await client.query(`DELETE FROM news_likes WHERE news_id = $1 AND user_id = $2`, [
        req.params.newsId,
        req.user!.id,
      ]);
      await client.query(`UPDATE news_items SET likes_count = GREATEST(0, likes_count - 1) WHERE id = $1`, [
        req.params.newsId,
      ]);
    } else {
      await client.query(`INSERT INTO news_likes (news_id, user_id) VALUES ($1, $2)`, [
        req.params.newsId,
        req.user!.id,
      ]);
      await client.query(`UPDATE news_items SET likes_count = likes_count + 1 WHERE id = $1`, [req.params.newsId]);
    }
    await client.query("COMMIT");
    res.json({ message: "واکنش ثبت شد." });
  } catch {
    await client.query("ROLLBACK");
    res.status(500).json({ error: "خطا در ثبت پسندیدن خبر." });
  } finally {
    client.release();
  }
});

newsRouter.get("/:newsId/comments", requireAuth, async (req, res) => {
  const rows = await query(
    `SELECT id, author_name, body, created_at FROM news_comments WHERE news_id = $1 ORDER BY created_at DESC LIMIT 100`,
    [req.params.newsId]
  );
  res.json({ comments: rows.rows });
});

newsRouter.post("/:newsId/comments", requireAuth, async (req, res) => {
  const schema = z.object({ body: z.string().min(2).max(500) });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "متن نظر باید بین ۲ تا ۵۰۰ کاراکتر باشد." });
    return;
  }

  if (req.user!.chatMutedUntil && new Date(req.user!.chatMutedUntil) > new Date()) {
    res.status(403).json({ error: "دسترسی شما به ارسال پیام و نظر به دلیل تخلف کلامی به مدت ۲۴ ساعت محدود شده است." });
    return;
  }

  if (containsProfanity(parsed.data.body)) {
    await query(`UPDATE users SET chat_muted_until = NOW() + INTERVAL '24 hours' WHERE id = $1`, [req.user!.id]);
    res.status(403).json({
      error: "استفاده از الفاظ توهین‌آمیز مجاز نیست. پیام شما مسدود و دسترسی به مدت ۲۴ ساعت محدود شد.",
    });
    return;
  }

  await query(
    `INSERT INTO news_comments (news_id, user_id, author_name, body) VALUES ($1, $2, $3, $4)`,
    [req.params.newsId, req.user!.id, req.user!.displayName, parsed.data.body.trim()]
  );
  res.status(201).json({ message: "نظر شما ثبت شد." });
});
