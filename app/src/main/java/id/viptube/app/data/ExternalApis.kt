package id.viptube.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object ExternalApis {
    private val client = OkHttpClient.Builder()
        .readTimeout(12, TimeUnit.SECONDS)
        .connectTimeout(8, TimeUnit.SECONDS)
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

    suspend fun summarizeVideoWithFreeAi(detail: VideoDetail): String = withContext(Dispatchers.IO) {
        val descSnippet = detail.description.replace("\n", " ").take(450)
        val commentsSnippet = detail.comments.take(5).joinToString(" | ") { it.text.take(80) }
        val prompt = "Ringkas video YouTube ini dalam 3-4 poin singkat berbahasa Indonesia yang santai. " +
            "Judul: ${detail.video.title}. Channel: ${detail.video.uploaderName}. " +
            "Deskripsi: $descSnippet. Komentar penonton: $commentsSnippet"
        try {
            val encoded = URLEncoder.encode(prompt, "UTF-8")
            val url = "https://text.pollinations.ai/$encoded"
            val req = Request.Builder().url(url).build()
            client.newCall(req).execute().use { res ->
                val text = res.body?.string()?.trim().orEmpty()
                if (res.isSuccessful && text.length > 20 && !text.startsWith("<!")) {
                    return@withContext text
                }
            }
        } catch (_: Exception) {}

        // Instant local fallback so the button always works even when free server is busy
        val localPoints = buildList {
            add("• Judul: ${detail.video.title} (${detail.video.uploaderName})")
            if (descSnippet.isNotBlank()) add("• Deskripsi singkat: ${descSnippet.take(180)}...")
            if (detail.comments.isNotEmpty()) add("• Reaksi penonton: \"${detail.comments.first().text.take(120)}\"")
            add("• (Server AI gratis sedang padat — ini ringkasan lokal otomatis. Kamu juga bisa tekan 'Tanya Gemini' untuk analisa lengkap!)")
        }
        localPoints.joinToString("\n")
    }

    suspend fun checkLatestGitHubRelease(repo: String): GitHubReleaseInfo? = withContext(Dispatchers.IO) {
        val clean = repo.trim().removePrefix("https://github.com/").trim('/')
        if (!clean.contains("/")) return@withContext null
        val url = "https://api.github.com/repos/$clean/releases/latest"
        try {
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@withContext null
                val body = res.body?.string() ?: return@withContext null
                val obj = JSONObject(body)
                val tag = obj.optString("tag_name", "")
                val name = obj.optString("name", tag)
                val htmlUrl = obj.optString("html_url", "https://github.com/$clean/releases")
                var apkUrl = htmlUrl
                val assets = obj.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val a = assets.getJSONObject(i)
                        val dl = a.optString("browser_download_url", "")
                        if (dl.endsWith(".apk", ignoreCase = true)) {
                            apkUrl = dl
                            break
                        }
                    }
                }
                if (tag.isNotBlank()) GitHubReleaseInfo(tag, name, apkUrl, htmlUrl) else null
            }
        } catch (_: Exception) {
            null
        }
    }
}
