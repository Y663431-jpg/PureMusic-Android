package com.personal.puremusic

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.personal.puremusic.data.LibraryRepository
import com.personal.puremusic.data.MusicSourceEngine
import com.personal.puremusic.service.AudioPlayerController
import okhttp3.OkHttpClient

class PureMusicApplication : Application(), ImageLoaderFactory {
    lateinit var sourceEngine: MusicSourceEngine
        private set
    lateinit var libraryRepository: LibraryRepository
        private set
    lateinit var playerController: AudioPlayerController
        private set

    override fun onCreate() {
        super.onCreate()
        sourceEngine = MusicSourceEngine()
        libraryRepository = LibraryRepository(this, sourceEngine)
        playerController = AudioPlayerController(this, sourceEngine, libraryRepository)
    }

    override fun newImageLoader(): ImageLoader {
        val imageClient = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val original = chain.request()
                val host = original.url.host.lowercase()
                val builder = original.newBuilder()
                    .header("User-Agent", MusicSourceEngine.BROWSER_UA)
                when {
                    host.contains("kuwo.cn") -> builder.header("Referer", "https://www.kuwo.cn/")
                    host.contains("126.net") || host.contains("163.com") ->
                        builder.header("Referer", "https://music.163.com/")
                }
                chain.proceed(builder.build())
            }
            .build()

        return ImageLoader.Builder(this)
            .okHttpClient(imageClient)
            .crossfade(true)
            .build()
    }
}
