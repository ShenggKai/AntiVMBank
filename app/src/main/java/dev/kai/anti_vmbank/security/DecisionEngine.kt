package dev.kai.anti_vmbank.security

import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.SensorManager
import android.os.Build
import android.os.SystemClock
import android.telephony.TelephonyManager
import java.io.File
import java.util.concurrent.TimeUnit

private data class CheckSpec(
    val group: DetectionGroup,
    val name: String,
    val weight: Double,
    val signalStrength: SignalStrength,
    val hardRule: Boolean = false,
    val evaluator: (Context) -> Boolean
)

private data class StageAnalysis(
    val checks: List<DetectionCheckResult>,
    val hardRuleTriggered: Boolean,
    val hardRuleReason: String?,
    val strongSignalCount: Int,
    val weakSignalCount: Int,
    val snapshot: ScoringSnapshot
)

object DecisionEngine {

    private const val HIGH_RISK_STOP_SCORE = 70
    private const val HARD_SIGNAL_COUNT = 3

    private val stageOneChecks = listOf(
        CheckSpec(DetectionGroup.BUILD, "Build Fingerprint", 0.14, SignalStrength.STRONG) {
            isSuspiciousFingerprint()
        },
        CheckSpec(DetectionGroup.BUILD, "Build Model", 0.10, SignalStrength.STRONG) {
            isSuspiciousModel()
        },
        CheckSpec(DetectionGroup.BUILD, "Build Product", 0.14, SignalStrength.STRONG) {
            isSuspiciousProduct()
        },
        CheckSpec(DetectionGroup.BUILD, "Build Hardware", 0.16, SignalStrength.STRONG) {
            isSuspiciousHardware()
        },
        CheckSpec(DetectionGroup.BUILD, "Build Board", 0.12, SignalStrength.STRONG) {
            isSuspiciousBoard()
        },
        CheckSpec(DetectionGroup.BUILD, "Build Host", 0.10, SignalStrength.WEAK) {
            isSuspiciousHost()
        },
        CheckSpec(DetectionGroup.BUILD, "Build Bootloader", 0.10, SignalStrength.WEAK) {
            isSuspiciousBootloader()
        },
        CheckSpec(DetectionGroup.BUILD, "CPU / ABI", 0.08, SignalStrength.WEAK) {
            isSuspiciousAbi()
        },
        CheckSpec(DetectionGroup.BUILD, "CPU Core Count", 0.03, SignalStrength.WEAK) {
            isSuspiciousCoreCount(context = it)
        },
        CheckSpec(DetectionGroup.BUILD, "Memory Size", 0.03, SignalStrength.WEAK) {
            isSuspiciousMemorySize(it)
        },
        CheckSpec(DetectionGroup.BUILD, "ro.kernel.qemu", 0.22, SignalStrength.STRONG, hardRule = true) {
            isQemuKernelEnabled()
        },
        CheckSpec(DetectionGroup.BUILD, "ro.product.device", 0.10, SignalStrength.STRONG) {
            isSuspiciousSystemProperty("ro.product.device")
        },
        CheckSpec(DetectionGroup.BUILD, "ro.hardware", 0.10, SignalStrength.STRONG) {
            isSuspiciousSystemProperty("ro.hardware")
        },
        CheckSpec(DetectionGroup.ARTIFACT, "QEMU Socket", 0.05, SignalStrength.STRONG) {
            fileExists("/dev/socket/qemud") || fileExists("/dev/socket/qemu_pipe")
        },
        CheckSpec(DetectionGroup.ARTIFACT, "QEMU Pipe", 0.05, SignalStrength.STRONG) {
            fileExists("/dev/qemu_pipe")
        },
        CheckSpec(DetectionGroup.ARTIFACT, "QEMU Library", 0.03, SignalStrength.STRONG) {
            fileExists("/system/lib/libc_malloc_debug_qemu.so") || fileExists("/system/lib64/libc_malloc_debug_qemu.so")
        },
        CheckSpec(DetectionGroup.ARTIFACT, "QEMU Trace", 0.03, SignalStrength.STRONG) {
            fileExists("/sys/qemu_trace") || fileExists("/dev/qemu_trace")
        },
        CheckSpec(DetectionGroup.ARTIFACT, "TTY Drivers Goldfish", 0.04, SignalStrength.STRONG) {
            fileContains("/proc/tty/drivers", "goldfish")
        }
    )

