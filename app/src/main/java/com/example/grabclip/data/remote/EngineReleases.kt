package com.example.grabclip.data.remote

import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

private const val CONNECT_TIMEOUT_MILLIS: Int = 5_000
private const val READ_TIMEOUT_MILLIS: Int = 5_000

private const val LATEST_RELEASE_URL: String = "https://api.github.com/repos/yt-dlp/yt-dlp/releases/latest"
private const val TAG_KEY: String = "tag_name"

class EngineReleases {
    fun latestTag(): String {
        val connection = URL(LATEST_RELEASE_URL).openConnection() as HttpURLConnection
        connection.connectTimeout = CONNECT_TIMEOUT_MILLIS
        connection.readTimeout = READ_TIMEOUT_MILLIS
        try {
            return tagOf(connection.inputStream.bufferedReader().use { reader -> reader.readText() }).ifEmpty { throw IOException("the release has no tag") }
        } finally {
            connection.disconnect()
        }
    }

    private fun tagOf(body: String): String = try {
        JSONObject(body).optString(TAG_KEY)
    } catch (exception: JSONException) {
        ""
    }
}
