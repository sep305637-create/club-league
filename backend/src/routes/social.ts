import { Router } from "express";
import { z } from "zod";
import { query } from "../db";
import { requireAuth } from "../middleware/auth";
import { containsProfanity } from "../services/newsAndChat";
import { getIranTimeString, getTodayJalali } from "../utils/jalali";

export const socialRouter = Router();

socialRouter.get("/public-chat", requireAuth, async (req, res) => {
  const rows = await query(
    `SELECT cm.id, cm.sender_user_id, cm.sender_name, cm.body, cm.jalali_date, cm.iran_time, cm.created_at
     FROM chat_messages cm
     WHERE cm.channel_type = 'public'
       AND NOT EXISTS (
         SELECT 1 FROM social_relations sr
         WHERE sr.actor_user_id = $1 AND sr.target_user_id = cm.sender_user_id AND sr.relation_type = 'block'
       )
     ORDER BY cm.created_at DESC LIMIT 80`,
    [req.user!.id]
  );
  res.json({ messages: rows.rows });
});

socialRouter.get("/private-chat/:peerUserId", requireAuth, async (req, res) => {
  const rows = await query(
    `SELECT id, sender_user_id, recipient_user_id, sender_name, body, jalali_date, iran_time, created_at
     FROM chat_messages
     WHERE channel_type = 'private'
       AND ((sender_user_id = $1 AND recipient_user_id = $2) OR (sender_user_id = $2 AND recipient_user_id = $1))
     ORDER BY created_at DESC LIMIT 100`,
    [req.user!.id, req.params.peerUserId]
  );
  res.json({ messages: rows.rows });
});

socialRouter.post("/chat", requireAuth, async (req, res) => {
  const schema = z.object({
    channelType: z.enum(["public", "private"]),
    recipientUserId: z.string().uuid().optional(),
    body: z.string().min(1).max(1000),
  });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "پیام متنی نامعتبر است (فقط پیام متنی مجاز است)." });
    return;
  }

  if (req.user!.chatMutedUntil && new Date(req.user!.chatMutedUntil) > new Date()) {
    res.status(403).json({ error: "حساب شما به دلیل نقض قوانین چت به مدت ۲۴ ساعت محدود شده است." });
    return;
  }

  if (containsProfanity(parsed.data.body)) {
    await query(`UPDATE users SET chat_muted_until = NOW() + INTERVAL '24 hours' WHERE id = $1`, [req.user!.id]);
    res.status(403).json({
      error: "ارسال الفاظ نامناسب ممنوع است. شما به مدت ۲۴ ساعت از ارسال پیام محروم شدید.",
    });
    return;
  }

  if (parsed.data.channelType === "private") {
    if (!parsed.data.recipientUserId) {
      res.status(400).json({ error: "گیرنده پیام خصوصی مشخص نشده است." });
      return;
    }
    const blocked = await query(
      `SELECT 1 FROM social_relations
       WHERE relation_type = 'block'
         AND ((actor_user_id = $1 AND target_user_id = $2) OR (actor_user_id = $2 AND target_user_id = $1))`,
      [req.user!.id, parsed.data.recipientUserId]
    );
    if (blocked.rows.length > 0) {
      res.status(403).json({ error: "امکان ارسال پیام به کاربر مسدودشده وجود ندارد." });
      return;
    }
  }

  const inserted = await query<{ id: string }>(
    `INSERT INTO chat_messages (channel_type, sender_user_id, recipient_user_id, sender_name, body, jalali_date, iran_time)
     VALUES ($1, $2, $3, $4, $5, $6, $7)
     RETURNING id`,
    [
      parsed.data.channelType,
      req.user!.id,
      parsed.data.channelType === "private" ? parsed.data.recipientUserId : null,
      req.user!.displayName,
      parsed.data.body.trim(),
      getTodayJalali(),
      getIranTimeString(),
    ]
  );

  res.status(201).json({ message: "پیام ارسال شد.", messageId: inserted.rows[0].id });
});

socialRouter.post("/relations", requireAuth, async (req, res) => {
  const schema = z.object({
    targetUserId: z.string().uuid(),
    relationType: z.enum(["friend_request", "friend", "follow", "block"]),
  });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success || parsed.data.targetUserId === req.user!.id) {
    res.status(400).json({ error: "درخواست ارتباط اجتماعی نامعتبر است." });
    return;
  }

  await query(
    `INSERT INTO social_relations (actor_user_id, target_user_id, relation_type)
     VALUES ($1, $2, $3) ON CONFLICT DO NOTHING`,
    [req.user!.id, parsed.data.targetUserId, parsed.data.relationType]
  );
  res.status(201).json({ message: "وضعیت ارتباط کاربری ثبت شد." });
});

socialRouter.post("/report", requireAuth, async (req, res) => {
  const schema = z.object({
    reportedUserId: z.string().uuid(),
    reason: z.string().min(4).max(400),
  });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "دلیل گزارش باید حداقل ۴ کاراکتر باشد." });
    return;
  }

  await query(
    `INSERT INTO abuse_reports (reporter_user_id, reported_user_id, reason) VALUES ($1, $2, $3)`,
    [req.user!.id, parsed.data.reportedUserId, parsed.data.reason.trim()]
  );
  res.status(201).json({ message: "گزارش تخلف برای بررسی تیم مدیریت ثبت شد." });
});

// Coach directory & Global Coach Ranking (note: email is strictly omitted)
socialRouter.get("/coaches/ranking", requireAuth, async (_req, res) => {
  const rows = await query(
    `SELECT u.id, u.display_name, u.avatar_url, u.career_matches, u.career_wins, u.career_draws,
            u.career_losses, u.career_titles, u.global_rank_score,
            c.id AS club_id, c.name_fa AS club_name_fa
     FROM users u
     LEFT JOIN clubs c ON c.owner_user_id = u.id
     WHERE u.is_temporarily_disabled = FALSE
     ORDER BY u.global_rank_score DESC, u.career_titles DESC, u.career_wins DESC
     LIMIT 100`
  );
  res.json({ coaches: rows.rows });
});
