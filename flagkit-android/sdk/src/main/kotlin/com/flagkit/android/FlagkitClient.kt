package com.flagkit.android

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class Flag(val key: String, val enabled: Boolean, val value: String, val reason: String, val variation: String?)

class FlagkitException(message: String) : RuntimeException(message)

class FlagkitClient(
    private val baseUrl: String,
    private val environmentKey: String,
    private val http: OkHttpClient = OkHttpClient(),
) {
    private val json = "application/json".toMediaType()
    private var cache: List<Flag> = emptyList()

    fun getFeatureFlags(): List<Flag> {
        cache = parseFlags(get("/api/v1/flags"))
        return cache
    }

    fun hasFeatureFlag(key: String): Boolean = (cache.find { it.key == key } ?: getFeatureFlags().find { it.key == key })?.enabled == true

    fun getValueForFeature(key: String): String? = (cache.find { it.key == key } ?: getFeatureFlags().find { it.key == key })?.value

    fun getIdentityFlags(identifier: String, traits: Map<String, String> = emptyMap()): List<Flag> {
        val body = JSONObject().put("identifier", identifier).put("traits", JSONObject(traits))
        val flags = parseFlags(post("/api/v1/identities", body.toString()).getJSONArray("flags").toString())
        cache = flags
        return flags
    }

    fun setTrait(identifier: String, key: String, value: String): List<Flag> =
        getIdentityFlags(identifier, mapOf(key to value))

    fun postAnalytics(counts: Map<String, Int>) {
        post("/api/v1/analytics/flags", JSONObject().put("flags", JSONObject(counts)).toString())
    }

    fun refetchRequired(eventName: String): Boolean = eventName == "environment_updated"

    fun listenForUpdates(onRefetch: (List<Flag>) -> Unit) {
        val connection = URL("$baseUrl/api/v1/sse/stream").openConnection() as HttpURLConnection
        connection.setRequestProperty("X-Environment-Key", environmentKey)
        connection.setRequestProperty("Accept", "text/event-stream")
        BufferedReader(InputStreamReader(connection.inputStream)).use { reader ->
            var event = ""
            reader.lineSequence().forEach { line ->
                if (line.startsWith("event:")) event = line.substringAfter(":").trim()
                if (line.startsWith("data:") && refetchRequired(event)) {
                    cache = emptyList()
                    onRefetch(getFeatureFlags())
                }
            }
        }
    }

    private fun get(path: String): String {
        val request = Request.Builder().url(baseUrl + path).header("X-Environment-Key", environmentKey).get().build()
        return execute(request)
    }

    private fun post(path: String, body: String): JSONObject {
        val request = Request.Builder()
            .url(baseUrl + path)
            .header("X-Environment-Key", environmentKey)
            .post(body.toRequestBody(json))
            .build()
        return JSONObject(execute(request))
    }

    private fun execute(request: Request): String {
        http.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            if (!response.isSuccessful) throw FlagkitException(text.ifBlank { "HTTP ${response.code}" })
            return text
        }
    }

    private fun parseFlags(text: String): List<Flag> {
        val array = JSONArray(text)
        return (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            Flag(
                item.getString("key"),
                item.getBoolean("enabled"),
                item.getString("value"),
                item.getString("reason"),
                if (item.isNull("variation")) null else item.getString("variation"),
            )
        }
    }
}
