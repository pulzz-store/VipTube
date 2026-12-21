package id.viptube.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import id.viptube.app.data.CacheHelper
import id.viptube.app.data.LocalStorage
import id.viptube.app.data.OkHttpDownloader
import okhttp3.OkHttpClient
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import java.util.concurrent.TimeUnit

class VipTubeApp : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        NewPipe.init(
            OkHttpDownloader(),
            Localization("id", "ID"),
            ContentCountry("ID")
        )
        // Auto-bersihkan cache jika melebihi 100 MB (saat pengaturan aktif)
        try {
            val settings = LocalStorage(this).load().settings
            if (settings.autoCleanCache) {
                val bytes = CacheHelper.getCacheSizeBytes(this)
                if (bytes > 100L * 1024L * 1024L) {
                    CacheHelper.clearAppCache(this)
                }
            }
        } catch (_: Exception) {
            // safe ignore
        }
    }

    override fun newImageLoader(): ImageLoader {
        val okHttpClient = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36")
                    .header("Accept", "image/webp,image/apng,image/jpeg,image/*,*/*;q=0.8")
                    .build()
                chain.proceed(req)
            }
            .build()

        return ImageLoader.Builder(this)
            .okHttpClient(okHttpClient)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(64L * 1024L * 1024L) // 64 MB cap for smooth phones
                    .build()
            }
            .crossfade(false)
            .respectCacheHeaders(false)
            .build()
    }
}
