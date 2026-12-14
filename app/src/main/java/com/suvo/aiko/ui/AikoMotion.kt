package com.suvo.aiko.ui

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

@Composable
fun Modifier.springSquish(
    interactionSource: InteractionSource,
    targetScale: Float = 0.94f,
    enabled: Boolean = true
): Modifier {
    if (!enabled) return this
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) targetScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "AikoSpringSquish"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

fun zafiroDirectionalTransition(forward: Boolean): ContentTransform {
    val enterOffset = if (forward) { w: Int -> (w * 0.22f).toInt() } else { w: Int -> -(w * 0.22f).toInt() }
    val exitOffset = if (forward) { w: Int -> -(w * 0.14f).toInt() } else { w: Int -> (w * 0.14f).toInt() }
    val spec = spring<androidx.compose.ui.unit.IntOffset>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )
    return (slideInHorizontally(animationSpec = spec, initialOffsetX = enterOffset) + fadeIn())
        .togetherWith(slideOutHorizontally(animationSpec = spec, targetOffsetX = exitOffset) + fadeOut())
}
