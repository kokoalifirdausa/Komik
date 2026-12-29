package com.komikreader.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.komikreader.app.data.backup.BackupManager
import com.komikreader.app.data.download.OfflineDownloader
import com.komikreader.app.data.local.ApiPreferences
import com.komikreader.app.data.local.ServerPreferences
import com.komikreader.app.data.local.ThemePreferences
import com.komikreader.app.data.local.db.ComicDatabase
import com.komikreader.app.data.repository.LocalComicRepository
import com.komikreader.app.data.source.local.CbzReader
import com.komikreader.app.data.source.local.LocalCbzSource
import com.komikreader.app.data.source.remote.ComicApiSource
import com.komikreader.app.data.source.remote.PersonalServerSource
import com.komikreader.app.ui.reader.coil.CbzPageFetcher
import com.komikreader.app.ui.reader.coil.CbzPageKeyer

class AppContainer(application: Application) {
    val cbzReader = CbzReader(application)
    val localCbzSource = LocalCbzSource(cbzReader)
    val database = ComicDatabase.getInstance(application)
    val themePreferences = ThemePreferences(application)
    val serverPreferences = ServerPreferences(application)
    val apiPreferences = ApiPreferences(application)
    val personalServerSource = PersonalServerSource { serverPreferences.serverUrl.value }
    val comicApiSource = ComicApiSource { apiPreferences.baseUrl.value }
    val offlineDownloader = OfflineDownloader(application)
    val backupManager = BackupManager(
        context = application,
        comicDao = database.comicDao(),
        readHistoryDao = database.readHistoryDao(),
        themePreferences = themePreferences,
        serverPreferences = serverPreferences
    )
    val repository = LocalComicRepository(
        comicDao = database.comicDao(),
        readHistoryDao = database.readHistoryDao(),
        localCbzSource = localCbzSource,
        comicApiSource = comicApiSource
    )
}

class ComicApp : Application(), ImageLoaderFactory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(CbzPageKeyer())
                add(CbzPageFetcher.Factory(container.cbzReader))
            }
            .crossfade(true)
            .build()
    }
}
