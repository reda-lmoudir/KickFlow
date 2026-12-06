package com.reda.kickflow.offline

import android.content.Context
import androidx.media3.database.DatabaseProvider
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.offline.DownloadManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton

// Everything that has to exist exactly once for offline videos: the on-disk
// cache holding the downloaded segments (never evicted), and the
// DownloadManager that fills it. Built lazily, so the app pays nothing until
// a download or an offline playback needs it. The playback service and the
// download service reach it through OfflineEntryPoint.
@Singleton
class OfflineStorage @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val databaseProvider: DatabaseProvider by lazy { StandaloneDatabaseProvider(context) }

    val cache: Cache by lazy {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        SimpleCache(File(base, "offline"), NoOpCacheEvictor(), databaseProvider)
    }

    val upstreamFactory: DataSource.Factory by lazy { DefaultDataSource.Factory(context) }

    val downloadManager: DownloadManager by lazy {
        DownloadManager(
            context,
            databaseProvider,
            cache,
            upstreamFactory,
            Executors.newFixedThreadPool(2),
        ).also { it.setMaxParallelDownloads(2) }
    }

    // Reads from the downloads first and falls back to the network; it never
    // writes, so streaming does not fill the cache.
    fun cacheDataSourceFactory(): DataSource.Factory =
        CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(upstreamFactory)
            .setCacheWriteDataSinkFactory(null)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
}
