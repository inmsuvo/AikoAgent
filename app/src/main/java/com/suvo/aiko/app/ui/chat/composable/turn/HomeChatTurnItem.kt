package com.suvo.aiko.app.ui.chat.composable.turn

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.suvo.aiko.app.R
import com.suvo.aiko.app.ui.chat.composable.TurnItem
import com.suvo.aiko.app.ui.chat.composable.bubble.UserBubblePosition
import com.suvo.aiko.app.ui.chat.composable.section.CompactedDividerItem
import com.suvo.aiko.app.ui.helper.AikoToast
import com.suvo.aiko.app.ui.chat.helper.honestCopyToClipboard
import com.suvo.aiko.app.ui.chat.mapper.toTurnUiModel
import com.suvo.aiko.app.ui.model.home.ActionSource
import com.suvo.aiko.app.ui.model.home.HomeChatTurn
import com.suvo.aiko.app.ui.model.home.MessageActionsDisplay
import kotlinx.coroutines.launch

@Composable
internal fun HomeChatTurnItem(
    turn: HomeChatTurn,
    userBubblePosition: UserBubblePosition,
    isLastTurn: Boolean,
    actionsDisplay: MessageActionsDisplay,
    userGroupTailTurnId: Long,
    userGroupTappable: Boolean,
    userGroupText: String,
    onContentTap: () -> Unit,
    onReGenerate: (Long) -> Unit,
    onFork: (Long) -> Unit,
    onRewind: (Long) -> Unit,
    expandedActionTurnId: Long?,
    expandedActionSource: ActionSource?,
    activeThinkingKey: String? = null,
    onToggleActionRow: (Long, ActionSource) -> Unit,
    isGenerating: Boolean,
    branchIndex: Int = 1,
    branchCount: Int = 1,
    onSwitchBranch: (Int) -> Unit = {},
    alwaysShowDetailed: Boolean = false,
    userToggledKeys: Map<String, Boolean> = emptyMap(),
    onToggleAction: (key: String, nextExpanded: Boolean) -> Unit = { _, _ -> },
    safeZoneMinHeight: Dp = 0.dp,
    userMessageMaxHeight: Dp = Dp.Unspecified,
    modifier: Modifier = Modifier,
) {
    if (turn.isCompactedDivider) {
        CompactedDividerItem(
            isCompacting = turn.isCompacting,
            modifier = modifier,
        )
        return
    }

    val canToggleAction = turn.blocks.isNotEmpty() && (!isGenerating || !isLastTurn)
    // WHY: user action row stays enabled during generation so copy works while mutating actions are guarded below.
    val userRowEligible = turn.blocks.isNotEmpty() || isLastTurn
    val isUserGroupTail = turn.id == userGroupTailTurnId

    val clipboard = LocalClipboard.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    fun copyText(text: String) {
        scope.launch {
            honestCopyToClipboard(text = text, clipboard = clipboard, hapticFeedback = haptic)
        }
    }

    fun toastGenerating() {
        AikoToast.show(R.string.ui_toast_generating)
    }
    // WHY: intercept mutating actions during generation with a toast because the controller silently drops them.
    val guardedReGenerate: (Long) -> Unit = { id ->
        if (isGenerating) toastGenerating() else onReGenerate(id)
    }
    val guardedFork: (Long) -> Unit = { id ->
        if (isGenerating) toastGenerating() else onFork(id)
    }
    val guardedRewind: (Long) -> Unit = { id ->
        if (isGenerating) toastGenerating() else onRewind(id)
    }

    val isActionExpanded = expandedActionTurnId == turn.id
    val actionSource = expandedActionSource
    val showActionRow = isActionExpanded

    val turnUi = turn.toTurnUiModel(
        alwaysShowDetailed = alwaysShowDetailed,
        userToggledKeys = userToggledKeys,
        onToggleAction = onToggleAction,
        activeThinkingKey = activeThinkingKey,
        isGenerating = isGenerating && isLastTurn,
    )

    TurnItem(
        turn = turnUi,
        userBubblePosition = userBubblePosition,
        isUserGroupTail = isUserGroupTail,
        userRowEligible = userRowEligible,
        userGroupTappable = userGroupTappable,
        userGroupText = userGroupText,
        showUserActionRow = showActionRow && actionSource == ActionSource.User,
        showAgentActionRow = showActionRow && actionSource == ActionSource.Agent,
        canToggleAgentAction = canToggleAction,
        actionsDisplay = actionsDisplay,
        onContentTap = onContentTap,
        onToggleUserAction = { onToggleActionRow(userGroupTailTurnId, ActionSource.User) },
        onToggleAgentAction = { onToggleActionRow(turn.id, ActionSource.Agent) },
        onCopyText = { copyText(it) },
        onReGenerate = { guardedReGenerate(turn.id) },
        onFork = { guardedFork(turn.id) },
        onRewind = { guardedRewind(turn.id) },
        branchIndex = branchIndex,
        branchCount = branchCount,
        onSwitchBranch = onSwitchBranch,
        safeZoneMinHeight = safeZoneMinHeight,
        userMessageMaxHeight = userMessageMaxHeight,
        modifier = modifier,
    )
}
