package com.example.grabclip.feature.grab

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.grabclip.common.STATE_STOP_TIMEOUT_MILLIS
import com.example.grabclip.data.local.SettingsPreferences
import com.example.grabclip.data.local.SharedLinkInbox
import com.example.grabclip.data.remote.ExtractionException
import com.example.grabclip.data.repository.VideoRepository
import com.example.grabclip.domain.download.DownloadState
import com.example.grabclip.domain.download.DownloadedVideo
import com.example.grabclip.domain.download.ShareOutcome
import com.example.grabclip.domain.link.VideoLink
import com.example.grabclip.domain.link.VideoLinkParser
import com.example.grabclip.domain.trim.ClipEdit
import com.example.grabclip.domain.trim.TrimSelection
import com.example.grabclip.domain.trim.TrimState
import com.example.grabclip.domain.video.QualityCatalog
import com.example.grabclip.domain.video.VideoDetails
import com.example.grabclip.domain.video.VideoError
import com.example.grabclip.domain.video.VideoQuality
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private data class GrabLocalState(
    val isFetching: Boolean = false,
    val edit: ClipEdit? = null,
    val shareRequest: DownloadedVideo? = null,
    val feedback: GrabFeedback? = null,
    val details: VideoDetails? = null,
    val error: VideoError? = null,
    val link: VideoLink? = null,
    val waiting: VideoLink? = null,
    val selected: VideoQuality? = null,
)

class GrabViewModel(private val settings: SettingsPreferences, private val inbox: SharedLinkInbox, private val repository: VideoRepository) : ViewModel() {
    private val local: MutableStateFlow<GrabLocalState> = MutableStateFlow(GrabLocalState())

    val state: StateFlow<GrabUiState> = combine(local, repository.download, repository.trim) { current, download, trim -> toUiState(current = current, download = download, trim = trim) }.stateIn(initialValue = GrabUiState(), scope = viewModelScope, started = SharingStarted.WhileSubscribed(STATE_STOP_TIMEOUT_MILLIS))

    private var isClipboardOutdated: Boolean = false
    private var wasDownloading: Boolean = false
    private var wasTrimming: Boolean = false

    private var videoLocation: String? = null

    private var fetchJob: Job? = null

    init {
        viewModelScope.launch { repository.download.collect { download -> onDownloadChanged(download) } }
        viewModelScope.launch { repository.trim.collect { trim -> onTrimChanged(trim) } }
        viewModelScope.launch { inbox.text.collect { text -> if (text != null) onLinkShared(text) } }
    }

    private val isBusy: Boolean get() = repository.download.value is DownloadState.Running || repository.trim.value is TrimState.Running || local.value.shareRequest != null

    fun onEvent(event: GrabEvent) {
        when (event) {
            GrabEvent.CancelDownload -> cancelDownload()
            GrabEvent.CancelTrim -> cancelTrim()
            is GrabEvent.ClipboardRead -> onClipboardRead(isManual = event.isManual, text = event.text)
            GrabEvent.DiscardVideo -> discardVideo()
            GrabEvent.DismissFeedback -> local.update { current -> current.copy(feedback = null) }
            GrabEvent.Download -> startDownload()
            is GrabEvent.DurationKnown -> onDurationKnown(event.durationMs)
            is GrabEvent.EditClip -> local.update { current -> current.copy(edit = event.edit) }
            GrabEvent.LoadWaiting -> loadWaiting()
            GrabEvent.Retry -> retry()
            GrabEvent.Returned -> completeShare()
            is GrabEvent.SelectQuality -> local.update { current -> current.copy(selected = event.quality) }
            GrabEvent.Share -> share()
            GrabEvent.ShareFailed -> local.update { current -> current.copy(shareRequest = null, feedback = GrabFeedback.ShareFailed) }
            GrabEvent.ShareOpened -> local.update { current -> current.copy(shareRequest = null) }
        }
    }

    private fun toUiState(download: DownloadState, current: GrabLocalState, trim: TrimState): GrabUiState = GrabUiState(
        progress = (download as? DownloadState.Running)?.fraction ?: (trim as? TrimState.Running)?.fraction ?: 0f,
        edit = current.edit,
        shareRequest = current.shareRequest,
        video = (download as? DownloadState.Completed)?.video,
        feedback = current.feedback,
        phase = when {
            download is DownloadState.Running -> GrabPhase.DOWNLOADING
            download is DownloadState.Completed && trim is TrimState.Running -> GrabPhase.TRIMMING
            download is DownloadState.Completed -> GrabPhase.READY
            current.isFetching -> GrabPhase.FETCHING
            current.error != null -> GrabPhase.FAILED
            current.details != null -> GrabPhase.CHOOSING
            else -> GrabPhase.EMPTY
        },
        details = current.details,
        error = current.error,
        link = current.link,
        waiting = current.waiting,
        selected = current.selected,
    )

