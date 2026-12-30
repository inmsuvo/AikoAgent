package com.suvo.aiko.remote

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class FloatingBallMode {
    HIDDEN,
    COLLAPSED,
    EXPANDED,
}

data class RemoteViewState(
    val mode: FloatingBallMode = FloatingBallMode.HIDDEN,
    val activeDisplayId: Int = 0,
    val statusText: String = "Idle",
    val dockedRight: Boolean = true,
    val updatedAtMs: Long = 0L,
)

object AikoRemoteViewController {
    private val _state = MutableStateFlow(RemoteViewState())
    val state: StateFlow<RemoteViewState> = _state.asStateFlow()

    fun setMode(mode: FloatingBallMode, status: String? = null) {
        val cur = _state.value
        _state.value = cur.copy(
            mode = mode,
            statusText = status ?: when (mode) {
                FloatingBallMode.HIDDEN -> "Idle"
                FloatingBallMode.COLLAPSED -> "Floating ball active"
                FloatingBallMode.EXPANDED -> "Remote controls expanded"
            },
            updatedAtMs = System.currentTimeMillis(),
        )
    }

    fun toggleExpanded() {
        val next = when (_state.value.mode) {
            FloatingBallMode.HIDDEN -> FloatingBallMode.COLLAPSED
            FloatingBallMode.COLLAPSED -> FloatingBallMode.EXPANDED
            FloatingBallMode.EXPANDED -> FloatingBallMode.COLLAPSED
        }
        setMode(next)
    }

    fun bindDisplay(displayId: Int, status: String = "Bound to display $displayId") {
        _state.value = _state.value.copy(
            activeDisplayId = displayId,
            statusText = status,
            updatedAtMs = System.currentTimeMillis(),
        )
    }

    fun toggleDockSide() {
        val cur = _state.value
        _state.value = cur.copy(
            dockedRight = !cur.dockedRight,
            updatedAtMs = System.currentTimeMillis(),
        )
    }
}
