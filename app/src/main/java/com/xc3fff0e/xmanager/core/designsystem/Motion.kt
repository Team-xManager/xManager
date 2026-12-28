package com.xc3fff0e.xmanager.core.designsystem

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

object XMotion {
    const val DURATION_FAST = 160
    const val DURATION = 260
    const val DURATION_SLOW = 340

    const val STAGGER_STEP = 45
    const val STAGGER_MAX_ITEMS = 8

    val EaseOut: Easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

    val EaseInOut: Easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
}

fun tabEnter(forward: Boolean): EnterTransition {
    val side = if (forward) 1 else -1
    return slideInHorizontally(
        animationSpec = tween(XMotion.DURATION, easing = XMotion.EaseOut),
        initialOffsetX = { full -> (full / 7) * side },
    ) + fadeIn(tween(XMotion.DURATION - 40)) +
        scaleIn(
            animationSpec = tween(XMotion.DURATION, easing = XMotion.EaseOut),
            initialScale = 0.97f,
        )
}

fun tabExit(forward: Boolean): ExitTransition {
    val side = if (forward) -1 else 1
    return slideOutHorizontally(
        animationSpec = tween(XMotion.DURATION - 60, easing = XMotion.EaseInOut),
        targetOffsetX = { full -> (full / 10) * side },
    ) + fadeOut(tween(XMotion.DURATION - 90)) +
        scaleOut(
            animationSpec = tween(XMotion.DURATION - 60, easing = XMotion.EaseInOut),
            targetScale = 0.98f,
        )
}

fun tabTransition(forward: Boolean): ContentTransform =
    tabEnter(forward) togetherWith tabExit(forward)

fun drillEnter(): EnterTransition =
    slideInHorizontally(
        animationSpec = tween(XMotion.DURATION, easing = XMotion.EaseOut),
        initialOffsetX = { full -> full / 6 },
    ) + fadeIn(tween(XMotion.DURATION - 100))

fun drillExit(): ExitTransition =
    slideOutHorizontally(
        animationSpec = tween(XMotion.DURATION, easing = XMotion.EaseInOut),
        targetOffsetX = { full -> full / 6 },
    ) + fadeOut(tween(XMotion.DURATION - 120))

fun riseIn(): EnterTransition =
    slideInVertically(
        animationSpec = tween(XMotion.DURATION, easing = XMotion.EaseOut),
        initialOffsetY = { full -> full / 12 },
    ) + fadeIn(tween(XMotion.DURATION - 80))

fun riseOut(): ExitTransition =
    slideOutVertically(
        animationSpec = tween(XMotion.DURATION - 60, easing = XMotion.EaseInOut),
        targetOffsetY = { full -> full / 16 },
    ) + fadeOut(tween(XMotion.DURATION - 120))

@Composable
fun RevealItem(
    index: Int,
    modifier: Modifier = Modifier,
    key: Any? = Unit,
    content: @Composable () -> Unit,
) {
    var shown by remember(key) { mutableStateOf(false) }
    LaunchedEffect(key) { shown = true }

    val delay = index.coerceIn(0, XMotion.STAGGER_MAX_ITEMS) * XMotion.STAGGER_STEP
    val progress by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(
            durationMillis = XMotion.DURATION,
            delayMillis = delay,
            easing = XMotion.EaseOut,
        ),
        label = "reveal",
    )

    val rise = with(LocalDensity.current) { 28.dp.toPx() }

    androidx.compose.foundation.layout.Box(
        modifier = modifier.graphicsLayer {
            alpha = progress
            translationY = (1f - progress) * rise
        },
    ) {
        content()
    }
}
