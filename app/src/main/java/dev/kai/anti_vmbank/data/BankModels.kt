package dev.kai.anti_vmbank.data

data class BankState(
    val ownerName: String,
    val accountNumber: String,
    val balance: Long,
    val transactions: List<BankTransaction>
)

data class BankTransaction(
    val id: String,
    val recipientName: String,
    val recipientAccount: String,
    val amount: Long,
    val note: String,
    val timestamp: Long
)

sealed class TransferResult {
    data object Success : TransferResult()
    data object InvalidRecipientName : TransferResult()
    data object InvalidRecipientAccount : TransferResult()
    data object InvalidAmount : TransferResult()
    data object InsufficientBalance : TransferResult()
    data object BlockedBySecurity : TransferResult()
}