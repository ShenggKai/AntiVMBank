package dev.kai.anti_vmbank.security

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.nio.charset.StandardCharsets

object AntiVMLogger {

    fun record(context: Context, result: DetectionResult) {
        AntiVMPreferences.setLatestResultJson(context.applicationContext, result.toJsonObject().toString())
    }

    fun loadLatest(context: Context): DetectionResult? {
        val json = AntiVMPreferences.getLatestResultJson(context.applicationContext) ?: return null
        return runCatching { JSONObject(json).toDetectionResult() }.getOrNull()
    }

    fun exportLatest(context: Context, uri: Uri): Boolean {
        val json = AntiVMPreferences.getLatestResultJson(context.applicationContext)
            ?: loadLatest(context.applicationContext)?.toJsonObject()?.toString(2)
            ?: return false

        return runCatching {
            context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                outputStream.write(json.toByteArray(StandardCharsets.UTF_8))
                outputStream.flush()
            } ?: return false
            true
        }.getOrDefault(false)
    }

    private fun DetectionResult.toJsonObject(): JSONObject {
        val root = JSONObject()
        root.put("score", score)
        root.put("level", level.name)
        root.put("timestamp_ms", timestampMs)
        root.put("duration_ms", durationMs)
        root.put("blocked", blocked)
        root.put("disabled", disabled)
        root.put("bypass_enabled", bypassEnabled)
        root.put("triggered_hard_rule", triggeredHardRule)
        root.put("hard_rule_reason", hardRuleReason ?: JSONObject.NULL)
        root.put("strong_signal_count", strongSignalCount)
        root.put("weak_signal_count", weakSignalCount)

        val groupsArray = JSONArray()
        groups.forEach { group ->
            val groupJson = JSONObject()
            groupJson.put("group", group.group.name)
            groupJson.put("score", group.score)
            groupJson.put("weight", group.weight)

            val checksArray = JSONArray()
            group.checks.forEach { check ->
                checksArray.put(check.toJsonObject())
            }
            groupJson.put("checks", checksArray)
            groupsArray.put(groupJson)
        }
        root.put("groups", groupsArray)

        val checksArray = JSONArray()
        checks.forEach { check ->
            checksArray.put(check.toJsonObject())
        }
        root.put("checks", checksArray)
        return root
    }

    private fun DetectionCheckResult.toJsonObject(): JSONObject {
        return JSONObject().apply {
            put("group", group.name)
            put("name", name)
            put("result", result)
            put("score", score)
            put("weight", weight)
            put("time_ms", timeMs)
            put("signal_strength", signalStrength.name)
            put("hard_rule", hardRule)
        }
    }

    private fun JSONObject.toDetectionResult(): DetectionResult {
        val checksArray = optJSONArray("checks") ?: JSONArray()
        val checks = buildList {
            for (index in 0 until checksArray.length()) {
                add(checksArray.getJSONObject(index).toDetectionCheckResult())
            }
        }

        val groupsArray = optJSONArray("groups") ?: JSONArray()
        val groups = buildList {
            for (index in 0 until groupsArray.length()) {
                add(groupsArray.getJSONObject(index).toDetectionGroupResult())
            }
        }

        return DetectionResult(
            score = optInt("score", 0),
            level = RiskLevel.valueOf(optString("level", RiskLevel.SAFE.name)),
            groups = if (groups.isEmpty()) RiskScorer.score(checks).groups else groups,
            checks = checks,
            timestampMs = optLong("timestamp_ms", System.currentTimeMillis()),
            durationMs = optLong("duration_ms", 0L),
            blocked = optBoolean("blocked", false),
            disabled = optBoolean("disabled", false),
            bypassEnabled = optBoolean("bypass_enabled", false),
            triggeredHardRule = optBoolean("triggered_hard_rule", false),
            hardRuleReason = if (isNull("hard_rule_reason")) null else optString("hard_rule_reason").takeIf { it.isNotBlank() && it != "null" },
            strongSignalCount = optInt("strong_signal_count", checks.count { it.signalStrength == SignalStrength.STRONG && it.result }),
            weakSignalCount = optInt("weak_signal_count", checks.count { it.signalStrength == SignalStrength.WEAK && it.result })
        )
    }

    private fun JSONObject.toDetectionCheckResult(): DetectionCheckResult {
        return DetectionCheckResult(
            group = DetectionGroup.valueOf(optString("group", DetectionGroup.BUILD.name)),
            name = optString("name", ""),
            result = optBoolean("result", false),
            score = optDouble("score", 0.0),
            weight = optDouble("weight", 0.0),
            timeMs = optLong("time_ms", 0L),
            signalStrength = SignalStrength.valueOf(optString("signal_strength", SignalStrength.WEAK.name)),
            hardRule = optBoolean("hard_rule", false)
        )
    }

    private fun JSONObject.toDetectionGroupResult(): DetectionGroupResult {
        val checksArray = optJSONArray("checks") ?: JSONArray()
        val checks = buildList {
            for (index in 0 until checksArray.length()) {
                add(checksArray.getJSONObject(index).toDetectionCheckResult())
            }
        }

        return DetectionGroupResult(
            group = DetectionGroup.valueOf(optString("group", DetectionGroup.BUILD.name)),
            score = optDouble("score", 0.0),
            weight = optDouble("weight", 0.0),
            checks = checks
        )
    }
}
