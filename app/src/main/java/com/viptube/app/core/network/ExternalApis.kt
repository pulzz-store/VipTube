package com.viptube.app.core.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

@Serializable
data class SponsorSegment(
    val category: String,
    val segment: List<Double>
) {
    val startMs: Long get() = ((segment.getOrNull(0) ?: 0.0) * 1000.0).toLong()
    val endMs: Long get() = ((segment.getOrNull(1) ?: 0.0) * 1000.0).toLong()
}

interface SponsorBlockApi {
    @GET("api/skipSegments")
    suspend fun getSegments(
        @Query("videoID") videoId: String,
        @Query("categories") categoriesJson: String = "[\"sponsor\",\"intro\",\"outro\"]"
    ): List<SponsorSegment>
}

@Serializable
data class RydResponse(
    val id: String = "",
    val likes: Long = 0L,
    val dislikes: Long = 0L
)

interface RydApi {
    @GET("votes")
    suspend fun getVotes(@Query("videoId") videoId: String): RydResponse
}

@Serializable
data class GitHubAsset(
    val name: String = "",
    @SerialName("browser_download_url") val downloadUrl: String = ""
)

@Serializable
data class GitHubRelease(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val assets: List<GitHubAsset> = emptyList()
)

interface GitHubReleaseApi {
    @GET("repos/{owner}/{repo}/releases/latest")
    suspend fun getLatestRelease(
        @Path("owner") owner: String,
        @Path("repo") repo: String
    ): GitHubRelease
}

class GeminiSummaryClient(private val client: OkHttpClient, private val json: Json) {

    suspend fun summarize(
        apiKey: String,
        title: String,
        description: String,
        videoUrl: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(apiKey.isNotBlank()) { "API Key Gemini belum diatur." }
            val prompt = buildString {
                appendLine("Ringkas video YouTube berikut dalam 4-5 poin singkat berbahasa Indonesia tanpa basa-basi.")
                appendLine("Judul: $title")
                appendLine("URL: $videoUrl")
                if (description.isNotBlank()) {
                    appendLine("Deskripsi: ${description.take(2500)}")
                }
            }

            val payload = buildJsonObject {
                putJsonArray("contents") {
                    addJsonObject {
                        putJsonArray("parts") {
                            addJsonObject {
                                put("text", prompt)
                            }
                        }
                    }
                }
            }.toString()

            val request = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=$apiKey")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(request).execute().use { response ->
                val raw = response.body?.string() ?: ""
                if (!response.isSuccessful) {
                    throw IllegalStateException("Gagal memanggil Gemini API (${response.code}).")
                }
                val root = json.parseToJsonElement(raw).jsonObject
                root["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("content")?.jsonObject
                    ?.get("parts")?.jsonArray?.firstOrNull()?.jsonObject
                    ?.get("text")?.jsonPrimitive?.content
                    ?: throw IllegalStateException("Respons AI kosong.")
            }
        }
    }
}