    private val stageTwoChecks = listOf(
        CheckSpec(DetectionGroup.HARDWARE, "Accelerometer Missing", 0.28, SignalStrength.WEAK) {
            missingSensor(it, android.hardware.Sensor.TYPE_ACCELEROMETER)
        },
        CheckSpec(DetectionGroup.HARDWARE, "Gyroscope Missing", 0.24, SignalStrength.WEAK) {
            missingSensor(it, android.hardware.Sensor.TYPE_GYROSCOPE)
        },
        CheckSpec(DetectionGroup.HARDWARE, "Light Sensor Missing", 0.18, SignalStrength.WEAK) {
            missingSensor(it, android.hardware.Sensor.TYPE_LIGHT)
        },
        CheckSpec(DetectionGroup.HARDWARE, "Proximity Sensor Missing", 0.18, SignalStrength.WEAK) {
            missingSensor(it, android.hardware.Sensor.TYPE_PROXIMITY)
        },
        CheckSpec(DetectionGroup.TELEPHONY, "Telephony Feature Missing", 0.40, SignalStrength.WEAK) {
            !it.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
        },
        CheckSpec(DetectionGroup.TELEPHONY, "Phone Type None", 0.25, SignalStrength.WEAK) {
            val telephonyManager = it.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            telephonyManager == null || telephonyManager.phoneType == TelephonyManager.PHONE_TYPE_NONE
        },
        CheckSpec(DetectionGroup.TELEPHONY, "No SIM Card", 0.18, SignalStrength.WEAK) {
            val telephonyManager = it.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            telephonyManager == null || !telephonyManager.hasIccCard()
        },
        CheckSpec(DetectionGroup.TELEPHONY, "Operator Empty", 0.17, SignalStrength.WEAK) {
            val telephonyManager = it.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            telephonyManager == null || telephonyManager.networkOperatorName.isNullOrBlank()
        }
    )

    private val stageThreeChecks = listOf(
        CheckSpec(DetectionGroup.RUNTIME, "Debugger Connected", 0.50, SignalStrength.STRONG) {
            android.os.Debug.isDebuggerConnected() || android.os.Debug.waitingForDebugger()
        },
        CheckSpec(DetectionGroup.RUNTIME, "Timing Drift", 0.28, SignalStrength.WEAK) {
            hasSuspiciousTiming()
        },
        CheckSpec(DetectionGroup.RUNTIME, "Hook Delay", 0.22, SignalStrength.WEAK) {
            hasSuspiciousSystemScheduling()
        }
    )

    suspend fun evaluate(context: Context): DetectionResult {
        val startedAt = SystemClock.elapsedRealtime()
        val collectedChecks = mutableListOf<DetectionCheckResult>()

        val stageOne = runStage(context, stageOneChecks, startedAt, collectedChecks)
        if (stageOne.hardRuleTriggered || stageOne.strongSignalCount >= HARD_SIGNAL_COUNT || stageOne.snapshot.score >= HIGH_RISK_STOP_SCORE) {
            return buildResult(stageOne, collectedChecks, startedAt, stageOne.hardRuleTriggered, stageOne.hardRuleReason)
        }

        collectedChecks += runChecks(context, stageTwoChecks)
        val stageTwoSnapshot = RiskScorer.score(collectedChecks)
        val stageTwoStrongCount = collectedChecks.count { it.signalStrength == SignalStrength.STRONG && it.result }
        val stageTwoWeakCount = collectedChecks.count { it.signalStrength == SignalStrength.WEAK && it.result }
        val stageTwoHardRule = stageOne.hardRuleTriggered

        if (stageTwoSnapshot.score >= HIGH_RISK_STOP_SCORE) {
            return DetectionResult(
                score = stageTwoSnapshot.score,
                level = RiskLevel.HIGH,
                groups = stageTwoSnapshot.groups,
                checks = collectedChecks,
                timestampMs = System.currentTimeMillis(),
                durationMs = SystemClock.elapsedRealtime() - startedAt,
                blocked = false,
                disabled = false,
                bypassEnabled = false,
                triggeredHardRule = stageTwoHardRule,
                hardRuleReason = stageOne.hardRuleReason,
                strongSignalCount = stageTwoStrongCount,
                weakSignalCount = stageTwoWeakCount
            )
        }

        collectedChecks += runChecks(context, stageThreeChecks)
        val snapshot = RiskScorer.score(collectedChecks)
        return DetectionResult(
            score = snapshot.score,
            level = snapshot.level,
            groups = snapshot.groups,
            checks = collectedChecks,
            timestampMs = System.currentTimeMillis(),
            durationMs = SystemClock.elapsedRealtime() - startedAt,
            blocked = false,
            disabled = false,
            bypassEnabled = false,
            triggeredHardRule = stageTwoHardRule,
            hardRuleReason = stageOne.hardRuleReason,
            strongSignalCount = collectedChecks.count { it.signalStrength == SignalStrength.STRONG && it.result },
            weakSignalCount = collectedChecks.count { it.signalStrength == SignalStrength.WEAK && it.result }
        )
    }

