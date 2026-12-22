package com.example.grabclip.domain.trim

import androidx.compose.runtime.Immutable
import com.example.grabclip.domain.video.VideoQuality

enum class ClipSound { KEEP, MUTE, ONLY }

@Immutable
data class ClipEdit(val isSmaller: Boolean, val sound: ClipSound, val selection: TrimSelection) {
    companion object {
        fun untouched(selection: TrimSelection): ClipEdit = ClipEdit(isSmaller = false, sound = ClipSound.KEEP, selection = selection)
    }

    val isChanged: Boolean get() = !isPlainCut || selection.isTrimmed
    val isPlainCut: Boolean get() = sound == ClipSound.KEEP && !isShrunk
    val isShrunk: Boolean get() = isSmaller && sound != ClipSound.ONLY

    fun qualityOf(source: VideoQuality): VideoQuality = when {
        sound == ClipSound.ONLY -> source.copy(isAudioOnly = true)
        isShrunk && source.resolution > SmallerFile.SHORT_SIDE -> source.copy(resolution = SmallerFile.SHORT_SIDE)
        else -> source
    }
}
