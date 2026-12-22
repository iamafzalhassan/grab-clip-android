package com.example.grabclip.domain.trim

import com.example.grabclip.domain.download.DownloadedVideo
import com.example.grabclip.domain.video.VideoError

sealed interface TrimState {
    data class Failed(val error: VideoError) : TrimState

    data object Idle : TrimState

    data class Ready(val clip: DownloadedVideo, val selection: TrimSelection) : TrimState

    data class Running(val fraction: Float) : TrimState
}
