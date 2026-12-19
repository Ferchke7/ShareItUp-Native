package uz.duda.shareitup.platform

import android.content.Context
import android.content.SharedPreferences
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.cio.CIO
import java.util.concurrent.ConcurrentHashMap

actual fun createPlatformHttpClient(block: HttpClientConfig<*>.() -> Unit): HttpClient =
    HttpClient(CIO) { block() }

actual object PlatformStore {
    private var prefs: SharedPreferences? = null
    private val memoryFallback = ConcurrentHashMap<String, String>()

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences("shareitup_prefs", Context.MODE_PRIVATE)
    }

    actual fun getString(key: String): String? {
        val p = prefs
        return if (p != null) p.getString(key, null) else memoryFallback[key]
    }

    actual fun putString(key: String, value: String?) {
        val p = prefs
        if (p != null) {
            p.edit().apply {
                if (value == null) remove(key) else putString(key, value)
            }.apply()
        } else {
            if (value == null) memoryFallback.remove(key) else memoryFallback[key] = value
        }
    }
}

actual fun currentPlatformLabel(): String = "Android"
