package com.nowpulse.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import com.nowpulse.app.module.NowColors
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/**
 * Extracts the prominent brand color from an installed application's icon.
 *
 * Employs lightweight, zero-dependency pixel analysis and HSV quantization to identify
 * vibrant brand accents while rejecting transparent masks, plain monochrome backgrounds,
 * and washed-out borders. Results are cached per package name.
 */
object AppIconColorExtractor {

    private val cache = ConcurrentHashMap<String, Long>()

    fun extractColor(context: Context, packageName: String): Long {
        return cache.getOrPut(packageName) {
            runCatching {
                val pm = context.packageManager
                val appInfo = pm.getApplicationInfo(packageName, 0)
                val iconDrawable = pm.getApplicationIcon(appInfo)
                extractDominantColor(iconDrawable)
            }.getOrDefault(fallbackColorForPackage(packageName))
        }
    }

    /**
     * Fallback brand colors for prominent popular apps if package is uninstalled or simulated.
     */
    fun fallbackColorForPackage(packageName: String): Long {
        val lower = packageName.lowercase()
        return when {
            lower.contains("whatsapp") -> 0xFF25D366L // WhatsApp Green
            lower.contains("spotify") -> 0xFF1DB954L  // Spotify Green
            lower.contains("telegram") -> 0xFF2AABEEL // Telegram Cyan
            lower.contains("youtube") -> 0xFFFF0000L  // YouTube Red
            lower.contains("maps") -> 0xFF34A853L     // Google Maps Green
            lower.contains("gmail") || lower.contains("mail") || lower.contains(".gm") -> 0xFFEA4335L // Gmail Red
            lower.contains("slack") -> 0xFF4A154BL    // Slack Aubergine
            lower.contains("twitter") || lower.contains("x.android") -> 0xFF1DA1F2L // Twitter Blue
            lower.contains("instagram") -> 0xFFE1306CL // Instagram Pink/Purple
            lower.contains("discord") -> 0xFF5865F2L  // Discord Blurple
            lower.contains("uber") -> 0xFF000000L     // Uber Black
            else -> NowColors.Primary
        }
    }

    /**
     * Extracts the most prominent, vibrant color from any [Drawable].
     */
    fun extractDominantColor(drawable: Drawable, sampleSize: Int = 48): Long {
        val bitmap = drawableToBitmap(drawable, sampleSize, sampleSize) ?: return NowColors.Primary

        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        val hsv = FloatArray(3)
        var maxWeight = 0f

        // Fallback for monochrome/low-saturation icons (e.g. black & white icons)
        var fallbackPixel: Int? = null

        val bucketWeight = FloatArray(16)
        val bucketColors = LongArray(16)
        val bucketCounts = IntArray(16)

        for (pixel in pixels) {
            val alpha = Color.alpha(pixel)
            if (alpha < 180) continue // Skip transparent or semi-transparent

            Color.colorToHSV(pixel, hsv)
            val sat = hsv[1]
            val value = hsv[2]

            // Record first prominent non-transparent pixel as fallback
            if (fallbackPixel == null && value in 0.15f..0.85f) {
                fallbackPixel = pixel
            }

            // Skip near-white and near-black pixels when seeking vibrant brand color
            if (sat < 0.18f || value < 0.15f || (value > 0.90f && sat < 0.25f)) {
                continue
            }

            val hueBucket = ((hsv[0] / 360f) * 16).toInt().coerceIn(0, 15)
            // Weight higher for high saturation and good contrast
            val weight = sat * (1f - abs(value - 0.6f))
            bucketWeight[hueBucket] += weight
            bucketCounts[hueBucket]++

            if (bucketCounts[hueBucket] == 1 || weight > 0.5f) {
                bucketColors[hueBucket] = (pixel.toLong() and 0xFFFFFFFFL) or 0xFF000000L
            }
        }

        var winningBucket = -1
        for (i in 0 until 16) {
            if (bucketWeight[i] > maxWeight) {
                maxWeight = bucketWeight[i]
                winningBucket = i
            }
        }

        return if (winningBucket >= 0 && bucketColors[winningBucket] != 0L) {
            bucketColors[winningBucket]
        } else if (fallbackPixel != null) {
            (fallbackPixel.toLong() and 0xFFFFFFFFL) or 0xFF000000L
        } else {
            NowColors.Primary
        }
    }

    fun drawableToBitmap(drawable: Drawable, width: Int = 96, height: Int = 96): Bitmap? {
        return runCatching {
            if (drawable is BitmapDrawable && drawable.bitmap != null) {
                val orig = drawable.bitmap
                if (orig.width <= width && orig.height <= height) orig
                else Bitmap.createScaledBitmap(orig, width, height, false)
            } else {
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                drawable.setBounds(0, 0, width, height)
                drawable.draw(canvas)
                bitmap
            }
        }.getOrNull()
    }

    /**
     * Retrieves the application icon as a Bitmap for notification large/small icons.
     */
    fun getAppIconBitmap(context: Context, packageName: String, size: Int = 96): Bitmap? {
        return runCatching {
            val pm = context.packageManager
            val appInfo = pm.getApplicationInfo(packageName, 0)
            val iconDrawable = pm.getApplicationIcon(appInfo)
            drawableToBitmap(iconDrawable, size, size)
        }.getOrNull()
    }

    fun clearCache() {
        cache.clear()
    }
}
