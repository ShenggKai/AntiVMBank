package dev.kai.anti_vmbank.ui.transfer

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import dev.kai.anti_vmbank.R
import dev.kai.anti_vmbank.data.TransferResult
import dev.kai.anti_vmbank.databinding.FragmentTransferBinding
import dev.kai.anti_vmbank.util.BankFormatters

class TransferFragment : Fragment() {

    private var _binding: FragmentTransferBinding? = null
    private lateinit var viewModel: TransferViewModel

    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTransferBinding.inflate(inflater, container, false)
        viewModel = ViewModelProvider(this).get(TransferViewModel::class.java)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.buttonConfirmTransfer.setOnClickListener {
            handleTransfer()
        }

        viewModel.bankState.observe(viewLifecycleOwner) { state ->
            binding.textCurrentBalance.text = BankFormatters.formatMoney(state.balance)
        }
    }

    private fun handleTransfer() {
        val recipientName = binding.inputRecipientName.text?.toString()?.trim().orEmpty()
        val recipientAccount = binding.inputRecipientAccount.text?.toString()?.trim().orEmpty()
        val amountText = binding.inputAmount.text?.toString()?.trim().orEmpty()
        val note = binding.inputNote.text?.toString()?.trim().orEmpty()
        val amount = amountText.toLongOrNull()

        if (recipientName.isBlank()) {
            showError(R.string.transfer_error_name)
            return
        }

        if (recipientAccount.isBlank()) {
            showError(R.string.transfer_error_account)
            return
        }

        if (amount == null || amount <= 0L) {
            showError(R.string.transfer_error_amount)
            return
        }

        when (viewModel.transfer(recipientName, recipientAccount, amount, note)) {
            TransferResult.Success -> {
                binding.inputRecipientName.setText("")
                binding.inputRecipientAccount.setText("")
                binding.inputAmount.setText("")
                binding.inputNote.setText("")
                Toast.makeText(requireContext(), getString(R.string.transfer_success), Toast.LENGTH_SHORT).show()
            }

            TransferResult.InvalidRecipientName -> showError(R.string.transfer_error_name)
            TransferResult.InvalidRecipientAccount -> showError(R.string.transfer_error_account)
            TransferResult.InvalidAmount -> showError(R.string.transfer_error_amount)
            TransferResult.InsufficientBalance -> showError(R.string.transfer_error_balance)
        }
    }

    private fun showError(messageRes: Int) {
        Toast.makeText(requireContext(), getString(messageRes), Toast.LENGTH_SHORT).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}