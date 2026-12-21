package com.hayatayubi.shelf.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.LocalTextStyle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import com.hayatayubi.shelf.R

private val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
)

@Composable
fun ShelfTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = darkColorScheme()) {
        val text = LocalTextStyle.current.copy(fontFamily = Inter, letterSpacing = 0.sp)
        CompositionLocalProvider(LocalTextStyle provides text, content = content)
    }
}

/** A dialog panel's entrance (it eases up to size as it fades in) and its thin light edge. */
@Composable
fun Modifier.panel(shape: Shape): Modifier {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 500f)) }
    return graphicsLayer {
        alpha = shown.value.coerceIn(0f, 1f)
        scaleX = 0.92f + 0.08f * shown.value
        scaleY = scaleX
    }.border(1.dp, Color.White.copy(alpha = 0.1f), shape)
}
