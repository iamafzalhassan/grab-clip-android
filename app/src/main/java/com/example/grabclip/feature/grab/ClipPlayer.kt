package com.example.grabclip.feature.grab

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import com.example.grabclip.R
import com.example.grabclip.domain.trim.TrimSelection
import com.example.grabclip.ui.components.control.AppIconButton
import com.example.grabclip.ui.theme.AppColors
import com.example.grabclip.ui.theme.AppSpacing

private const val DEFAULT_ASPECT_RATIO: Float = 16f / 9f

private const val LAST_FRAME_MARGIN_MS: Long = 50L

@OptIn(UnstableApi::class)
@Composable
fun ClipPlayer(isAudioOnly: Boolean, isEnabled: Boolean, state: ClipPlayerState, modifier: Modifier = Modifier) {
    val label = stringResource(if (state.isPlaying) R.string.action_pause else R.string.action_play)

    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        if (isAudioOnly) {
            AppIconButton(contentDescription = label, icon = if (state.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, isCircular = true, isInverted = true, onClick = { if (isEnabled) state.toggle() })
        } else {
            Box(
                modifier = Modifier
                    .heightIn(max = AppSpacing.playerMaxHeight)
                    .aspectRatio(state.aspectRatio)
                    .clip(RoundedCornerShape(AppSpacing.radiusField))
                    .background(AppColors.primary)
                    .clickable(enabled = isEnabled, onClick = state::toggle, onClickLabel = label),
                contentAlignment = Alignment.Center,
            ) {
                PlayerSurface(modifier = Modifier.matchParentSize(), player = state.player, surfaceType = SURFACE_TYPE_TEXTURE_VIEW)
                if (!state.isPlaying && isEnabled) {
                    AppIconButton(contentDescription = label, icon = Icons.Outlined.PlayArrow, isCircular = true, onClick = state::toggle)
                }
            }
        }
    }
}

@Composable
fun rememberClipPlayerState(uri: String, selection: TrimSelection?): ClipPlayerState {
    val context = LocalContext.current
    val state = remember(uri) { ClipPlayerState(uri = uri, player = ExoPlayer.Builder(context.applicationContext).build()) }

    SideEffect { state.selection = selection }

    DisposableEffect(state) {
        onDispose { state.release() }
    }

    LifecycleStartEffect(state) {
        state.start()
        onStopOrDispose { state.stop() }
    }

    LifecycleResumeEffect(state) {
        onPauseOrDispose { state.pause() }
    }

    LaunchedEffect(state, state.isPlaying) {
        while (state.isPlaying) {
            withFrameMillis {}
            state.advance()
        }
    }

    return state
}

@OptIn(UnstableApi::class)
@Stable
class ClipPlayerState(uri: String, val player: ExoPlayer) {
    private val listener: Player.Listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            this@ClipPlayerState.isPlaying = isPlaying
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            when {
                playbackState == Player.STATE_READY -> {
                    durationMs = player.duration.coerceAtLeast(0L)
                    hasFailed = false
                }
                playbackState == Player.STATE_ENDED && player.playWhenReady -> rewind()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            hasFailed = true
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                aspectRatio = videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
            }
        }
    }

    var hasFailed: Boolean by mutableStateOf(false)
        private set

    var isPlaying: Boolean by mutableStateOf(false)
        private set

    var aspectRatio: Float by mutableFloatStateOf(DEFAULT_ASPECT_RATIO)
        private set

    var durationMs: Long by mutableLongStateOf(0L)
        private set

    var positionMs: Long by mutableLongStateOf(0L)
        private set

    var selection: TrimSelection? = null

    init {
        player.addListener(listener)
        player.setAudioAttributes(AudioAttributes.Builder().setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).setUsage(C.USAGE_MEDIA).build(), true)
        player.setHandleAudioBecomingNoisy(true)
        player.setMediaItem(MediaItem.fromUri(uri))
    }

    fun advance() {
        if (!player.isPlaying) return
        val current = player.currentPosition
        val end = selection?.endMs ?: Long.MAX_VALUE
        if (current >= end) rewind() else positionMs = current
    }

    fun finishScrub(handle: TrimHandle) {
        player.setScrubbingModeEnabled(false)
        if (handle != TrimHandle.POSITION) {
            positionMs = selection?.startMs ?: 0L
        }
        seek(positionMs)
    }

    fun preview(frame: Long, start: Long) {
        player.pause()
        player.setScrubbingModeEnabled(true)
        positionMs = start
        seek(frame)
    }

    fun recover() {
        if (hasFailed) start()
    }

    fun start() {
        hasFailed = false
        player.prepare()
        seek(positionMs)
    }

    fun scrubTo(target: Long) {
        player.pause()
        player.setScrubbingModeEnabled(true)
        positionMs = target
        seek(target)
    }

    fun setMuted(isMuted: Boolean) {
        player.volume = if (isMuted) 0f else 1f
    }

    fun stop() = player.stop()

    fun toggle() {
        if (player.isPlaying) pause() else play()
    }

    fun pause() = player.pause()

    private fun play() {
        val start = selection?.startMs ?: 0L
        val end = selection?.endMs ?: durationMs
        player.setScrubbingModeEnabled(false)
        positionMs = if (positionMs in start until end) positionMs else start
        player.seekTo(positionMs)
        player.play()
    }

    private fun rewind() {
        player.pause()
        positionMs = selection?.startMs ?: 0L
        seek(positionMs)
    }

    private fun seek(target: Long) = player.seekTo(target.coerceAtMost(durationMs - LAST_FRAME_MARGIN_MS).coerceAtLeast(0L))

    fun release() {
        player.removeListener(listener)
        player.release()
    }
}
