import crypto from "crypto";
import { Router } from "express";
import jwt from "jsonwebtoken";
import { z } from "zod";
import { config } from "../config";
import { logSecurityEvent, pool, query } from "../db";
import { requireAuth } from "../middleware/auth";
import { getIranTimeString, getTodayJalali } from "../utils/jalali";

export const authRouter = Router();

interface GoogleTokenInfo {
  sub?: string;
  email?: string;
  email_verified?: string | boolean;
  name?: string;
  picture?: string;
  aud?: string;
}

async function verifyGoogleIdToken(idToken: string): Promise<GoogleTokenInfo | null> {
  try {
    const res = await fetch(
      `https://oauth2.googleapis.com/tokeninfo?id_token=${encodeURIComponent(idToken)}`
    );
    if (!res.ok) return null;
    const data = (await res.json()) as GoogleTokenInfo;
    if (!data.sub || !data.email) return null;
    const emailVerified = data.email_verified === true || data.email_verified === "true";
    if (!emailVerified) return null;
    if (config.googleWebClientId && data.aud && data.aud !== config.googleWebClientId) {
      return null;
    }
    return data;
  } catch {
    return null;
  }
}

authRouter.post("/google", async (req, res) => {
  const schema = z.object({
    idToken: z.string().min(20),
    deviceId: z.string().min(4).max(128),
    deviceLabel: z.string().max(160).optional(),
    displayName: z.string().min(2).max(60).optional(),
    forceTakeover: z.boolean().optional().default(false),
    reactivateIfDisabled: z.boolean().optional().default(true),
  });

  const parsed = schema.safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "اطلاعات ورود گوگل ناقص است." });
    return;
  }

  if (!config.jwtSecret) {
    res.status(500).json({ error: "تنظیمات JWT_SECRET روی سرور کامل نیست." });
    return;
  }

  const tokenInfo = await verifyGoogleIdToken(parsed.data.idToken);
  if (!tokenInfo || !tokenInfo.sub || !tokenInfo.email) {
    res.status(401).json({ error: "توکن گوگل نامعتبر است یا ایمیل تأیید نشده است." });
    return;
  }

  const email = tokenInfo.email.trim().toLowerCase();
  const client = await pool.connect();

  try {
    await client.query("BEGIN");

    let userRes = await client.query<{
      id: string;
      google_sub: string;
      email: string;
      display_name: string;
      avatar_url: string | null;
      role: "manager" | "admin";
      is_temporarily_disabled: boolean;
      fc_token_balance: string;
      chat_muted_until: Date | null;
    }>(`SELECT * FROM users WHERE google_sub = $1 FOR UPDATE`, [tokenInfo.sub]);

    let isNewUser = false;
    let user = userRes.rows[0];

    if (!user) {
      isNewUser = true;
      const role = config.mainAdminEmail && email === config.mainAdminEmail ? "admin" : "manager";
      const initialName = (parsed.data.displayName || tokenInfo.name || "سرمربی").trim().slice(0, 60);
      const inserted = await client.query<typeof user>(
        `INSERT INTO users (google_sub, email, display_name, avatar_url, role, fc_token_balance)
         VALUES ($1, $2, $3, $4, $5, 10000)
         RETURNING *`,
        [tokenInfo.sub, email, initialName, tokenInfo.picture || null, role]
      );
      user = inserted.rows[0];
      await client.query(
        `INSERT INTO fc_token_ledger (user_id, delta, balance_after, category, description_fa, jalali_date)
         VALUES ($1, 10000, 10000, 'starter_grant', 'موجودی اولیه ورود به Football Club Manager', $2)`,
        [user.id, getTodayJalali()]
      );
    } else if (user.is_temporarily_disabled) {
      if (!parsed.data.reactivateIfDisabled) {
        await client.query("ROLLBACK");
        res.status(403).json({ error: "حساب شما موقتاً غیرفعال شده است." });
        return;
      }
      await client.query(`UPDATE users SET is_temporarily_disabled = FALSE, updated_at = NOW() WHERE id = $1`, [
        user.id,
      ]);
      user.is_temporarily_disabled = false;
    }

    // Check active concurrent session on a DIFFERENT device (Single-device enforcement)
    const activeOther = await client.query<{ id: string; device_id: string; device_label: string | null }>(
      `SELECT id, device_id, device_label
       FROM user_sessions
       WHERE user_id = $1 AND is_active = TRUE AND revoked_at IS NULL AND expires_at > NOW() AND device_id <> $2`,
      [user.id, parsed.data.deviceId]
    );

    if (activeOther.rows.length > 0 && !parsed.data.forceTakeover) {
      await client.query("ROLLBACK");
      res.status(409).json({
        error: "این حساب هم‌اکنون روی دستگاه دیگری فعال است. برای انتقال نشست به این دستگاه تأیید کنید.",
        requiresTakeoverConfirmation: true,
        activeDeviceLabel: activeOther.rows[0].device_label || "دستگاه دیگر",
      });
      return;
    }

    // Revoke any previous sessions so strictly ONE session/device is active
    await client.query(
      `UPDATE user_sessions SET is_active = FALSE, revoked_at = NOW()
       WHERE user_id = $1 AND is_active = TRUE`,
      [user.id]
    );

    const jti = crypto.randomUUID();
    const expiresAt = new Date(Date.now() + 30 * 24 * 60 * 60 * 1000);
    await client.query(
      `INSERT INTO user_sessions (user_id, token_jti, device_id, device_label, ip_address, is_active, expires_at)
       VALUES ($1, $2, $3, $4, $5, TRUE, $6)`,
      [
        user.id,
        jti,
        parsed.data.deviceId,
        parsed.data.deviceLabel?.slice(0, 160) || "اندروید",
        req.ip?.slice(0, 64) || null,
        expiresAt,
      ]
    );

    await client.query(
      `INSERT INTO login_history (user_id, device_id, device_label, ip_address, status, jalali_date, iran_time)
       VALUES ($1, $2, $3, $4, 'success', $5, $6)`,
      [
        user.id,
        parsed.data.deviceId,
        parsed.data.deviceLabel?.slice(0, 160) || "اندروید",
        req.ip?.slice(0, 64) || null,
        getTodayJalali(),
        getIranTimeString(),
      ]
    );

    const clubRes = await client.query<{ id: number; name_fa: string; league_id: number }>(
      `SELECT id, name_fa, league_id FROM clubs WHERE owner_user_id = $1 LIMIT 1`,
      [user.id]
    );

    await client.query("COMMIT");

    const token = jwt.sign(
      { sub: user.id, jti, deviceId: parsed.data.deviceId, role: user.role },
      config.jwtSecret,
      { expiresIn: "30d" }
    );

    await logSecurityEvent(user.id, isNewUser ? "register_google" : "login_google", req.ip, parsed.data.deviceId);

    res.json({
      token,
      expiresAt: expiresAt.toISOString(),
      isNewUser,
      user: {
        id: user.id,
        displayName: user.display_name,
        avatarUrl: user.avatar_url,
        role: user.role,
        fcTokenBalance: Number(user.fc_token_balance),
        chatMutedUntil: user.chat_muted_until,
        clubId: clubRes.rows[0]?.id || null,
        clubNameFa: clubRes.rows[0]?.name_fa || null,
        leagueId: clubRes.rows[0]?.league_id || null,
      },
    });
  } catch (err) {
    await client.query("ROLLBACK");
    console.error("[Auth] Google sign-in error:", err);
    res.status(500).json({ error: "خطا در ورود با حساب گوگل." });
  } finally {
    client.release();
  }
});

