package dev.kai.anti_vmbank.util

import android.os.SystemClock

class SecretTapTracker(
    private val tapTarget: Int = 5,
    private val tapWindowMs: Long = 1_200L,
    private val onTriggered: () -> Unit
) {

    private var tapCount = 0
    private var tapStartMs = 0L

    fun onTap() {
        val now = SystemClock.elapsedRealtime()
        if (now - tapStartMs > tapWindowMs) {
            tapCount = 0
            tapStartMs = now
        }

        if (tapCount == 0) {
            tapStartMs = now
        }

        tapCount += 1
        if (tapCount >= tapTarget) {
            reset()
            onTriggered()
        }
    }

    fun reset() {
        tapCount = 0
        tapStartMs = 0L
    }
}