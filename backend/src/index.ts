import cors from "cors";
import express from "express";
import rateLimit from "express-rate-limit";
import helmet from "helmet";
import { config } from "./config";
import { initDatabase, pool } from "./db";
import { adminRouter } from "./routes/admin";
import { authRouter } from "./routes/auth";
import { clubsRouter } from "./routes/clubs";
import { economyRouter } from "./routes/economy";
import { leaguesRouter } from "./routes/leagues";
import { matchesRouter } from "./routes/matches";
import { newsRouter } from "./routes/news";
import { playersRouter } from "./routes/players";
import { socialRouter } from "./routes/social";
import { stadiumRouter } from "./routes/stadium";
import { transfersRouter } from "./routes/transfers";
import { seedLeaguesAndClubs } from "./services/footballCatalog";
import { seedVerifiedPlayers } from "./services/playersCatalog";
import { startBackgroundSchedulers } from "./services/scheduler";

const app = express();
app.set("trust proxy", 1);

app.use(helmet());
app.use(
  cors({
    origin: config.allowedOrigins.includes("*") ? true : config.allowedOrigins,
  })
);
app.use(express.json({ limit: "2mb" }));

const globalLimiter = rateLimit({
  windowMs: 15 * 60 * 1000,
  max: 400,
  standardHeaders: true,
  legacyHeaders: false,
  message: { error: "تعداد درخواست‌ها بیش از حد مجاز است. دقایقی بعد تلاش کنید." },
});
app.use("/api/", globalLimiter);

app.get("/api/health", async (_req, res) => {
  try {
    await pool.query("SELECT 1");
    res.json({
      status: "ok",
      service: "Football Club Manager API",
      database: "connected",
      footballApiConfigured: Boolean(config.footballApiKey),
      newsFeedConfigured: Boolean(config.footballNewsFeedUrl),
      timestamp: new Date().toISOString(),
    });
  } catch {
    res.status(503).json({
      status: "degraded",
      database: "disconnected",
      error: "اتصال سرور به پایگاه داده PostgreSQL برقرار نیست.",
    });
  }
});

app.use("/api/auth", authRouter);
app.use("/api/leagues", leaguesRouter);
app.use("/api/clubs", clubsRouter);
app.use("/api/players", playersRouter);
app.use("/api/matches", matchesRouter);
app.use("/api/transfers", transfersRouter);
app.use("/api/stadium", stadiumRouter);
app.use("/api/news", newsRouter);
app.use("/api/social", socialRouter);
app.use("/api/economy", economyRouter);
app.use("/api/admin", adminRouter);

app.use((err: Error, _req: express.Request, res: express.Response, _next: express.NextFunction) => {
  console.error("[ServerError]", err.message);
  res.status(500).json({ error: "خطای داخلی سرور رخ داد." });
});

async function start() {
  try {
    if (config.databaseUrl) {
      await initDatabase();
      await seedLeaguesAndClubs();
      const seededPlayers = await seedVerifiedPlayers();
      console.log(`[DB] PostgreSQL Club League schema, clubs, and players (+${seededPlayers}) ready.`);
    }
  } catch (err) {
    console.error("[DB] Schema initialization warning:", err);
  }
  startBackgroundSchedulers();
  app.listen(config.port, () => {
    console.log(`[Server] Football Club Manager API listening on port ${config.port}`);
  });
}

start();
