package dev.kai.anti_vmbank.ui.transfer

import android.text.Editable
import android.text.InputFilter
import android.text.TextWatcher
import android.text.method.DigitsKeyListener
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import dev.kai.anti_vmbank.R
import dev.kai.anti_vmbank.data.TransferResult
import dev.kai.anti_vmbank.databinding.FragmentTransferBinding
import dev.kai.anti_vmbank.security.AntiVMManager
import dev.kai.anti_vmbank.util.BankFormatters
import java.text.NumberFormat
import java.util.Locale

class TransferFragment : Fragment() {

    private var _binding: FragmentTransferBinding? = null
    private lateinit var viewModel: TransferViewModel
    private var isFormattingAccount = false
    private var isFormattingAmount = false
    private val moneyInputFormatter = NumberFormat.getInstance(Locale.forLanguageTag("vi-VN"))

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

        setupInputFormatting()

        binding.buttonConfirmTransfer.setOnClickListener {
            handleTransfer()
        }

        viewModel.bankState.observe(viewLifecycleOwner) { state ->
            binding.textCurrentBalance.text = BankFormatters.formatMoney(state.balance)
        }
    }

    private fun setupInputFormatting() {
        binding.inputRecipientAccount.keyListener = DigitsKeyListener.getInstance("0123456789")
        binding.inputAmount.keyListener = DigitsKeyListener.getInstance("0123456789")
        binding.inputRecipientAccount.filters = arrayOf(InputFilter.LengthFilter(19))
        binding.inputAmount.filters = arrayOf(InputFilter.LengthFilter(18))

        binding.inputRecipientAccount.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(text: CharSequence?, start: Int, count: Int, after: Int) = Unit

            override fun onTextChanged(text: CharSequence?, start: Int, before: Int, count: Int) = Unit

            override fun afterTextChanged(editable: Editable?) {
                if (isFormattingAccount) return

                val formatted = formatAccountInput(editable?.toString().orEmpty())
                if (editable?.toString().orEmpty() != formatted) {
                    isFormattingAccount = true
                    binding.inputRecipientAccount.setText(formatted)
                    binding.inputRecipientAccount.setSelection(formatted.length)
                    isFormattingAccount = false
                }
            }
        })

        binding.inputAmount.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(text: CharSequence?, start: Int, count: Int, after: Int) = Unit

            override fun onTextChanged(text: CharSequence?, start: Int, before: Int, count: Int) = Unit

            override fun afterTextChanged(editable: Editable?) {
                if (isFormattingAmount) return

                val formatted = formatAmountInput(editable?.toString().orEmpty())
                if (editable?.toString().orEmpty() != formatted) {
                    isFormattingAmount = true
                    binding.inputAmount.setText(formatted)
                    binding.inputAmount.setSelection(formatted.length)
                    isFormattingAmount = false
                }
            }
        })
    }

    private fun handleTransfer() {
        if (AntiVMManager.shouldBlockSensitiveAction()) {
            navigateToSecurityBlock()
            return
        }

        clearFieldErrors()

        val recipientName = binding.inputRecipientName.text?.toString()?.trim().orEmpty()
        val recipientAccount = normalizeAccountNumber(binding.inputRecipientAccount.text?.toString().orEmpty())
        val amountText = binding.inputAmount.text?.toString().orEmpty()
        val note = binding.inputNote.text?.toString()?.trim().orEmpty()
        val amount = normalizeAmount(amountText)
        val amountValue = amount ?: 0L

        var hasError = false

        if (recipientName.isBlank()) {
            binding.layoutRecipientName.error = getString(R.string.transfer_error_name)
            hasError = true
        }

        if (recipientAccount.isBlank()) {
            binding.layoutRecipientAccount.error = getString(R.string.transfer_error_account)
            hasError = true
        } else if (recipientAccount.length !in 8..16) {
            binding.layoutRecipientAccount.error = getString(R.string.transfer_error_account_format)
            hasError = true
        }

        if (amount == null || amount <= 0L) {
            binding.layoutAmount.error = getString(R.string.transfer_error_amount_format)
            hasError = true
        }

        if (hasError) return

        when (viewModel.transfer(recipientName, recipientAccount, amountValue, note)) {
            TransferResult.Success -> {
                clearForm()
                Toast.makeText(requireContext(), getString(R.string.transfer_success), Toast.LENGTH_SHORT).show()
            }

            TransferResult.BlockedBySecurity -> navigateToSecurityBlock()

            TransferResult.InvalidRecipientName -> binding.layoutRecipientName.error = getString(R.string.transfer_error_name)
            TransferResult.InvalidRecipientAccount -> binding.layoutRecipientAccount.error = getString(R.string.transfer_error_account_format)
            TransferResult.InvalidAmount -> binding.layoutAmount.error = getString(R.string.transfer_error_amount_format)
            TransferResult.InsufficientBalance -> binding.layoutAmount.error = getString(R.string.transfer_error_balance)
        }
    }

    private fun navigateToSecurityBlock() {
        if (findNavController().currentDestination?.id != R.id.securityBlockFragment) {
            findNavController().navigate(R.id.securityBlockFragment)
        }
    }

    private fun clearForm() {
        clearFieldErrors()
        binding.inputRecipientName.setText("")
        binding.inputRecipientAccount.setText("")
        binding.inputAmount.setText("")
        binding.inputNote.setText("")
    }

    private fun clearFieldErrors() {
        binding.layoutRecipientName.error = null
        binding.layoutRecipientAccount.error = null
        binding.layoutAmount.error = null
        binding.layoutNote.error = null
    }

    private fun normalizeAccountNumber(input: String): String {
        return input.filter(Char::isDigit).take(16)
    }

    private fun normalizeAmount(input: String): Long? {
        val digits = input.filter(Char::isDigit)
        return if (digits.isBlank()) null else digits.toLongOrNull()
    }

    private fun formatAccountInput(input: String): String {
        return BankFormatters.formatAccountNumber(normalizeAccountNumber(input))
    }

    private fun formatAmountInput(input: String): String {
        val digits = input.filter(Char::isDigit).trimStart('0')
        if (digits.isBlank()) {
            return ""
        }

        val amount = digits.toLongOrNull() ?: return ""
        return moneyInputFormatter.format(amount)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}