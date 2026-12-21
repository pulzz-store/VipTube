package id.viptube.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object ExternalApis {
    private val client = OkHttpClient.Builder()
        .readTimeout(8, TimeUnit.SECONDS)
        .connectTimeout(6, TimeUnit.SECONDS)
        .build()

    suspend fun fetchSponsorSegments(videoId: String): List<SponsorSegment> = withContext(Dispatchers.IO) {
        if (videoId.length != 11) return@withContext emptyList()
        val url = "https://sponsor.ajay.app/api/skipSegments?videoID=$videoId&categories=[\"sponsor\",\"selfpromo\",\"intro\",\"outro\",\"interaction\"]"
        try {
            val req = Request.Builder().url(url).build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@withContext emptyList()
                val body = res.body?.string() ?: return@withContext emptyList()
                val arr = JSONArray(body)
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val seg = obj.getJSONArray("segment")
                        val cat = obj.optString("category", "sponsor")
                        add(SponsorSegment(seg.getDouble(0), seg.getDouble(1), cat))
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun fetchDislikeCount(videoId: String): Long? = withContext(Dispatchers.IO) {
        if (videoId.length != 11) return@withContext null
        val url = "https://returnyoutubedislikeapi.com/votes?videoId=$videoId"
        try {
            val req = Request.Builder().url(url).build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@withContext null
                val body = res.body?.string() ?: return@withContext null
                val obj = JSONObject(body)
                if (obj.has("dislikes")) obj.getLong("dislikes") else null
            }
        } catch (_: Exception) {
            null
        }
    }
}
