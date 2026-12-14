package com.suvo.aiko.uikit.screen.internal

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import com.suvo.aiko.uikit.base.ThemeStyle
import com.suvo.aiko.uikit.base.UiStylePart
import com.suvo.aiko.uikit.base.resolvedUiStyle
import com.suvo.aiko.uikit.button.AikoTopBarButton
import com.suvo.aiko.uikit.infra.LiquidScreenTitle
import com.suvo.aiko.uikit.screen.TitleDirection
import com.suvo.aiko.uikit.screen.AikoScreenTitle
import com.suvo.aiko.uikit.screen.AikoTopBarDefaults

@Composable
internal fun AikoTopBarLayout(
    title: AikoScreenTitle,
    titleDirection: TitleDirection,
    baseTitleAlpha: Float,
    topInset: Dp,
    modifier: Modifier = Modifier,
    isOccluded: Boolean = false,
    leftButtonAlpha: Float = 1f,
    rightButtonAlpha: Float = 1f,
    showLeftButton: Boolean = true,
    showRightButton: Boolean = true,
    actionsEnabled: Boolean = true,
    backdrop: Backdrop? = null,
    titleHorizontalPadding: Dp = AikoTopBarDefaults.TitleHorizontalPadding,
    onLeftClick: (() -> Unit)? = null,
    onRightClick: (() -> Unit)? = null,
    onLeftButtonBoundsChanged: ((Rect) -> Unit)? = null,
    onRightButtonBoundsChanged: ((Rect) -> Unit)? = null,
    leftButton: (@Composable () -> Unit)? = null,
    rightButton: (@Composable () -> Unit)? = null,
    overlayContent: (@Composable () -> Unit)? = null,
) {
    val plateIsLiquid = resolvedUiStyle(UiStylePart.TopBarPlate) == ThemeStyle.LiquidGlass
    val buttonsAreLiquid = resolvedUiStyle(UiStylePart.TopBarButtons) == ThemeStyle.LiquidGlass

    val titleDuration = 320

    // WHY: only LiquidGlass hides the title under floating overlays; solid plates keep the title visible.
    val shouldOcclude = plateIsLiquid && isOccluded
    val occludedAlpha by animateFloatAsState(
        targetValue = if (shouldOcclude) 0f else 1f,
        animationSpec = tween(durationMillis = 200, easing = LinearOutSlowInEasing),
        label = "aikoTopBarOccludedAlpha",
    )

    val effectiveTitleAlpha = baseTitleAlpha * occludedAlpha

    // WHY: cache the last non-null button content so exit animations render instead of flashing blank.
    var lastNonNullLeftButton by remember { mutableStateOf(leftButton) }
    if (leftButton != null) {
        lastNonNullLeftButton = leftButton
    }
    val displayedLeftButton = leftButton ?: lastNonNullLeftButton
    val isLeftButtonVisible = showLeftButton && leftButton != null

    var lastNonNullRightButton by remember { mutableStateOf(rightButton) }
    if (rightButton != null) {
        lastNonNullRightButton = rightButton
    }
    val displayedRightButton = rightButton ?: lastNonNullRightButton
    val isRightButtonVisible = showRightButton && rightButton != null
    val isLtr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val dirSign = if (isLtr) 1 else -1

    val (leftEnterTransition, leftExitTransition) = remember(buttonsAreLiquid) {
        if (buttonsAreLiquid) {
            (fadeIn(tween(280, easing = LinearOutSlowInEasing)) +
                scaleIn(initialScale = 0f, animationSpec = tween(280, easing = LinearOutSlowInEasing))) to
            (fadeOut(tween(280, easing = LinearOutSlowInEasing)) +
                scaleOut(targetScale = 0f, animationSpec = tween(280, easing = LinearOutSlowInEasing)))
        } else {
            (fadeIn(tween(200, easing = LinearOutSlowInEasing)) +
                slideInHorizontally(tween(200, easing = FastOutSlowInEasing)) { -it / 4 }) to
            (fadeOut(tween(150, easing = LinearOutSlowInEasing)) +
                slideOutHorizontally(tween(150, easing = FastOutSlowInEasing)) { -it / 4 })
        }
    }

    val (rightEnterTransition, rightExitTransition) = remember(buttonsAreLiquid) {
        if (buttonsAreLiquid) {
            (fadeIn(tween(280, easing = LinearOutSlowInEasing)) +
                scaleIn(initialScale = 0f, animationSpec = tween(280, easing = LinearOutSlowInEasing))) to
            (fadeOut(tween(280, easing = LinearOutSlowInEasing)) +
                scaleOut(targetScale = 0f, animationSpec = tween(280, easing = LinearOutSlowInEasing)))
        } else {
            (fadeIn(tween(200, easing = LinearOutSlowInEasing)) +
                slideInHorizontally(tween(200, easing = FastOutSlowInEasing)) { it / 4 }) to
            (fadeOut(tween(150, easing = LinearOutSlowInEasing)) +
                slideOutHorizontally(tween(150, easing = FastOutSlowInEasing)) { it / 4 })
        }
    }

    val titleHasContent = when (title) {
        is LiquidScreenTitle.Text -> title.value.isNotEmpty()
        is LiquidScreenTitle.Content -> true
    }
    val shouldInterceptTaps = isLeftButtonVisible || isRightButtonVisible || titleHasContent || overlayContent != null

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(topInset + AikoTopBarDefaults.ButtonSlotHeight)
            .then(
                if (shouldInterceptTaps) Modifier.pointerInput(Unit) { detectTapGestures { } }
                else Modifier
            )
            .padding(horizontal = AikoTopBarDefaults.HorizontalPadding),
    ) {
        val effectiveHorizontalPadding by animateDpAsState(
            targetValue = if (!isLeftButtonVisible && !isRightButtonVisible) {
                AikoTopBarDefaults.ExpandedContentPadding - AikoTopBarDefaults.HorizontalPadding
            } else {
                titleHorizontalPadding
            },
            animationSpec = tween(durationMillis = titleDuration, easing = FastOutSlowInEasing),
            label = "aikoTopBarHorizontalPadding",
        )

        AnimatedContent(
            targetState = title,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(top = topInset)
                .fillMaxHeight()
                .padding(horizontal = effectiveHorizontalPadding),
            contentKey = { it.key ?: it },
            transitionSpec = {
                val titleEasing = FastOutSlowInEasing
                val enterForward = slideInHorizontally(
                    animationSpec = tween(titleDuration, easing = titleEasing),
                    initialOffsetX = { fullWidth -> fullWidth * dirSign },
                ) + fadeIn(tween(titleDuration, easing = titleEasing))
                val exitForward = slideOutHorizontally(
                    animationSpec = tween(titleDuration, easing = titleEasing),
                    targetOffsetX = { fullWidth -> -fullWidth * dirSign },
                ) + fadeOut(tween(titleDuration, easing = titleEasing))
                val enterBack = slideInHorizontally(
                    animationSpec = tween(titleDuration, easing = titleEasing),
                    initialOffsetX = { fullWidth -> -fullWidth * dirSign },
                ) + fadeIn(tween(titleDuration, easing = titleEasing))
                val exitBack = slideOutHorizontally(
                    animationSpec = tween(titleDuration, easing = titleEasing),
                    targetOffsetX = { fullWidth -> fullWidth * dirSign },
                ) + fadeOut(tween(titleDuration, easing = titleEasing))

                when (titleDirection) {
                    TitleDirection.Forward -> enterForward togetherWith exitForward
                    TitleDirection.Back -> enterBack togetherWith exitBack
                    TitleDirection.None -> {
                        ContentTransform(
                            targetContentEnter = EnterTransition.None,
                            initialContentExit = ExitTransition.None,
                            sizeTransform = SizeTransform(clip = false),
                        )
                    }
                }.using(SizeTransform(clip = false))
            },
            label = "aikoTitle",
        ) { targetTitle ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = effectiveTitleAlpha },
                contentAlignment = Alignment.Center,
            ) {
                when (targetTitle) {
                    is LiquidScreenTitle.Text -> Text(
                        text = targetTitle.value,
                        modifier = Modifier.fillMaxWidth(),
                        style = TextStyle(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    is LiquidScreenTitle.Content -> targetTitle.content()
                }
            }
        }

        displayedLeftButton?.let { buttonContent ->
            AnimatedVisibility(
                visible = isLeftButtonVisible,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = topInset),
                enter = leftEnterTransition,
                exit = leftExitTransition,
            ) {
                Box(modifier = Modifier.graphicsLayer { alpha = leftButtonAlpha }) {
                    AikoTopBarButton(
                        onClick = { onLeftClick?.invoke() },
                        enabled = actionsEnabled && isLeftButtonVisible,
                        backdrop = backdrop,
                        onButtonBoundsChanged = onLeftButtonBoundsChanged,
                        content = buttonContent,
                    )
                }
            }
        }

        displayedRightButton?.let { buttonContent ->
            AnimatedVisibility(
                visible = isRightButtonVisible,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = topInset),
                enter = rightEnterTransition,
                exit = rightExitTransition,
            ) {
                Box(modifier = Modifier.graphicsLayer { alpha = rightButtonAlpha }) {
                    AikoTopBarButton(
                        onClick = { onRightClick?.invoke() },
                        enabled = actionsEnabled && isRightButtonVisible,
                        backdrop = backdrop,
                        onButtonBoundsChanged = onRightButtonBoundsChanged,
                        content = buttonContent,
                    )
                }
            }
        }

        overlayContent?.let { overlay ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = topInset),
                contentAlignment = Alignment.Center,
            ) {
                overlay()
            }
        }
    }
}
