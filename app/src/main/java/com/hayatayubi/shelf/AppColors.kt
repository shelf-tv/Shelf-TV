package com.hayatayubi.shelf

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/** The hues in an app's artwork (radians), used to light the screen behind it. */
data class AppColors(
    val hue: Float,
    /** A second hue from the artwork, or a neighbour of [hue] if it only has one. */
    val accent: Float,
    /** 0 = grey, 1 = full colour. */
    val strength: Float,
    /** Fills the tile behind an icon, for apps without a banner. */
    val tile: Color,
)

val IdleColors = AppColors(hue = 4.75f, accent = 4.9f, strength = 0.45f, tile = Color(0xFF2A2D40))

/** OKLCH: unlike HSV, equal [lightness] looks equally bright in every hue. */
fun oklch(lightness: Float, chroma: Float, hue: Float) =
    Color(lightness, chroma * cos(hue), chroma * sin(hue), 1f, ColorSpaces.Oklab).convert(ColorSpaces.Srgb)

/**
 * Finds the artwork's main hue and a second one. Vivid pixels count for more, so a red logo
 * on a white banner reads as red.
 */
fun colorsOf(artwork: Bitmap, tile: Color): AppColors {
    val small = Bitmap.createScaledBitmap(artwork, 80, 45, true)
    val pixels = IntArray(80 * 45)
    small.getPixels(pixels, 0, 80, 0, 0, 80, 45)
    if (small !== artwork) small.recycle()

    val weight = FloatArray(BINS)
    val sumA = FloatArray(BINS)
    val sumB = FloatArray(BINS)
    val count = IntArray(BINS)
    for (pixel in pixels) {
        if (pixel ushr 24 < 128) continue
        val (l, a, b) = Color(pixel).convert(ColorSpaces.Oklab)
        val chroma = hypot(a, b)
        if (chroma < 0.045f) continue
        val bin = ((atan2(b, a) + PI) / (2 * PI) * BINS).toInt() % BINS
        val w = chroma * chroma * min(1f, l * 2)
        weight[bin] += w
        sumA[bin] += a * w
        sumB[bin] += b * w
        count[bin]++
    }
    val ranked = (0 until BINS).filter { count[it] > 8 }.sortedByDescending { weight[it] }
    val main = ranked.firstOrNull() ?: return IdleColors.copy(tile = tile)
    val second = ranked.firstOrNull { bin ->
        val apart = abs(bin - main)
        min(apart, BINS - apart) >= 2 && weight[bin] > weight[main] * 0.12f
    }
    val hue = atan2(sumB[main], sumA[main])
    return AppColors(hue, second?.let { atan2(sumB[it], sumA[it]) } ?: (hue - 0.28f), 1f, tile)
}

private const val BINS = 24
