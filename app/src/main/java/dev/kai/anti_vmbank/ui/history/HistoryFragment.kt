package dev.kai.anti_vmbank.ui.history

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import dev.kai.anti_vmbank.R
import dev.kai.anti_vmbank.data.BankTransaction
import dev.kai.anti_vmbank.databinding.FragmentHistoryBinding
import dev.kai.anti_vmbank.databinding.ItemTransactionBinding
import dev.kai.anti_vmbank.util.BankFormatters

class HistoryFragment : Fragment() {

    private var _binding: FragmentHistoryBinding? = null
    private lateinit var viewModel: HistoryViewModel

    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHistoryBinding.inflate(inflater, container, false)
        viewModel = ViewModelProvider(this).get(HistoryViewModel::class.java)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewModel.bankState.observe(viewLifecycleOwner) { state ->
            val transactions = state.transactions
            binding.textHistoryCount.text = getString(R.string.history_count_format, transactions.size)
            renderTransactions(transactions)
        }
    }

    private fun renderTransactions(transactions: List<BankTransaction>) {
        binding.emptyHistoryText.isVisible = transactions.isEmpty()
        binding.historyContainer.isVisible = transactions.isNotEmpty()
        binding.historyContainer.removeAllViews()

        transactions.forEach { transaction ->
            val itemBinding = ItemTransactionBinding.inflate(
                layoutInflater,
                binding.historyContainer,
                false
            )

            itemBinding.transactionStatus.text = getString(R.string.transaction_outgoing)
            itemBinding.transactionName.text = transaction.recipientName
            itemBinding.transactionAccount.text = "${getString(R.string.transaction_account_prefix)} ${BankFormatters.formatAccountNumber(transaction.recipientAccount)}"
            itemBinding.transactionAmount.text = "-${BankFormatters.formatMoney(transaction.amount)}"
            itemBinding.transactionNote.text = "${getString(R.string.transaction_note_prefix)}: ${transaction.note}"
            itemBinding.transactionTime.text = "${getString(R.string.transaction_time_prefix)}: ${BankFormatters.formatTime(transaction.timestamp)}"

            binding.historyContainer.addView(itemBinding.root)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}