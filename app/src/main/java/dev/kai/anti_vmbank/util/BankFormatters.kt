package dev.kai.anti_vmbank.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object BankFormatters {

    private val moneyFormatter = NumberFormat.getInstance(Locale("vi", "VN"))
    private val dateFormatter = SimpleDateFormat("HH:mm dd/MM/yyyy", Locale("vi", "VN"))

    fun formatMoney(amount: Long): String {
        return "${moneyFormatter.format(amount)} đ"
    }

    fun formatTime(timestamp: Long): String {
        return dateFormatter.format(Date(timestamp))
    }
}