    private fun runStage(
        context: Context,
        specs: List<CheckSpec>,
        startedAt: Long,
        collectedChecks: MutableList<DetectionCheckResult>
    ): StageAnalysis {
        val checks = runChecks(context, specs)
        collectedChecks += checks
        val snapshot = RiskScorer.score(collectedChecks)
        val hardRuleReason = determineHardRuleReason(checks)
        val hardRuleTriggered = hardRuleReason != null
        return StageAnalysis(
            checks = collectedChecks.toList(),
            hardRuleTriggered = hardRuleTriggered,
            hardRuleReason = hardRuleReason,
            strongSignalCount = collectedChecks.count { it.signalStrength == SignalStrength.STRONG && it.result },
            weakSignalCount = collectedChecks.count { it.signalStrength == SignalStrength.WEAK && it.result },
            snapshot = snapshot
        )
    }

    private fun buildResult(
        stage: StageAnalysis,
        checks: List<DetectionCheckResult>,
        startedAt: Long,
        hardRuleTriggered: Boolean,
        hardRuleReason: String?
    ): DetectionResult {
        val score = if (hardRuleTriggered) 100 else stage.snapshot.score
        return DetectionResult(
            score = score,
            level = RiskLevel.fromScore(score),
            groups = stage.snapshot.groups,
            checks = checks,
            timestampMs = System.currentTimeMillis(),
            durationMs = SystemClock.elapsedRealtime() - startedAt,
            blocked = false,
            disabled = false,
            bypassEnabled = false,
            triggeredHardRule = hardRuleTriggered,
            hardRuleReason = hardRuleReason,
            strongSignalCount = stage.strongSignalCount,
            weakSignalCount = stage.weakSignalCount
        )
    }

    private fun runChecks(
        context: Context,
        specs: List<CheckSpec>
    ): List<DetectionCheckResult> {
        return specs.map { spec ->
            val startedAt = SystemClock.elapsedRealtimeNanos()
            val suspicious = runCatching { spec.evaluator(context) }.getOrDefault(false)
            val elapsedMs = TimeUnit.NANOSECONDS.toMillis(SystemClock.elapsedRealtimeNanos() - startedAt)
            DetectionCheckResult(
                group = spec.group,
                name = spec.name,
                result = suspicious,
                score = if (suspicious) 1.0 else 0.0,
                weight = spec.weight,
                timeMs = elapsedMs,
                signalStrength = spec.signalStrength,
                hardRule = spec.hardRule && suspicious
            )
        }
    }

    private fun determineHardRuleReason(checks: List<DetectionCheckResult>): String? {
        val qemuKernelCheck = checks.firstOrNull { it.name == "ro.kernel.qemu" && it.result }
        if (qemuKernelCheck != null) {
            return "ro.kernel.qemu=1"
        }

        val buildFingerprintMatched = checks.firstOrNull { it.name == "Build Fingerprint" && it.result } != null
        val buildHardwareMatched = checks.firstOrNull { it.name == "Build Hardware" && it.result } != null
        if (buildFingerprintMatched && buildHardwareMatched) {
            return "fingerprint+hardware"
        }

        val strongSignals = checks.count { it.result && it.signalStrength == SignalStrength.STRONG }
        if (strongSignals >= HARD_SIGNAL_COUNT) {
            return "multiple-strong-signals"
        }

        return null
    }

