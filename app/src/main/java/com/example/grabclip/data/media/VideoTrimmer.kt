package com.example.grabclip.data.media

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.ExperimentalApi
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.example.grabclip.domain.download.DownloadedVideo
import com.example.grabclip.domain.trim.ClipEdit
import com.example.grabclip.domain.trim.ClipSound
import com.example.grabclip.domain.trim.SmallerFile
import com.example.grabclip.domain.trim.TrimSelection
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

private const val PERCENT_SCALE: Float = 100f

private const val PROGRESS_INTERVAL_MILLIS: Long = 200L

@OptIn(ExperimentalApi::class, UnstableApi::class)
class VideoTrimmer(private val context: Context) {
    suspend fun trim(onProgress: (Float) -> Unit, edit: ClipEdit, video: DownloadedVideo, output: File) = withContext(Dispatchers.Main) {
        val finished = CompletableDeferred<Unit>()
        val transformer = transformerFor(edit = edit, finished = finished, video = video)
        val holder = ProgressHolder()
        transformer.start(editedItem(edit = edit, video = video), output.absolutePath)
        val progress = launch {
            while (true) {
                if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) {
                    onProgress(holder.progress / PERCENT_SCALE)
                }
                delay(PROGRESS_INTERVAL_MILLIS)
            }
        }
        try {
            finished.await()
        } finally {
            progress.cancel()
            transformer.cancel()
        }
    }

    private fun transformerFor(edit: ClipEdit, finished: CompletableDeferred<Unit>, video: DownloadedVideo): Transformer {
        val builder = Transformer.Builder(context).experimentalSetTrimOptimizationEnabled(edit.isPlainCut && !video.quality.isAudioOnly).addListener(listenerFor(finished))
        if (edit.isShrunk) {
            val bitrate = SmallerFile.bitrate(durationMs = edit.selection.durationMs, sizeBytes = video.sizeBytes)
            val settings = VideoEncoderSettings.Builder().setBitrate(bitrate).build()
            builder.setEncoderFactory(DefaultEncoderFactory.Builder(context).setRequestedVideoEncoderSettings(settings).build()).setVideoMimeType(MimeTypes.VIDEO_H264)
        }
        return builder.build()
    }

    private fun listenerFor(finished: CompletableDeferred<Unit>): Transformer.Listener = object : Transformer.Listener {
        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
            finished.complete(Unit)
        }

        override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
            finished.completeExceptionally(IOException(exportException))
        }
    }

    private fun editedItem(edit: ClipEdit, video: DownloadedVideo): EditedMediaItem {
        val resize = if (edit.isShrunk && video.quality.resolution > SmallerFile.SHORT_SIDE) listOf(Presentation.createForShortSide(SmallerFile.SHORT_SIDE)) else emptyList()
        return EditedMediaItem.Builder(clippedItem(uri = video.uri, selection = edit.selection))
            .setEffects(Effects(emptyList(), resize))
            .setRemoveAudio(edit.sound == ClipSound.MUTE)
            .setRemoveVideo(edit.sound == ClipSound.ONLY)
            .build()
    }

    private fun clippedItem(uri: String, selection: TrimSelection): MediaItem {
        val builder = MediaItem.Builder().setUri(uri)
        if (selection.isTrimmed) {
            builder.setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(selection.startMs).setEndPositionMs(selection.endMs).build())
        }
        return builder.build()
    }
}
