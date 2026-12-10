package com.example.data.model

enum class CoachSpecialty(
  val key: String,
  val titleFa: String,
  val descriptionFa: String,
) {
  OFFENSIVE("offensive", "مربی هجومی", "تقویت تخصصی شوت، پاس و دریبل"),
  DEFENSIVE("defensive", "مربی دفاعی", "تقویت تخصصی دفاع، تکل و جای‌گیری"),
  FITNESS("fitness", "مربی بدنساز", "تقویت تخصصی سرعت، قدرت بدنی و استقامت"),
  GOALKEEPING("goalkeeping", "مربی دروازه‌بان", "تقویت تخصصی واکنش و مهار دروازه‌بانی"),
  YOUTH("youth", "مربی جوانان", "پرورش سریع‌تر بازیکنان مستعد و زیر ۲۳ سال");

  companion object {
    fun fromKey(key: String?): CoachSpecialty = entries.firstOrNull { it.key == key } ?: OFFENSIVE
  }
}

data class FixedCoachSpec(
  val id: String,
  val nameFa: String,
  val nationalityFa: String,
  val isIranian: Boolean,
  val ovr: Int,
  val priceCoin: Long,
  val priceDiamond: Int,
  val specialty: CoachSpecialty,
  val qualityTier: String,
) {
  val nationalityType: String get() = if (isIranian) "iranian" else "foreign"
  val currencySummaryFa: String
    get() = if (priceDiamond > 0) "$priceDiamond الماس" else "$priceCoin FC Coin"
}

data class TrainingClubLevelSpec(
  val level: Int,
  val titleFa: String,
  val maxPlayersPerSession: Int,
  val maxAttributesPerPlayer: Int,
  val baseCostPerAttribute: Long,
  val efficiencyMultiplier: Double,
  val upgradeCostCoin: Long,
  val upgradeCostDiamond: Int,
  val facilitiesNoteFa: String,
)

enum class TrainingProgram(
  val key: String,
  val titleFa: String,
  val descriptionFa: String,
  val efficiencyMultiplier: Double,
  val costMultiplier: Double,
  val energyCost: Int,
) {
  FINISHING_DRILL(
    "finishing_drill",
    "تمرین تاکتیکی یک‌سوم هجومی",
    "تمرکز بالا و فشار هدفمند (مستقل از ویژگی انتخابی شما)",
    efficiencyMultiplier = 1.12,
    costMultiplier = 1.15,
    energyCost = 6,
  ),
  TACTICAL_VISION(
    "tactical_vision",
    "کمپ فنی و خوانش بازی",
    "رشد متعادل با حفظ آمادگی بدنی مناسب",
    efficiencyMultiplier = 1.06,
    costMultiplier = 1.05,
    energyCost = 5,
  ),
  PHYSICAL_CAMP(
    "physical_camp",
    "تمرین پرفشار استقامتی",
    "بازده بالا با مصرف انرژی بیشتر (انتخاب ویژگی آزاد)",
    efficiencyMultiplier = 1.18,
    costMultiplier = 1.22,
    energyCost = 8,
  ),
  TECHNICAL_LAB(
    "technical_lab",
    "آکادمی تکنیک و دقت فردی",
    "تقویت دقیق ویژگی‌های انتخابی با کیفیت بالا",
    efficiencyMultiplier = 1.14,
    costMultiplier = 1.16,
    energyCost = 6,
  ),
  RECOVERY_LIGHT(
    "recovery_light",
    "تمرین سبک و ریکاوری",
    "خستگی بسیار کم، مناسب هفته‌های فشرده مسابقات",
    efficiencyMultiplier = 0.85,
    costMultiplier = 0.85,
    energyCost = 2,
  );

  companion object {
    fun fromKey(key: String?): TrainingProgram = entries.firstOrNull { it.key == key } ?: TACTICAL_VISION
  }
}

