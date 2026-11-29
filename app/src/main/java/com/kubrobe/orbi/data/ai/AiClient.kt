package com.kubrobe.orbi.data.ai

import com.kubrobe.orbi.data.prefs.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Why an AI call didn't work, in terms the screen can explain. */
enum class AiProblem { NOT_SET_UP, NO_CONNECTION, WRONG_TOKEN, BUSY, FAILED }

sealed interface AiResult<out T> {
    data class Ok<T>(val value: T) : AiResult<T>
    data class Failed(val problem: AiProblem) : AiResult<Nothing>
}

/**
 * Talks to the user's own Orbi AI proxy (see /worker). The app never holds an AI key: it sends a fixed
 * kind of request with a shared token, over https only, with no redirects.
 */
class AiClient(private val settings: SettingsStore) {

    /** Which category name fits this payment text? Ok(null) means the AI wasn't sure. */
    suspend fun categorize(paymentText: String, categoryNames: List<String>): AiResult<String?> {
        val body = JSONObject()
            .put("merchant", paymentText.take(160))
            .put("categories", JSONArray(categoryNames.take(40)))
        return post("/v1/categorize", body) { json ->
            if (json.isNull("category")) null else json.optString("category").ifEmpty { null }
        }
    }

    /** [history] is the recent conversation as (fromUser, text) pairs, oldest first, not including [question]. */
    suspend fun chat(question: String, context: String, history: List<Pair<Boolean, String>> = emptyList()): AiResult<String> {
        val turns = JSONArray()
        history.takeLast(MAX_HISTORY).forEach { (fromUser, text) ->
            turns.put(JSONObject().put("role", if (fromUser) "user" else "model").put("text", text.take(600)))
        }
        val body = JSONObject().put("question", question.take(500)).put("context", context).put("history", turns)
        return post("/v1/chat", body) { json -> json.optString("answer") }
            .let { r -> if (r is AiResult.Ok && r.value.isBlank()) AiResult.Failed(AiProblem.FAILED) else r }
    }

    private suspend fun <T> post(path: String, body: JSONObject, parse: (JSONObject) -> T): AiResult<T> = withContext(Dispatchers.IO) {
        val s = settings.settings.first()
        if (s.aiUrl.isBlank() || s.aiToken.isBlank()) return@withContext AiResult.Failed(AiProblem.NOT_SET_UP)
        val connection = try {
            (URL(s.aiUrl + path).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 30_000
                instanceFollowRedirects = false
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer ${s.aiToken}")
            }
        } catch (e: IOException) {
            return@withContext AiResult.Failed(AiProblem.FAILED)
        }
        try {
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            when (connection.responseCode) {
                HttpURLConnection.HTTP_OK -> {
                    val text = connection.inputStream.use { readLimited(it) }
                    runCatching { AiResult.Ok(parse(JSONObject(text))) }.getOrElse { AiResult.Failed(AiProblem.FAILED) }
                }
                401 -> AiResult.Failed(AiProblem.WRONG_TOKEN)
                429, 502, 503 -> AiResult.Failed(AiProblem.BUSY)
                else -> AiResult.Failed(AiProblem.FAILED)
            }
        } catch (e: IOException) {
            AiResult.Failed(AiProblem.NO_CONNECTION)
        } finally {
            connection.disconnect()
        }
    }

    private fun readLimited(input: java.io.InputStream): String {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        var total = 0
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            total += n
            if (total > MAX_BODY_BYTES) throw IOException("response too large")
            out.write(buffer, 0, n)
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private companion object {
        const val MAX_BODY_BYTES = 64 * 1024
        const val MAX_HISTORY = 6
    }
}
