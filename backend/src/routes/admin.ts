import { Router } from "express";
import { z } from "zod";
import { logSecurityEvent, query } from "../db";
import { requireAdmin, requireAuth } from "../middleware/auth";
import { seedLeaguesAndClubs } from "../services/footballCatalog";

export const adminRouter = Router();

// Strictly allows editing economy configuration & catalog seeding;
// NEVER exposes endpoints to alter live match scores or individual user balances (Section 25)
adminRouter.put("/economy-config", requireAuth, requireAdmin, async (req, res) => {
  const schema = z.object({
    key: z.string().min(2).max(60),
    valueNum: z.number().int().min(0).max(10000000),
  });
  const parsed = schema.safeParse(req.body);
  if (!parsed.success) {
    res.status(400).json({ error: "کلید یا مقدار تنظیمات اقتصادی نامعتبر است." });
    return;
  }

  const upd = await query(
    `UPDATE economy_config SET value_num = $2, updated_at = NOW() WHERE key = $1 RETURNING key, value_num`,
    [parsed.data.key, parsed.data.valueNum]
  );
  if (upd.rows.length === 0) {
    res.status(404).json({ error: "کلید تنظیمات اقتصادی یافت نشد." });
    return;
  }

  await logSecurityEvent(req.user!.id, "admin_update_economy_config", req.ip, req.user!.deviceId, parsed.data.key);
  res.json({ message: "تنظیمات اقتصادی سرور به‌روزرسانی شد.", config: upd.rows[0] });
});

adminRouter.post("/seed-catalog", requireAuth, requireAdmin, async (req, res) => {
  await seedLeaguesAndClubs();
  await logSecurityEvent(req.user!.id, "admin_seed_catalog", req.ip, req.user!.deviceId);
  res.json({ message: "۱۰ لیگ و ۱۴۰ باشگاه واقعی در دیتابیس ثبت و همگام‌سازی شدند." });
});

adminRouter.get("/audit-logs", requireAuth, requireAdmin, async (_req, res) => {
  const rows = await query(
    `SELECT id, user_id, action, ip_address, device_id, detail, created_at
     FROM security_audit_logs
     ORDER BY created_at DESC LIMIT 100`
  );
  res.json({ logs: rows.rows });
});
