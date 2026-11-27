package com.tuanbao.news.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Resolves the live stream URL for a station.
 *
 * 中国之声 exposes a stable open HLS URL. FM105.5's 云听 stream is signed;
 * the public 123tv redirect is asked for a fresh URL just before playback.
 */
class RadioRepository {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val noRedirectClient = client.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun resolveStream(station: RadioStation): String = withContext(Dispatchers.IO) {
        station.streamUrl?.takeIf { it.isNotBlank() }?.let { return@withContext it }
        when (station.id) {
            "fm1055" -> resolveFm1055()
            else -> throw IllegalStateException("暂不支持这个广播台")
        }
    }

    private fun resolveFm1055(): String {
        // Radio5's own page API returns the current 云听 stream URL. The
        // Referer is required by their endpoint.
        runCatching {
            val request = Request.Builder()
                .url("https://radio5.cn/api/play/play/2568?type=post")
                .header("User-Agent", USER_AGENT)
                .header("Referer", "https://radio5.cn/play/radio/sxtvs-myfm")
                .header("Accept", "application/json")
                .build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string().orEmpty()
                    val stream = json.parseToJsonElement(body)
                        .jsonObject["stream_url"]
                        ?.jsonPrimitive
                        ?.contentOrNull
                    if (!stream.isNullOrBlank() && stream.startsWith("https://")) {
                        return stream
                    }
                }
            }
        }

        // Fallback: the 123tv redirect contains the same signed 云听 URL.
        val request = Request.Builder()
            .url("https://s.123tv.cn/b/cnr.php?id=sxqs")
            .header("User-Agent", USER_AGENT)
            .build()

        noRedirectClient.newCall(request).execute().use { response ->
            val location = response.header("Location")?.replace("&amp;", "&")
            if (location != null) {
                // The redirect embeds the whole m3u8 URL after "?id=", including
                // its own "&key=" and "&time=" parameters. Parsing only the "id"
                // query parameter would drop the signature.
                STREAM_URL.find(location)?.let { return it.value }
                val resolved = response.request.url.resolve(location)
                val stream = resolved?.queryParameter("id")
                if (!stream.isNullOrBlank() && stream.startsWith("https://")) {
                    return stream
                }
            }

            val body = response.body?.string().orEmpty().replace("&amp;", "&")
            return STREAM_URL.find(body)?.value
                ?: throw IllegalStateException("暂时无法获取广播地址")
        }
    }

    companion object {
        private val STREAM_URL = Regex("""https://ytcast\.radio\.cn/[^"'<> ]+\.m3u8[^"'<> ]*""")

        private const val USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/155.0.0.0 Safari/537.36"
    }
}
