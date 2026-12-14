package com.suvo.aiko.masking

import com.suvo.aiko.okia.hooks.Hooks
import com.suvo.aiko.okia.hooks.SerializationHolder
import com.suvo.aiko.settings.model.RuntimeMaskingRule

class MaskingHook(
    private val sessionMasker: SessionMasker = SessionMasker(),
    private val listMaskingRules: suspend () -> List<RuntimeMaskingRule>,
) : Hooks {

    override suspend fun beforeSerialization(request: SerializationHolder) {
        val rules = listMaskingRules().filter { it.enabled && it.patterns.isNotEmpty() }
        if (rules.isEmpty()) return

        val maskedHistory = sessionMasker.maskHistory(request.history, rules)
        if (maskedHistory != request.history) {
            request.write(request.snapshot, maskedHistory, "masking")
        }
    }
}
