package com.rork.foreheadz.services

import java.net.HttpURLConnection
import java.net.URL

/** Minimal blocking GET used from IO dispatchers. */
internal object Http {
    class Response(val code: Int, val body: ByteArray?)

    fun get(url: String, headers: Map<String, String> = emptyMap(), timeoutMs: Int = 15_000): Response {
        val connection = URL(url).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = timeoutMs
            connection.readTimeout = timeoutMs
            connection.useCaches = false
            headers.forEach { (key, value) -> connection.setRequestProperty(key, value) }
            val code = connection.responseCode
            val body = if (code == 200) connection.inputStream.use { it.readBytes() } else null
            Response(code, body)
        } finally {
            connection.disconnect()
        }
    }
}
