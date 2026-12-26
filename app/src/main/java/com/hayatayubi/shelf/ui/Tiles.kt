package com.hayatayubi.shelf.ui

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.hayatayubi.shelf.AppEntry
import kotlin.math.roundToInt

private val TileCorner = 14.dp
private val TileShape = RoundedCornerShape(TileCorner)
private const val FocusedScale = 1.12f
private const val PressedScale = 1.06f

@Composable
fun AppTile(
    app: AppEntry,
    width: Dp,
    height: Dp,
    moving: Boolean,
    showLabel: Boolean,
    focusRequester: FocusRequester,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMove: (Int) -> Unit,
    onMoveDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val wiggle = if (moving) {
        rememberInfiniteTransition(label = "wiggle").animateFloat(
            initialValue = -1.6f,
            targetValue = 1.6f,
            animationSpec = infiniteRepeatable(tween(130), RepeatMode.Reverse),
            label = "rotation",
        )
    } else {
        null
    }

    TileFrame(
        label = app.label,
        width = width,
        height = height,
        background = app.colors.tile,
        showLabel = showLabel,
        focusRequester = focusRequester,
        onFocused = onFocused,
        onClick = onClick,
        onLongClick = onLongClick,
        artwork = app.banner,
        modifier = modifier
            .graphicsLayer { rotationZ = wiggle?.value ?: 0f }
            .onPreviewKeyEvent { event ->
                if (!moving) return@onPreviewKeyEvent false
                // While moving, the D-pad drags the tile instead of moving focus.
                if (event.type == KeyEventType.KeyDown) {
                    when (event.key) {
                        Key.DirectionLeft -> onMove(-1)
                        Key.DirectionRight -> onMove(1)
                        Key.DirectionUp -> onMove(-COLUMNS)
                        Key.DirectionDown -> onMove(COLUMNS)
                    }
                } else if (event.type == KeyEventType.KeyUp && event.key in DoneKeys) {
                    onMoveDone()
                }
                true
            },
    ) {
        if (app.icon != null) Image(app.icon, null, Modifier.align(Alignment.Center).fillMaxHeight(0.6f).aspectRatio(1f))
    }
}

@Composable
fun SettingsTile(
    width: Dp,
    height: Dp,
    focusRequester: FocusRequester,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    /** A blue dot, like tvOS's: something's waiting (an update) in the long-press menu. */
    badge: Boolean = false,
) {
    TileFrame(
        label = if (badge) "Settings · Update ready" else "Settings",
        width = width,
        height = height,
        background = Color.White.copy(alpha = 0.14f),
        focusedBackground = Color.White.copy(alpha = 0.26f),
        restingShade = 0f,
        focusRequester = focusRequester,
        onFocused = onFocused,
        onClick = onClick,
        onLongClick = onLongClick,
    ) {
        Image(
            Icons.Filled.Settings,
            contentDescription = null,
            modifier = Modifier.align(Alignment.Center).size(height * 0.42f),
            colorFilter = ColorFilter.tint(Color.White),
        )
        if (badge) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0A84FF)),
            )
        }
    }
}

/** Shared tvOS-style tile: springs up over a soft shadow when focused; the label appears beneath. */
@Composable
private fun TileFrame(
    label: String,
    width: Dp,
    height: Dp,
    background: Color,
    focusRequester: FocusRequester,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    focusedBackground: Color = background,
    /** False where the Top Shelf already shows the name. */
    showLabel: Boolean = true,
    /** How much the tile darkens while another one is focused. */
    restingShade: Float = 0.14f,
    /** Fills the whole tile; already the tile's shape (16:9). */
    artwork: ImageBitmap? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val scale by animateFloatAsState(
        when {
            !focused -> 1f
            pressed -> PressedScale
            else -> FocusedScale
        },
        spring(dampingRatio = 0.62f, stiffness = 420f),
        label = "scale",
    )
    val lift by animateFloatAsState(if (focused) 1f else 0f, tween(220), label = "lift")

    // Above its neighbours, so the shadow falls on both of them.
    Column(Modifier.zIndex(if (focused) 1f else 0f).width(width), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .drawBehind {
                    if (lift == 0f) return@drawBehind
                    val margin = size.width * TileShadow.MARGIN
                    drawImage(
                        TileShadow.image,
                        dstOffset = IntOffset(-margin.roundToInt(), -margin.roundToInt()),
                        dstSize = IntSize((size.width + margin * 2).roundToInt(), (size.height + margin * 2).roundToInt()),
                        alpha = lift,
                        filterQuality = FilterQuality.Low,
                    )
                },
        ) {
            Surface(
                onClick = onClick,
                onLongClick = onLongClick,
                modifier = modifier
                    .size(width, height)
                    .focusRequester(focusRequester)
                    .onFocusChanged {
                        focused = it.isFocused
                        if (it.isFocused) onFocused()
                    },
                shape = ClickableSurfaceDefaults.shape(TileShape),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = background,
                    focusedContainerColor = focusedBackground,
                    pressedContainerColor = focusedBackground,
                    contentColor = Color.White,
                    focusedContentColor = Color.White,
                    pressedContentColor = Color.White,
                ),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1f, pressedScale = 1f),
                interactionSource = interactions,
            ) {
                content()
                // Resting tiles sit back a little; every tile has a thin light edge, brighter on focus.
                Box(
                    Modifier.fillMaxSize().drawBehind {
                        val shade = restingShade * (1f - lift)
                        if (artwork != null) {
                            // Shaded as it's drawn, rather than painting the tile twice.
                            val light = 1f - shade
                            drawImage(
                                artwork,
                                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                                colorFilter = if (shade > 0f) ColorFilter.lighting(Color(light, light, light), Color.Black) else null,
                                filterQuality = FilterQuality.Low,
                            )
                        } else if (shade > 0f) {
                            drawRect(Color.Black.copy(alpha = shade))
                        }
                        val stroke = 0.75.dp.toPx()
                        drawRoundRect(
                            Color.White.copy(alpha = 0.08f + 0.16f * lift),
                            topLeft = Offset(stroke / 2, stroke / 2),
                            size = Size(size.width - stroke, size.height - stroke),
                            cornerRadius = CornerRadius(TileCorner.toPx() - stroke / 2),
                            style = Stroke(stroke),
                        )
                    },
                )
            }
        }
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(top = 18.dp)
                .graphicsLayer { alpha = if (showLabel) lift else 0f; compositingStrategy = CompositingStrategy.ModulateAlpha },
        )
    }
}

/** One blurred shadow, baked once and stretched behind whichever tile is focused. */
internal object TileShadow {
    /** Room for the blur around the tile, as a fraction of its width. */
    const val MARGIN = 0.25f

    val image: ImageBitmap by lazy {
        val w = 160f
        val h = w * 9 / 16
        val m = w * MARGIN
        val bitmap = Bitmap.createBitmap((w + m * 2).toInt(), (h + m * 2).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        fun layer(alpha: Int, blur: Float, drop: Float) {
            paint.color = alpha shl 24
            paint.maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
            canvas.drawRoundRect(m, m + drop, m + w, m + h + drop, 14f, 14f, paint)
        }
        layer(alpha = 150, blur = 22f, drop = 12f)
        layer(alpha = 100, blur = 7f, drop = 3f)
        bitmap.asImageBitmap()
    }
}

private val DoneKeys = setOf(Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.Back)
