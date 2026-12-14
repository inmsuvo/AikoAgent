package com.suvo.aiko.okia.loop

import com.suvo.aiko.okia.error.RetryPolicy

data class LoopOptions(
    val segmentFailurePolicy: SegmentFailurePolicy = SegmentFailurePolicy.Discard,
    val turnRetryPolicy: RetryPolicy? = null
)

enum class SegmentFailurePolicy {
    Discard,
    Commit
}
