package com.example.data.model

import com.example.util.JalaliCalendar
import java.security.MessageDigest
import kotlin.math.abs

data class UsernameValidationResult(
  val isValid: Boolean,
  val cleanDisplayName: String,
  val normalizedKey: String,
  val reservationDocId: String,
  val errorMessageFa: String? = null,
)

object PersianIdentityValidator {

  private val reservedClubKeys: Set<String> by lazy {
    LeaguesCatalog.LEAGUES
      .flatMap { it.clubs }
      .flatMap { listOf(it.nameFa, it.nameOriginal) }
      .map { canonicalKey(it) }
      .filter { it.isNotBlank() }
      .toSet()
  }

  private fun isPersianLetterChar(ch: Char): Boolean =
    ch in '\u0621'..'\u064a' ||
      ch == '\u067e' ||
      ch == '\u0686' ||
      ch == '\u0698' ||
      ch == '\u06a9' ||
      ch == '\u06af' ||
      ch == '\u06cc' ||
      ch == '\u0622' ||
      ch == '\u0623' ||
      ch == '\u0625' ||
      ch == '\u0624' ||
      ch == '\u0626' ||
      ch == '\u0629' ||
      ch == '\u0649'

  private fun isPersianDigitChar(ch: Char): Boolean = ch in '۰'..'۹'

  private fun isSpacingChar(ch: Char): Boolean = ch == ' ' || ch == '\u200c'

  fun standardizeChars(input: String): String {
    val sb = StringBuilder(input.length)
    for (raw in input) {
      val ch = when (raw) {
        'ي', 'ى', '\u0626' -> 'ی'
        'ك' -> 'ک'
        'ة', 'ۀ' -> 'ه'
        'ؤ' -> 'و'
        'أ', 'إ', 'ٱ' -> 'ا'
        in '٠'..'٩' -> ('۰'.code + (raw.code - '٠'.code)).toChar()
        in '0'..'9' -> ('۰'.code + (raw.code - '0'.code)).toChar()
        '\u0640', '\u200d' -> continue
        in '\u064b'..'\u065f', '\u0670' -> continue
        else -> raw
      }
      sb.append(ch)
    }
    return sb.toString()
  }

  fun canonicalKey(input: String): String {
    val std = standardizeChars(input).lowercase()
    val sb = StringBuilder(std.length)
    for (ch in std) {
      if (isPersianLetterChar(ch) || isPersianDigitChar(ch) || ch in 'a'..'z' || ch in '0'..'9') {
        sb.append(ch)
      }
    }
    return sb.toString()
  }

  fun reservationDocIdForKey(normalizedKey: String): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(normalizedKey.toByteArray(Charsets.UTF_8))
    val hex = digest.joinToString("") { "%02x".format(it) }.take(24)
    return "un_$hex"
  }

  fun validatePersianUsername(raw: String): UsernameValidationResult {
    val trimmed = raw.trim().replace("\\s+".toRegex(), " ")
    if (trimmed.length < 2) {
      return UsernameValidationResult(false, trimmed, "", "", "نام کاربری باید حداقل ۲ کاراکتر باشد.")
    }
    if (trimmed.length > 30) {
      return UsernameValidationResult(false, trimmed, "", "", "نام کاربری نباید بیشتر از ۳۰ کاراکتر باشد.")
    }
    if (trimmed.any { it in 'a'..'z' || it in 'A'..'Z' }) {
      return UsernameValidationResult(false, trimmed, "", "", "استفاده از حروف انگلیسی در نام کاربری مجاز نیست؛ لطفاً نام فارسی انتخاب کنید.")
    }
    val standardized = standardizeChars(trimmed).trim()
    val invalidChar = standardized.firstOrNull { ch ->
      !isPersianLetterChar(ch) && !isPersianDigitChar(ch) && !isSpacingChar(ch)
    }
    if (invalidChar != null) {
      return UsernameValidationResult(
        false,
        standardized,
        "",
        "",
        "نام کاربری فقط باید شامل حروف فارسی و در صورت نیاز ارقام فارسی باشد.",
      )
    }
    val persianLetterCount = standardized.count { isPersianLetterChar(it) }
    if (persianLetterCount < 2) {
      return UsernameValidationResult(
        false,
        standardized,
        "",
        "",
        "نام کاربری باید حداقل دارای ۲ حرف فارسی باشد.",
      )
    }
    if (GameDomainLogic.containsProfanity(standardized)) {
      return UsernameValidationResult(false, standardized, "", "", "استفاده از واژه‌های نامناسب در نام کاربری مجاز نیست.")
    }
    val key = canonicalKey(standardized)
    if (key.isBlank()) {
      return UsernameValidationResult(false, standardized, "", "", "نام کاربری معتبر نیست.")
    }
    if (key in reservedClubKeys) {
      return UsernameValidationResult(
        false,
        standardized,
        key,
        "",
        "امکان انتخاب نام باشگاه‌های رسمی بازی به‌عنوان نام کاربری وجود ندارد.",
      )
    }
    val docId = reservationDocIdForKey(key)
    return UsernameValidationResult(
      isValid = true,
      cleanDisplayName = standardized,
      normalizedKey = key,
      reservationDocId = docId,
      errorMessageFa = null,
    )
  }

  fun isValidPermanentPublicId(id: String?): Boolean {
    if (id.isNullOrBlank()) return false
    return id.matches("^CL-[0-9]{6}$".toRegex())
  }

  fun generateCandidatePublicId(uid: String, attempt: Int = 0): String {
    val seed = "${uid}_$attempt".toByteArray(Charsets.UTF_8)
    val digest = MessageDigest.getInstance("SHA-256").digest(seed)
    val raw = ((digest[0].toInt() and 0xFF) shl 24) or
      ((digest[1].toInt() and 0xFF) shl 16) or
      ((digest[2].toInt() and 0xFF) shl 8) or
      (digest[3].toInt() and 0xFF)
    val num = (abs(raw) % 900_000) + 100_000
    return "CL-$num"
  }

  fun generateUniqueTempPersianName(uid: String, attempt: Int = 0): String {
    val digest = MessageDigest.getInstance("SHA-256").digest("tmp_${uid}_$attempt".toByteArray(Charsets.UTF_8))
    val num = (((digest[0].toInt() and 0x7F) shl 16) or ((digest[1].toInt() and 0xFF) shl 8) or (digest[2].toInt() and 0xFF)) % 900_000 + 100_000
    val persianDigits = JalaliCalendar.toPersianDigits(num.toString())
    return "مربی $persianDigits"
  }

  fun normalizePublicIdQuery(query: String): String {
    val eng = JalaliCalendar.toEnglishDigits(query).trim().uppercase()
    if (eng.matches("^[0-9]{6}$".toRegex())) return "CL-$eng"
    return eng
  }
}
