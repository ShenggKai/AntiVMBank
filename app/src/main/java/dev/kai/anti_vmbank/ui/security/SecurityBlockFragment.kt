package dev.kai.anti_vmbank.ui.security

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.addCallback
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import dev.kai.anti_vmbank.R
import dev.kai.anti_vmbank.databinding.FragmentSecurityBlockBinding
import dev.kai.anti_vmbank.util.SecretTapTracker

class SecurityBlockFragment : Fragment() {

    private var _binding: FragmentSecurityBlockBinding? = null
    private val binding get() = _binding!!
    private lateinit var secretTapTracker: SecretTapTracker

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSecurityBlockBinding.inflate(inflater, container, false)
        secretTapTracker = SecretTapTracker {
            if (findNavController().currentDestination?.id != R.id.dashboardFragment) {
                findNavController().navigate(R.id.dashboardFragment)
            }
        }
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner) {
            requireActivity().finishAffinity()
        }

        binding.buttonSecurityIcon.setOnClickListener {
            secretTapTracker.onTap()
        }

        binding.buttonCloseApp.setOnClickListener {
            requireActivity().finishAffinity()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        if (::secretTapTracker.isInitialized) {
            secretTapTracker.reset()
        }
        _binding = null
    }
}
