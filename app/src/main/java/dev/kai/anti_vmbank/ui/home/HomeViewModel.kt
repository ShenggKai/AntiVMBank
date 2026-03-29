package dev.kai.anti_vmbank.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.LiveData
import dev.kai.anti_vmbank.data.BankRepository
import dev.kai.anti_vmbank.data.BankState

class HomeViewModel : ViewModel() {

    val bankState: LiveData<BankState> = BankRepository.state
}