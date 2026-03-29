package dev.kai.anti_vmbank.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BankFormatters {

    private val moneyFormatter = NumberFormat.getInstance(Locale.forLanguageTag("vi-VN"))
    private val accountFormatter = Regex("(\\d{4})(?=\\d)")
    private val dateFormatter = SimpleDateFormat("HH:mm dd/MM/yyyy", Locale.forLanguageTag("vi-VN"))

    fun formatMoney(amount: Long): String {
        return "${moneyFormatter.format(amount)} đ"
    }

    fun formatAccountNumber(accountNumber: String): String {
        val digits = accountNumber.filter(Char::isDigit)
        if (digits.isEmpty()) {
            return accountNumber
        }

        return digits.replace(accountFormatter, "$1 ")
    }

    fun formatTime(timestamp: Long): String {
        return dateFormatter.format(Date(timestamp))
    }
}