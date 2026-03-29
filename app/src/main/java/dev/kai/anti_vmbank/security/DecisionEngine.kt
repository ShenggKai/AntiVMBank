package dev.kai.anti_vmbank.security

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
    val evaluator: (Context) -> Boolean
)

object DecisionEngine {

    private val stageOneChecks = listOf(
        CheckSpec(DetectionGroup.BUILD, "Build Fingerprint", 0.35) { context ->
            isSuspiciousFingerprint()
        },
        CheckSpec(DetectionGroup.BUILD, "Build Model", 0.25) {
            isSuspiciousModel()
        },
        CheckSpec(DetectionGroup.BUILD, "Build Manufacturer", 0.15) {
            isSuspiciousManufacturer()
        },
        CheckSpec(DetectionGroup.BUILD, "CPU / ABI", 0.25) {
            isSuspiciousAbi()
        },
        CheckSpec(DetectionGroup.ARTIFACT, "QEMU Pipe", 0.40) {
            fileExists("/dev/qemu_pipe")
        },
        CheckSpec(DetectionGroup.ARTIFACT, "QEMU Socket", 0.30) {
            fileExists("/dev/socket/qemud") || fileExists("/dev/socket/qemu_pipe")
        },
        CheckSpec(DetectionGroup.ARTIFACT, "Emulator Artifacts", 0.30) {
            listOf(
                "/system/lib/libc_malloc_debug_qemu.so",
                "/system/bin/qemu-props",
                "/sys/qemu_trace",
                "/dev/qemu_trace"
            ).any(::fileExists)
        }
    )

    private val stageTwoChecks = listOf(
        CheckSpec(DetectionGroup.HARDWARE, "Accelerometer Missing", 0.30) { context ->
            missingSensor(context, android.hardware.Sensor.TYPE_ACCELEROMETER)
        },
        CheckSpec(DetectionGroup.HARDWARE, "Gyroscope Missing", 0.30) { context ->
            missingSensor(context, android.hardware.Sensor.TYPE_GYROSCOPE)
        },
        CheckSpec(DetectionGroup.HARDWARE, "Light Sensor Missing", 0.20) { context ->
            missingSensor(context, android.hardware.Sensor.TYPE_LIGHT)
        },
        CheckSpec(DetectionGroup.HARDWARE, "Proximity Sensor Missing", 0.20) { context ->
            missingSensor(context, android.hardware.Sensor.TYPE_PROXIMITY)
        },
        CheckSpec(DetectionGroup.TELEPHONY, "Telephony Feature Missing", 0.40) { context ->
            !context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
        },
        CheckSpec(DetectionGroup.TELEPHONY, "Phone Type None", 0.30) { context ->
            val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            telephonyManager == null || telephonyManager.phoneType == TelephonyManager.PHONE_TYPE_NONE
        },
        CheckSpec(DetectionGroup.TELEPHONY, "No SIM Card", 0.15) { context ->
            val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            telephonyManager == null || !telephonyManager.hasIccCard()
        },
        CheckSpec(DetectionGroup.TELEPHONY, "Operator Empty", 0.15) { context ->
            val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            telephonyManager == null || telephonyManager.networkOperatorName.isNullOrBlank()
        }
    )

    private val stageThreeChecks = listOf(
        CheckSpec(DetectionGroup.RUNTIME, "Debugger Connected", 0.50) {
            android.os.Debug.isDebuggerConnected() || android.os.Debug.waitingForDebugger()
        },
        CheckSpec(DetectionGroup.RUNTIME, "Timing Drift", 0.50) {
            hasSuspiciousTiming()
        }
    )

    suspend fun evaluate(context: Context): DetectionResult {
        val startedAt = SystemClock.elapsedRealtime()
        val collectedChecks = mutableListOf<DetectionCheckResult>()

        collectedChecks += runChecks(context, stageOneChecks)
        var snapshot = RiskScorer.score(collectedChecks)

        if (snapshot.level == RiskLevel.SAFE) {
            return snapshot.toDetectionResult(collectedChecks, startedAt)
        }

        collectedChecks += runChecks(context, stageTwoChecks)
        snapshot = RiskScorer.score(collectedChecks)

        if (snapshot.level != RiskLevel.SUSPICIOUS) {
            return snapshot.toDetectionResult(collectedChecks, startedAt)
        }

        collectedChecks += runChecks(context, stageThreeChecks)
        snapshot = RiskScorer.score(collectedChecks)
        return snapshot.toDetectionResult(collectedChecks, startedAt)
    }

    private fun ScoringSnapshot.toDetectionResult(
        checks: List<DetectionCheckResult>,
        startedAt: Long
    ): DetectionResult {
        return DetectionResult(
            score = score,
            level = level,
            groups = groups,
            checks = checks,
            timestampMs = System.currentTimeMillis(),
            durationMs = SystemClock.elapsedRealtime() - startedAt,
            blocked = false,
            disabled = false,
            bypassEnabled = false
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
                timeMs = elapsedMs
            )
        }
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

    private fun isSuspiciousManufacturer(): Boolean {
        val manufacturer = Build.MANUFACTURER.lowercase()
        val brand = Build.BRAND.lowercase()
        return manufacturer.contains("genymotion") ||
            manufacturer.contains("unknown") ||
            brand.contains("generic") ||
            brand.contains("sdk")
    }

    private fun isSuspiciousAbi(): Boolean {
        val abis = Build.SUPPORTED_ABIS.map { it.lowercase() }
        return abis.any { it.contains("x86") || it.contains("amd64") }
    }

    private fun fileExists(path: String): Boolean {
        return File(path).exists()
    }

    private fun missingSensor(context: Context, sensorType: Int): Boolean {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        return sensorManager?.getDefaultSensor(sensorType) == null
    }

    private fun hasSuspiciousTiming(): Boolean {
        val startedAt = SystemClock.elapsedRealtimeNanos()
        Thread.sleep(10)
        val elapsedMs = TimeUnit.NANOSECONDS.toMillis(SystemClock.elapsedRealtimeNanos() - startedAt)
        return elapsedMs < 5L || elapsedMs > 200L
    }
}
