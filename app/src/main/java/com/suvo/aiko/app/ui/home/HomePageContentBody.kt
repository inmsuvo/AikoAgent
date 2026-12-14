// githooks:ignore-file file-token-limit
package com.suvo.aiko.app.ui.home

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.suvo.aiko.logging.Logger
import com.suvo.aiko.uikit.button.AikoScrollToBottomButton
import com.suvo.aiko.api.telemetry.Metrics
import com.suvo.aiko.app.ui.home.composer.suggestion.SlashCategory
import com.suvo.aiko.uikit.screen.AikoLocalBackdropContainer
import com.suvo.aiko.uikit.screen.aikoScreenTopPadding
import com.suvo.aiko.uikit.scroll.AikoOverscrollContainer
import com.suvo.aiko.uikit.scroll.AikoOverscrollController
import com.suvo.aiko.uikit.scroll.rememberAikoOverscrollController
import com.suvo.aiko.api.util.tryIgnore
import com.suvo.aiko.app.conversation.TurnBranchState
import com.suvo.aiko.app.ui.chat.composable.attachment.HomeChatAttachmentRow
import com.suvo.aiko.app.ui.chat.composable.bubble.UserBubblePosition
import com.suvo.aiko.app.ui.chat.composable.spacing.ContinuousUserBubbleSpacing
import com.suvo.aiko.app.ui.chat.composable.spacing.TurnSeparatorSpacing
import com.suvo.aiko.app.ui.chat.composable.turn.HomeChatTurnItem
import com.suvo.aiko.app.ui.chat.helper.userBubblePosition
import com.suvo.aiko.app.ui.chat.helper.userGroupTailIndex
import com.suvo.aiko.app.ui.chat.helper.userGroupText
import com.suvo.aiko.app.ui.home.composer.AikoChatComposer
import com.suvo.aiko.app.ui.home.composer.attach.CameraTarget
import com.suvo.aiko.app.ui.home.composer.attach.GrantingTakePicture
import com.suvo.aiko.app.ui.home.composer.attach.HomeAttachmentSheet
import com.suvo.aiko.app.ui.home.composer.attach.createCameraTarget
import com.suvo.aiko.app.ui.home.composer.attach.isImportableImage
import com.suvo.aiko.app.ui.home.composer.suggestion.HomeComposerSuggestionOverlay
import com.suvo.aiko.app.ui.home.composer.suggestion.SlashFuzzyMatcher
import com.suvo.aiko.app.ui.home.composer.suggestion.SlashSuggestion
import com.suvo.aiko.app.ui.home.composer.suggestion.SlashTrigger
import com.suvo.aiko.app.ui.home.composer.suggestion.SuggestionAction
import com.suvo.aiko.app.ui.home.composer.suggestion.SuggestionScope
import com.suvo.aiko.app.ui.home.composer.suggestion.isStandalone
import com.suvo.aiko.app.ui.model.home.ActionSource
import com.suvo.aiko.app.ui.model.home.HomeChatFile
import com.suvo.aiko.app.ui.model.home.HomeChatImage
import com.suvo.aiko.app.ui.model.home.HomeChatUiState
import com.suvo.aiko.app.ui.model.home.HomeVirtualDisplayUiState
import com.suvo.aiko.api.model.ApprovalDecision
import com.suvo.aiko.api.model.ApprovalRequest
import com.suvo.aiko.app.ui.model.home.MessageActionsDisplay
import kotlinx.coroutines.launch

private const val ATTACH_LOG_TAG = "suvo_aiko_Attach"

