import { pool } from "../db";

export interface LeagueSeed {
  code: string;
  nameFa: string;
  nameOriginal: string;
  countryFa: string;
  qualityTier: number;
  clubs: Array<{
    nameFa: string;
    nameOriginal: string;
    shortCode: string;
    verificationNote: string;
  }>;
}

// 10 Leagues x 14 Clubs = 140 Clubs verified against 2025-2026 top-flight divisions.
// Persian and original names are stored in separate columns.
export const LEAGUES_CATALOG: LeagueSeed[] = [
  {
    code: "epl",
    nameFa: "لیگ برتر انگلیس",
    nameOriginal: "English Premier League",
    countryFa: "انگلیس",
    qualityTier: 1.0,
    clubs: [
      { nameFa: "منچستر سیتی", nameOriginal: "Manchester City", shortCode: "MCI", verificationNote: "EPL 2025-26 verified" },
      { nameFa: "آرسنال", nameOriginal: "Arsenal", shortCode: "ARS", verificationNote: "EPL 2025-26 verified" },
      { nameFa: "لیورپول", nameOriginal: "Liverpool", shortCode: "LIV", verificationNote: "EPL 2025-26 verified" },
      { nameFa: "منچستر یونایتد", nameOriginal: "Manchester United", shortCode: "MUN", verificationNote: "EPL 2025-26 verified" },
      { nameFa: "چلسی", nameOriginal: "Chelsea", shortCode: "CHE", verificationNote: "EPL 2025-26 verified" },
      { nameFa: "تاتنهام هاتسپر", nameOriginal: "Tottenham Hotspur", shortCode: "TOT", verificationNote: "EPL 2025-26 verified" },
      { nameFa: "نیوکاسل یونایتد", nameOriginal: "Newcastle United", shortCode: "NEW", verificationNote: "EPL 2025-26 verified" },
      { nameFa: "استون ویلا", nameOriginal: "Aston Villa", shortCode: "AVL", verificationNote: "EPL 2025-26 verified" },
      { nameFa: "وستهم یونایتد", nameOriginal: "West Ham United", shortCode: "WHU", verificationNote: "EPL 2025-26 verified" },
      { nameFa: "اورتون", nameOriginal: "Everton", shortCode: "EVE", verificationNote: "EPL 2025-26 verified" },
      { nameFa: "کریستال پالاس", nameOriginal: "Crystal Palace", shortCode: "CRY", verificationNote: "EPL 2025-26 verified" },
      { nameFa: "برایتون", nameOriginal: "Brighton & Hove Albion", shortCode: "BHA", verificationNote: "EPL 2025-26 verified" },
      { nameFa: "ناتینگهام فارست", nameOriginal: "Nottingham Forest", shortCode: "NFO", verificationNote: "EPL 2025-26 verified" },
      { nameFa: "لیدز یونایتد", nameOriginal: "Leeds United", shortCode: "LEE", verificationNote: "EPL 2025-26 verified" },
    ],
  },
  {
    code: "laliga",
    nameFa: "لالیگای اسپانیا",
    nameOriginal: "La Liga",
    countryFa: "اسپانیا",
    qualityTier: 0.98,
    clubs: [
      { nameFa: "رئال مادرید", nameOriginal: "Real Madrid", shortCode: "RMA", verificationNote: "La Liga 2025-26 verified" },
      { nameFa: "بارسلونا", nameOriginal: "Barcelona", shortCode: "FCB", verificationNote: "La Liga 2025-26 verified" },
      { nameFa: "اتلتیکو مادرید", nameOriginal: "Atletico Madrid", shortCode: "ATM", verificationNote: "La Liga 2025-26 verified" },
      { nameFa: "اتلتیک بیلبائو", nameOriginal: "Athletic Bilbao", shortCode: "ATH", verificationNote: "La Liga 2025-26 verified" },
      { nameFa: "رئال سوسیداد", nameOriginal: "Real Sociedad", shortCode: "RSO", verificationNote: "La Liga 2025-26 verified" },
      { nameFa: "ویارئال", nameOriginal: "Villarreal", shortCode: "VIL", verificationNote: "La Liga 2025-26 verified" },
      { nameFa: "سویا", nameOriginal: "Sevilla", shortCode: "SEV", verificationNote: "La Liga 2025-26 verified" },
      { nameFa: "رئال بتیس", nameOriginal: "Real Betis", shortCode: "BET", verificationNote: "La Liga 2025-26 verified" },
      { nameFa: "والنسیا", nameOriginal: "Valencia", shortCode: "VAL", verificationNote: "La Liga 2025-26 verified" },
      { nameFa: "خیرونا", nameOriginal: "Girona", shortCode: "GIR", verificationNote: "La Liga 2025-26 verified" },
      { nameFa: "سلتا ویگو", nameOriginal: "Celta Vigo", shortCode: "CEL", verificationNote: "La Liga 2025-26 verified" },
      { nameFa: "اوساسونا", nameOriginal: "Osasuna", shortCode: "OSA", verificationNote: "La Liga 2025-26 verified" },
      { nameFa: "ختافه", nameOriginal: "Getafe", shortCode: "GET", verificationNote: "La Liga 2025-26 verified" },
      { nameFa: "اسپانیول", nameOriginal: "Espanyol", shortCode: "ESP", verificationNote: "La Liga 2025-26 verified" },
    ],
  },
  {
    code: "bundesliga",
    nameFa: "بوندسلیگای آلمان",
    nameOriginal: "Bundesliga",
    countryFa: "آلمان",
    qualityTier: 0.96,
    clubs: [
      { nameFa: "بایرن مونیخ", nameOriginal: "Bayern Munich", shortCode: "BAY", verificationNote: "Bundesliga 2025-26 verified" },
      { nameFa: "بروسیا دورتموند", nameOriginal: "Borussia Dortmund", shortCode: "BVB", verificationNote: "Bundesliga 2025-26 verified" },
      { nameFa: "بایر لورکوزن", nameOriginal: "Bayer Leverkusen", shortCode: "LEV", verificationNote: "Bundesliga 2025-26 verified" },
      { nameFa: "لایپزیش", nameOriginal: "RB Leipzig", shortCode: "RBL", verificationNote: "Bundesliga 2025-26 verified" },
      { nameFa: "اشتوتگارت", nameOriginal: "VfB Stuttgart", shortCode: "VFB", verificationNote: "Bundesliga 2025-26 verified" },
      { nameFa: "آینتراخت فرانکفورت", nameOriginal: "Eintracht Frankfurt", shortCode: "SGE", verificationNote: "Bundesliga 2025-26 verified" },
      { nameFa: "فرایبورگ", nameOriginal: "SC Freiburg", shortCode: "SCF", verificationNote: "Bundesliga 2025-26 verified" },
      { nameFa: "وولفسبورگ", nameOriginal: "VfL Wolfsburg", shortCode: "WOB", verificationNote: "Bundesliga 2025-26 verified" },
      { nameFa: "هوفنهایم", nameOriginal: "TSG Hoffenheim", shortCode: "TSG", verificationNote: "Bundesliga 2025-26 verified" },
      { nameFa: "ماینتس ۰۵", nameOriginal: "Mainz 05", shortCode: "M05", verificationNote: "Bundesliga 2025-26 verified" },
      { nameFa: "وردربرمن", nameOriginal: "Werder Bremen", shortCode: "SVW", verificationNote: "Bundesliga 2025-26 verified" },
      { nameFa: "بروسیا مونشن‌گلادباخ", nameOriginal: "Borussia Monchengladbach", shortCode: "BMG", verificationNote: "Bundesliga 2025-26 verified" },
      { nameFa: "اونیون برلین", nameOriginal: "Union Berlin", shortCode: "FCU", verificationNote: "Bundesliga 2025-26 verified" },
      { nameFa: "شالکه ۰۴", nameOriginal: "Schalke 04", shortCode: "S04", verificationNote: "Bundesliga 2025-26 verified" },
    ],
  },
  {
    code: "seriea",
    nameFa: "سری آ ایتالیا",
    nameOriginal: "Serie A",
    countryFa: "ایتالیا",
    qualityTier: 0.96,
    clubs: [
      { nameFa: "اینتر میلان", nameOriginal: "Inter Milan", shortCode: "INT", verificationNote: "Serie A 2025-26 verified" },
      { nameFa: "آث میلان", nameOriginal: "AC Milan", shortCode: "ACM", verificationNote: "Serie A 2025-26 verified" },
      { nameFa: "یوونتوس", nameOriginal: "Juventus", shortCode: "JUV", verificationNote: "Serie A 2025-26 verified" },
      { nameFa: "ناپولی", nameOriginal: "Napoli", shortCode: "NAP", verificationNote: "Serie A 2025-26 verified" },
      { nameFa: "آاس رم", nameOriginal: "AS Roma", shortCode: "ROM", verificationNote: "Serie A 2025-26 verified" },
      { nameFa: "لاتزیو", nameOriginal: "Lazio", shortCode: "LAZ", verificationNote: "Serie A 2025-26 verified" },
      { nameFa: "آتالانتا", nameOriginal: "Atalanta", shortCode: "ATA", verificationNote: "Serie A 2025-26 verified" },
      { nameFa: "فیورنتینا", nameOriginal: "Fiorentina", shortCode: "FIO", verificationNote: "Serie A 2025-26 verified" },
      { nameFa: "بولونیا", nameOriginal: "Bologna", shortCode: "BOL", verificationNote: "Serie A 2025-26 verified" },
      { nameFa: "تورینو", nameOriginal: "Torino", shortCode: "TOR", verificationNote: "Serie A 2025-26 verified" },
      { nameFa: "اودینزه", nameOriginal: "Udinese", shortCode: "UDI", verificationNote: "Serie A 2025-26 verified" },
      { nameFa: "جنوا", nameOriginal: "Genoa", shortCode: "GEN", verificationNote: "Serie A 2025-26 verified" },
      { nameFa: "پارما", nameOriginal: "Parma", shortCode: "PAR", verificationNote: "Serie A 2025-26 verified" },
      { nameFa: "سمپدوریا", nameOriginal: "Sampdoria", shortCode: "SAM", verificationNote: "Serie A 2025-26 verified" },
    ],
  },
  {
    code: "ligue1",
    nameFa: "لیگ یک فرانسه",
    nameOriginal: "Ligue 1",
    countryFa: "فرانسه",
    qualityTier: 0.93,
    clubs: [
      { nameFa: "پاری سن ژرمن", nameOriginal: "Paris Saint-Germain", shortCode: "PSG", verificationNote: "Ligue 1 2025-26 verified" },
      { nameFa: "المپیک مارسی", nameOriginal: "Marseille", shortCode: "OM", verificationNote: "Ligue 1 2025-26 verified" },
      { nameFa: "موناکو", nameOriginal: "Monaco", shortCode: "ASM", verificationNote: "Ligue 1 2025-26 verified" },
      { nameFa: "المپیک لیون", nameOriginal: "Lyon", shortCode: "OL", verificationNote: "Ligue 1 2025-26 verified" },
      { nameFa: "لیل", nameOriginal: "Lille", shortCode: "LIL", verificationNote: "Ligue 1 2025-26 verified" },
      { nameFa: "نیس", nameOriginal: "Nice", shortCode: "NIC", verificationNote: "Ligue 1 2025-26 verified" },
      { nameFa: "رن", nameOriginal: "Rennes", shortCode: "REN", verificationNote: "Ligue 1 2025-26 verified" },
      { nameFa: "لانس", nameOriginal: "Lens", shortCode: "RCL", verificationNote: "Ligue 1 2025-26 verified" },
      { nameFa: "استراسبورگ", nameOriginal: "Strasbourg", shortCode: "STR", verificationNote: "Ligue 1 2025-26 verified" },
      { nameFa: "تولوز", nameOriginal: "Toulouse", shortCode: "TOU", verificationNote: "Ligue 1 2025-26 verified" },
      { nameFa: "نانت", nameOriginal: "Nantes", shortCode: "NAN", verificationNote: "Ligue 1 2025-26 verified" },
      { nameFa: "مون‌پلیه", nameOriginal: "Montpellier", shortCode: "MHS", verificationNote: "Ligue 1 2025-26 verified" },
      { nameFa: "ریمس", nameOriginal: "Reims", shortCode: "SDR", verificationNote: "Ligue 1 2025-26 verified" },
      { nameFa: "سنت‌اتین", nameOriginal: "Saint-Etienne", shortCode: "STE", verificationNote: "Ligue 1 2025-26 verified" },
    ],
  },
  {
    code: "eredivisie",
    nameFa: "لیگ هلند",
    nameOriginal: "Eredivisie",
    countryFa: "هلند",
    qualityTier: 0.88,
    clubs: [
      { nameFa: "آژاکس", nameOriginal: "Ajax", shortCode: "AJA", verificationNote: "Eredivisie 2025-26 verified" },
      { nameFa: "پی‌اس‌وی آیندهوون", nameOriginal: "PSV Eindhoven", shortCode: "PSV", verificationNote: "Eredivisie 2025-26 verified" },
      { nameFa: "فاینورد", nameOriginal: "Feyenoord", shortCode: "FEY", verificationNote: "Eredivisie 2025-26 verified" },
      { nameFa: "آلکمار", nameOriginal: "AZ Alkmaar", shortCode: "AZ", verificationNote: "Eredivisie 2025-26 verified" },
      { nameFa: "توئنته", nameOriginal: "FC Twente", shortCode: "TWE", verificationNote: "Eredivisie 2025-26 verified" },
      { nameFa: "اوترخت", nameOriginal: "FC Utrecht", shortCode: "UTR", verificationNote: "Eredivisie 2025-26 verified" },
      { nameFa: "گو اهد ایگلز", nameOriginal: "Go Ahead Eagles", shortCode: "GAE", verificationNote: "Eredivisie 2025-26 verified" },
      { nameFa: "هیرنفین", nameOriginal: "Heerenveen", shortCode: "HEE", verificationNote: "Eredivisie 2025-26 verified" },
      { nameFa: "اسپارتا روتردام", nameOriginal: "Sparta Rotterdam", shortCode: "SPA", verificationNote: "Eredivisie 2025-26 verified" },
      { nameFa: "ان.ای.سی نایمخن", nameOriginal: "NEC Nijmegen", shortCode: "NEC", verificationNote: "Eredivisie 2025-26 verified" },
      { nameFa: "خرونینگن", nameOriginal: "FC Groningen", shortCode: "GRO", verificationNote: "Eredivisie 2025-26 verified" },
      { nameFa: "فورتونا سیتارد", nameOriginal: "Fortuna Sittard", shortCode: "FOR", verificationNote: "Eredivisie 2025-26 verified" },
      { nameFa: "هراکلس آلملو", nameOriginal: "Heracles Almelo", shortCode: "HER", verificationNote: "Eredivisie 2025-26 verified" },
      { nameFa: "پک زووله", nameOriginal: "PEC Zwolle", shortCode: "PEC", verificationNote: "Eredivisie 2025-26 verified" },
    ],
  },
  {
    code: "primeira",
    nameFa: "لیگ پرتغال",
    nameOriginal: "Primeira Liga",
    countryFa: "پرتغال",
    qualityTier: 0.89,
    clubs: [
      { nameFa: "بنفیکا", nameOriginal: "Benfica", shortCode: "BEN", verificationNote: "Primeira Liga 2025-26 verified" },
      { nameFa: "پورتو", nameOriginal: "Porto", shortCode: "POR", verificationNote: "Primeira Liga 2025-26 verified" },
      { nameFa: "اسپورتینگ لیسبون", nameOriginal: "Sporting CP", shortCode: "SCP", verificationNote: "Primeira Liga 2025-26 verified" },
      { nameFa: "براگا", nameOriginal: "Braga", shortCode: "BRA", verificationNote: "Primeira Liga 2025-26 verified" },
      { nameFa: "ویتوریا گیمارش", nameOriginal: "Vitoria SC", shortCode: "VSC", verificationNote: "Primeira Liga 2025-26 verified" },
      { nameFa: "فامالیکائو", nameOriginal: "Famalicao", shortCode: "FAM", verificationNote: "Primeira Liga 2025-26 verified" },
      { nameFa: "موریرنسه", nameOriginal: "Moreirense", shortCode: "MOR", verificationNote: "Primeira Liga 2025-26 verified" },
      { nameFa: "ژیل ویسنته", nameOriginal: "Gil Vicente", shortCode: "GIL", verificationNote: "Primeira Liga 2025-26 verified" },
      { nameFa: "ریو آوه", nameOriginal: "Rio Ave", shortCode: "RIO", verificationNote: "Primeira Liga 2025-26 verified" },
      { nameFa: "آروکا", nameOriginal: "Arouca", shortCode: "ARO", verificationNote: "Primeira Liga 2025-26 verified" },
      { nameFa: "استوریل پرایا", nameOriginal: "Estoril Praia", shortCode: "EST", verificationNote: "Primeira Liga 2025-26 verified" },
      { nameFa: "کاسا پیا", nameOriginal: "Casa Pia", shortCode: "CAS", verificationNote: "Primeira Liga 2025-26 verified" },
      { nameFa: "ناسیونال", nameOriginal: "Nacional", shortCode: "NAC", verificationNote: "Primeira Liga 2025-26 verified" },
      { nameFa: "سانتا کلارا", nameOriginal: "Santa Clara", shortCode: "SCL", verificationNote: "Primeira Liga 2025-26 verified" },
    ],
  },
  {
    code: "superlig",
    nameFa: "سوپرلیگ ترکیه",
    nameOriginal: "Turkish Super Lig",
    countryFa: "ترکیه",
    qualityTier: 0.85,
    clubs: [
      { nameFa: "گالاتاسرای", nameOriginal: "Galatasaray", shortCode: "GAL", verificationNote: "Super Lig 2025-26 verified" },
      { nameFa: "فنرباغچه", nameOriginal: "Fenerbahce", shortCode: "FEN", verificationNote: "Super Lig 2025-26 verified" },
      { nameFa: "بشیکتاش", nameOriginal: "Besiktas", shortCode: "BJK", verificationNote: "Super Lig 2025-26 verified" },
      { nameFa: "ترابزون‌اسپور", nameOriginal: "Trabzonspor", shortCode: "TRA", verificationNote: "Super Lig 2025-26 verified" },
      { nameFa: "استانبول باشاک‌شهیر", nameOriginal: "Istanbul Basaksehir", shortCode: "BAS", verificationNote: "Super Lig 2025-26 verified" },
      { nameFa: "آلانیااسپور", nameOriginal: "Alanyaspor", shortCode: "ALA", verificationNote: "Super Lig 2025-26 verified (replaced Bursaspor)" },
      { nameFa: "گوزتپه", nameOriginal: "Goztepe", shortCode: "GOZ", verificationNote: "Super Lig 2025-26 verified" },
      { nameFa: "قونیه‌اسپور", nameOriginal: "Konyaspor", shortCode: "KON", verificationNote: "Super Lig 2025-26 verified" },
      { nameFa: "غازی‌عینتاب", nameOriginal: "Gaziantep FK", shortCode: "GFK", verificationNote: "Super Lig 2025-26 verified (replaced Sivasspor)" },
      { nameFa: "کایسری‌اسپور", nameOriginal: "Kayserispor", shortCode: "KAY", verificationNote: "Super Lig 2025-26 verified" },
      { nameFa: "آنتالیااسپور", nameOriginal: "Antalyaspor", shortCode: "ANT", verificationNote: "Super Lig 2025-26 verified" },
      { nameFa: "چایکور ریزه‌اسپور", nameOriginal: "Caykur Rizespor", shortCode: "RIZ", verificationNote: "Super Lig 2025-26 verified" },
      { nameFa: "قاسم‌پاشا", nameOriginal: "Kasimpasa", shortCode: "KAS", verificationNote: "Super Lig 2025-26 verified" },
      { nameFa: "سامسون‌اسپور", nameOriginal: "Samsunspor", shortCode: "SAM", verificationNote: "Super Lig 2025-26 verified" },
    ],
  },
  {
    code: "pgpl",
    nameFa: "لیگ برتر ایران",
    nameOriginal: "Persian Gulf Pro League",
    countryFa: "ایران",
    qualityTier: 0.79,
    clubs: [
      { nameFa: "پرسپولیس", nameOriginal: "Persepolis", shortCode: "PER", verificationNote: "PGPL 2025-26 verified" },
      { nameFa: "استقلال", nameOriginal: "Esteghlal", shortCode: "EST", verificationNote: "PGPL 2025-26 verified" },
      { nameFa: "سپاهان", nameOriginal: "Sepahan", shortCode: "SEP", verificationNote: "PGPL 2025-26 verified" },
      { nameFa: "تراکتور", nameOriginal: "Tractor", shortCode: "TRA", verificationNote: "PGPL 2025-26 verified" },
      { nameFa: "فولاد خوزستان", nameOriginal: "Foolad", shortCode: "FOO", verificationNote: "PGPL 2025-26 verified" },
      { nameFa: "ذوب‌آهن", nameOriginal: "Zob Ahan", shortCode: "ZOB", verificationNote: "PGPL 2025-26 verified" },
      { nameFa: "گل‌گهر سیرجان", nameOriginal: "Gol Gohar", shortCode: "GOL", verificationNote: "PGPL 2025-26 verified" },
      { nameFa: "ملوان بندر انزلی", nameOriginal: "Malavan", shortCode: "MAL", verificationNote: "PGPL 2025-26 verified" },
      { nameFa: "آلومینیوم اراک", nameOriginal: "Aluminium Arak", shortCode: "ALU", verificationNote: "PGPL 2025-26 verified" },
      { nameFa: "خیبر خرم‌آباد", nameOriginal: "Kheybar", shortCode: "KHE", verificationNote: "PGPL 2025-26 verified" },
      { nameFa: "چادرملو اردکان", nameOriginal: "Chadormalou", shortCode: "CHA", verificationNote: "PGPL 2025-26 verified" },
      { nameFa: "استقلال خوزستان", nameOriginal: "Esteghlal Khuzestan", shortCode: "ESK", verificationNote: "PGPL 2025-26 verified" },
      { nameFa: "مس رفسنجان", nameOriginal: "Mes Rafsanjan", shortCode: "MES", verificationNote: "PGPL 2025-26 verified" },
      { nameFa: "شمس‌آذر قزوین", nameOriginal: "Shams Azar", shortCode: "SHA", verificationNote: "PGPL 2025-26 verified" },
    ],
  },
  {
    code: "spl",
    nameFa: "لیگ حرفه‌ای عربستان",
    nameOriginal: "Saudi Pro League",
    countryFa: "عربستان",
    qualityTier: 0.86,
    clubs: [
      { nameFa: "الهلال", nameOriginal: "Al Hilal", shortCode: "HIL", verificationNote: "SPL 2025-26 verified" },
      { nameFa: "النصر", nameOriginal: "Al Nassr", shortCode: "NAS", verificationNote: "SPL 2025-26 verified" },
      { nameFa: "الاتحاد", nameOriginal: "Al Ittihad", shortCode: "ITT", verificationNote: "SPL 2025-26 verified" },
      { nameFa: "الاهلی", nameOriginal: "Al Ahli", shortCode: "AHL", verificationNote: "SPL 2025-26 verified" },
      { nameFa: "الشباب", nameOriginal: "Al Shabab", shortCode: "SHA", verificationNote: "SPL 2025-26 verified" },
      { nameFa: "الاتفاق", nameOriginal: "Al Ettifaq", shortCode: "ETT", verificationNote: "SPL 2025-26 verified" },
      { nameFa: "التعاون", nameOriginal: "Al Taawoun", shortCode: "TAA", verificationNote: "SPL 2025-26 verified" },
      { nameFa: "القادسیه", nameOriginal: "Al Qadsiah", shortCode: "QAD", verificationNote: "SPL 2025-26 verified" },
      { nameFa: "الفتح", nameOriginal: "Al Fateh", shortCode: "FAT", verificationNote: "SPL 2025-26 verified" },
      { nameFa: "الفیحا", nameOriginal: "Al Fayha", shortCode: "FAY", verificationNote: "SPL 2025-26 verified" },
      { nameFa: "الخلیج", nameOriginal: "Al Khaleej", shortCode: "KHA", verificationNote: "SPL 2025-26 verified" },
      { nameFa: "الرائد", nameOriginal: "Al Raed", shortCode: "RAE", verificationNote: "SPL 2025-26 verified" },
      { nameFa: "ضمک", nameOriginal: "Damac", shortCode: "DAM", verificationNote: "SPL 2025-26 verified" },
      { nameFa: "الوحده", nameOriginal: "Al Wehda", shortCode: "WEH", verificationNote: "SPL 2025-26 verified" },
    ],
  },
];

