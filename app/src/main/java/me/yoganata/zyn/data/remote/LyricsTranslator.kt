package me.yoganata.zyn.data.remote

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Translates lyric lines through an OpenAI-compatible chat endpoint supplied
 * by the user (base URL, model, and API key live in Settings).
 *
 * The provider returns a JSON object with a `lines` array aligned with the
 * input. Any shape mismatch falls back to the original lines so a broken
 * provider never blanks the lyrics panel.
 */
class LyricsTranslator(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()
) {
    /**
     * Translates [lines] into [targetLanguageName]. Blank lines stay blank.
     * Returns the original lines on any failure; the broad catch is
     * deliberate because any provider or network failure must fall back to
     * the untranslated lyrics instead of failing the panel.
     */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    suspend fun translateLines(
        lines: List<String>,
        baseUrl: String,
        model: String,
        apiKey: String,
        targetLanguageName: String
    ): List<String> = withContext(Dispatchers.IO) {
        val nonBlank = lines.mapIndexedNotNull { index, line ->
            if (line.isBlank()) null else index to line
        }
        if (nonBlank.isEmpty()) return@withContext lines
        val endpoint = normalizeEndpoint(baseUrl)
        val prompt = buildPrompt(nonBlank.map { it.second }, targetLanguageName)
        val body = JSONObject().apply {
            if (model.isNotBlank()) put("model", model)
            put(
                "messages", JSONArray().apply {
                    put(
                        JSONObject().apply {
                            put("role", "system")
                            put(
                                "content",
                                "You translate song lyrics. Reply with JSON only: " +
                                    """{"lines":["..."]}""" +
                                    " with exactly one entry per input line, in order. " +
                                    "Keep line breaks and blank lines empty."
                            )
                        }
                    )
                    put(
                        JSONObject().apply {
                            put("role", "user")
                            put("content", prompt)
                        }
                    )
                }
            )
            put("temperature", 0.2)
            put("max_tokens", 4096)
        }
        val request = Request.Builder()
            .url(endpoint)
            .post(body.toString().toRequestBody(JSON_MEDIA_TYPE))
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .apply {
                if (apiKey.isNotBlank()) header("Authorization", "Bearer ${apiKey.trim()}")
            }
            .build()
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext lines
                val text = response.body.string()
                val translated = parseTranslatedLines(text)
                if (translated == null || translated.size != nonBlank.size) {
                    return@withContext lines
                }
                val result = lines.toMutableList()
                nonBlank.forEachIndexed { position, (index, _) ->
                    val value = translated[position].trim()
                    if (value.isNotEmpty()) result[index] = value
                }
                result
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return@withContext lines
        }
    }

    /** Joins lines for the prompt with visible indices so alignment is checkable. */
    private fun buildPrompt(lines: List<String>, targetLanguageName: String): String =
        buildString {
            append("Translate each numbered lyric line into ")
            append(targetLanguageName)
            append(". Keep singing-natural wording. Return JSON ")
            append("""{"lines":[...]}""")
            append(" with exactly ")
            append(lines.size)
            append(" strings in the same order.\n")
            lines.forEachIndexed { index, line ->
                append(index + 1)
                append(": ")
                append(line)
                append('\n')
            }
        }

    /**
     * Romanizes [lines] through the same provider: the model returns one
     * Latin-script reading per input line. Blank and already-Latin lines pass
     * through untouched. Returns the original lines on any failure.
     */
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    suspend fun romanizeLines(
        lines: List<String>,
        baseUrl: String,
        model: String,
        apiKey: String
    ): List<String> = withContext(Dispatchers.IO) {
        val nonBlank = lines.mapIndexedNotNull { index, line ->
            if (line.isBlank() || isPurelyLatin(line)) null else index to line
        }
        if (nonBlank.isEmpty()) return@withContext lines
        val endpoint = normalizeEndpoint(baseUrl)
        val prompt = buildString {
            append("Romanize each numbered lyric line into plain ASCII Latin letters ")
            append("(pinyin for Chinese, romaji for Japanese, standard transliteration ")
            append("for Hangul/Cyrillic/Arabic). Preserve spacing and punctuation. ")
            append("Return JSON {\"lines\":[...]} with exactly ")
            append(nonBlank.size)
            append(" strings in the same order.\n")
            nonBlank.forEachIndexed { position, (_, line) ->
                append(position + 1)
                append(": ")
                append(line)
                append('\n')
            }
        }
        val body = JSONObject().apply {
            if (model.isNotBlank()) put("model", model)
            put(
                "messages", JSONArray().apply {
                    put(
                        JSONObject().apply {
                            put("role", "system")
                            put(
                                "content",
                                "You romanize song lyrics. Reply with JSON only: " +
                                    """{"lines":["..."]}""" +
                                    " with exactly one entry per input line, in order."
                            )
                        }
                    )
                    put(
                        JSONObject().apply {
                            put("role", "user")
                            put("content", prompt)
                        }
                    )
                }
            )
            put("temperature", 0.2)
            put("max_tokens", 4096)
        }
        val request = Request.Builder()
            .url(endpoint)
            .post(body.toString().toRequestBody(JSON_MEDIA_TYPE))
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .apply {
                if (apiKey.isNotBlank()) header("Authorization", "Bearer ${apiKey.trim()}")
            }
            .build()
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext lines
                val text = response.body.string()
                val romanized = parseTranslatedLines(text)
                if (romanized == null || romanized.size != nonBlank.size) {
                    return@withContext lines
                }
                val result = lines.toMutableList()
                nonBlank.forEachIndexed { position, (index, _) ->
                    val value = romanized[position].trim()
                    if (value.isNotEmpty()) result[index] = value
                }
                result
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return@withContext lines
        }
    }

    /** True when [text] holds no non-Latin script that needs romanizing. */
    private fun isPurelyLatin(text: String): Boolean {
        if (text.isBlank()) return true
        return text.all { char ->
            char.isWhitespace() ||
                char in 'a'..'z' || char in 'A'..'Z' || char in '0'..'9' ||
                char in "!\"#$%&'()*+,-./:;<=>?@[\\]^_`{|}~"
        }
    }

    /** The endpoint accepts a base URL, a `/chat/completions` URL, or blank. */
    private fun normalizeEndpoint(baseUrl: String): String {
        val trimmed = baseUrl.trim().trimEnd('/')
        return when {
            trimmed.isEmpty() -> DEFAULT_ENDPOINT
            trimmed.endsWith(CHAT_COMPLETIONS_PATH) -> trimmed
            else -> "$trimmed$CHAT_COMPLETIONS_PATH"
        }
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

        const val DEFAULT_ENDPOINT = "https://openrouter.ai/api/v1/chat/completions"
        const val CHAT_COMPLETIONS_PATH = "/chat/completions"

        /**
         * Reads the translated lines out of an OpenAI-compatible chat response.
         * Tolerant of code fences around the JSON and of a model that answers
         * with a bare array; returns `null` for anything else.
         */
        fun parseTranslatedLines(responseText: String): List<String>? {
            val content = extractContent(responseText) ?: responseText
            val unfenced = content.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .trim()
                .removeSuffix("```")
                .trim()
            val jsonText = if (unfenced.startsWith("{") || unfenced.startsWith("[")) {
                unfenced
            } else {
                val objectStart = unfenced.indexOf('{')
                val arrayStart = unfenced.indexOf('[')
                val start = listOf(objectStart, arrayStart)
                    .filter { it >= 0 }
                    .minOrNull()
                if (start == null) unfenced else unfenced.substring(start)
            }
            val lines = runCatching {
                val root = when {
                    jsonText.startsWith("{") -> JSONObject(jsonText)
                    jsonText.startsWith("[") -> JSONObject().put("lines", JSONArray(jsonText))
                    else -> return null
                }
                val array = root.optJSONArray("lines") ?: return null
                buildList {
                    for (index in 0 until array.length()) {
                        add(array.optString(index))
                    }
                }
            }.getOrNull() ?: return null
            return lines.takeIf { it.isNotEmpty() }
        }

        private fun extractContent(responseText: String): String? {
            val root = runCatching { JSONObject(responseText) }.getOrNull() ?: return null
            val choices = root.optJSONArray("choices") ?: return null
            val first = choices.optJSONObject(0) ?: return null
            val message = first.optJSONObject("message")
            val content = message?.optString("content")
            if (!content.isNullOrBlank()) return content
            val text = first.optString("text")
            return text.takeIf { it.isNotBlank() }
        }
    }
}
