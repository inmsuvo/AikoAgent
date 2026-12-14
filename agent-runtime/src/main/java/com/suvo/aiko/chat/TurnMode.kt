package com.suvo.aiko.chat

sealed interface TurnMode {
    data object InjectedLLM : TurnMode
    data object NativeTakeover : TurnMode
}