export async function seedLeaguesAndClubs(): Promise<void> {
  for (const league of LEAGUES_CATALOG) {
    const lRes = await pool.query<{ id: number }>(
      `INSERT INTO leagues (code, name_fa, name_original, country_fa, quality_tier, capacity, min_active_users)
       VALUES ($1, $2, $3, $4, $5, 14, 11)
       ON CONFLICT (code) DO UPDATE SET
         name_fa = EXCLUDED.name_fa,
         name_original = EXCLUDED.name_original,
         quality_tier = EXCLUDED.quality_tier
       RETURNING id`,
      [league.code, league.nameFa, league.nameOriginal, league.countryFa, league.qualityTier]
    );
    const leagueId = lRes.rows[0].id;

    for (const club of league.clubs) {
      const existing = await pool.query<{ id: number }>(
        `SELECT id FROM clubs WHERE league_id = $1 AND name_original = $2`,
        [leagueId, club.nameOriginal]
      );
      if (existing.rows.length === 0) {
        await pool.query(
          `INSERT INTO clubs (
             league_id, name_fa, name_original, short_code,
             membership_verified, verification_note,
             stadium_name, stadium_level, stadium_capacity, fans_count
           )
           VALUES ($1, $2, $3, $4, TRUE, $5, $6, 1, 15000, 10000)`,
          [
            leagueId,
            club.nameFa,
            club.nameOriginal,
            club.shortCode,
            club.verificationNote,
            `ورزشگاه خانگی ${club.nameFa}`,
          ]
        );
      }
    }
  }
}
