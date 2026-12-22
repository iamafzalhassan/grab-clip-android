package com.example.grabclip.data.repository

import com.example.grabclip.data.local.SettingsPreferences
import com.example.grabclip.data.media.VideoTrimmer
import com.example.grabclip.data.remote.ExtractionException
import com.example.grabclip.data.remote.ExtractorErrors
import com.example.grabclip.data.remote.VideoExtractor
import com.example.grabclip.data.storage.VideoFiles
import com.example.grabclip.domain.download.DownloadState
import com.example.grabclip.domain.download.DownloadedVideo
import com.example.grabclip.domain.download.ShareCleanup
import com.example.grabclip.domain.download.ShareOutcome
import com.example.grabclip.domain.link.VideoLink
import com.example.grabclip.domain.trim.TrimSelection
import com.example.grabclip.domain.trim.TrimState
import com.example.grabclip.domain.video.VideoDetails
import com.example.grabclip.domain.video.VideoError
import com.example.grabclip.domain.video.VideoQuality
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

private const val PROGRESS_STEP: Float = 0.005f

private const val AUDIO_CLIP_NAME: String = "clip.m4a"
private const val VIDEO_CLIP_NAME: String = "clip.mp4"

class VideoRepository(
    private val onWorkStarted: () -> Unit,
    private val scope: CoroutineScope,
    private val settings: SettingsPreferences,
    private val extractor: VideoExtractor,
    private val files: VideoFiles,
    private val trimmer: VideoTrimmer,
) {
    private val state: MutableStateFlow<DownloadState> = MutableStateFlow(DownloadState.Idle)

    private val trimState: MutableStateFlow<TrimState> = MutableStateFlow(TrimState.Idle)

    private val cleanup: Mutex = Mutex()

    val download: StateFlow<DownloadState> = state

    val trim: StateFlow<TrimState> = trimState

    @Volatile
    private var isShareTargetChosen: Boolean = false

    @Volatile
    private var sharing: DownloadedVideo? = null

    private var downloadJob: Job? = null
    private var trimJob: Job? = null

    private val clip: DownloadedVideo? get() = (trimState.value as? TrimState.Ready)?.clip
    private val completedVideo: DownloadedVideo? get() = (state.value as? DownloadState.Completed)?.video

    fun acknowledgeFailure() = state.update { current -> if (current is DownloadState.Failed) DownloadState.Idle else current }

    fun acknowledgeTrimFailure() = trimState.update { current -> if (current is TrimState.Failed) TrimState.Idle else current }

    fun beginShare(video: DownloadedVideo) {
        isShareTargetChosen = false
        sharing = video
    }

    fun cancelDownload() {
        downloadJob?.cancel()
    }

    fun cancelTrim() {
        trimJob?.cancel()
    }

    suspend fun completeShare(): ShareOutcome = withContext(Dispatchers.IO) {
        cleanup.withLock {
            val video = completedVideo
            val shared = sharing ?: video
            when {
                !isShareTargetChosen || video == null || shared == null -> ShareOutcome.NONE
                !video.isKept -> {
                    deletePending()
                    reset(DownloadState.Idle)
                    ShareOutcome.DELETED
                }
                else -> {
                    deletePending()
                    reset(DownloadState.Completed(shared))
                    if (shared == video) ShareOutcome.NONE else ShareOutcome.CLIP_KEPT
                }
            }
        }
    }

    suspend fun discard() = withContext(Dispatchers.IO) {
        cleanup.withLock {
            val video = completedVideo
            if (video != null && !video.isKept) {
                files.deleteShared(video.location)
            }
            deletePending()
            reset(DownloadState.Idle)
        }
    }

    suspend fun fetchDetails(link: VideoLink): VideoDetails = extractor.fetchDetails(link)

    fun onShareTargetChosen() {
        val video = completedVideo ?: return
        isShareTargetChosen = true
        settings.setPendingDeletes(ShareCleanup.locationsToDelete(clip = clip, shared = sharing ?: video, video = video))
    }

    fun prepare() {
        scope.launch(Dispatchers.IO) {
            files.clearTemporary()
            deletePending()
            extractor.prepare()
        }
    }

    suspend fun release() = withContext(Dispatchers.IO) {
        cleanup.withLock {
            if (state.value !is DownloadState.Running && trimState.value !is TrimState.Running) {
                if (!isShareTargetChosen) {
                    deletePending()
                }
                reset(DownloadState.Idle)
            }
        }
    }

    fun startDownload(details: VideoDetails, quality: VideoQuality) {
        if (state.value is DownloadState.Running) return
        reset(DownloadState.Running(0f))
        onWorkStarted()
        downloadJob = scope.launch(Dispatchers.IO) { runDownload(details = details, quality = quality) }
    }

    fun startTrim(selection: TrimSelection) {
        val video = completedVideo ?: return
        if (trimState.value is TrimState.Running) return
        val previous = clip
        isShareTargetChosen = false
        sharing = null
        trimState.value = TrimState.Running(0f)
        onWorkStarted()
        trimJob = scope.launch(Dispatchers.IO) { runTrim(previous = previous, selection = selection, video = video) }
    }

    private fun deletePending() {
        settings.pendingDeletes().forEach(files::deleteShared)
        settings.clearPendingDeletes()
    }

    private fun reset(next: DownloadState) {
        isShareTargetChosen = false
        sharing = null
        trimState.value = TrimState.Idle
        state.value = next
    }

    private suspend fun runDownload(details: VideoDetails, quality: VideoQuality) {
        val context = currentCoroutineContext()
        var finished: DownloadedVideo? = null
        try {
            val directory = files.newJobDirectory()
            extractor.download(directory = directory, onProgress = ::onProgress, quality = quality, url = details.link.url)
            val video = files.finish(directory = directory, ensureActive = context::ensureActive, isKept = !settings.deleteAfterSharing(), quality = quality, title = details.title)
            finished = video
            context.ensureActive()
            state.value = DownloadState.Completed(video)
        } catch (exception: CancellationException) {
            finished?.let { video -> files.deleteShared(video.location) }
            fail(DownloadState.Idle)
            throw exception
        } catch (exception: ExtractionException) {
            fail(DownloadState.Failed(exception.error))
        } catch (exception: IOException) {
            fail(DownloadState.Failed(errorOf(exception)))
        } catch (exception: RuntimeException) {
            fail(DownloadState.Failed(errorOf(exception)))
        }
    }

    private fun onProgress(fraction: Float) = state.update { current -> if (current is DownloadState.Running && fraction - current.fraction >= PROGRESS_STEP) DownloadState.Running(fraction) else current }

    private fun fail(next: DownloadState) {
        files.clearTemporary()
        state.value = next
    }

    private fun errorOf(failure: Exception): VideoError = if (ExtractorErrors.isOutOfSpace(failure)) VideoError.NO_SPACE else VideoError.FAILED

    private suspend fun runTrim(previous: DownloadedVideo?, video: DownloadedVideo, selection: TrimSelection) {
        val context = currentCoroutineContext()
        var finished: DownloadedVideo? = null
        try {
            previous?.let { unshared -> files.deleteShared(unshared.location) }
            settings.clearPendingDeletes()
            val directory = files.newJobDirectory()
            val isAudioOnly = video.quality.isAudioOnly
            trimmer.trim(isAudioOnly = isAudioOnly, onProgress = ::onTrimProgress, output = File(directory, if (isAudioOnly) AUDIO_CLIP_NAME else VIDEO_CLIP_NAME), selection = selection, uri = video.uri)
            val clip = files.finish(directory = directory, ensureActive = context::ensureActive, isKept = video.isKept, quality = video.quality, title = video.title)
            finished = clip
            settings.setPendingDeletes(setOf(clip.location))
            context.ensureActive()
            trimState.value = TrimState.Ready(clip = clip, selection = selection)
        } catch (exception: CancellationException) {
            failTrim(finished = finished, next = TrimState.Idle)
            throw exception
        } catch (exception: IOException) {
            failTrim(finished = finished, next = TrimState.Failed(errorOf(exception)))
        } catch (exception: RuntimeException) {
            failTrim(finished = finished, next = TrimState.Failed(errorOf(exception)))
        }
    }

    private fun onTrimProgress(fraction: Float) = trimState.update { current -> if (current is TrimState.Running && fraction - current.fraction >= PROGRESS_STEP) TrimState.Running(fraction) else current }

    private fun failTrim(finished: DownloadedVideo?, next: TrimState) {
        files.clearTemporary()
        finished?.let { clip -> files.deleteShared(clip.location) }
        settings.clearPendingDeletes()
        trimState.value = next
    }
}
