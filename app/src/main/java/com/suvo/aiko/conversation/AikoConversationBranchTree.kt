package com.suvo.aiko.conversation

object AikoConversationBranchTree {

    fun computeTurnBranches(
        currentConversationId: String,
        turnCount: Int,
        family: List<AikoConversationSummary>
    ): Map<Int, AikoTurnBranchState> {
        if (family.size <= 1 || turnCount <= 0) return emptyMap()

        val summaryById = family.associateBy { it.id }
        if (!summaryById.containsKey(currentConversationId)) return emptyMap()

        val result = mutableMapOf<Int, AikoTurnBranchState>()
        for (turnIndex in 0 until turnCount) {
            val state = computeForTurn(currentConversationId, turnIndex, family, summaryById)
            if (state != null && state.total > 1) {
                result[turnIndex] = state
            }
        }
        return result
    }

    private fun computeForTurn(
        currentConversationId: String,
        turnIndex: Int,
        family: List<AikoConversationSummary>,
        summaryById: Map<String, AikoConversationSummary>
    ): AikoTurnBranchState? {
        val currentHead = findVariantHead(currentConversationId, turnIndex, summaryById) ?: return null

        val candidates = if (turnIndex == 0) {
            family
        } else {
            val prefixHead = findVariantHead(currentConversationId, turnIndex - 1, summaryById)
            family.filter { findVariantHead(it.id, turnIndex - 1, summaryById) == prefixHead }
        }
        if (candidates.isEmpty()) return null

        val groups = candidates.groupBy { conv ->
            findVariantHead(conv.id, turnIndex, summaryById)
        }
        val orderedHeads = groups.keys.filterNotNull().sortedBy { headId ->
            summaryById[headId]?.createdAt ?: 0L
        }
        if (orderedHeads.size <= 1) return null

        val currentIdx = orderedHeads.indexOf(currentHead)
        if (currentIdx < 0) return null

        val targets = orderedHeads.map { headId ->
            val group = groups[headId].orEmpty()
            group.maxByOrNull { it.updatedAt }?.id ?: headId
        }

        return AikoTurnBranchState(
            current = currentIdx + 1,
            total = orderedHeads.size,
            variantConversationIds = targets
        )
    }

    private fun findVariantHead(
        conversationId: String,
        turnIndex: Int,
        summaryById: Map<String, AikoConversationSummary>
    ): String? {
        var cursor = summaryById[conversationId] ?: return null
        val visited = HashSet<String>()
        while (visited.add(cursor.id)) {
            val forkTurn = cursor.forkTurn
            val parentId = cursor.parentId
            if (forkTurn == null || parentId == null) return cursor.id
            if (forkTurn == turnIndex) return cursor.id
            if (forkTurn > turnIndex) {
                cursor = summaryById[parentId] ?: return cursor.id
            } else {
                return cursor.id
            }
        }
        return cursor.id
    }
}
