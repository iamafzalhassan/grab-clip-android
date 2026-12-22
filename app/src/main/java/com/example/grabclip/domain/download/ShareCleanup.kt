package com.example.grabclip.domain.download

enum class ShareOutcome { CLIP_KEPT, DELETED, NONE }

object ShareCleanup {
    fun locationsToDelete(shared: DownloadedVideo, video: DownloadedVideo, clip: DownloadedVideo?): Set<String> = listOfNotNull(video, clip).filter { file -> !video.isKept || file != shared }.map(DownloadedVideo::location).toSet()
}
