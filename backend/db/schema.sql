-- Football Club Manager — Authoritative Multiplayer PostgreSQL Schema
-- All school tables removed; strictly sports management domain.

CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- Drop any legacy school tables if migrating existing PostgreSQL instance
DROP TABLE IF EXISTS counseling_notes, parent_requests, soroush_groups, library_files,
  calendar_events, announcements, exams, assignments, discipline_records,
  attendance_audit_logs, attendance_records, grade_audit_logs, grade_records,
  teacher_assignments, parent_student_links, student_profiles, subjects,
  school_classes, grade_levels, school_settings, otp_codes, sms_logs,
  ai_audit_logs, activity_logs CASCADE;

CREATE TABLE IF NOT EXISTS users (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  google_sub VARCHAR(128) UNIQUE NOT NULL,
  email VARCHAR(200) UNIQUE NOT NULL,
  display_name VARCHAR(60) NOT NULL,
  avatar_url TEXT,
  role VARCHAR(20) NOT NULL DEFAULT 'manager' CHECK (role IN ('manager', 'admin')),
  is_temporarily_disabled BOOLEAN NOT NULL DEFAULT FALSE,
  fc_token_balance BIGINT NOT NULL DEFAULT 10000 CHECK (fc_token_balance >= 0),
  chat_muted_until TIMESTAMPTZ,
  last_daily_pack_at TIMESTAMPTZ,
  career_matches INTEGER NOT NULL DEFAULT 0,
  career_wins INTEGER NOT NULL DEFAULT 0,
  career_draws INTEGER NOT NULL DEFAULT 0,
  career_losses INTEGER NOT NULL DEFAULT 0,
  career_titles INTEGER NOT NULL DEFAULT 0,
  global_rank_score NUMERIC(10,2) NOT NULL DEFAULT 0,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS user_sessions (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  token_jti VARCHAR(96) UNIQUE NOT NULL,
  device_id VARCHAR(128) NOT NULL,
  device_label VARCHAR(160),
  ip_address VARCHAR(64),
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  expires_at TIMESTAMPTZ NOT NULL,
  revoked_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_sessions_user_active ON user_sessions(user_id, is_active);

CREATE TABLE IF NOT EXISTS login_history (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  device_id VARCHAR(128) NOT NULL,
  device_label VARCHAR(160),
  ip_address VARCHAR(64),
  status VARCHAR(30) NOT NULL,
  jalali_date VARCHAR(20) NOT NULL,
  iran_time VARCHAR(10) NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS seasons (
  id SERIAL PRIMARY KEY,
  season_number INTEGER UNIQUE NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'upcoming' CHECK (status IN ('upcoming', 'active', 'archived')),
  transfer_window VARCHAR(20) NOT NULL DEFAULT 'opening' CHECK (transfer_window IN ('opening', 'closed_1', 'midseason', 'closed_2')),
  started_at TIMESTAMPTZ,
  ends_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS leagues (
  id SERIAL PRIMARY KEY,
  code VARCHAR(40) UNIQUE NOT NULL,
  name_fa VARCHAR(80) NOT NULL,
  name_original VARCHAR(80) NOT NULL,
  country_fa VARCHAR(50) NOT NULL,
  quality_tier NUMERIC(4,2) NOT NULL DEFAULT 1.00,
  capacity INTEGER NOT NULL DEFAULT 14,
  min_active_users INTEGER NOT NULL DEFAULT 11,
  is_active BOOLEAN NOT NULL DEFAULT FALSE,
  last_checked_at TIMESTAMPTZ
);

CREATE TABLE IF NOT EXISTS clubs (
  id SERIAL PRIMARY KEY,
  league_id INTEGER NOT NULL REFERENCES leagues(id) ON DELETE CASCADE,
  name_fa VARCHAR(80) NOT NULL,
  name_original VARCHAR(80) NOT NULL,
  short_code VARCHAR(8) NOT NULL,
  membership_verified BOOLEAN NOT NULL DEFAULT FALSE,
  verification_note VARCHAR(160),
  owner_user_id UUID UNIQUE REFERENCES users(id) ON DELETE SET NULL,
  stadium_name VARCHAR(80) NOT NULL,
  stadium_level INTEGER NOT NULL DEFAULT 1 CHECK (stadium_level >= 1 AND stadium_level <= 10),
  stadium_capacity INTEGER NOT NULL DEFAULT 15000,
  facility_level INTEGER NOT NULL DEFAULT 1 CHECK (facility_level >= 1 AND facility_level <= 10),
  academy_level INTEGER NOT NULL DEFAULT 1 CHECK (academy_level >= 1 AND academy_level <= 10),
  fans_count INTEGER NOT NULL DEFAULT 10000,
  fans_mood INTEGER NOT NULL DEFAULT 65 CHECK (fans_mood >= 0 AND fans_mood <= 100),
  win_streak INTEGER NOT NULL DEFAULT 0,
  loss_streak INTEGER NOT NULL DEFAULT 0,
  honors_json JSONB NOT NULL DEFAULT '[]'::jsonb,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_clubs_league ON clubs(league_id);

CREATE TABLE IF NOT EXISTS club_manager_history (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  club_id INTEGER NOT NULL REFERENCES clubs(id) ON DELETE CASCADE,
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  season_number INTEGER NOT NULL,
  joined_jalali VARCHAR(20) NOT NULL,
  left_jalali VARCHAR(20),
  end_reason VARCHAR(40)
);

CREATE TABLE IF NOT EXISTS players (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  club_id INTEGER REFERENCES clubs(id) ON DELETE SET NULL,
  external_api_id INTEGER UNIQUE,
  name_fa VARCHAR(100) NOT NULL,
  name_original VARCHAR(100) NOT NULL,
  birth_date DATE,
  age SMALLINT NOT NULL CHECK (age >= 17 AND age <= 41),
  nationality_fa VARCHAR(60) NOT NULL,
  primary_position VARCHAR(10) NOT NULL CHECK (primary_position IN ('GK', 'DF', 'MF', 'FW')),
  ovr SMALLINT NOT NULL CHECK (ovr >= 1 AND ovr <= 99),
  pace SMALLINT NOT NULL CHECK (pace >= 1 AND pace <= 99),
  shooting SMALLINT NOT NULL CHECK (shooting >= 1 AND shooting <= 99),
  passing SMALLINT NOT NULL CHECK (passing >= 1 AND passing <= 99),
  defending SMALLINT NOT NULL CHECK (defending >= 1 AND defending <= 99),
  physical SMALLINT NOT NULL CHECK (physical >= 1 AND physical <= 99),
  dribbling SMALLINT NOT NULL CHECK (dribbling >= 1 AND dribbling <= 99),
  goalkeeping SMALLINT NOT NULL DEFAULT 10 CHECK (goalkeeping >= 1 AND goalkeeping <= 99),
  verification_status VARCHAR(20) NOT NULL DEFAULT 'unverified' CHECK (verification_status IN ('verified', 'unverified')),
  data_season VARCHAR(20) NOT NULL DEFAULT '2025-2026',
  performance_history JSONB NOT NULL DEFAULT '[]'::jsonb,
  injury_status VARCHAR(20) NOT NULL DEFAULT 'healthy' CHECK (injury_status IN ('healthy', 'minor', 'moderate', 'severe', 'season_ending')),
  injury_matches_remaining SMALLINT NOT NULL DEFAULT 0,
  energy SMALLINT NOT NULL DEFAULT 100 CHECK (energy >= 0 AND energy <= 100),
  training_growth_used SMALLINT NOT NULL DEFAULT 0,
  training_growth_cap SMALLINT NOT NULL DEFAULT 5,
  contract_years SMALLINT NOT NULL DEFAULT 2 CHECK (contract_years >= 0 AND contract_years <= 5),
  contract_expires_at TIMESTAMPTZ,
  is_free_agent BOOLEAN NOT NULL DEFAULT FALSE,
  is_retired BOOLEAN NOT NULL DEFAULT FALSE,
  on_transfer_list BOOLEAN NOT NULL DEFAULT FALSE,
  listed_price BIGINT,
  market_value_min BIGINT NOT NULL DEFAULT 500,
  market_value_max BIGINT NOT NULL DEFAULT 5000,
  resale_locked_until_window VARCHAR(20),
  last_synced_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_players_club ON players(club_id);
CREATE INDEX IF NOT EXISTS idx_players_ovr ON players(ovr DESC);

CREATE TABLE IF NOT EXISTS coaches (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  club_id INTEGER NOT NULL REFERENCES clubs(id) ON DELETE CASCADE,
  name_fa VARCHAR(80) NOT NULL,
  nationality_type VARCHAR(15) NOT NULL CHECK (nationality_type IN ('iranian', 'foreign')),
  quality_tier VARCHAR(20) NOT NULL CHECK (quality_tier IN ('low', 'basic', 'standard', 'high', 'elite')),
  is_assistant BOOLEAN NOT NULL DEFAULT FALSE,
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS training_logs (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  club_id INTEGER NOT NULL REFERENCES clubs(id) ON DELETE CASCADE,
  player_id UUID NOT NULL REFERENCES players(id) ON DELETE CASCADE,
  coach_id UUID REFERENCES coaches(id) ON DELETE SET NULL,
  attribute_trained VARCHAR(20) NOT NULL,
  delta SMALLINT NOT NULL,
  cost_fc_token BIGINT NOT NULL,
  jalali_date VARCHAR(20) NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS matches (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  season_id INTEGER NOT NULL REFERENCES seasons(id) ON DELETE CASCADE,
  league_id INTEGER REFERENCES leagues(id) ON DELETE SET NULL,
  match_type VARCHAR(20) NOT NULL CHECK (match_type IN ('league', 'knockout', 'friendly')),
  round_number INTEGER NOT NULL DEFAULT 1,
  home_club_id INTEGER NOT NULL REFERENCES clubs(id),
  away_club_id INTEGER NOT NULL REFERENCES clubs(id),
  scheduled_at TIMESTAMPTZ NOT NULL,
  kickoff_jalali VARCHAR(20) NOT NULL,
  kickoff_irst VARCHAR(10) NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'scheduled' CHECK (status IN ('scheduled', 'in_progress', 'completed')),
  computed_at TIMESTAMPTZ,
  reveal_at TIMESTAMPTZ,
  home_score SMALLINT,
  away_score SMALLINT,
  home_lineup_json JSONB,
  away_lineup_json JSONB,
  report_json JSONB,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_matches_schedule ON matches(scheduled_at, status);

CREATE TABLE IF NOT EXISTS league_standings (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  season_id INTEGER NOT NULL REFERENCES seasons(id) ON DELETE CASCADE,
  league_id INTEGER NOT NULL REFERENCES leagues(id) ON DELETE CASCADE,
  club_id INTEGER NOT NULL REFERENCES clubs(id) ON DELETE CASCADE,
  played SMALLINT NOT NULL DEFAULT 0,
  wins SMALLINT NOT NULL DEFAULT 0,
  draws SMALLINT NOT NULL DEFAULT 0,
  losses SMALLINT NOT NULL DEFAULT 0,
  gf INTEGER NOT NULL DEFAULT 0,
  ga INTEGER NOT NULL DEFAULT 0,
  gd INTEGER NOT NULL DEFAULT 0,
  pts INTEGER NOT NULL DEFAULT 0,
  UNIQUE(season_id, league_id, club_id)
);

CREATE TABLE IF NOT EXISTS knockout_brackets (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  season_id INTEGER NOT NULL REFERENCES seasons(id) ON DELETE CASCADE,
  round_name VARCHAR(30) NOT NULL,
  bracket_slot INTEGER NOT NULL,
  home_club_id INTEGER REFERENCES clubs(id),
  away_club_id INTEGER REFERENCES clubs(id),
  winner_club_id INTEGER REFERENCES clubs(id),
  match_id UUID REFERENCES matches(id),
  is_bye BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE IF NOT EXISTS transfer_offers (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  season_id INTEGER NOT NULL REFERENCES seasons(id),
  window_code VARCHAR(20) NOT NULL,
  offer_type VARCHAR(20) NOT NULL CHECK (offer_type IN ('buy', 'swap', 'free_transfer', 'loan')),
  player_id UUID NOT NULL REFERENCES players(id) ON DELETE CASCADE,
  swap_player_id UUID REFERENCES players(id) ON DELETE SET NULL,
  from_club_id INTEGER REFERENCES clubs(id) ON DELETE SET NULL,
  to_club_id INTEGER NOT NULL REFERENCES clubs(id) ON DELETE CASCADE,
  offered_amount BIGINT NOT NULL DEFAULT 0,
  counter_amount BIGINT,
  loan_duration_days INTEGER,
  loan_buyout_amount BIGINT,
  buyer_fee_paid BIGINT NOT NULL DEFAULT 0,
  seller_fee_paid BIGINT NOT NULL DEFAULT 0,
  status VARCHAR(25) NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'countered', 'accepted', 'rejected', 'cancelled', 'expired')),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS loans (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  player_id UUID NOT NULL REFERENCES players(id) ON DELETE CASCADE,
  owner_club_id INTEGER NOT NULL REFERENCES clubs(id),
  borrower_club_id INTEGER NOT NULL REFERENCES clubs(id),
  loan_fee BIGINT NOT NULL DEFAULT 0,
  buyout_amount BIGINT,
  early_recall_fee_percent SMALLINT NOT NULL DEFAULT 25,
  starts_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  ends_at TIMESTAMPTZ NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'active' CHECK (status IN ('active', 'returned', 'recalled', 'bought_out'))
);

CREATE TABLE IF NOT EXISTS transfer_history (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  player_id UUID NOT NULL REFERENCES players(id) ON DELETE CASCADE,
  from_club_id INTEGER REFERENCES clubs(id),
  to_club_id INTEGER REFERENCES clubs(id),
  transfer_type VARCHAR(20) NOT NULL,
  amount BIGINT NOT NULL DEFAULT 0,
  jalali_date VARCHAR(20) NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS economy_config (
  key VARCHAR(60) PRIMARY KEY,
  value_num BIGINT NOT NULL,
  description_fa VARCHAR(200) NOT NULL,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS fc_token_ledger (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  delta BIGINT NOT NULL,
  balance_after BIGINT NOT NULL,
  category VARCHAR(40) NOT NULL,
  reference_id VARCHAR(128),
  description_fa VARCHAR(200) NOT NULL,
  jalali_date VARCHAR(20) NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_ledger_user ON fc_token_ledger(user_id, created_at DESC);

CREATE TABLE IF NOT EXISTS payment_transactions (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  idempotency_key VARCHAR(128) UNIQUE NOT NULL,
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  pack_code VARCHAR(40) NOT NULL,
  fc_tokens BIGINT NOT NULL,
  gateway_name VARCHAR(40) NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'verified', 'failed')),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  verified_at TIMESTAMPTZ
);

CREATE TABLE IF NOT EXISTS news_items (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  news_type VARCHAR(20) NOT NULL CHECK (news_type IN ('club', 'real_football')),
  club_id INTEGER REFERENCES clubs(id) ON DELETE CASCADE,
  title_fa VARCHAR(200) NOT NULL,
  body TEXT NOT NULL,
  source_name VARCHAR(100) NOT NULL,
  source_url TEXT,
  published_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  published_jalali VARCHAR(20) NOT NULL,
  likes_count INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS news_likes (
  news_id UUID NOT NULL REFERENCES news_items(id) ON DELETE CASCADE,
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  PRIMARY KEY (news_id, user_id)
);

CREATE TABLE IF NOT EXISTS news_comments (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  news_id UUID NOT NULL REFERENCES news_items(id) ON DELETE CASCADE,
  user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  author_name VARCHAR(60) NOT NULL,
  body VARCHAR(500) NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS social_relations (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  actor_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  target_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  relation_type VARCHAR(20) NOT NULL CHECK (relation_type IN ('friend_request', 'friend', 'follow', 'block')),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  UNIQUE(actor_user_id, target_user_id, relation_type)
);

CREATE TABLE IF NOT EXISTS chat_messages (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  channel_type VARCHAR(15) NOT NULL CHECK (channel_type IN ('public', 'private')),
  sender_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  recipient_user_id UUID REFERENCES users(id) ON DELETE CASCADE,
  sender_name VARCHAR(60) NOT NULL,
  body VARCHAR(1000) NOT NULL,
  jalali_date VARCHAR(20) NOT NULL,
  iran_time VARCHAR(10) NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS abuse_reports (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  reporter_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  reported_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  reason VARCHAR(400) NOT NULL,
  status VARCHAR(20) NOT NULL DEFAULT 'pending',
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS coaching_offers (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  club_id INTEGER NOT NULL REFERENCES clubs(id) ON DELETE CASCADE,
  target_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
  status VARCHAR(20) NOT NULL DEFAULT 'pending' CHECK (status IN ('pending', 'accepted', 'rejected')),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS security_audit_logs (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user_id UUID REFERENCES users(id) ON DELETE SET NULL,
  action VARCHAR(80) NOT NULL,
  ip_address VARCHAR(64),
  device_id VARCHAR(128),
  detail VARCHAR(300),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Initial configurable server economy settings (Section 15, 16, 18, 20, 25)
INSERT INTO economy_config (key, value_num, description_fa) VALUES
  ('contract_1y', 2000, 'هزینه تمدید قرارداد ۱ ساله'),
  ('contract_2y', 3500, 'هزینه تمدید قرارداد ۲ ساله'),
  ('contract_3y', 5000, 'هزینه تمدید قرارداد ۳ ساله'),
  ('contract_4y', 7000, 'هزینه تمدید قرارداد ۴ ساله'),
  ('contract_5y', 9000, 'هزینه تمدید قرارداد ۵ ساله'),
  ('win_reward', 1200, 'پاداش برد مسابقه'),
  ('draw_reward', 450, 'پاداش مساوی مسابقه'),
  ('league_champion_reward', 25000, 'پاداش قهرمانی لیگ'),
  ('knockout_champion_reward', 40000, 'پاداش قهرمانی رقابت حذفی مشترک'),
  ('training_cost', 250, 'هزینه هر جلسه تمرین'),
  ('energy_drink_cost', 300, 'هزینه نوشیدنی انرژی‌زا'),
  ('coach_hire_cost', 4000, 'هزینه استخدام مربی جدید'),
  ('assistant_hire_cost', 2500, 'هزینه استخدام دستیار مربی'),
  ('stadium_upgrade_base', 6000, 'پایه هزینه ارتقای ورزشگاه'),
  ('facility_upgrade_base', 5000, 'پایه هزینه ارتقای امکانات تمرینی'),
  ('academy_upgrade_base', 4500, 'پایه هزینه ارتقای آکادمی'),
  ('friendly_cost_min', 200, 'حداقل هزینه درخواست بازی دوستانه'),
  ('friendly_cost_max', 3000, 'حداکثر هزینه درخواست بازی دوستانه'),
  ('friendly_win_reward', 500, 'پاداش برد مسابقه دوستانه'),
  ('daily_free_pack_tokens', 250, 'توکن بسته رایگان روزانه'),
  ('early_loan_recall_fee_pct', 25, 'درصد کارمزد بازگشت زودهنگام قرضی')
ON CONFLICT (key) DO NOTHING;

INSERT INTO seasons (season_number, status, transfer_window)
VALUES (1, 'upcoming', 'opening')
ON CONFLICT (season_number) DO NOTHING;
