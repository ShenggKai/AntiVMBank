package dev.kai.anti_vmbank.data

import android.content.Context
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import dev.kai.anti_vmbank.security.AntiVMManager
import java.util.UUID

object BankRepository {

    private var stateSource: BankStateSource? = null
    private val stateLiveData = MutableLiveData<BankState>()

    val state: LiveData<BankState>
        get() = stateLiveData

    fun initialize(context: Context) {
        if (stateSource == null) {
            stateSource = LocalBankStateSource(context.applicationContext)
        }

        if (stateLiveData.value == null) {
            stateLiveData.value = stateSource?.loadState() ?: emptyState()
        }
    }

    fun transfer(
        recipientName: String,
        recipientAccount: String,
        amount: Long,
        note: String
    ): TransferResult {
        if (AntiVMManager.shouldBlockSensitiveAction()) {
            return TransferResult.BlockedBySecurity
        }

        val currentState = stateLiveData.value ?: return TransferResult.InvalidAmount
        val normalizedAccount = recipientAccount.filter(Char::isDigit)

        if (recipientName.isBlank()) return TransferResult.InvalidRecipientName
        if (normalizedAccount.isBlank()) return TransferResult.InvalidRecipientAccount
        if (normalizedAccount.length !in 8..16) return TransferResult.InvalidRecipientAccount
        if (amount <= 0L) return TransferResult.InvalidAmount
        if (amount > currentState.balance) return TransferResult.InsufficientBalance

        val transaction = BankTransaction(
            id = UUID.randomUUID().toString(),
            recipientName = recipientName,
            recipientAccount = normalizedAccount,
            amount = amount,
            note = note.ifBlank { "Chuyển khoản" },
            timestamp = System.currentTimeMillis()
        )

        val updatedState = currentState.copy(
            balance = currentState.balance - amount,
            transactions = listOf(transaction) + currentState.transactions
        )

        stateLiveData.value = updatedState
        stateSource?.saveState(updatedState)
        return TransferResult.Success
    }

    private fun emptyState(): BankState {
        return BankState(
            ownerName = "",
            accountNumber = "",
            balance = 0L,
            transactions = emptyList()
        )
    }
}