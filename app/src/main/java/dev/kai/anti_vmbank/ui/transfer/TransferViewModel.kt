package dev.kai.anti_vmbank.ui.transfer

import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import dev.kai.anti_vmbank.data.BankRepository
import dev.kai.anti_vmbank.data.BankState
import dev.kai.anti_vmbank.data.TransferResult

class TransferViewModel : ViewModel() {

    val bankState: LiveData<BankState> = BankRepository.state

    fun transfer(
        recipientName: String,
        recipientAccount: String,
        amount: Long,
        note: String
    ): TransferResult {
        return BankRepository.transfer(recipientName, recipientAccount, amount, note)
    }
}