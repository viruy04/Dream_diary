package com.example.dreamdiary.data

import android.content.Context
import com.example.dreamdiary.BuildConfig
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// Сетевой клиент для запросов
object NetworkClient {
    val client = HttpClient {
        install(ContentNegotiation) { // плагин Ktor для преобразования данных
            json(Json { // обработка JSON с помощью Kotlin Serialization
                ignoreUnknownKeys = true // лишние поля из ответа сервера игнорируем
            })
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 8000
        }
    }
}

// Ответ ZenQuotes
@Serializable
class QuoteDto(
    val q: String? = null, // текст
    val a: String? = null // автор
)

// Запрос к DeepL
@Serializable
class DeepLRequest(
    val text: List<String>,
    @SerialName("source_lang") val sourceLang: String, // с какого языка
    @SerialName("target_lang") val targetLang: String // на какой
)

@Serializable
class DeepLResponse(
    val translations: List<DeepLTranslation> = emptyList() // список вариантов переводов
)

@Serializable
class DeepLTranslation(
    val text: String? = null // переведённый текст
)

data class Quote(
    val text: String,
    val author: String,
    val translatedText: String? // перевод на русский, null - если перевести не удалось
) {
    // показ перевода, если нет - орига
    val displayText: String get() = translatedText ?: text
}

// Упрощенный репозиторий цитат без кэша и лишней логики
object QuoteRepository {

    private const val QUOTE_URL = "https://zenquotes.io/api/today"
    const val SITE_URL = "https://zenquotes.io/"
    private const val DEEPL_URL = "https://api-free.deepl.com/v2/translate"

    // Заглушка от ошибки
    fun getCached(context: Context): Quote? = null

    // Скачиваем цитату и сразу переводим ее "на лету" (без сохранения на диск и проверки дат)
    suspend fun loadToday(context: Context): Quote? {
        return try {
            // GET-запрос на ZenQuotes
            val response = NetworkClient.client.get(QUOTE_URL)
            if (!response.status.isSuccess()) return null

            val item = response.body<List<QuoteDto>>().firstOrNull() ?: return null
            val text = item.q.orEmpty().trim()
            val author = item.a.orEmpty().trim()

            // Если текст пустой или пришла заглушка лимита — null
            if (text.isEmpty() || author.equals("zenquotes.io", ignoreCase = true)) {
                return null
            }

            // Перевод
            val translated = translate(text)

            // Возврат цитаты
            Quote(text = text, author = author, translatedText = translated)
        } catch (e: Exception) {
            null
        }
    }

    // POST-запрос перевод на русский
    private suspend fun translate(text: String): String? {
        val key = BuildConfig.DEEPL_API_KEY
        if (key.isBlank()) return null

        return try {
            val response = NetworkClient.client.post(DEEPL_URL) {
                header("Authorization", "DeepL-Auth-Key $key")
                contentType(ContentType.Application.Json)
                setBody(DeepLRequest(listOf(text), "EN", "RU"))
            }

            if (response.status.isSuccess()) {
                response.body<DeepLResponse>().translations
                    .firstOrNull()?.text?.trim()?.ifEmpty { null }
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }
}