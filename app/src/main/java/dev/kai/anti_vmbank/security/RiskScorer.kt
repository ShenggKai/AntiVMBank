package dev.kai.anti_vmbank.security

import kotlin.math.roundToInt

data class ScoringSnapshot(
    val score: Int,
    val level: RiskLevel,
    val groups: List<DetectionGroupResult>
)

object RiskScorer {

    private val groupWeights = linkedMapOf(
        DetectionGroup.BUILD to 0.50,
        DetectionGroup.ARTIFACT to 0.12,
        DetectionGroup.HARDWARE to 0.16,
        DetectionGroup.RUNTIME to 0.11,
        DetectionGroup.TELEPHONY to 0.11
    )

    fun score(checks: List<DetectionCheckResult>): ScoringSnapshot {
        val groups = DetectionGroup.values().map { group ->
            val groupChecks = checks.filter { it.group == group }
            val groupWeightSum = groupChecks.sumOf { it.weight }
            val groupScore = if (groupWeightSum == 0.0) {
                0.0
            } else {
                groupChecks.sumOf { it.score * it.weight } / groupWeightSum
            }

            DetectionGroupResult(
                group = group,
                score = groupScore.coerceIn(0.0, 1.0),
                weight = groupWeights[group] ?: 0.0,
                checks = groupChecks
            )
        }

        val rawScore = groups.sumOf { it.score * it.weight }
        val totalScore = (rawScore * 100.0).roundToInt().coerceIn(0, 100)

        return ScoringSnapshot(
            score = totalScore,
            level = RiskLevel.fromScore(totalScore),
            groups = groups
        )
    }
}
