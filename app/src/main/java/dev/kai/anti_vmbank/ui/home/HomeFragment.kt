package dev.kai.anti_vmbank.ui.home

import android.os.Bundle
import android.os.SystemClock
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.core.view.isVisible
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import dev.kai.anti_vmbank.R
import dev.kai.anti_vmbank.data.BankTransaction
import dev.kai.anti_vmbank.databinding.FragmentHomeBinding
import dev.kai.anti_vmbank.databinding.ItemTransactionBinding
import dev.kai.anti_vmbank.util.BankFormatters

class HomeFragment : Fragment() {

    private companion object {
        const val SECRET_TAP_WINDOW_MS = 1_200L
        const val SECRET_TAP_TARGET = 5
    }

    private var _binding: FragmentHomeBinding? = null
    private lateinit var viewModel: HomeViewModel
    private var secretTapCount = 0
    private var secretTapStart = 0L

    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        viewModel = ViewModelProvider(this).get(HomeViewModel::class.java)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: android.os.Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.buttonHomeIcon.setOnClickListener {
            handleSecretTap()
        }

        viewModel.bankState.observe(viewLifecycleOwner) { state ->
            binding.textAccountHolderValue.text = state.ownerName
            binding.textAccountNumberValue.text = BankFormatters.formatAccountNumber(state.accountNumber)
            binding.textBalanceValue.text = BankFormatters.formatMoney(state.balance)
            renderRecentTransactions(state.transactions.take(3))
        }
    }

    private fun handleSecretTap() {
        val now = SystemClock.elapsedRealtime()
        if (now - secretTapStart > SECRET_TAP_WINDOW_MS) {
            secretTapCount = 0
            secretTapStart = now
        }

        if (secretTapCount == 0) {
            secretTapStart = now
        }

        secretTapCount += 1
        if (secretTapCount >= SECRET_TAP_TARGET) {
            secretTapCount = 0
            secretTapStart = 0L
            if (findNavController().currentDestination?.id != R.id.dashboardFragment) {
                findNavController().navigate(R.id.dashboardFragment)
            }
        }
    }

    private fun renderRecentTransactions(transactions: List<BankTransaction>) {
        binding.emptyRecentText.isVisible = transactions.isEmpty()
        binding.recentTransactionsContainer.isVisible = transactions.isNotEmpty()
        binding.recentTransactionsContainer.removeAllViews()

        transactions.forEach { transaction ->
            val itemBinding = ItemTransactionBinding.inflate(
                layoutInflater,
                binding.recentTransactionsContainer,
                false
            )

            itemBinding.transactionStatus.text = getString(R.string.transaction_outgoing)
            itemBinding.transactionName.text = transaction.recipientName
            itemBinding.transactionAccount.text = "${getString(R.string.transaction_account_prefix)} ${BankFormatters.formatAccountNumber(transaction.recipientAccount)}"
            itemBinding.transactionAmount.text = "-${BankFormatters.formatMoney(transaction.amount)}"
            itemBinding.transactionNote.text = "${getString(R.string.transaction_note_prefix)}: ${transaction.note}"
            itemBinding.transactionTime.text = "${getString(R.string.transaction_time_prefix)}: ${BankFormatters.formatTime(transaction.timestamp)}"

            binding.recentTransactionsContainer.addView(itemBinding.root)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        secretTapCount = 0
        secretTapStart = 0L
        _binding = null
    }
}