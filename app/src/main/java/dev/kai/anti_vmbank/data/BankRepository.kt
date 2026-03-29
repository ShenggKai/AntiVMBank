package dev.kai.anti_vmbank.data

import android.content.Context
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

object BankRepository {

    private const val PREFS_NAME = "bank_repository"
    private const val PREF_KEY_STATE = "bank_state"
    private const val SEED_FILE_NAME = "bank_seed.json"

    private var appContext: Context? = null
    private val stateLiveData = MutableLiveData<BankState>()

    val state: LiveData<BankState>
        get() = stateLiveData

    fun initialize(context: Context) {
        val applicationContext = context.applicationContext
        if (appContext == null) {
            appContext = applicationContext
        }

        if (stateLiveData.value == null) {
            stateLiveData.value = loadState()
        }
    }

    fun transfer(
        recipientName: String,
        recipientAccount: String,
        amount: Long,
        note: String
    ): TransferResult {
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
        persistState(updatedState)
        return TransferResult.Success
    }

    private fun loadState(): BankState {
        val context = appContext ?: return defaultState()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cachedState = prefs.getString(PREF_KEY_STATE, null)

        if (!cachedState.isNullOrBlank()) {
            return runCatching { parseState(cachedState) }.getOrElse { defaultState() }
        }

        val seedState = runCatching {
            context.assets.open(SEED_FILE_NAME).bufferedReader().use { reader ->
                parseState(reader.readText())
            }
        }.getOrElse { defaultState() }

        persistState(seedState)
        return seedState
    }

    private fun persistState(state: BankState) {
        val context = appContext ?: return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(PREF_KEY_STATE, serializeState(state)).apply()
    }

    private fun parseState(json: String): BankState {
        val root = JSONObject(json)
        val transactionsArray = root.optJSONArray("transactions") ?: JSONArray()
        val transactions = buildList {
            for (index in 0 until transactionsArray.length()) {
                val transaction = transactionsArray.getJSONObject(index)
                add(
                    BankTransaction(
                        id = transaction.optString("id", UUID.randomUUID().toString()),
                        recipientName = transaction.optString("recipientName", ""),
                        recipientAccount = transaction.optString("recipientAccount", ""),
                        amount = transaction.optLong("amount", 0L),
                        note = transaction.optString("note", ""),
                        timestamp = transaction.optLong("timestamp", System.currentTimeMillis())
                    )
                )
            }
        }

        return BankState(
            ownerName = root.optString("ownerName", ""),
            accountNumber = root.optString("accountNumber", ""),
            balance = root.optLong("balance", 0L),
            transactions = transactions
        )
    }

    private fun serializeState(state: BankState): String {
        val root = JSONObject()
        val transactionsArray = JSONArray()

        root.put("ownerName", state.ownerName)
        root.put("accountNumber", state.accountNumber)
        root.put("balance", state.balance)

        state.transactions.forEach { transaction ->
            val transactionJson = JSONObject()
            transactionJson.put("id", transaction.id)
            transactionJson.put("recipientName", transaction.recipientName)
            transactionJson.put("recipientAccount", transaction.recipientAccount)
            transactionJson.put("amount", transaction.amount)
            transactionJson.put("note", transaction.note)
            transactionJson.put("timestamp", transaction.timestamp)
            transactionsArray.put(transactionJson)
        }

        root.put("transactions", transactionsArray)
        return root.toString()
    }

    private fun defaultState(): BankState {
        return BankState(
            ownerName = "Nguyễn Văn Minh",
            accountNumber = "0123456789",
            balance = 25_480_000L,
            transactions = listOf(
                BankTransaction(
                    id = "TXN-001",
                    recipientName = "Trần Thảo Vy",
                    recipientAccount = "9988776655",
                    amount = 350_000L,
                    note = "Tiền ăn trưa",
                    timestamp = 1742889600000L
                ),
                BankTransaction(
                    id = "TXN-002",
                    recipientName = "Cửa hàng tiện lợi",
                    recipientAccount = "1002003004",
                    amount = 82_000L,
                    note = "Thanh toán mua hàng",
                    timestamp = 1742803200000L
                ),
                BankTransaction(
                    id = "TXN-003",
                    recipientName = "Nguyễn Hải Nam",
                    recipientAccount = "8899001122",
                    amount = 1_250_000L,
                    note = "Hoàn tiền đặt cọc",
                    timestamp = 1742716800000L
                )
            )
        )
    }
}