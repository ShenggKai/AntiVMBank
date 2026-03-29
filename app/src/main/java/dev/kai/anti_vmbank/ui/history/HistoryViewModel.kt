package dev.kai.anti_vmbank.ui.history

import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import dev.kai.anti_vmbank.data.BankRepository
import dev.kai.anti_vmbank.data.BankState

class HistoryViewModel : ViewModel() {

    val bankState: LiveData<BankState> = BankRepository.state
}