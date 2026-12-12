package com.ai7en.filenger

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import com.ai7en.filenger.data.ThumbFetcher
import com.ai7en.filenger.data.ThumbKeyer
import com.ai7en.filenger.data.ThumbRequest
import com.ai7en.filenger.data.ThumbnailCache
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class FilengerApp : Application(), ImageLoaderFactory {
    @Inject lateinit var thumbnails: ThumbnailCache

    /** Загрузчик картинок с поддержкой кадров из видео — для миниатюр. */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this)
        .components {
            add(VideoFrameDecoder.Factory())
            add(ThumbKeyer(), ThumbRequest::class.java)
            add(ThumbFetcher.Factory(thumbnails), ThumbRequest::class.java)
        }
        .crossfade(true)
        .build()
}
