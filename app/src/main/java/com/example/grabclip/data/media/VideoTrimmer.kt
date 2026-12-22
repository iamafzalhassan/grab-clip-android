package com.example.grabclip.data.media

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.util.ExperimentalApi
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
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
    suspend fun trim(isAudioOnly: Boolean, uri: String, output: File, onProgress: (Float) -> Unit, selection: TrimSelection) = withContext(Dispatchers.Main) {
        val finished = CompletableDeferred<Unit>()
        val transformer = Transformer.Builder(context).experimentalSetTrimOptimizationEnabled(!isAudioOnly).addListener(listenerFor(finished)).build()
        val holder = ProgressHolder()
        transformer.start(clippedItem(uri = uri, selection = selection), output.absolutePath)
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

    private fun listenerFor(finished: CompletableDeferred<Unit>): Transformer.Listener = object : Transformer.Listener {
        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
            finished.complete(Unit)
        }

        override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
            finished.completeExceptionally(IOException(exportException))
        }
    }

    private fun clippedItem(uri: String, selection: TrimSelection): MediaItem = MediaItem.Builder()
        .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(selection.startMs).setEndPositionMs(selection.endMs).build())
        .setUri(uri)
        .build()
}
