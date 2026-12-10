package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.data.model.SuperCupBracketNode
import com.example.data.model.SuperCupBracketState
import com.example.data.model.SuperCupEngine
import java.io.File
import java.io.FileOutputStream

object BracketPdfExporter {
  data class ExportResult(
    val cacheFile: File,
    val savedToDownloads: Boolean,
  )

  fun exportSuperCupBracketPdf(
    context: Context,
    bracket: SuperCupBracketState,
  ): Result<ExportResult> =
    runCatching {
      val doc = PdfDocument()
      val pageWidth = 842
      val pageHeight = 595
      val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
      val page = doc.startPage(pageInfo)
      val canvas = page.canvas

      val bgPaint = Paint().apply { color = Color.parseColor("#FAF7EE") }
      canvas.drawRect(0f, 0f, pageWidth.toFloat(), pageHeight.toFloat(), bgPaint)

      val headerPaint = Paint().apply { color = Color.parseColor("#0D4B2B") }
      canvas.drawRect(0f, 0f, pageWidth.toFloat(), 66f, headerPaint)

      val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 20f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
      }
      val subTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFE082")
        textSize = 12f
        textAlign = Paint.Align.CENTER
      }
      canvas.drawText(
        "سوپرکاپ کلاب لیگ — براکت مرحله حذفی و جدول نهایی",
        pageWidth / 2f,
        30f,
        titlePaint,
      )
      canvas.drawText(
        "${bracket.currentStageTitleFa} • تاریخ: ${JalaliCalendar.todayJalaliSlash()} • ساعت برگزاری: ${SuperCupEngine.KNOCKOUT_KICKOFF_IRST} ایران",
        pageWidth / 2f,
        52f,
        subTitlePaint,
      )

      val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#90A4AE")
        strokeWidth = 2.4f
        style = Paint.Style.STROKE
      }
      val goldLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#D4AF37")
        strokeWidth = 3f
        style = Paint.Style.STROKE
      }

      val qfNodes = bracket.qfNodes
      val sfNodes = bracket.sfNodes
      val finNode = bracket.finalNode

      val cardW = 148f
      val cardH = 68f
      val qfLeftX = 28f
      val sfLeftX = 196f
      val finX = (pageWidth - 166f) / 2f
      val sfRightX = pageWidth - 196f - cardW
      val qfRightX = pageWidth - 28f - cardW

      val qfTopY = 104f
      val qfBotY = 236f
      val sfMidY = (qfTopY + qfBotY) / 2f
      val finY = sfMidY - 12f

      val qf1Rect = RectF(qfLeftX, qfTopY, qfLeftX + cardW, qfTopY + cardH)
      val qf2Rect = RectF(qfLeftX, qfBotY, qfLeftX + cardW, qfBotY + cardH)
      val sf1Rect = RectF(sfLeftX, sfMidY, sfLeftX + cardW, sfMidY + cardH)

      val qf3Rect = RectF(qfRightX, qfTopY, qfRightX + cardW, qfTopY + cardH)
      val qf4Rect = RectF(qfRightX, qfBotY, qfRightX + cardW, qfBotY + cardH)
      val sf2Rect = RectF(sfRightX, sfMidY, sfRightX + cardW, sfMidY + cardH)

      val finRect = RectF(finX, finY, finX + 166f, finY + 92f)

      // Connectors left -> center
      canvas.drawLine(qf1Rect.right, qf1Rect.centerY(), sf1Rect.left - 8f, qf1Rect.centerY(), linePaint)
      canvas.drawLine(qf2Rect.right, qf2Rect.centerY(), sf1Rect.left - 8f, qf2Rect.centerY(), linePaint)
      canvas.drawLine(sf1Rect.left - 8f, qf1Rect.centerY(), sf1Rect.left - 8f, qf2Rect.centerY(), linePaint)
      canvas.drawLine(sf1Rect.left - 8f, sf1Rect.centerY(), sf1Rect.left, sf1Rect.centerY(), linePaint)
      canvas.drawLine(sf1Rect.right, sf1Rect.centerY(), finRect.left, finRect.centerY(), goldLinePaint)

      // Connectors right -> center
      canvas.drawLine(qf3Rect.left, qf3Rect.centerY(), sf2Rect.right + 8f, qf3Rect.centerY(), linePaint)
      canvas.drawLine(qf4Rect.left, qf4Rect.centerY(), sf2Rect.right + 8f, qf4Rect.centerY(), linePaint)
      canvas.drawLine(sf2Rect.right + 8f, qf3Rect.centerY(), sf2Rect.right + 8f, qf4Rect.centerY(), linePaint)
      canvas.drawLine(sf2Rect.right + 8f, sf2Rect.centerY(), sf2Rect.right, sf2Rect.centerY(), linePaint)
      canvas.drawLine(sf2Rect.left, sf2Rect.centerY(), finRect.right, finRect.centerY(), goldLinePaint)

      drawPdfMatchBox(canvas, qf1Rect, "یک‌چهارم ۱", qfNodes.getOrNull(0), isFinal = false)
      drawPdfMatchBox(canvas, qf2Rect, "یک‌چهارم ۲", qfNodes.getOrNull(1), isFinal = false)
      drawPdfMatchBox(canvas, sf1Rect, "نیمه‌نهایی ۱", sfNodes.getOrNull(0), isFinal = false)
      drawPdfMatchBox(canvas, qf3Rect, "یک‌چهارم ۳", qfNodes.getOrNull(2), isFinal = false)
      drawPdfMatchBox(canvas, qf4Rect, "یک‌چهارم ۴", qfNodes.getOrNull(3), isFinal = false)
      drawPdfMatchBox(canvas, sf2Rect, "نیمه‌نهایی ۲", sfNodes.getOrNull(1), isFinal = false)
      drawPdfMatchBox(canvas, finRect, "فینال سوپرکاپ", finNode, isFinal = true)

      // Swiss Top 8 & Champion Summary Box at Bottom
      val summaryTop = 342f
      val summaryRect = RectF(28f, summaryTop, pageWidth - 28f, pageHeight - 24f)
      val boxBg = Paint().apply { color = Color.WHITE }
      val boxBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#D5CEC0")
        style = Paint.Style.STROKE
        strokeWidth = 1.5f
      }
      canvas.drawRoundRect(summaryRect, 14f, 14f, boxBg)
      canvas.drawRoundRect(summaryRect, 14f, 14f, boxBorder)

      val secTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0D4B2B")
        textSize = 13f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.RIGHT
      }
      val rowTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1D2420")
        textSize = 10.5f
        textAlign = Paint.Align.RIGHT
      }
      canvas.drawText(
        "۸ تیم برتر مرحله سوئیسی و جوایز رسمی سوپرکاپ",
        summaryRect.right - 14f,
        summaryTop + 22f,
        secTitlePaint,
      )
      bracket.swissStandings.take(8).forEachIndexed { idx, row ->
        val y = summaryTop + 44f + idx * 21f
        val text = "${JalaliCalendar.toPersianDigits((idx + 1).toString())}. ${row.club.nameFa} (${row.leagueNameFa}) — بازی: ${JalaliCalendar.toPersianDigits(row.played.toString())} | تفاضل: ${JalaliCalendar.toPersianDigits(row.gd.toString())} | امتیاز: ${JalaliCalendar.toPersianDigits(row.pts.toString())}"
        canvas.drawText(text, summaryRect.right - 16f, y, rowTextPaint)
      }

      val prizeLeftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#5D4000")
        textSize = 11f
        textAlign = Paint.Align.LEFT
      }
      val prizes = buildList {
        add("قهرمان: ۲۰۰٬۰۰۰ سکه + ۵۰ الماس (${bracket.champion?.nameFa ?: "نامشخص"})")
        add("نایب‌قهرمان: ۸۰٬۰۰۰ سکه + ۳۰ الماس (${bracket.runnerUp?.nameFa ?: "نامشخص"})")
        add("آقای گل: ۲۰٬۰۰۰ سکه + ۶ الماس (${bracket.topScorer?.player?.nameFa ?: "نامشخص"})")
        add("آقای پاس گل: ۱۰٬۰۰۰ سکه + ۳ الماس (${bracket.topAssist?.player?.nameFa ?: "نامشخص"})")
        add("پاداش برد/مساوی: ۱۰٬۰۰۰ / ۵٬۰۰۰ سکه")
      }
      prizes.forEachIndexed { idx, pLine ->
        canvas.drawText(pLine, summaryRect.left + 16f, summaryTop + 50f + idx * 26f, prizeLeftPaint)
      }

      doc.finishPage(page)

      val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
      val file = File(reportsDir, "supercup_bracket_${System.currentTimeMillis()}.pdf")
      FileOutputStream(file).use { out -> doc.writeTo(out) }
      doc.close()

      val savedDownloads = saveCopyToDownloads(context, file)
      ExportResult(cacheFile = file, savedToDownloads = savedDownloads)
    }

  private fun drawPdfMatchBox(
    canvas: android.graphics.Canvas,
    rect: RectF,
    label: String,
    node: SuperCupBracketNode?,
    isFinal: Boolean,
  ) {
    val isDone = node?.match?.status == "completed"
    val isLive = node?.match?.status == "in_progress"
    val fillColor = when {
      isFinal && isDone -> Color.parseColor("#FFF8E1")
      isDone -> Color.parseColor("#EAF7EF")
      isLive -> Color.parseColor("#FFF8E1")
      else -> Color.WHITE
    }
    val strokeColor = when {
      isFinal -> Color.parseColor("#D4AF37")
      isDone -> Color.parseColor("#248F52")
      isLive -> Color.parseColor("#D99B00")
      else -> Color.parseColor("#B0BEC5")
    }
    canvas.drawRoundRect(rect, 10f, 10f, Paint().apply { color = fillColor })
    canvas.drawRoundRect(
      rect,
      10f,
      10f,
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = strokeColor
        style = Paint.Style.STROKE
        strokeWidth = if (isFinal) 2.2f else 1.4f
      },
    )
    val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = strokeColor
      textSize = 9.5f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      textAlign = Paint.Align.CENTER
    }
    val teamPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#1D2420")
      textSize = 10.5f
      textAlign = Paint.Align.CENTER
    }
    val statusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#546E7A")
      textSize = 8.5f
      textAlign = Paint.Align.CENTER
    }
    val homeName = node?.homeClub?.nameFa ?: node?.match?.homeClubName ?: "نامشخص"
    val awayName = node?.awayClub?.nameFa ?: node?.match?.awayClubName ?: "نامشخص"
    val scoreTxt = if (node?.match?.homeScore != null && node.match.awayScore != null) {
      "${JalaliCalendar.toPersianDigits(node.match.homeScore.toString())} - ${JalaliCalendar.toPersianDigits(node.match.awayScore.toString())}"
    } else "VS"

    canvas.drawText(label, rect.centerX(), rect.top + 14f, labelPaint)
    canvas.drawText("$homeName  $scoreTxt  $awayName", rect.centerX(), rect.centerY() + 3f, teamPaint)
    val footer = node?.penaltyLabelFa ?: node?.statusLabelFa ?: "در انتظار"
    canvas.drawText(footer, rect.centerX(), rect.bottom - 8f, statusPaint)
  }

  private fun saveCopyToDownloads(context: Context, source: File): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
    return runCatching {
      val values = ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, "club_league_supercup_bracket.pdf")
        put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
        put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
      }
      val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
      context.contentResolver.openOutputStream(uri)?.use { out ->
        source.inputStream().use { input -> input.copyTo(out) }
      }
      true
    }.getOrDefault(false)
  }

  fun shareOrOpenPdfIntent(context: Context, file: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(uri, "application/pdf")
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
      type = "application/pdf"
      putExtra(Intent.EXTRA_STREAM, uri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(viewIntent, "باز کردن یا اشتراک‌گذاری PDF براکت سوپرکاپ").apply {
      putExtra(Intent.EXTRA_INITIAL_INTENTS, arrayOf(shareIntent))
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(chooser)
  }
}
