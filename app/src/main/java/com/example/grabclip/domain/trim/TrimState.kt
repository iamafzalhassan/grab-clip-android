package com.example.grabclip.domain.trim

import com.example.grabclip.domain.download.DownloadedVideo

sealed interface TrimState {
    data object Failed : TrimState

    data object Idle : TrimState

    data class Ready(val clip: DownloadedVideo, val selection: TrimSelection) : TrimState

    data class Running(val fraction: Float) : TrimState
}
