package com.suvo.aiko.runtime

sealed interface TurnMode {
    data object InjectedLLM : TurnMode
    data object NativeTakeover : TurnMode
}
