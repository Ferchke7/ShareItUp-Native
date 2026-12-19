package uz.duda.shareitup.platform

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig

expect fun createPlatformHttpClient(block: HttpClientConfig<*>.() -> Unit): HttpClient

expect object PlatformStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String?)
}

expect fun currentPlatformLabel(): String
