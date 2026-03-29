package dev.kai.anti_vmbank.data

interface BankStateSource {
    fun loadState(): BankState?
    fun saveState(state: BankState)
}