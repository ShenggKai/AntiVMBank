package dev.kai.anti_vmbank.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class LocalBankStateSource(
    private val context: Context
) : BankStateSource {

    companion object {
        private const val PREFS_NAME = "bank_repository"
        private const val PREF_KEY_STATE = "bank_state"
        private const val SEED_FILE_NAME = "bank_seed.json"
    }

    override fun loadState(): BankState? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cachedState = prefs.getString(PREF_KEY_STATE, null)

        if (!cachedState.isNullOrBlank()) {
            return runCatching { parseState(cachedState) }.getOrNull()
        }

        val seedState = runCatching {
            context.assets.open(SEED_FILE_NAME).bufferedReader().use { reader ->
                parseState(reader.readText())
            }
        }.getOrNull()

        if (seedState != null) {
            saveState(seedState)
        }

        return seedState
    }

    override fun saveState(state: BankState) {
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
}