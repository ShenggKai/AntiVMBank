package dev.kai.anti_vmbank.security

import android.content.Context
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

object AntiVMManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val resultLiveData = MutableLiveData<DetectionResult?>()
    private var startupJob: Deferred<DetectionResult>? = null

    val result: LiveData<DetectionResult?> = resultLiveData

    fun initialize(context: Context) {
        val applicationContext = context.applicationContext
        val cachedResult = resultLiveData.value ?: AntiVMLogger.loadLatest(applicationContext)
        if (cachedResult != null) {
            resultLiveData.value = applyCurrentFlags(applicationContext, cachedResult)
        }
    }

    fun startBackgroundScan(context: Context, force: Boolean = false): Deferred<DetectionResult> {
        val activeJob = startupJob
        if (!force && activeJob != null && activeJob.isActive) {
            return activeJob
        }

        if (force || activeJob == null || activeJob.isCompleted || activeJob.isCancelled) {
            val job = scope.async {
                AntiVMDetector.detect(context.applicationContext)
            }
            startupJob = job
            return job
        }

        return activeJob
    }

    suspend fun awaitBackgroundScan(context: Context, force: Boolean = false): DetectionResult {
        val result = startBackgroundScan(context, force).await()
        publishResult(context.applicationContext, result)
        return result
    }

    fun currentResult(): DetectionResult? {
        return resultLiveData.value
    }

    fun shouldBlockSensitiveAction(context: Context): Boolean {
        val applicationContext = context.applicationContext
        val result = resultLiveData.value
            ?: AntiVMLogger.loadLatest(applicationContext)?.let { applyCurrentFlags(applicationContext, it) }
            ?: return false

        val disabled = AntiVMPreferences.isAntiVmDisabled(applicationContext)
        val bypassEnabled = AntiVMPreferences.isBypassEnabled(applicationContext)
        return result.level == RiskLevel.HIGH && !disabled && !bypassEnabled
    }

    fun shouldBlockSensitiveAction(): Boolean {
        val result = resultLiveData.value ?: return false
        return result.level == RiskLevel.HIGH && !result.disabled && !result.bypassEnabled
    }

    fun setBypassEnabled(context: Context, enabled: Boolean) {
        val applicationContext = context.applicationContext
        AntiVMPreferences.setBypassEnabled(applicationContext, enabled)
        refreshCurrentResult(applicationContext)
    }

    fun setAntiVmDisabled(context: Context, enabled: Boolean) {
        val applicationContext = context.applicationContext
        AntiVMPreferences.setAntiVmDisabled(applicationContext, enabled)
        refreshCurrentResult(applicationContext)
    }

    fun isAntiVmDisabled(context: Context): Boolean {
        return AntiVMPreferences.isAntiVmDisabled(context.applicationContext)
    }

    fun isBypassEnabled(context: Context): Boolean {
        return AntiVMPreferences.isBypassEnabled(context.applicationContext)
    }

    private fun publishResult(context: Context, result: DetectionResult) {
        val applicationContext = context.applicationContext
        val effectiveResult = applyCurrentFlags(applicationContext, result)
        AntiVMLogger.record(applicationContext, effectiveResult)
        resultLiveData.postValue(effectiveResult)
    }

    private fun refreshCurrentResult(context: Context) {
        val applicationContext = context.applicationContext
        val latestResult = resultLiveData.value ?: AntiVMLogger.loadLatest(applicationContext)
        if (latestResult != null) {
            resultLiveData.value = applyCurrentFlags(applicationContext, latestResult)
        }
    }

    private fun applyCurrentFlags(context: Context, result: DetectionResult): DetectionResult {
        val applicationContext = context.applicationContext
        val disabled = AntiVMPreferences.isAntiVmDisabled(applicationContext)
        val bypassEnabled = AntiVMPreferences.isBypassEnabled(applicationContext)
        val blocked = result.level == RiskLevel.HIGH && !disabled && !bypassEnabled
        return result.copy(
            blocked = blocked,
            disabled = disabled,
            bypassEnabled = bypassEnabled
        )
    }
}
