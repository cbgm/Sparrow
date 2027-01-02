package com.cbgm.sparrow.feature.messaging.domain.model

data class OutboxProcessingResult(
    val processedCount: Int,
    val sentCount: Int,
    val failedCount: Int
) {
    init {
        require(processedCount >= 0)
        require(sentCount >= 0)
        require(failedCount >= 0)

        require(sentCount + failedCount == processedCount) {
            "Sent and failed counts must equal processed count"
        }
    }
}
