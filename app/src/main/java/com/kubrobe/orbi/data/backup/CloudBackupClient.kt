package com.kubrobe.orbi.data.backup

import com.kubrobe.orbi.data.ai.AiProblem
import com.kubrobe.orbi.data.ai.AiResult
import com.kubrobe.orbi.data.prefs.SettingsStore
import com.kubrobe.orbi.domain.BackupCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** What is stored in the cloud right now. [uploaded] is an ISO time such as 2026-11-29T12:00:00.000Z. */
data class CloudBackupInfo(val size: Long, val uploaded: String)

/**
 * Keeps one copy of the already password-encrypted backup file in the user's own storage, through the
 * same Orbi proxy as the AI features. Only the encrypted file ever leaves the phone, over https.
 */
class CloudBackupClient(private val settings: SettingsStore) {

    /** Ok(null) means nothing has been uploaded yet. */
    suspend fun info(): AiResult<CloudBackupInfo?> = call("GET", "/v1/backup/info", null) { code, bytes ->
        if (code != HttpURLConnection.HTTP_OK) return@call null
        val json = JSONObject(String(bytes, Charsets.UTF_8))
        if (json.optBoolean("exists")) AiResult.Ok(CloudBackupInfo(json.optLong("size"), json.optString("uploaded"))) else AiResult.Ok(null)
    }

    suspend fun upload(file: ByteArray): AiResult<Unit> {
        val result = call("PUT", "/v1/backup", file) { code, _ -> if (code == HttpURLConnection.HTTP_OK) AiResult.Ok(Unit) else null }
        return result
    }

    /** The stored file, to be opened with the backup password. */
    suspend fun download(): AiResult<ByteArray> =
        call("GET", "/v1/backup", null) { code, bytes -> if (code == HttpURLConnection.HTTP_OK) AiResult.Ok(bytes) else null }

    /** [handle] returns a result for an expected status or null to fall through to the common error mapping. */
    private suspend fun <T> call(
        method: String,
        path: String,
        body: ByteArray?,
        handle: (code: Int, bytes: ByteArray) -> AiResult<T>?,
    ): AiResult<T> = withContext(Dispatchers.IO) {
        val s = settings.settings.first()
        if (!s.aiConfigured) return@withContext AiResult.Failed(AiProblem.NOT_SET_UP)
        val connection = try {
            (URL(s.aiUrl + path).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 60_000
                instanceFollowRedirects = false
                requestMethod = method
                setRequestProperty("Authorization", "Bearer ${s.aiToken}")
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/octet-stream")
                    setFixedLengthStreamingMode(body.size)
                }
            }
        } catch (e: IOException) {
            return@withContext AiResult.Failed(AiProblem.FAILED)
        }
        try {
            if (body != null) connection.outputStream.use { it.write(body) }
            val code = connection.responseCode
            val bytes = if (code == HttpURLConnection.HTTP_OK) connection.inputStream.use { read(it) } else ByteArray(0)
            handle(code, bytes)
                ?: when (code) {
                    401 -> AiResult.Failed(AiProblem.WRONG_TOKEN)
                    404 -> AiResult.Failed(AiProblem.FAILED)
                    413, 429, 502, 503 -> AiResult.Failed(AiProblem.BUSY)
                    else -> AiResult.Failed(AiProblem.FAILED)
                }
        } catch (e: IOException) {
            AiResult.Failed(AiProblem.NO_CONNECTION)
        } catch (e: org.json.JSONException) {
            AiResult.Failed(AiProblem.FAILED)
        } finally {
            connection.disconnect()
        }
    }

    /** Never reads more than a backup file can be. */
    private fun read(input: java.io.InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(32 * 1024)
        var total = 0L
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            total += n
            if (total > MAX_DOWNLOAD_BYTES) throw IOException("backup too large")
            out.write(buffer, 0, n)
        }
        return out.toByteArray()
    }

    private companion object {
        /** Backup file is the compressed data plus about 50 bytes; the plain limit is a safe upper bound. */
        val MAX_DOWNLOAD_BYTES = BackupCrypto.MAX_PLAIN_BYTES.toLong() + 1024
    }
}
