package dev.kai.anti_vmbank.security

object SystemPropertyReader {

    private val systemPropertiesClass = runCatching {
        Class.forName("android.os.SystemProperties")
    }.getOrNull()

    private val getMethod = runCatching {
        systemPropertiesClass?.getMethod("get", String::class.java, String::class.java)
    }.getOrNull()

    fun get(key: String, defaultValue: String = ""): String {
        return runCatching {
            getMethod?.invoke(null, key, defaultValue) as? String ?: defaultValue
        }.getOrDefault(defaultValue)
    }

    fun isTruthy(key: String): Boolean {
        val value = get(key, "0").trim().lowercase()
        return value == "1" || value == "true" || value == "y" || value == "yes"
    }
}
