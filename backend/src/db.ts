import fs from "fs";
import path from "path";
import { Pool, QueryResultRow } from "pg";
import { config } from "./config";

if (!config.databaseUrl) {
  console.warn("[DB] DATABASE_URL تنظیم نشده است. سرور بدون PostgreSQL نمی‌تواند داده دائمی ذخیره کند.");
}

export const pool = new Pool({
  connectionString: config.databaseUrl || undefined,
  max: 25,
  idleTimeoutMillis: 30000,
  connectionTimeoutMillis: 10000,
});

export async function query<T extends QueryResultRow = QueryResultRow>(
  text: string,
  params?: unknown[]
) {
  return pool.query<T>(text, params);
}

export async function initDatabase(): Promise<void> {
  const schemaPath = path.resolve(__dirname, "../db/schema.sql");
  const sql = fs.readFileSync(schemaPath, "utf8");
  await pool.query(sql);
}

export async function logSecurityEvent(
  userId: string | null,
  action: string,
  ipAddress?: string,
  deviceId?: string,
  detail?: string
): Promise<void> {
  try {
    await pool.query(
      `INSERT INTO security_audit_logs (user_id, action, ip_address, device_id, detail)
       VALUES ($1, $2, $3, $4, $5)`,
      [
        userId,
        action.slice(0, 80),
        ipAddress?.slice(0, 64) || null,
        deviceId?.slice(0, 128) || null,
        detail?.slice(0, 300) || null,
      ]
    );
  } catch (err) {
    console.error("[SecurityLog] Failed:", err);
  }
}
