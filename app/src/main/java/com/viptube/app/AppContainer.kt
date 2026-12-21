package com.viptube.app

import android.content.Context
import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.viptube.app.core.database.VipTubeDatabase
import com.viptube.app.core.extractor.DownloaderImpl
import com.viptube.app.core.extractor.NewPipeExtractorRepository
import com.viptube.app.core.extractor.StreamExtractorRepository
import com.viptube.app.core.network.GeminiSummaryClient
import com.viptube.app.core.network.GitHubReleaseApi
import com.viptube.app.core.network.RydApi
import com.viptube.app.core.network.SponsorBlockApi
import com.viptube.app.core.util.AppPreferences
import com.viptube.app.core.util.CacheManager
import com.viptube.app.player.PlayerController
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import org.schabi.newpipe.extractor.NewPipe
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val prefs = AppPreferences(appContext)
    val cacheManager = CacheManager(appContext)
    val database = VipTubeDatabase.build(appContext)
    val dao = database.dao()

    val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    init {
        runCatching {
            NewPipe.init(DownloaderImpl(okHttpClient))
        }
        cacheManager.autoClearIfNeeded(prefs)
    }

    private val contentType = "application/json".toMediaType()

    val sponsorBlockApi: SponsorBlockApi = Retrofit.Builder()
        .baseUrl("https://sponsor.ajay.app/")
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory(contentType))
        .build()
        .create(SponsorBlockApi::class.java)

    val rydApi: RydApi = Retrofit.Builder()
        .baseUrl("https://returnyoutubedislikeapi.com/")
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory(contentType))
        .build()
        .create(RydApi::class.java)

    val gitHubReleaseApi: GitHubReleaseApi = Retrofit.Builder()
        .baseUrl("https://api.github.com/")
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory(contentType))
        .build()
        .create(GitHubReleaseApi::class.java)

    val geminiSummaryClient = GeminiSummaryClient(okHttpClient, json)
    val extractorRepository: StreamExtractorRepository = NewPipeExtractorRepository()

    val playerController = PlayerController(
        context = appContext,
        okHttpClient = okHttpClient,
        extractor = extractorRepository,
        dao = dao,
        sponsorBlockApi = sponsorBlockApi,
        rydApi = rydApi,
        prefs = prefs
    )
}
