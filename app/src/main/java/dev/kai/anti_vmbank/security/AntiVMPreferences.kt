package dev.kai.anti_vmbank.security

import android.content.Context

object AntiVMPreferences {

    private const val PREFS_NAME = "anti_vm_security"
    private const val KEY_DISABLED = "anti_vm_disabled"
    private const val KEY_BYPASS = "anti_vm_bypass"
    private const val KEY_LAST_RESULT = "anti_vm_last_result"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isAntiVmDisabled(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_DISABLED, false)
    }

    fun setAntiVmDisabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_DISABLED, enabled).apply()
    }

    fun isBypassEnabled(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_BYPASS, false)
    }

    fun setBypassEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_BYPASS, enabled).apply()
    }

    fun getLatestResultJson(context: Context): String? {
        return prefs(context).getString(KEY_LAST_RESULT, null)
    }

    fun setLatestResultJson(context: Context, json: String) {
        prefs(context).edit().putString(KEY_LAST_RESULT, json).apply()
    }
}
