package dev.kai.anti_vmbank.ui.dashboard

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import com.google.android.material.card.MaterialCardView
import dev.kai.anti_vmbank.R
import dev.kai.anti_vmbank.databinding.FragmentDashboardBinding
import dev.kai.anti_vmbank.databinding.ItemDetectionCheckBinding
import dev.kai.anti_vmbank.security.AntiVMLogger
import dev.kai.anti_vmbank.security.AntiVMManager
import dev.kai.anti_vmbank.security.DetectionCheckResult
import dev.kai.anti_vmbank.security.DetectionGroup
import dev.kai.anti_vmbank.security.DetectionResult
import dev.kai.anti_vmbank.security.RiskLevel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DashboardFragment : Fragment() {

    private var _binding: FragmentDashboardBinding? = null
    private val binding get() = _binding!!
    private val viewModel: DashboardViewModel by viewModels()

    private lateinit var exportLogsLauncher: androidx.activity.result.ActivityResultLauncher<String>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        exportLogsLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) {
                val exported = AntiVMLogger.exportLatest(requireContext(), uri)
                if (!exported) {
                    Toast.makeText(requireContext(), getString(R.string.dashboard_export_failed), Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(requireContext(), getString(R.string.dashboard_export_success), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        AntiVMManager.initialize(requireContext())

        binding.buttonBypassContinue.setOnClickListener {
            AntiVMManager.setBypassEnabled(requireContext(), true)
            findNavController().popBackStack(R.id.navigation_home, false)
        }

        binding.buttonDisableAntiVm.setOnClickListener {
            val nextState = !AntiVMManager.isAntiVmDisabled(requireContext())
            AntiVMManager.setAntiVmDisabled(requireContext(), nextState)
        }

        binding.buttonExportLogs.setOnClickListener {
            exportLogsLauncher.launch(buildExportFileName())
        }

        viewModel.detectionResult.observe(viewLifecycleOwner) { result ->
            renderResult(result)
        }

        renderResult(viewModel.detectionResult.value)
    }

    private fun renderResult(result: DetectionResult?) {
        if (result == null) {
            binding.textDashboardState.text = getString(R.string.dashboard_state_loading)
            binding.textDetectionScore.text = getString(R.string.dashboard_score_loading)
            binding.textRiskLevel.text = getString(R.string.dashboard_level_loading)
            binding.textDashboardEmpty.isVisible = true
            binding.textDashboardEmpty.text = getString(R.string.dashboard_logs_empty)
            binding.checkLogContainer.removeAllViews()
            binding.buttonDisableAntiVm.text = getString(R.string.dashboard_action_disable)
            binding.buttonBypassContinue.text = getString(R.string.dashboard_action_bypass)
            return
        }

        binding.textDashboardState.text = getString(
            R.string.dashboard_state_format,
            result.durationMs,
            if (result.triggeredHardRule) getString(R.string.dashboard_flag_yes) else getString(R.string.dashboard_flag_no),
            result.strongSignalCount,
            result.weakSignalCount,
            if (result.disabled) getString(R.string.dashboard_flag_disabled) else getString(R.string.dashboard_flag_enabled),
            if (result.bypassEnabled) getString(R.string.dashboard_flag_bypass_on) else getString(R.string.dashboard_flag_bypass_off)
        )
        binding.textDetectionScore.text = result.score.toString()
        binding.textRiskLevel.text = riskLevelLabel(result.level)
        binding.textRiskLevel.setTextColor(
            requireContext().getColor(
                when (result.level) {
                    RiskLevel.SAFE -> R.color.bank_success
                    RiskLevel.SUSPICIOUS -> R.color.bank_accent
                    RiskLevel.HIGH -> R.color.bank_error
                }
            )
        )

        renderGroupBreakdown(result)
        renderChecks(result.checks)

        binding.buttonDisableAntiVm.text = if (result.disabled) {
            getString(R.string.dashboard_action_enable)
        } else {
            getString(R.string.dashboard_action_disable)
        }
        binding.buttonBypassContinue.text = if (result.bypassEnabled) {
            getString(R.string.dashboard_action_bypass_active)
        } else {
            getString(R.string.dashboard_action_bypass)
        }
    }

    private fun renderGroupBreakdown(result: DetectionResult) {
        binding.textBuildScore.text = formatGroup(result, DetectionGroup.BUILD)
        binding.textArtifactScore.text = formatGroup(result, DetectionGroup.ARTIFACT)
        binding.textHardwareScore.text = formatGroup(result, DetectionGroup.HARDWARE)
        binding.textRuntimeScore.text = formatGroup(result, DetectionGroup.RUNTIME)
        binding.textTelephonyScore.text = formatGroup(result, DetectionGroup.TELEPHONY)

        styleGroupSummaryRow(binding.cardBuildSummary, binding.textBuildScore, DetectionGroup.BUILD)
        styleGroupSummaryRow(binding.cardArtifactSummary, binding.textArtifactScore, DetectionGroup.ARTIFACT)
        styleGroupSummaryRow(binding.cardHardwareSummary, binding.textHardwareScore, DetectionGroup.HARDWARE)
        styleGroupSummaryRow(binding.cardRuntimeSummary, binding.textRuntimeScore, DetectionGroup.RUNTIME)
        styleGroupSummaryRow(binding.cardTelephonySummary, binding.textTelephonyScore, DetectionGroup.TELEPHONY)
    }

    private fun renderChecks(checks: List<DetectionCheckResult>) {
        binding.checkLogContainer.removeAllViews()
        binding.textDashboardEmpty.isVisible = checks.isEmpty()

        if (checks.isEmpty()) {
            return
        }

        checks.forEach { check ->
            val itemBinding = ItemDetectionCheckBinding.inflate(
                layoutInflater,
                binding.checkLogContainer,
                false
            )

            itemBinding.textCheckName.text = check.name
            itemBinding.textCheckDetails.text = getString(
                R.string.dashboard_check_details_format,
                check.group.name,
                check.signalStrength.name,
                check.result,
                String.format(Locale.US, "%.2f", check.score),
                String.format(Locale.US, "%.2f", check.weight),
                check.timeMs
            )

            styleCheckItem(itemBinding, check)

            binding.checkLogContainer.addView(itemBinding.root)
        }
    }

    private fun styleGroupSummaryRow(cardView: MaterialCardView, labelView: android.widget.TextView, group: DetectionGroup) {
        val groupColor = groupColor(group)
        cardView.setCardBackgroundColor(ColorUtils.setAlphaComponent(groupColor, 14))
        cardView.strokeColor = ColorUtils.setAlphaComponent(groupColor, 90)
        labelView.setTextColor(groupColor)
    }

    private fun styleCheckItem(itemBinding: ItemDetectionCheckBinding, check: DetectionCheckResult) {
        val groupColor = groupColor(check.group)

        itemBinding.root.setCardBackgroundColor(ContextCompat.getColor(requireContext(), R.color.bank_surface))
        itemBinding.root.setStrokeColor(ColorUtils.setAlphaComponent(groupColor, 110))
        itemBinding.viewCheckAccent.setBackgroundColor(groupColor)
        itemBinding.textCheckGroupBadge.setBackgroundColor(groupColor)
        itemBinding.textCheckGroupBadge.text = groupLabel(check.group)
        itemBinding.textCheckGroupBadge.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
        itemBinding.textCheckName.setTextColor(groupColor)
    }

    private fun groupColor(group: DetectionGroup): Int {
        val colorRes = when (group) {
            DetectionGroup.BUILD -> R.color.bank_group_build
            DetectionGroup.ARTIFACT -> R.color.bank_group_artifact
            DetectionGroup.HARDWARE -> R.color.bank_group_hardware
            DetectionGroup.RUNTIME -> R.color.bank_group_runtime
            DetectionGroup.TELEPHONY -> R.color.bank_group_telephony
        }

        return ContextCompat.getColor(requireContext(), colorRes)
    }

    private fun formatGroup(result: DetectionResult, group: DetectionGroup): String {
        val groupResult = result.groups.firstOrNull { it.group == group }
        return if (groupResult == null) {
            getString(R.string.dashboard_group_format, groupLabel(group), 0.0)
        } else {
            getString(
                R.string.dashboard_group_format,
                groupLabel(group),
                groupResult.score
            )
        }
    }

    private fun riskLevelLabel(level: RiskLevel): String {
        return when (level) {
            RiskLevel.SAFE -> getString(R.string.dashboard_level_safe)
            RiskLevel.SUSPICIOUS -> getString(R.string.dashboard_level_suspicious)
            RiskLevel.HIGH -> getString(R.string.dashboard_level_high)
        }
    }

    private fun groupLabel(group: DetectionGroup): String {
        return when (group) {
            DetectionGroup.BUILD -> getString(R.string.dashboard_group_build)
            DetectionGroup.ARTIFACT -> getString(R.string.dashboard_group_artifact)
            DetectionGroup.HARDWARE -> getString(R.string.dashboard_group_hardware)
            DetectionGroup.RUNTIME -> getString(R.string.dashboard_group_runtime)
            DetectionGroup.TELEPHONY -> getString(R.string.dashboard_group_telephony)
        }
    }

    private fun buildExportFileName(): String {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        return "anti_vm_logs_$timestamp.json"
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}