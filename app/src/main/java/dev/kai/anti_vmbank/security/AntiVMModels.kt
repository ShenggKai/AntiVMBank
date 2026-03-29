package dev.kai.anti_vmbank.security

enum class RiskLevel {
    SAFE,
    SUSPICIOUS,
    HIGH;

    companion object {
        fun fromScore(score: Int): RiskLevel {
            return when {
                score < 30 -> SAFE
                score <= 60 -> SUSPICIOUS
                else -> HIGH
            }
        }
    }
}

enum class DetectionGroup {
    BUILD,
    ARTIFACT,
    HARDWARE,
    RUNTIME,
    TELEPHONY
}

data class DetectionCheckResult(
    val group: DetectionGroup,
    val name: String,
    val result: Boolean,
    val score: Double,
    val weight: Double,
    val timeMs: Long
)

data class DetectionGroupResult(
    val group: DetectionGroup,
    val score: Double,
    val weight: Double,
    val checks: List<DetectionCheckResult>
)

data class DetectionResult(
    val score: Int,
    val level: RiskLevel,
    val groups: List<DetectionGroupResult>,
    val checks: List<DetectionCheckResult>,
    val timestampMs: Long,
    val durationMs: Long,
    val blocked: Boolean,
    val disabled: Boolean,
    val bypassEnabled: Boolean
)
