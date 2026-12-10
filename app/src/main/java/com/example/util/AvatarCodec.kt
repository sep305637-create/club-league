package com.example.util

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import kotlin.math.min
import kotlin.math.roundToInt

object AvatarCodec {
  const val MAX_DATA_URI_LENGTH = 24_000
  private const val TARGET_PX = 160
  private const val FALLBACK_PX = 112
  private const val JPEG_PREFIX = "data:image/jpeg;base64,"

  fun isPersistableAvatarUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    return url.startsWith(JPEG_PREFIX) || url.startsWith("https://")
  }

  fun decodeDataUriToBitmap(dataUri: String?): Bitmap? {
    if (dataUri.isNullOrBlank() || !dataUri.startsWith(JPEG_PREFIX)) return null
    val b64 = dataUri.removePrefix(JPEG_PREFIX)
    return runCatching {
      val bytes = Base64.decode(b64, Base64.DEFAULT)
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()
  }

  suspend fun encodeGalleryUriToDataUri(context: Context, uri: Uri): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
      val resolver = context.applicationContext.contentResolver
      val decoded = decodeBitmapFromUri(resolver, uri)
      try {
        encodeBitmapToDataUri(decoded)
      } finally {
        if (!decoded.isRecycled) decoded.recycle()
      }
    }
  }

  fun encodeBitmapToDataUri(source: Bitmap): String {
    val primary = cropAndScaleSquare(source, TARGET_PX)
    try {
      val qualities = listOf(82, 70, 58, 45, 34)
      for (q in qualities) {
        val candidate = compressToDataUri(primary, q)
        if (candidate.length <= MAX_DATA_URI_LENGTH) {
          return candidate
        }
      }
      val smaller = cropAndScaleSquare(primary, FALLBACK_PX)
      try {
        for (q in listOf(45, 32)) {
          val compact = compressToDataUri(smaller, q)
          if (compact.length <= MAX_DATA_URI_LENGTH) {
            return compact
          }
        }
        throw IllegalStateException("حجم تصویر پس از فشرده‌سازی همچنان بیش از حد مجاز است.")
      } finally {
        if (smaller !== primary && !smaller.isRecycled) smaller.recycle()
      }
    } finally {
      if (!primary.isRecycled) primary.recycle()
    }
  }

  private fun decodeBitmapFromUri(resolver: ContentResolver, uri: Uri): Bitmap {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      val viaDecoder = runCatching {
        val source = ImageDecoder.createSource(resolver, uri)
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
          decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
          val w = info.size.width
          val h = info.size.height
          val maxDim = maxOf(w, h)
          if (maxDim > 512 && w > 0 && h > 0) {
            val scale = 512.0 / maxDim
            decoder.setTargetSize(
              (w * scale).roundToInt().coerceAtLeast(1),
              (h * scale).roundToInt().coerceAtLeast(1),
            )
          }
        }
      }.getOrNull()
      if (viaDecoder != null && viaDecoder.width > 0 && viaDecoder.height > 0) {
        return viaDecoder
      }
    }
    return decodeWithBitmapFactory(resolver, uri)
  }

  private fun decodeWithBitmapFactory(resolver: ContentResolver, uri: Uri): Bitmap {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    val streamOpened = openUriInputStream(resolver, uri)?.use { stream ->
      // BitmapFactory.decodeStream intentionally returns null when inJustDecodeBounds = true.
      BitmapFactory.decodeStream(stream, null, bounds)
      true
    } ?: false
    if (!streamOpened) {
      throw IllegalStateException("فایل تصویر انتخاب‌شده قابل خواندن نیست.")
    }

    val srcW = bounds.outWidth
    val srcH = bounds.outHeight
    if (srcW <= 0 || srcH <= 0) {
      throw IllegalStateException("فرمت تصویر انتخاب‌شده معتبر نیست.")
    }

    var sampleSize = 1
    while ((srcW / sampleSize) > TARGET_PX * 2 && (srcH / sampleSize) > TARGET_PX * 2) {
      sampleSize *= 2
    }
    val decodeOpts = BitmapFactory.Options().apply {
      inSampleSize = sampleSize
      inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    return openUriInputStream(resolver, uri)?.use { stream ->
      BitmapFactory.decodeStream(stream, null, decodeOpts)
    } ?: throw IllegalStateException("بارگذاری تصویر از گالری ناموفق بود.")
  }

  private fun openUriInputStream(resolver: ContentResolver, uri: Uri): InputStream? =
    runCatching { resolver.openInputStream(uri) }.getOrNull()
      ?: runCatching { resolver.openAssetFileDescriptor(uri, "r")?.createInputStream() }.getOrNull()

  private fun cropAndScaleSquare(source: Bitmap, targetPx: Int): Bitmap {
    val side = min(source.width, source.height).coerceAtLeast(1)
    val left = ((source.width - side) / 2).coerceAtLeast(0)
    val top = ((source.height - side) / 2).coerceAtLeast(0)
    val srcRect = Rect(left, top, left + side, top + side)
    val dstRect = Rect(0, 0, targetPx, targetPx)

    val output = Bitmap.createBitmap(targetPx, targetPx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(output)
    canvas.drawColor(Color.WHITE)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    canvas.drawBitmap(source, srcRect, dstRect, paint)
    return output
  }

  private fun compressToDataUri(bitmap: Bitmap, quality: Int): String {
    val out = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
    val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    return JPEG_PREFIX + b64
  }
}
