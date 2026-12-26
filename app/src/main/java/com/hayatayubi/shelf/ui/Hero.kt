package com.hayatayubi.shelf.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import com.hayatayubi.shelf.AppColors
import com.hayatayubi.shelf.AppEntry
import com.hayatayubi.shelf.Backdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.roundToInt

/**
 * The focused app's pre-rendered backdrop ([Backdrop]).
 *
 * Filling the screen is the dearest thing the Chromecast's GPU does here, so every frame fills it
 * exactly once. A crossfade is mixed at the backdrops' own small size first, then stretched, and
 * dimming tints the image instead of laying black over it. Nothing animates while idle.
 */
@Composable
fun HeroBackground(colors: () -> AppColors, dim: () -> Float) {
    val latestColors by rememberUpdatedState(colors)
    var settled by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(Unit) {
        snapshotFlow { latestColors() }.collectLatest {
            // Only follow the focus once it rests, so skimming along a row doesn't flash every colour.
            if (settled != null) delay(SETTLE_MS)
            settled = Backdrop.of(it)
        }
    }

    var current by remember { mutableStateOf<ImageBitmap?>(null) }
    var previous by remember { mutableStateOf<ImageBitmap?>(null) }
    val fadeIn = remember { Animatable(1f) }
    LaunchedEffect(settled) {
        if (settled === current) return@LaunchedEffect
        // Interrupted mid-fade? Carry on from exactly what's on screen instead of jumping.
        val over = current
        previous = previous?.let { under -> over?.let { blend(under, it, fadeIn.value) } } ?: over
        fadeIn.snapTo(0f)
        current = settled
        fadeIn.animateTo(1f, tween(650, easing = EaseInOut))
        previous = null
    }
    val mix = rememberGraphicsLayer()
    Box(
        Modifier.fillMaxSize().drawBehind {
            val image = current ?: return@drawBehind drawRect(Color.Black)
            val under = previous
            val light = 1f - 0.42f * dim()
            val tint = if (light < 1f) ColorFilter.lighting(Color(light, light, light), Color.Black) else null
            if (under == null) {
                val dst = IntSize(size.width.roundToInt(), size.height.roundToInt())
                drawImage(image, dstSize = dst, colorFilter = tint, filterQuality = FilterQuality.Low)
            } else {
                val small = IntSize(Backdrop.W, Backdrop.H)
                mix.compositingStrategy = CompositingStrategy.Offscreen
                mix.pivotOffset = Offset.Zero
                mix.scaleX = size.width / small.width
                mix.scaleY = size.height / small.height
                mix.record(size = small) {
                    drawImage(under, dstSize = small, colorFilter = tint, filterQuality = FilterQuality.Low)
                    drawImage(image, dstSize = small, alpha = fadeIn.value, colorFilter = tint, filterQuality = FilterQuality.Low)
                }
                drawLayer(mix)
            }
        },
    )
}

/** [over] at [alpha] on top of [under]. Tiny, as it's only soft light and runs on the main thread. */
private fun blend(under: ImageBitmap, over: ImageBitmap, alpha: Float): ImageBitmap {
    val result = Bitmap.createBitmap(160, 90, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(result)
    val full = Rect(0, 0, result.width, result.height)
    val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    canvas.drawBitmap(under.asAndroidBitmap(), null, full, paint)
    paint.alpha = (alpha * 255).roundToInt()
    canvas.drawBitmap(over.asAndroidBitmap(), null, full, paint)
    return result.asImageBitmap()
}

private const val SETTLE_MS = 110L

/** The Top Shelf: what the focused top-row app is, at a glance. */
@Composable
fun ShelfHero(app: () -> AppEntry?, modifier: Modifier = Modifier) {
    Box(modifier.padding(start = SidePadding, end = SidePadding, top = 72.dp, bottom = 20.dp)) {
        // Animate only the text block, so its fade layers stay small.
        AnimatedContent(
            targetState = app(),
            transitionSpec = {
                (fadeIn(tween(420)) + slideInVertically(tween(420)) { it / 14 }) togetherWith fadeOut(tween(250)) using null
            },
            contentAlignment = Alignment.BottomStart,
            label = "hero",
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth(0.6f),
        ) { current ->
            if (current == null) {
                IdleHero(Modifier)
            } else {
                Column {
                    Text(
                        text = current.label,
                        color = Color.White,
                        fontSize = 50.sp,
                        lineHeight = 54.sp,
                        letterSpacing = (-1.5).sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Press OK to open  ·  Hold OK for options",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 14.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun IdleHero(modifier: Modifier) {
    val now = rememberNow()
    Column(modifier) {
        Text(greeting(now), color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp)
        Spacer(Modifier.height(8.dp))
        Text(longDate(now), color = Color.White.copy(alpha = 0.6f), fontSize = 16.sp)
    }
}
