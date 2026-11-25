package com.servicebook.data

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject

data class AuthRequest(
    val requestId: String,
    val botUrl: String,
    val expiresIn: Int
)

enum class AuthRequestStatus {
    PENDING, APPROVED, REJECTED, EXPIRED
}

class AuthApiException(message: String, cause: Throwable? = null) : IOException(message, cause)

object AuthApiClient {
    private const val CONNECT_TIMEOUT_MS = 5_000
    private const val READ_TIMEOUT_MS = 5_000
    private const val MAX_RESPONSE_BYTES = 64 * 1024

    suspend fun createRequest(
        baseUrl: String,
        phone: String,
        mode: String,
        clientToken: String? = null
    ): AuthRequest =
        withContext(Dispatchers.IO) {
            require(mode == "register" || mode == "login") { "Неизвестный сценарий авторизации" }
            val payload = JSONObject().apply {
                put("phone", phone)
                put("mode", mode)
                if (clientToken != null) {
                    put("client_token", clientToken)
                }
            }
            val json = execute(baseUrl, "/auth/requests", "POST", payload.toString())
            try {
                AuthRequest(
                    requestId = json.getString("request_id"),
                    botUrl = json.getString("bot_url"),
                    expiresIn = json.getInt("expires_in")
                )
            } catch (error: JSONException) {
                throw AuthApiException("Сервер вернул некорректный ответ авторизации", error)
            }
        }

    suspend fun getStatus(baseUrl: String, requestId: String): AuthRequestStatus =
        withContext(Dispatchers.IO) {
            require(requestId.matches(Regex("[A-Za-z0-9_-]{20,64}"))) {
                "Некорректный идентификатор запроса"
            }
            val encodedId = URLEncoder.encode(requestId, Charsets.UTF_8.name())
            val json = execute(baseUrl, "/auth/requests/$encodedId", "GET", null)
            val status = try {
                json.getString("status")
            } catch (error: JSONException) {
                throw AuthApiException("Сервер вернул некорректный статус авторизации", error)
            }
            when (status) {
                "pending" -> AuthRequestStatus.PENDING
                "approved" -> AuthRequestStatus.APPROVED
                "rejected" -> AuthRequestStatus.REJECTED
                "expired" -> AuthRequestStatus.EXPIRED
                else -> throw AuthApiException("Сервер вернул неизвестный статус авторизации")
            }
        }

    private fun execute(baseUrl: String, path: String, method: String, body: String?): JSONObject {
        val normalizedBase = baseUrl.trim().trimEnd('/')
        if (!normalizedBase.startsWith("http://") && !normalizedBase.startsWith("https://")) {
            throw AuthApiException("Адрес локального сервера должен начинаться с http:// или https://")
        }
        val connection = try {
            (URL("$normalizedBase$path").openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                instanceFollowRedirects = false
                setRequestProperty("Accept", "application/json")
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
            }
        } catch (error: Exception) {
            throw AuthApiException("Не удалось подключиться к локальному серверу ServiceBook", error)
        }

        try {
            if (body != null) {
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val statusCode = connection.responseCode
            val stream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream?.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(4_096)
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > MAX_RESPONSE_BYTES) throw AuthApiException("Ответ локального сервера слишком большой")
                    output.write(buffer, 0, read)
                }
                output.toString(Charsets.UTF_8.name())
            }.orEmpty()

            if (statusCode !in 200..299) {
                val detail = try {
                    JSONObject(responseText).optString("detail").ifBlank { "Ошибка локального сервера (HTTP $statusCode)" }
                } catch (_: JSONException) {
                    "Ошибка локального сервера (HTTP $statusCode)"
                }
                throw AuthApiException(detail)
            }
            return try {
                JSONObject(responseText)
            } catch (error: JSONException) {
                throw AuthApiException("Сервер вернул некорректный JSON", error)
            }
        } catch (error: AuthApiException) {
            throw error
        } catch (error: Exception) {
            throw AuthApiException("Не удалось связаться с локальным сервером ServiceBook", error)
        } finally {
            connection.disconnect()
        }
    }
}
