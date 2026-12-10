import { NextFunction, Request, Response } from "express";
import jwt from "jsonwebtoken";
import { config } from "../config";
import { query } from "../db";

export type UserRole = "manager" | "admin";

export interface AuthUser {
  id: string;
  googleSub: string;
  email: string;
  displayName: string;
  avatarUrl: string | null;
  role: UserRole;
  jti: string;
  deviceId: string;
  fcTokenBalance: number;
  chatMutedUntil: string | null;
}

declare global {
  namespace Express {
    interface Request {
      user?: AuthUser;
    }
  }
}

export async function requireAuth(req: Request, res: Response, next: NextFunction): Promise<void> {
  const authHeader = req.headers.authorization;
  if (!authHeader || !authHeader.startsWith("Bearer ")) {
    res.status(401).json({ error: "نشست کاربری یافت نشد. لطفاً با حساب گوگل وارد شوید." });
    return;
  }

  if (!config.jwtSecret) {
    res.status(500).json({ error: "تنظیمات امنیتی سرور کامل نیست (JWT_SECRET)." });
    return;
  }

  const token = authHeader.slice(7);
  const requestDeviceId = String(req.headers["x-device-id"] || "").trim();

  try {
    const payload = jwt.verify(token, config.jwtSecret) as { sub: string; jti: string; deviceId?: string };
    const result = await query<{
      id: string;
      google_sub: string;
      email: string;
      display_name: string;
      avatar_url: string | null;
      role: UserRole;
      is_temporarily_disabled: boolean;
      fc_token_balance: string;
      chat_muted_until: Date | null;
      device_id: string;
      is_active: boolean;
      revoked_at: Date | null;
      expires_at: Date;
    }>(
      `SELECT u.id, u.google_sub, u.email, u.display_name, u.avatar_url, u.role,
              u.is_temporarily_disabled, u.fc_token_balance, u.chat_muted_until,
              s.device_id, s.is_active, s.revoked_at, s.expires_at
       FROM user_sessions s
       JOIN users u ON u.id = s.user_id
       WHERE s.token_jti = $1 AND u.id = $2`,
      [payload.jti, payload.sub]
    );

    const row = result.rows[0];
    if (!row || !row.is_active || row.revoked_at || new Date(row.expires_at) < new Date()) {
      res.status(401).json({
        error: "نشست شما منقضی یا روی دستگاه دیگری جایگزین شده است. مجدداً وارد شوید.",
      });
      return;
    }

    // Strict single-device enforcement
    if (requestDeviceId && row.device_id !== requestDeviceId) {
      res.status(409).json({
        error: "حساب شما روی دستگاه دیگری فعال است. هم‌زمان فقط یک دستگاه مجاز به بازی است.",
      });
      return;
    }

    if (row.is_temporarily_disabled) {
      res.status(403).json({
        error: "حساب کاربری شما موقتاً غیرفعال شده است. برای فعال‌سازی مجدد از صفحه ورود اقدام کنید.",
      });
      return;
    }

    req.user = {
      id: row.id,
      googleSub: row.google_sub,
      email: row.email,
      displayName: row.display_name,
      avatarUrl: row.avatar_url,
      role: row.role,
      jti: payload.jti,
      deviceId: row.device_id,
      fcTokenBalance: Number(row.fc_token_balance || 0),
      chatMutedUntil: row.chat_muted_until ? new Date(row.chat_muted_until).toISOString() : null,
    };
    next();
  } catch {
    res.status(401).json({ error: "توکن احراز هویت نامعتبر است." });
  }
}

export function requireAdmin(req: Request, res: Response, next: NextFunction): void {
  if (!req.user) {
    res.status(401).json({ error: "احراز هویت الزامی است." });
    return;
  }
  if (req.user.role !== "admin") {
    res.status(403).json({ error: "فقط مدیر فنی سرور مجاز به تغییر این تنظیمات است." });
    return;
  }
  next();
}