    private fun onDownloadChanged(download: DownloadState) {
        val hasJustFinished = wasDownloading
        wasDownloading = download is DownloadState.Running
        val location = (download as? DownloadState.Completed)?.video?.location
        if (location != videoLocation) {
            videoLocation = location
            local.update { current -> current.copy(edit = null) }
        }
        when {
            download is DownloadState.Failed -> {
                local.update { current -> current.copy(feedback = GrabFeedback.DownloadFailed(download.error)) }
                repository.acknowledgeFailure()
            }
            download is DownloadState.Completed && hasJustFinished && download.video.isKept -> local.update { current -> current.copy(feedback = GrabFeedback.VideoKept) }
        }
    }

    private fun onTrimChanged(trim: TrimState) {
        val hasJustFinished = wasTrimming
        when (trim) {
            is TrimState.Failed -> {
                wasTrimming = false
                local.update { current -> current.copy(feedback = GrabFeedback.TrimFailed(trim.error)) }
                repository.acknowledgeTrimFailure()
            }
            TrimState.Idle -> wasTrimming = false
            is TrimState.Ready -> {
                wasTrimming = false
                if (hasJustFinished) requestShare(trim.clip)
            }
            is TrimState.Running -> wasTrimming = true
        }
    }

    private fun onLinkShared(text: String) {
        inbox.clear()
        isClipboardOutdated = true
        val current = local.value
        val link = VideoLinkParser.parse(text)
        when {
            link == null -> local.update { latest -> latest.copy(feedback = GrabFeedback.SharedLinkUnsupported) }
            link.url == current.link?.url && (current.isFetching || current.details != null) -> Unit
            else -> open(link)
        }
    }

    private fun cancelDownload() {
        if (repository.download.value !is DownloadState.Running) return
        repository.cancelDownload()
        local.update { current -> current.copy(feedback = GrabFeedback.DownloadCancelled) }
    }

    private fun cancelTrim() {
        if (repository.trim.value !is TrimState.Running) return
        repository.cancelTrim()
        local.update { current -> current.copy(feedback = GrabFeedback.TrimCancelled) }
    }

    private fun onClipboardRead(isManual: Boolean, text: String?) {
        if (!isManual && isClipboardOutdated) {
            isClipboardOutdated = false
            return
        }
        val link = VideoLinkParser.parse(text)
        when {
            link == null -> if (isManual) local.update { current -> current.copy(feedback = GrabFeedback.LinkNotFound) }
            !isManual && link.url == local.value.link?.url -> Unit
            else -> open(link)
        }
    }

    private fun open(link: VideoLink) {
        if (isBusy) local.update { current -> current.copy(waiting = link) } else fetch(link)
    }

    private fun discardVideo() {
        viewModelScope.launch {
            val waiting = local.value.waiting
            repository.discard()
            local.update { current -> GrabLocalState(link = current.link) }
            waiting?.let(::fetch)
        }
    }

    private fun startDownload() {
        val current = local.value
        val details = current.details ?: return
        val quality = current.selected ?: return
        repository.startDownload(details = details, quality = quality)
    }

    private fun onDurationKnown(durationMs: Long) {
        local.update { current -> if (current.edit?.selection?.durationMs == durationMs) current else current.copy(edit = ClipEdit.untouched(TrimSelection.whole(durationMs))) }
    }

    private fun loadWaiting() {
        val link = local.value.waiting ?: return
        if (!isBusy) fetch(link)
    }

    private fun retry() {
        val link = local.value.link ?: return
        fetch(link)
    }

    private fun fetch(link: VideoLink) {
        fetchJob?.cancel()
        fetchJob = viewModelScope.launch {
            repository.release()
            local.update { current -> GrabLocalState(isFetching = true, feedback = current.feedback, link = link, waiting = current.waiting?.takeIf { waiting -> waiting.url != link.url }) }
            try {
                val details = repository.fetchDetails(link)
                local.update { current -> current.copy(isFetching = false, details = details, selected = QualityCatalog.preselect(preference = settings.preferredQuality(), qualities = details.qualities)) }
            } catch (exception: ExtractionException) {
                local.update { current -> current.copy(isFetching = false, error = exception.error) }
            }
        }
    }

    private fun completeShare() {
        viewModelScope.launch {
            when (repository.completeShare()) {
                ShareOutcome.CLIP_KEPT -> local.update { current -> current.copy(feedback = GrabFeedback.ClipKept) }
                ShareOutcome.DELETED -> onVideoDeleted()
                ShareOutcome.NONE -> Unit
            }
        }
    }

    private fun onVideoDeleted() {
        if (fetchJob?.isActive == true) {
            local.update { current -> current.copy(feedback = GrabFeedback.VideoDeleted) }
            return
        }
        val waiting = local.value.waiting
        local.update { current -> GrabLocalState(feedback = GrabFeedback.VideoDeleted, link = current.link) }
        waiting?.let(::fetch)
    }

    private fun share() {
        val video = (repository.download.value as? DownloadState.Completed)?.video ?: return
        val edit = local.value.edit
        val ready = repository.trim.value as? TrimState.Ready
        when {
            edit == null || !edit.isChanged -> requestShare(video)
            ready != null && ready.edit == edit -> requestShare(ready.clip)
            else -> {
                wasTrimming = true
                repository.startTrim(edit)
            }
        }
    }

    private fun requestShare(video: DownloadedVideo) {
        repository.beginShare(video)
        local.update { current -> current.copy(shareRequest = video) }
    }
}
