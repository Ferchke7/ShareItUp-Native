package uz.duda.shareitup.platform

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.cio.CIO
import java.io.File
import java.util.Properties

actual fun createPlatformHttpClient(block: HttpClientConfig<*>.() -> Unit): HttpClient =
    HttpClient(CIO) { block() }

actual object PlatformStore {
    private val file: File by lazy {
        val dir = File(System.getProperty("user.home") ?: ".", ".shareitup")
        if (!dir.exists()) dir.mkdirs()
        File(dir, "prefs.properties")
    }

    private val props: Properties by lazy {
        Properties().apply {
            if (file.exists()) {
                runCatching { file.inputStream().use { load(it) } }
            }
        }
    }

    @Synchronized
    actual fun getString(key: String): String? = props.getProperty(key)

    @Synchronized
    actual fun putString(key: String, value: String?) {
        if (value == null) props.remove(key) else props.setProperty(key, value)
        runCatching {
            file.outputStream().use { props.store(it, "ShareItUp Native Preferences") }
        }
    }
}

actual fun currentPlatformLabel(): String =
    "Desktop · ${System.getProperty("os.name") ?: "JVM"}"
