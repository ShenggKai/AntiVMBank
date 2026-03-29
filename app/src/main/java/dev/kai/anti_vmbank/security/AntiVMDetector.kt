package dev.kai.anti_vmbank.security

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object AntiVMDetector {

    suspend fun detect(context: Context): DetectionResult = withContext(Dispatchers.Default) {
        val rawResult = DecisionEngine.evaluate(context.applicationContext)
        val disabled = AntiVMPreferences.isAntiVmDisabled(context.applicationContext)
        val bypassEnabled = AntiVMPreferences.isBypassEnabled(context.applicationContext)
        val blocked = rawResult.level == RiskLevel.HIGH && !disabled && !bypassEnabled

        rawResult.copy(
            blocked = blocked,
            disabled = disabled,
            bypassEnabled = bypassEnabled
        )
    }

    fun shouldBlock(context: Context): Boolean {
        val result = AntiVMLogger.loadLatest(context.applicationContext) ?: return false
        return result.level == RiskLevel.HIGH &&
            !AntiVMPreferences.isAntiVmDisabled(context.applicationContext) &&
            !AntiVMPreferences.isBypassEnabled(context.applicationContext)
    }

    fun safeResult(): DetectionResult {
        return DetectionResult(
            score = 0,
            level = RiskLevel.SAFE,
            groups = emptyList(),
            checks = emptyList(),
            timestampMs = System.currentTimeMillis(),
            durationMs = 0L,
            blocked = false,
            disabled = false,
            bypassEnabled = false
        )
    }
}