// WHY: capped well below system getPickImagesMaxLimit() to bound context size.
private const val PHOTO_PICK_MAX_ITEMS = 10

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun HomePageContentBody(
    uiState: HomeChatUiState,
    actionsDisplay: MessageActionsDisplay,
    listState: LazyListState,
    overscrollController: AikoOverscrollController = rememberAikoOverscrollController(),
    composerBottomPadding: Dp,
    composerGap: Dp,
    composerHeight: MutableState<Dp>,
    composerFocusRequester: FocusRequester,
    followBottom: MutableState<Boolean>,
    isAtBottom: Boolean,
    onContentTap: () -> Unit,
    onInputChange: (String) -> Unit,
    onSendClick: () -> Unit,
    onStopClick: () -> Unit,
    pendingImages: List<HomeChatImage>,
    pendingFiles: List<HomeChatFile>,
    onImageAttached: (String) -> Unit,
    onRemoveImage: (String) -> Unit,
    onCameraCaptured: (String, String) -> Unit,
    onFileAttached: (String) -> Unit,
    onRemoveFile: (String) -> Unit,
    onComposerFocusChanged: (Boolean) -> Unit,
    onReGenerate: (Long) -> Unit,
    onFork: (Long) -> Unit,
    onRewind: (Long) -> Unit,
    expandedActionTurnId: Long?,
    expandedActionSource: ActionSource?,
    activeThinkingKey: String? = null,
    onToggleActionRow: (Long, ActionSource) -> Unit,
    turnBranches: Map<Long, TurnBranchState> = emptyMap(),
    onSwitchTurnBranch: (Long, Int) -> Unit = { _, _ -> },
    alwaysShowDetailed: Boolean = false,
    onToggleActionKey: (key: String, isExpanded: Boolean) -> Unit = { _, _ -> },
    virtualDisplayState: HomeVirtualDisplayUiState? = null,
    onOpenVirtualDisplay: () -> Unit = {},
    onTerminateVirtualDisplay: () -> Unit = {},
    onResolveApproval: (ApprovalDecision) -> Unit = {},
) {
    val restingBottomClearance = composerGap * 2 + composerHeight.value
    val bottomClearance = composerBottomPadding + composerHeight.value + composerGap
    val density = LocalDensity.current

    val context = LocalContext.current
    var attachSheetVisible by remember { mutableStateOf(false) }
    var pendingCapture by remember { mutableStateOf<CameraTarget?>(null) }

    var activeSlashTrigger by remember { mutableStateOf<SlashTrigger?>(null) }
    var pendingSuggestionToApply by remember { mutableStateOf<SlashSuggestion?>(null) }
    var isComposerTextExpanded by remember { mutableStateOf(false) }
    val virtualDisplayAmbientColors = rememberVirtualDisplayAmbientColors(virtualDisplayState)

    val isStandaloneContext = remember(activeSlashTrigger, uiState.input, pendingImages, pendingFiles) {
        val trigger = activeSlashTrigger ?: return@remember false
        trigger.isStandalone(
            input = uiState.input,
            hasAttachments = pendingImages.isNotEmpty() || pendingFiles.isNotEmpty(),
        )
    }

    val matchingSuggestions = remember(activeSlashTrigger?.query, uiState.slashSuggestions, isStandaloneContext) {
        val trigger = activeSlashTrigger
        if (trigger != null) {
            val candidates = uiState.slashSuggestions.filter { suggestion ->
                suggestion.scope == SuggestionScope.ANYWHERE || isStandaloneContext
            }
            SlashFuzzyMatcher.match(trigger.query, candidates)
        } else {
            emptyList()
        }
    }

    val isSuggestionPanelVisible = activeSlashTrigger != null && matchingSuggestions.isNotEmpty()

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(PHOTO_PICK_MAX_ITEMS),
    ) { uris ->
        uris.forEach { onImageAttached(it.toString()) }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        uris.forEach { uri ->
            // WHY: route image MIME types through the image pipeline to avoid requiring storage permissions or file paths.
            val type = context.contentResolver.getType(uri)
            val asImage = isImportableImage(context, uri, type)
            Logger.i(ATTACH_LOG_TAG, "file picked uri=$uri type=$type asImage=$asImage")
            if (asImage) onImageAttached(uri.toString()) else onFileAttached(uri.toString())
        }
    }
    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        uri?.let { onFileAttached(it.toString()) }
    }

    // WHY: keep the temporary camera FileProvider file on success because the VM deletes it after ingesting.
    val takePicture = rememberLauncherForActivityResult(
        contract = GrantingTakePicture(),
    ) { result ->
        val target = pendingCapture
        pendingCapture = null
        if (result.resultCode == Activity.RESULT_OK && target != null) {
            onCameraCaptured(target.uri.toString(), target.file.path)
        } else {
            Logger.w(ATTACH_LOG_TAG, "camera result not ok resultCode=${result.resultCode}")
            target?.file?.let { tryIgnore { it.delete() } }
        }
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize()
    ) {
        val topPadding = aikoScreenTopPadding(24.dp)
        val bottomAnchorHeight = 1.dp
        val availableChatHeight = (maxHeight - topPadding - bottomClearance).coerceAtLeast(0.dp)
        val userMessageMaxHeight = if (maxHeight > 0.dp) maxHeight * 0.35f else Dp.Unspecified
        AikoLocalBackdropContainer(
            modifier = Modifier.fillMaxSize(),
        ) { contentBackdropModifier ->
            AikoOverscrollContainer(
                overscrollController = overscrollController,
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    uiState.isLoadingConversation -> {
                        HomeChatLoadingState(
                            topPadding = topPadding,
                            bottomClearance = restingBottomClearance,
                            contentBackdropModifier = contentBackdropModifier,
                            onContentTap = onContentTap,
                        )
                    }

                    uiState.turns.isEmpty() -> {
                        HomeChatEmptyState(
                            topPadding = topPadding,
                            bottomClearance = restingBottomClearance,
                            contentBackdropModifier = contentBackdropModifier,
                            onContentTap = onContentTap,
                        )
                    }

                    else -> {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .then(contentBackdropModifier)
                                .background(MaterialTheme.colorScheme.background)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = onContentTap,
                                ),
                            contentPadding = PaddingValues(
                                start = 20.dp,
                                top = topPadding,
                                end = 20.dp,
                                bottom = bottomClearance,
                            ),
                        ) {
                            itemsIndexed(
                                items = uiState.turns,
                                key = { _, turn -> turn.id },
                            ) { index, turn ->
                                val position = userBubblePosition(uiState.turns, index)
                                val tailIndex = userGroupTailIndex(uiState.turns, index)
                                val tailTurn = uiState.turns[tailIndex]
                                val isLastTurn = index == uiState.turns.lastIndex
                                val safeZoneMinHeight = if (isLastTurn) {
                                    (availableChatHeight - bottomAnchorHeight).coerceAtLeast(0.dp)
                                } else {
                                    0.dp
                                }
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    when {
                                        index == 0 -> {}
                                        turn.isCompactedDivider -> {}
                                        position == UserBubblePosition.GroupMid || position == UserBubblePosition.GroupLast ->
                                            ContinuousUserBubbleSpacing()

                                        else ->
                                            TurnSeparatorSpacing()
                                    }
                                    HomeChatTurnItem(
                                        turn = turn,
                                        userBubblePosition = position,
                                        isLastTurn = isLastTurn,
                                        actionsDisplay = actionsDisplay,
                                        userGroupTailTurnId = tailTurn.id,
                                        userGroupTappable = tailTurn.blocks.isNotEmpty() || tailIndex == uiState.turns.lastIndex,
                                        userGroupText = userGroupText(uiState.turns, index),
                                        onContentTap = onContentTap,
                                        onReGenerate = onReGenerate,
                                        onFork = onFork,
                                        onRewind = onRewind,
                                        expandedActionTurnId = expandedActionTurnId,
                                        expandedActionSource = expandedActionSource,
                                        activeThinkingKey = activeThinkingKey,
                                        onToggleActionRow = onToggleActionRow,
                                        isGenerating = uiState.isGenerating,
                                        branchIndex = turnBranches[turn.id]?.current ?: 1,
                                        branchCount = turnBranches[turn.id]?.total ?: 1,
                                        onSwitchBranch = { delta -> onSwitchTurnBranch(turn.id, delta) },
                                        alwaysShowDetailed = alwaysShowDetailed,
                                        userToggledKeys = uiState.userToggledKeys,
                                        onToggleAction = onToggleActionKey,
                                        safeZoneMinHeight = safeZoneMinHeight,
                                        userMessageMaxHeight = userMessageMaxHeight,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                            item(key = "bottom_anchor") {
                                Spacer(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(bottomAnchorHeight),
                                )
                            }
                        }
                    }
                }
            }

            if (pendingImages.isNotEmpty() || pendingFiles.isNotEmpty()) {
                HomeChatAttachmentRow(
                    images = pendingImages,
                    files = pendingFiles,
                    cardSize = 60.dp,
                    cornerRadius = 18.dp,
                    onRemoveImage = onRemoveImage,
                    onRemoveFile = onRemoveFile,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(start = 20.dp, end = 20.dp)
                        .fillMaxWidth()
                        .padding(bottom = composerBottomPadding + composerHeight.value + 8.dp),
                )
            }

            HomeComposerSuggestionOverlay(
                visible = isSuggestionPanelVisible,
                suggestions = matchingSuggestions,
                onSelectSuggestion = { suggestion ->
                    if (suggestion.category == SlashCategory.PROMPT) {
                        Metrics.featureUse("quick_prompt")
                    }
                    when (val action = suggestion.action) {
                        is SuggestionAction.Insert -> {
                            pendingSuggestionToApply = suggestion
                        }
                        is SuggestionAction.Submit -> {
                            onInputChange(action.replaceToken)
                            activeSlashTrigger = null
                            onSendClick()
                        }
                    }
                },
                composerBottomPadding = composerBottomPadding,
                composerHeight = composerHeight.value,
                hasAttachments = pendingImages.isNotEmpty() || pendingFiles.isNotEmpty(),
                isComposerExpanded = isComposerTextExpanded,
            )

            AikoChatComposer(
                value = uiState.input,
                onValueChange = onInputChange,
                onSendClick = onSendClick,
                onStopClick = onStopClick,
                isGenerating = uiState.isGenerating,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .onFocusChanged { focusState ->
                        onComposerFocusChanged(focusState.hasFocus)
                    }
                    .focusRequester(composerFocusRequester)
                    .padding(
                        start = 20.dp,
                        end = 20.dp,
                        bottom = composerBottomPadding,
                    )
                    .onSizeChanged { size ->
                        composerHeight.value = with(density) { size.height.toDp() }
                    },
                contextProgress = uiState.contextProgress,
                onAttachImageClick = { attachSheetVisible = true },
                onSlashTriggerChange = { activeSlashTrigger = it },
                pendingSuggestion = pendingSuggestionToApply,
                onSuggestionApplied = { pendingSuggestionToApply = null },
                onExpandedChange = { isComposerTextExpanded = it },
                topAmbientColors = virtualDisplayAmbientColors,
                topAmbientAnimating = !(virtualDisplayState?.isOverlayExpanded ?: false),
                topContent = if (virtualDisplayState != null || uiState.pendingApproval is ApprovalRequest.ToolExecution) {
                    {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            InlineToolApprovalCard(
                                request = uiState.pendingApproval as? ApprovalRequest.ToolExecution,
                                onAllow = { onResolveApproval(ApprovalDecision.Allow) },
                                onDeny = { onResolveApproval(ApprovalDecision.Deny) },
                            )
                            virtualDisplayState?.let { vdState ->
                                HomeVirtualDisplayDock(
                                    state = vdState,
                                    onOpen = onOpenVirtualDisplay,
                                    onTerminate = onTerminateVirtualDisplay,
                                )
                            }
                        }
                    }
                } else {
                    null
                },
            )

            val scrollToBottomScope = rememberCoroutineScope()
            AikoScrollToBottomButton(
                visible = !uiState.isLoadingConversation && uiState.turns.isNotEmpty() && !followBottom.value && !isAtBottom,
                onClick = {
                    followBottom.value = true
                    scrollToBottomScope.launch {
                        listState.animateScrollToItem(uiState.turns.size)
                    }
                },
                modifier = Modifier.align(Alignment.BottomCenter),
                bottomClearance = bottomClearance,
            )

            HomeAttachmentSheet(
                visible = attachSheetVisible,
                onDismissRequest = { attachSheetVisible = false },
                onPhotosClick = {
                    photoPicker.launch(
                        PickVisualMediaRequest(
                            ActivityResultContracts.PickVisualMedia.ImageOnly
                        )
                    )
                },
                onCameraClick = {
                    val target = createCameraTarget(context)
                    if (target == null) {
                        Logger.w(ATTACH_LOG_TAG, "camera: output target unavailable")
                    } else {
                        pendingCapture = target
                        takePicture.launch(target.uri)
                    }
                },
                onFileClick = { filePicker.launch(arrayOf("*/*")) },
                onFolderClick = { folderPicker.launch(null) },
            )
        }
    }
}
