import dotenv from "dotenv";
dotenv.config();

export const config = {
  port: Number(process.env.PORT || 8080),
  nodeEnv: process.env.NODE_ENV || "development",
  databaseUrl: process.env.DATABASE_URL || "",
  jwtSecret: process.env.JWT_SECRET || "",
  allowedOrigins: (process.env.ALLOWED_ORIGINS || "*").split(",").map((s) => s.trim()),
  googleWebClientId:
    process.env.GOOGLE_WEB_CLIENT_ID ||
    "680322933105-r93vftcojea85ttfvpfa1mtdl81i2kh6.apps.googleusercontent.com",
  firebaseProjectId: process.env.FIREBASE_PROJECT_ID || "school-6ca1e",
  mainAdminEmail: (process.env.MAIN_ADMIN_EMAIL || "").trim().toLowerCase(),
  footballApiKey: (process.env.FOOTBALL_API_KEY || "").trim(),
  footballApiBaseUrl: (process.env.FOOTBALL_API_BASE_URL || "https://v3.football.api-sports.io").trim(),
  footballNewsFeedUrl: (process.env.FOOTBALL_NEWS_FEED_URL || "").trim(),
  newsApiKey: (process.env.NEWS_API_KEY || "").trim(),
};
