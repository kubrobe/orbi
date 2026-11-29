package com.kubrobe.orbi.data.rates

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.domain.RateTable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.IOException
import java.math.BigDecimal
import java.net.HttpURLConnection
import java.net.URL

private val Context.ratesStore: DataStore<Preferences> by preferencesDataStore(name = "orbi_rates")

/**
 * Official Central Bank of Uzbekistan rates, cached on the phone so conversion works offline.
 * Only USD and KRW are kept (UZS is the base).
 */
class RatesRepository(private val context: Context) {
    private val ratesKey = stringPreferencesKey("rates")
    private val dateKey = stringPreferencesKey("rate_date")
    private val fetchedKey = longPreferencesKey("fetched_at")
    private val refreshLock = Mutex()

    val rates: Flow<RateTable> = context.ratesStore.data.map { prefs ->
        RateTable(
            uzsPerUnit = RateTable.decode(prefs[ratesKey] ?: ""),
            rateDate = prefs[dateKey] ?: "",
            fetchedAt = prefs[fetchedKey] ?: 0L,
        )
    }

    /**
     * Downloads fresh rates when the cache is older than [maxAgeMillis] (or [force]).
     * Never throws: on any failure the old cached rates stay in place.
     * @return true when new rates were saved.
     */
    suspend fun refreshIfStale(force: Boolean = false, maxAgeMillis: Long = SIX_HOURS): Boolean = refreshLock.withLock {
        val current = rates.first()
        val age = System.currentTimeMillis() - current.fetchedAt
        if (!force && current.uzsPerUnit.isNotEmpty() && age in 0 until maxAgeMillis) return@withLock false
        val fetched = runCatching { download() }.getOrNull() ?: return@withLock false
        context.ratesStore.edit {
            it[ratesKey] = RateTable.encode(fetched.uzsPerUnit)
            it[dateKey] = fetched.rateDate
            it[fetchedKey] = System.currentTimeMillis()
        }
        true
    }

    private suspend fun download(): RateTable? = withContext(Dispatchers.IO) {
        val connection = (URL(CBU_URL).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 10_000
            instanceFollowRedirects = false // https only; never follow to another host
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
        }
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
            val body = connection.inputStream.use { input ->
                val bytes = input.readNBytesCompat(MAX_BODY_BYTES + 1)
                if (bytes.size > MAX_BODY_BYTES) throw IOException("response too large")
                String(bytes, Charsets.UTF_8)
            }
            parse(body)
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private const val CBU_URL = "https://cbu.uz/uz/arkhiv-kursov-valyut/json/"
        private const val MAX_BODY_BYTES = 512 * 1024
        const val SIX_HOURS = 6L * 60 * 60 * 1000

        /** Parses CBU's JSON array. Rejects the whole response if a needed currency looks wrong. */
        fun parse(json: String): RateTable? {
            val array = runCatching { JSONArray(json) }.getOrNull() ?: return null
            val wanted = setOf(CurrencyCode.USD, CurrencyCode.KRW)
            val result = mutableMapOf<CurrencyCode, BigDecimal>()
            var date = ""
            for (i in 0 until array.length()) {
                val row = array.optJSONObject(i) ?: continue
                val code = CurrencyCode.entries.firstOrNull { it.name == row.optString("Ccy") } ?: continue
                if (code !in wanted) continue
                val perUnit = RateTable.perUnit(row.optString("Rate"), row.optString("Nominal", "1")) ?: return null
                result[code] = perUnit
                if (date.isEmpty()) date = row.optString("Date").take(10)
            }
            if (result.keys != wanted) return null
            return RateTable(result, date)
        }
    }
}

/** InputStream.readNBytes needs API 33; this reads at most [limit] bytes on any version. */
private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8 * 1024)
    var total = 0
    while (total < limit) {
        val n = read(buffer, 0, minOf(buffer.size, limit - total))
        if (n < 0) break
        out.write(buffer, 0, n)
        total += n
    }
    return out.toByteArray()
}
