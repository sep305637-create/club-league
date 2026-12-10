package com.example.util

import java.util.Calendar
import java.util.TimeZone

object JalaliCalendar {
  private val persianDigits = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
  private val monthNames =
    listOf(
      "فروردین",
      "اردیبهشت",
      "خرداد",
      "تیر",
      "مرداد",
      "شهریور",
      "مهر",
      "آبان",
      "آذر",
      "دی",
      "بهمن",
      "اسفند",
    )

  fun toPersianDigits(input: String): String {
    val sb = StringBuilder(input.length)
    for (ch in input) {
      if (ch in '0'..'9') {
        sb.append(persianDigits[ch - '0'])
      } else {
        sb.append(ch)
      }
    }
    return sb.toString()
  }

  fun toEnglishDigits(input: String): String {
    val sb = StringBuilder(input.length)
    for (ch in input) {
      when (ch) {
        in '۰'..'۹' -> sb.append((ch - '۰').toString())
        in '٠'..'٩' -> sb.append((ch - '٠').toString())
        else -> sb.append(ch)
      }
    }
    return sb.toString()
  }

  fun gregorianToJalali(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
    val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
    val gy2 = if (gm > 2) gy + 1 else gy
    var days =
      355666 +
        365 * gy +
        (gy2 + 3) / 4 -
        (gy2 + 99) / 100 +
        (gy2 + 399) / 400 +
        gd +
        gdm[gm - 1]
    var jy = -1595 + 33 * (days / 12053)
    days %= 12053
    jy += 4 * (days / 1461)
    days %= 1461
    if (days > 365) {
      jy += (days - 1) / 365
      days = (days - 1) % 365
    }
    val jm = if (days < 186) 1 + days / 31 else 7 + (days - 186) / 30
    val jd = 1 + if (days < 186) days % 31 else (days - 186) % 30
    return Triple(jy, jm, jd)
  }

  fun formatJalaliSlash(timeMs: Long): String {
    val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Tehran")).apply {
      timeInMillis = timeMs
    }
    val (jy, jm, jd) =
      gregorianToJalali(
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1,
        cal.get(Calendar.DAY_OF_MONTH),
      )
    return toPersianDigits(String.format("%04d/%02d/%02d", jy, jm, jd))
  }

  fun todayJalaliSlash(): String = formatJalaliSlash(System.currentTimeMillis())

  fun todayJalaliPretty(): String {
    val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Tehran"))
    val (jy, jm, jd) =
      gregorianToJalali(
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1,
        cal.get(Calendar.DAY_OF_MONTH),
      )
    val weekday =
      when (cal.get(Calendar.DAY_OF_WEEK)) {
        Calendar.SATURDAY -> "شنبه"
        Calendar.SUNDAY -> "یکشنبه"
        Calendar.MONDAY -> "دوشنبه"
        Calendar.TUESDAY -> "سه‌شنبه"
        Calendar.WEDNESDAY -> "چهارشنبه"
        Calendar.THURSDAY -> "پنجشنبه"
        else -> "جمعه"
      }
    return "$weekday ${toPersianDigits(jd.toString())} ${monthNames[jm - 1]} ${toPersianDigits(jy.toString())}"
  }

  fun iranTimeNow(): String {
    val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Tehran"))
    return toPersianDigits(
      String.format("%02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
    )
  }
}
