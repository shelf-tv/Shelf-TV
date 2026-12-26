package com.hayatayubi.shelf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Random

/**
 * Bakes an app's whole Top Shelf background, soft light in the app's own colours, into
 * one small bitmap, off the main thread.
 *
 * On screen it's stretched to 1080p with bilinear filtering, which costs a single
 * full-screen draw. The Chromecast's GPU can't afford layering half a dozen live
 * full-screen gradients every frame.
 */
object Backdrop {
    const val W = 640
    const val H = 360
    private const val STEPS = 12

    /** Nearly 1 MB each, so only the top row's and a few recent ones are kept. */
    private val recent = LruCache<AppColors, ImageBitmap>(8)

    suspend fun of(colors: AppColors): ImageBitmap = recent.get(colors) ?: withContext(Dispatchers.Default) {
        val bitmap = render(colors)
        bitmap.setHasAlpha(false)
        bitmap.prepareToDraw()
        bitmap.asImageBitmap().also { recent.put(colors, it) }
    }

    /** Frees the lot while another app is on screen. They're quick to draw again. */
    fun trim() = recent.evictAll()

    private fun render(colors: AppColors): Bitmap {
        val bitmap = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val (hue, accent, s) = colors
        // Lightness is the same for every app, so none looks washed out or murky next to another.
        canvas.drawColor(oklch(0.15f, 0.03f * s, hue).toArgb())
        glow(canvas, oklch(0.36f, 0.115f * s, hue).toArgb(), 0.3f, 0.2f, 0.8f, 0.8f)
        glow(canvas, oklch(0.44f, 0.13f * s, accent).toArgb(), 1.02f, 0.62f, 0.55f, 0.7f)
        glow(canvas, oklch(0.56f, 0.18f * s, hue).toArgb(), 0.8f, -0.05f, 0.62f, 0.95f)

        // Settles to near-black behind the tiles.
        val shade = Paint(Paint.DITHER_FLAG)
        shade.shader = LinearGradient(
            0f, 0f, 0f, H.toFloat(),
            IntArray(STEPS + 1) { withAlpha(0x060609, 0.86f * smooth(it / STEPS.toFloat())) },
            null,
            Shader.TileMode.CLAMP,
        )
        canvas.drawPaint(shade)
        addGrain(bitmap)
        return bitmap
    }

    /** Fades out along a smooth curve; a plain two-stop gradient shows a visible edge. */
    private fun glow(canvas: Canvas, rgb: Int, x: Float, y: Float, radius: Float, alpha: Float) {
        val paint = Paint(Paint.DITHER_FLAG)
        paint.shader = RadialGradient(
            W * x, H * y, W * radius,
            IntArray(STEPS + 1) { withAlpha(rgb, alpha * (1f - smooth(it / STEPS.toFloat()))) },
            null,
            Shader.TileMode.CLAMP,
        )
        canvas.drawPaint(paint)
    }

    /** Fine noise, which hides the banding TVs show in dark gradients. */
    private fun addGrain(bitmap: Bitmap) {
        val pixels = IntArray(W * H)
        bitmap.getPixels(pixels, 0, W, 0, 0, W, H)
        val noise = ByteArray(pixels.size).also { Random(1).nextBytes(it) }
        for (i in pixels.indices) {
            val n = noise[i] * GRAIN / 128
            val p = pixels[i]
            val r = ((p shr 16 and 0xFF) + n).coerceIn(0, 255)
            val g = ((p shr 8 and 0xFF) + n).coerceIn(0, 255)
            val b = ((p and 0xFF) + n).coerceIn(0, 255)
            pixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        bitmap.setPixels(pixels, 0, W, 0, 0, W, H)
    }

    private fun smooth(t: Float) = t * t * (3 - 2 * t)

    private fun withAlpha(rgb: Int, alpha: Float) = ((alpha * 255).toInt() shl 24) or (rgb and 0xFFFFFF)

    private const val GRAIN = 4
}