authRouter.get("/me", requireAuth, async (req, res) => {
  const u = req.user!;
  const clubRes = await query<{ id: number; name_fa: string; league_id: number }>(
    `SELECT id, name_fa, league_id FROM clubs WHERE owner_user_id = $1 LIMIT 1`,
    [u.id]
  );
  const statsRes = await query<{
    career_matches: number;
    career_wins: number;
    career_draws: number;
    career_losses: number;
    career_titles: number;
    global_rank_score: string;
  }>(
    `SELECT career_matches, career_wins, career_draws, career_losses, career_titles, global_rank_score
     FROM users WHERE id = $1`,
    [u.id]
  );
  const st = statsRes.rows[0];
  res.json({
    user: {
      id: u.id,
      displayName: u.displayName,
      avatarUrl: u.avatarUrl,
      role: u.role,
      fcTokenBalance: u.fcTokenBalance,
      chatMutedUntil: u.chatMutedUntil,
      clubId: clubRes.rows[0]?.id || null,
      clubNameFa: clubRes.rows[0]?.name_fa || null,
      leagueId: clubRes.rows[0]?.league_id || null,
      careerMatches: st?.career_matches || 0,
      careerWins: st?.career_wins || 0,
      careerDraws: st?.career_draws || 0,
      careerLosses: st?.career_losses || 0,
      careerTitles: st?.career_titles || 0,
      globalRankScore: Number(st?.global_rank_score || 0),
    },
  });
});

authRouter.patch("/profile", requireAuth, async (req, res) => {
  const schema = z.object({
    displayName: z.string().min(2).max(60).optional(),
    avatarUrl: z.string().max(1000).nullable().optional(),
  });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "نام نمایشی یا نشانی تصویر پروفایل نامعتبر است." });
    return;
  }

  const nextName = parsed.data.displayName?.trim() || req.user!.displayName;
  const nextAvatar = parsed.data.avatarUrl !== undefined ? parsed.data.avatarUrl : req.user!.avatarUrl;

  await query(`UPDATE users SET display_name = $2, avatar_url = $3, updated_at = NOW() WHERE id = $1`, [
    req.user!.id,
    nextName,
    nextAvatar,
  ]);
  res.json({ message: "مشخصات پروفایل با موفقیت به‌روزرسانی شد.", displayName: nextName, avatarUrl: nextAvatar });
});

authRouter.get("/login-history", requireAuth, async (req, res) => {
  const rows = await query(
    `SELECT id, device_label, ip_address, status, jalali_date, iran_time, created_at
     FROM login_history
     WHERE user_id = $1
     ORDER BY created_at DESC LIMIT 30`,
    [req.user!.id]
  );
  res.json({ history: rows.rows });
});

authRouter.post("/deactivate-temporary", requireAuth, async (req, res) => {
  await query(`UPDATE users SET is_temporarily_disabled = TRUE, updated_at = NOW() WHERE id = $1`, [
    req.user!.id,
  ]);
  await query(`UPDATE user_sessions SET is_active = FALSE, revoked_at = NOW() WHERE user_id = $1`, [
    req.user!.id,
  ]);
  await logSecurityEvent(req.user!.id, "temporary_deactivate", req.ip, req.user!.deviceId);
  res.json({ message: "حساب شما موقتاً غیرفعال شد. با ورود مجدد حساب گوگل قابل فعال‌سازی است." });
});

authRouter.post("/logout", requireAuth, async (req, res) => {
  await query(`UPDATE user_sessions SET is_active = FALSE, revoked_at = NOW() WHERE token_jti = $1`, [
    req.user!.jti,
  ]);
  res.json({ message: "خروج با موفقیت انجام شد." });
});
