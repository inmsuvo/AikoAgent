package com.suvo.aiko.takeover

import com.suvo.aiko.logging.Logger
import com.suvo.aiko.settings.model.RuntimeTakeoverRule
import com.suvo.aiko.settings.model.RuntimeTakeoverTarget
import com.suvo.aiko.util.TextPatternMatcher

data class TakeoverDecision(
    val target: RuntimeTakeoverTarget,
    val matchedRuleId: String? = null,
    val matchedRuleName: String? = null,
)

object TakeoverResolver {
    private const val LOG_TAG = "suvo_aiko_TakeoverResolver"

    fun resolve(
        query: String,
        rules: List<RuntimeTakeoverRule>,
        defaultTarget: RuntimeTakeoverTarget,
    ): TakeoverDecision {
        val matchedRule = rules.firstOrNull { rule ->
            rule.enabled && TextPatternMatcher.matchesAny(query, rule.patterns)
        }
        if (matchedRule == null) {
            Logger.d(
                LOG_TAG,
                "takeover default target=$defaultTarget rulesCount=${rules.size} " +
                        "queryLength=${query.length}"
            )
            return TakeoverDecision(defaultTarget)
        }

        Logger.i(
            LOG_TAG,
            "takeover matched ruleId=${matchedRule.id} ruleName=${matchedRule.name} " +
                    "target=${matchedRule.target} rulesCount=${rules.size} queryLength=${query.length}"
        )
        return TakeoverDecision(
            target = matchedRule.target,
            matchedRuleId = matchedRule.id,
            matchedRuleName = matchedRule.name,
        )
    }
}
