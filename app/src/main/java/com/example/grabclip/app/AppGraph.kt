package com.example.grabclip.app

import android.content.Context
import com.example.grabclip.data.local.SettingsPreferences
import com.example.grabclip.data.local.SharedLinkInbox
import com.example.grabclip.data.media.VideoTrimmer
import com.example.grabclip.data.remote.EngineReleases
import com.example.grabclip.data.remote.VideoExtractor
import com.example.grabclip.data.repository.VideoRepository
import com.example.grabclip.data.storage.VideoFiles
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class AppGraph(context: Context) {
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val settings: SettingsPreferences = SettingsPreferences(context.applicationContext)

    val sharedLinks: SharedLinkInbox = SharedLinkInbox()

    val videoExtractor: VideoExtractor = VideoExtractor(context = context.applicationContext, now = System::currentTimeMillis, releases = EngineReleases(), settings = settings)

    private val videoFiles: VideoFiles = VideoFiles(context.applicationContext)

    val videoRepository: VideoRepository by lazy {
        VideoRepository(extractor = videoExtractor, files = videoFiles, onWorkStarted = { DownloadService.start(context.applicationContext) }, scope = scope, settings = settings, trimmer = VideoTrimmer(context.applicationContext))
    }
}
