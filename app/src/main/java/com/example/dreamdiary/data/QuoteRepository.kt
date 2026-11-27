package com.example.dreamdiary.data

import android.content.Context
import android.util.Log
import com.example.dreamdiary.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class Quote(
    val text: String,           // оригинал (английский)
    val author: String,
    val translatedText: String? // перевод на русский, null - если перевести не удалось
) {
    /** Что показывать на экране: перевод, а если его нет - оригинал. */
    val displayText: String get() = translatedText ?: text
}

/**
 * Цитата дня: ZenQuotes API (https://docs.zenquotes.io/zenquotes-documentation/)
 * + перевод на русский через DeepL API.
 *
 * Цитата и её перевод кэшируются на день: за сутки выполняется один запрос к ZenQuotes
 * (лимит бесплатного доступа - 5 запросов за 30 секунд) и один к DeepL.
 * Без интернета или без ключа DeepL показывается оригинал либо последняя сохранённая цитата.
 */
object QuoteRepository {

    private const val QUOTE_URL = "https://zenquotes.io/api/today"
    const val SITE_URL = "https://zenquotes.io/"

    // Ключи Free заканчиваются на ":fx" и работают только с api-free.deepl.com
    private const val DEEPL_FREE_URL = "https://api-free.deepl.com/v2/translate"
    private const val DEEPL_PRO_URL = "https://api.deepl.com/v2/translate"

    private const val PREFS_NAME = "dream_diary_quote"
    private const val KEY_TEXT = "text"
    private const val KEY_TRANSLATION = "translation"
    private const val KEY_AUTHOR = "author"
    private const val KEY_DATE = "date"

    private const val TIMEOUT_MS = 8000
    private const val LOG_TAG = "myLogs"

    /** Последняя сохранённая цитата (любого дня): показывается сразу, пока идёт запрос. */
    fun getCached(context: Context): Quote? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val text = prefs.getString(KEY_TEXT, null) ?: return null
        val author = prefs.getString(KEY_AUTHOR, null) ?: return null
        return Quote(text, author, prefs.getString(KEY_TRANSLATION, null))
    }

    /**
     * Цитата на сегодня.
     *  - есть цитата с переводом за сегодня - запросов нет;
     *  - есть цитата за сегодня без перевода - повторяется только перевод;
     *  - иначе запрашивается новая цитата и переводится;
     *  - если сервер недоступен - последняя сохранённая цитата или null.
     */
    suspend fun loadToday(context: Context): Quote? = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val today = DateUtils.todayIso()
        val cached = getCached(context)
        val cachedIsToday = prefs.getString(KEY_DATE, null) == today

        if (cached != null && cachedIsToday) {
            if (cached.translatedText != null || !isTranslationConfigured()) {
                return@withContext cached
            }
            val translation = translate(cached.text)
            if (translation == null) {
                return@withContext cached
            }
            prefs.edit().putString(KEY_TRANSLATION, translation).apply()
            return@withContext cached.copy(translatedText = translation)
        }

        val original = fetchQuote() ?: return@withContext cached
        val fresh = original.copy(translatedText = translate(original.text))

        val editor = prefs.edit()
            .putString(KEY_TEXT, fresh.text)
            .putString(KEY_AUTHOR, fresh.author)
            .putString(KEY_DATE, today)
        if (fresh.translatedText != null) {
            editor.putString(KEY_TRANSLATION, fresh.translatedText)
        } else {
            editor.remove(KEY_TRANSLATION)
        }
        editor.apply()
        fresh
    }

    private fun fetchQuote(): Quote? {
        return try {
            val connection = URL(QUOTE_URL).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "GET"
                connection.connectTimeout = TIMEOUT_MS
                connection.readTimeout = TIMEOUT_MS
                if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                    Log.d(LOG_TAG, "quote: HTTP ${connection.responseCode}")
                    null
                } else {
                    parseQuote(connection.inputStream.bufferedReader().use { it.readText() })
                }
            } finally {
                connection.disconnect()
            }
        } catch (e: Exception) {
            Log.d(LOG_TAG, "quote: request failed: ${e.message}")
            null
        }
    }

    /** Ответ - JSON-массив: [{"q": "текст", "a": "автор", ...}]. */
    private fun parseQuote(json: String): Quote? {
        val array = JSONArray(json)
        if (array.length() == 0) return null
        val item = array.getJSONObject(0)
        val text = item.optString("q").trim()
        val author = item.optString("a").trim()
        // при превышении лимита сервис может вернуть служебное сообщение вместо цитаты
        if (text.isEmpty() || author.equals("zenquotes.io", ignoreCase = true)) return null
        return Quote(text, author, null)
    }

    private fun isTranslationConfigured(): Boolean = BuildConfig.DEEPL_API_KEY.isNotBlank()

    /**
     * Перевод на русский через DeepL: POST /v2/translate,
     * заголовок Authorization: DeepL-Auth-Key <ключ>, тело {"text": [...], "target_lang": "RU"}.
     * Возвращает null, если ключа нет или запрос не удался.
     */
    private fun translate(text: String): String? {
        val key = BuildConfig.DEEPL_API_KEY
        if (key.isBlank()) return null

        return try {
            val url = if (key.endsWith(":fx")) DEEPL_FREE_URL else DEEPL_PRO_URL
            val connection = URL(url).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = TIMEOUT_MS
                connection.readTimeout = TIMEOUT_MS
                connection.doOutput = true
                connection.setRequestProperty("Authorization", "DeepL-Auth-Key $key")
                connection.setRequestProperty("Content-Type", "application/json")

                val body = JSONObject()
                    .put("text", JSONArray().put(text))
                    .put("source_lang", "EN")
                    .put("target_lang", "RU")
                    .toString()
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }

                if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                    // 403 - неверный ключ, 456 - исчерпана квота символов
                    Log.d(LOG_TAG, "deepl: HTTP ${connection.responseCode}")
                    null
                } else {
                    val response = connection.inputStream.bufferedReader().use { it.readText() }
                    JSONObject(response)
                        .getJSONArray("translations")
                        .getJSONObject(0)
                        .optString("text")
                        .trim()
                        .ifEmpty { null }
                }
            } finally {
                connection.disconnect()
            }
        } catch (e: Exception) {
            Log.d(LOG_TAG, "deepl: request failed: ${e.message}")
            null
        }
    }
}