    private fun isSuspiciousFingerprint(): Boolean {
        val fingerprint = Build.FINGERPRINT.lowercase()
        return fingerprint.contains("generic") ||
            fingerprint.contains("unknown") ||
            fingerprint.contains("emulator") ||
            fingerprint.contains("test-keys") ||
            fingerprint.contains("vbox") ||
            fingerprint.contains("sdk_gphone")
    }

    private fun isSuspiciousModel(): Boolean {
        val model = Build.MODEL.lowercase()
        return model.contains("android sdk built for x86") ||
            model.contains("emulator") ||
            model.contains("sdk") ||
            model.contains("genymotion")
    }

    private fun isSuspiciousProduct(): Boolean {
        val product = Build.PRODUCT.lowercase()
        return product.contains("sdk") ||
            product.contains("emulator") ||
            product.contains("generic") ||
            product.contains("vbox")
    }

    private fun isSuspiciousHardware(): Boolean {
        val hardware = Build.HARDWARE.lowercase()
        return hardware.contains("ranchu") ||
            hardware.contains("goldfish") ||
            hardware.contains("vbox")
    }

    private fun isSuspiciousBoard(): Boolean {
        val board = Build.BOARD.lowercase()
        return board.contains("goldfish") ||
            board.contains("ranchu") ||
            board.contains("qemu")
    }

    private fun isSuspiciousHost(): Boolean {
        return Build.HOST.lowercase().contains("android-build")
    }

    private fun isSuspiciousBootloader(): Boolean {
        val bootloader = Build.BOOTLOADER.lowercase()
        return bootloader.contains("unknown") ||
            bootloader.contains("emulator")
    }

    private fun isSuspiciousAbi(): Boolean {
        val abis = Build.SUPPORTED_ABIS.map { it.lowercase() }
        return abis.any { it.contains("x86") || it.contains("amd64") || it.contains("i686") }
    }

    private fun isSuspiciousSystemProperty(key: String): Boolean {
        val value = SystemPropertyReader.get(key, "").lowercase()
        return when (key) {
            "ro.product.device" -> value.contains("generic") || value.contains("sdk") || value.contains("emulator")
            "ro.hardware" -> value.contains("ranchu") || value.contains("goldfish") || value.contains("vbox")
            else -> false
        }
    }

    private fun isQemuKernelEnabled(): Boolean {
        return SystemPropertyReader.isTruthy("ro.kernel.qemu")
    }

    private fun fileExists(path: String): Boolean {
        return File(path).exists()
    }

    private fun fileContains(path: String, token: String): Boolean {
        return runCatching {
            File(path).useLines { lines ->
                lines.any { it.contains(token, ignoreCase = true) }
            }
        }.getOrDefault(false)
    }

    private fun missingSensor(context: Context, sensorType: Int): Boolean {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        return sensorManager?.getDefaultSensor(sensorType) == null
    }

    private fun isSuspiciousCoreCount(context: Context): Boolean {
        val cpuCount = Runtime.getRuntime().availableProcessors()
        return cpuCount == 4 || cpuCount == 8
    }

    private fun isSuspiciousMemorySize(context: Context): Boolean {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memoryInfo)
        val totalGb = memoryInfo.totalMem / (1024L * 1024L * 1024L)
        return totalGb == 2L || totalGb == 4L || totalGb == 6L || totalGb == 8L
    }

    private fun hasSuspiciousTiming(): Boolean {
        val startedAt = SystemClock.elapsedRealtimeNanos()
        Thread.sleep(10)
        val elapsedMs = TimeUnit.NANOSECONDS.toMillis(SystemClock.elapsedRealtimeNanos() - startedAt)
        return elapsedMs < 5L || elapsedMs > 200L
    }

    private fun hasSuspiciousSystemScheduling(): Boolean {
        val first = SystemClock.elapsedRealtimeNanos()
        Thread.yield()
        val second = SystemClock.elapsedRealtimeNanos()
        return TimeUnit.NANOSECONDS.toMicros(second - first) < 5L
    }
}