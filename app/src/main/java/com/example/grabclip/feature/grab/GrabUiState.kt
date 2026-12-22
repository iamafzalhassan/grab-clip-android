package com.example.grabclip.feature.grab

import androidx.compose.runtime.Immutable
import com.example.grabclip.domain.download.DownloadedVideo
import com.example.grabclip.domain.link.VideoLink
import com.example.grabclip.domain.trim.ClipEdit
import com.example.grabclip.domain.video.VideoDetails
import com.example.grabclip.domain.video.VideoError
import com.example.grabclip.domain.video.VideoQuality

enum class GrabPhase { CHOOSING, DOWNLOADING, EMPTY, FAILED, FETCHING, READY, TRIMMING }

sealed interface GrabEvent {
    data object CancelDownload : GrabEvent

    data object CancelTrim : GrabEvent

    data class ClipboardRead(val isManual: Boolean, val text: String?) : GrabEvent

    data object DiscardVideo : GrabEvent

    data object DismissFeedback : GrabEvent

    data object Download : GrabEvent

    data class DurationKnown(val durationMs: Long) : GrabEvent

    data class EditClip(val edit: ClipEdit) : GrabEvent

    data object LoadWaiting : GrabEvent

    data object Retry : GrabEvent

    data object Returned : GrabEvent

    data class SelectQuality(val quality: VideoQuality) : GrabEvent

    data object Share : GrabEvent

    data object ShareFailed : GrabEvent

    data object ShareOpened : GrabEvent
}

sealed interface GrabFeedback {
    data object ClipKept : GrabFeedback

    data object DownloadCancelled : GrabFeedback

    data class DownloadFailed(val error: VideoError) : GrabFeedback

    data object LinkNotFound : GrabFeedback

    data object SharedLinkUnsupported : GrabFeedback

    data object ShareFailed : GrabFeedback

    data object TrimCancelled : GrabFeedback

    data class TrimFailed(val error: VideoError) : GrabFeedback

    data object VideoDeleted : GrabFeedback

    data object VideoKept : GrabFeedback
}

@Immutable
data class GrabUiState(
    val progress: Float = 0f,
    val edit: ClipEdit? = null,
    val shareRequest: DownloadedVideo? = null,
    val video: DownloadedVideo? = null,
    val feedback: GrabFeedback? = null,
    val phase: GrabPhase = GrabPhase.EMPTY,
    val details: VideoDetails? = null,
    val error: VideoError? = null,
    val link: VideoLink? = null,
    val waiting: VideoLink? = null,
    val selected: VideoQuality? = null,
)