object CoachesCatalog {
  val FIXED_COACHES: List<FixedCoachSpec> = listOf(
    FixedCoachSpec("coach_01", "آرش نیک‌پی", "ایرانی", true, 52, 8000L, 0, CoachSpecialty.OFFENSIVE, "low"),
    FixedCoachSpec("coach_02", "میلاد فرهمند", "ایرانی", true, 58, 12000L, 0, CoachSpecialty.DEFENSIVE, "low"),
    FixedCoachSpec("coach_03", "سهراب کیانی", "ایرانی", true, 63, 18000L, 0, CoachSpecialty.FITNESS, "basic"),
    FixedCoachSpec("coach_04", "امیرسام راد", "ایرانی", true, 68, 25000L, 0, CoachSpecialty.GOALKEEPING, "basic"),
    FixedCoachSpec("coach_05", "فرهاد مهرگان", "ایرانی", true, 73, 35000L, 0, CoachSpecialty.YOUTH, "standard"),
    FixedCoachSpec("coach_06", "دانیل کراوس", "آلمانی", false, 77, 45000L, 0, CoachSpecialty.OFFENSIVE, "standard"),
    FixedCoachSpec("coach_07", "لوکا مارتینی", "ایتالیایی", false, 81, 60000L, 0, CoachSpecialty.DEFENSIVE, "high"),
    FixedCoachSpec("coach_08", "آندره سیلوا", "پرتغالی", false, 84, 75000L, 0, CoachSpecialty.FITNESS, "high"),
    FixedCoachSpec("coach_09", "الکساندر پتروف", "صربستانی", false, 87, 90000L, 0, CoachSpecialty.OFFENSIVE, "high"),
    FixedCoachSpec("coach_10", "ماتیاس وبر", "اتریشی", false, 90, 120000L, 0, CoachSpecialty.DEFENSIVE, "elite"),
    FixedCoachSpec("coach_11", "ژولین مورو", "فرانسوی", false, 93, 0L, 150, CoachSpecialty.YOUTH, "elite"),
    FixedCoachSpec("coach_12", "ادواردو والنسیا", "اسپانیایی", false, 96, 0L, 250, CoachSpecialty.OFFENSIVE, "elite"),
  )

  fun findById(id: String?): FixedCoachSpec? = FIXED_COACHES.firstOrNull { it.id == id }

  val TRAINING_CLUB_LEVELS: List<TrainingClubLevelSpec> = listOf(
    TrainingClubLevelSpec(1, "سطح ۱ - کمپ پایه", 3, 2, 140L, 1.00, 0L, 0, "زمین تمرین استاندارد، حداکثر ۳ بازیکن و ۲ ویژگی"),
    TrainingClubLevelSpec(2, "سطح ۲ - مجموعه مجهز", 5, 3, 190L, 1.18, 4500L, 0, "سالن بدنسازی پیشرفته، ۵ بازیکن و ۳ ویژگی"),
    TrainingClubLevelSpec(3, "سطح ۳ - آکادمی حرفه‌ای", 7, 4, 250L, 1.36, 12000L, 0, "آنالیز ویدئویی و ریکاوری، ۷ بازیکن و ۴ ویژگی"),
    TrainingClubLevelSpec(4, "سطح ۴ - کمپ مدرن قاره‌ای", 10, 5, 320L, 1.55, 28000L, 0, "تجهیزات بیومکانیک و سنسور، ۱۰ بازیکن و ۵ ویژگی"),
    TrainingClubLevelSpec(5, "سطح ۵ - ابرکمپ نخبگان", 15, 6, 410L, 1.82, 15000L, 45, "کامل‌ترین مرکز ورزشی (نیازمند الماس کمیاب)، ۱۵ بازیکن و ۶ ویژگی"),
  )

  fun levelSpec(level: Int): TrainingClubLevelSpec =
    TRAINING_CLUB_LEVELS.firstOrNull { it.level == level.coerceIn(1, 5) } ?: TRAINING_CLUB_LEVELS.first()
}
