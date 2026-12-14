package com.suvo.aiko.uikit.button

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.suvo.aiko.uikit.base.ThemeStyle
import com.suvo.aiko.uikit.base.UiStylePart
import com.suvo.aiko.uikit.base.resolvedUiStyle
import com.suvo.aiko.uikit.infra.component.MaterialTintLiquidButton
import com.suvo.aiko.uikit.infra.component.TintLiquidButton

@Composable
fun AikoButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    buttonHeight: Dp = 56.dp,
    isLoading: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    when (resolvedUiStyle(UiStylePart.Button)) {
        ThemeStyle.LiquidGlass -> {
            MaterialTintLiquidButton(
                text = text,
                onClick = onClick,
                modifier = modifier,
                enabled = enabled,
                containerColor = containerColor,
                contentColor = contentColor,
                buttonHeight = buttonHeight,
                leadingIcon = leadingIcon,
            )
        }

        ThemeStyle.Material3,
        ThemeStyle.Material3Expressive -> {
            MaterialButton(
                text = text,
                onClick = onClick,
                modifier = modifier,
                enabled = enabled,
                containerColor = containerColor,
                contentColor = contentColor,
                buttonHeight = buttonHeight,
                isLoading = isLoading,
                leadingIcon = leadingIcon,
                trailingIcon = trailingIcon,
            )
        }
    }
}

@Composable
fun AikoTonalButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    lightContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    darkContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    buttonHeight: Dp = 56.dp,
    isLoading: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    when (resolvedUiStyle(UiStylePart.Button)) {
        ThemeStyle.LiquidGlass -> {
            TintLiquidButton(
                text = text,
                onClick = onClick,
                modifier = modifier,
                enabled = enabled,
                lightContainerColor = lightContainerColor,
                darkContainerColor = darkContainerColor,
                contentColor = contentColor,
                buttonHeight = buttonHeight,
                isLoading = isLoading,
            )
        }

        ThemeStyle.Material3,
        ThemeStyle.Material3Expressive -> {
            MaterialTonalButton(
                text = text,
                onClick = onClick,
                modifier = modifier,
                enabled = enabled,
                lightContainerColor = lightContainerColor,
                darkContainerColor = darkContainerColor,
                contentColor = contentColor,
                buttonHeight = buttonHeight,
                isLoading = isLoading,
                leadingIcon = leadingIcon,
                trailingIcon = trailingIcon,
            )
        }
    }
}
