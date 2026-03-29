package dev.kai.anti_vmbank.ui.dashboard

import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import dev.kai.anti_vmbank.security.AntiVMManager
import dev.kai.anti_vmbank.security.DetectionResult

class DashboardViewModel : ViewModel() {

    val detectionResult: LiveData<DetectionResult?> = AntiVMManager.result
}