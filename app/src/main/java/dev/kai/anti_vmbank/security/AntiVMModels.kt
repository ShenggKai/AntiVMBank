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

enum class SignalStrength {
    STRONG,
    WEAK
}

data class DetectionCheckResult(
    val group: DetectionGroup,
    val name: String,
    val result: Boolean,
    val score: Double,
    val weight: Double,
    val timeMs: Long,
    val signalStrength: SignalStrength = SignalStrength.WEAK,
    val hardRule: Boolean = false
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
    val bypassEnabled: Boolean,
    val triggeredHardRule: Boolean = false,
    val hardRuleReason: String? = null,
    val strongSignalCount: Int = 0,
    val weakSignalCount: Int = 0
)
