package com.example.grabclip.feature.grab

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import com.example.grabclip.R
import com.example.grabclip.domain.trim.TrimSelection
import com.example.grabclip.ui.components.control.AppIconButton
import com.example.grabclip.ui.format.DurationFormat
import com.example.grabclip.ui.theme.AppColors
import com.example.grabclip.ui.theme.AppSpacing
import com.example.grabclip.ui.theme.AppTextStyles
import kotlin.math.abs

private const val NUDGE_MS: Long = 100L

enum class TrimHandle { END, POSITION, START }

private class TrimScale(private val handle: Float, private val width: Float, private val durationMs: Long) {
    private val usable: Float = (width - handle * 2f).coerceAtLeast(1f)

    fun handleAt(touch: Float, x: Float, selection: TrimSelection): TrimHandle {
        val toEnd = abs(x - xOf(selection.endMs) - handle / 2f)
        val toStart = abs(x - xOf(selection.startMs) + handle / 2f)
        return when {
            !selection.isTrimmable || minOf(toEnd, toStart) > touch -> TrimHandle.POSITION
            toStart < toEnd -> TrimHandle.START
            else -> TrimHandle.END
        }
    }

    fun xOf(positionMs: Long): Float = handle + usable * (positionMs.toFloat() / durationMs)

    fun millisAt(x: Float): Long = ((x - handle) / usable * durationMs).toLong().coerceIn(0L, durationMs)
}

@Composable
fun TrimBar(
    isEnabled: Boolean,
    position: () -> Long,
    onDragEnd: (TrimHandle) -> Unit,
    onDrag: (TrimHandle, Long) -> Unit,
    onNudge: (TrimHandle, Long) -> Unit,
    selection: TrimSelection,
    modifier: Modifier = Modifier,
) {
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentPosition by rememberUpdatedState(position)
    val currentSelection by rememberUpdatedState(selection)
    val description = stringResource(R.string.trim_bar)
    val glow = remember { Brush.horizontalGradient(AppColors.iridescent) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AppSpacing.controlHeight)
                    .systemGestureExclusion()
                    .semantics { contentDescription = description }
                    .pointerInput(isEnabled, selection.durationMs) {
                        if (!isEnabled) return@pointerInput
                        val scale = TrimScale(durationMs = selection.durationMs, handle = AppSpacing.trimHandle.toPx(), width = size.width.toFloat())
                        var handle = TrimHandle.POSITION
                        var target = 0f
                        detectHorizontalDragGestures(
                            onDragCancel = { currentOnDragEnd(handle) },
                            onDragEnd = { currentOnDragEnd(handle) },
                            onDragStart = { offset ->
                                handle = scale.handleAt(selection = currentSelection, touch = AppSpacing.xl.toPx(), x = offset.x)
                                target = when (handle) {
                                    TrimHandle.END -> scale.xOf(currentSelection.endMs)
                                    TrimHandle.POSITION -> offset.x
                                    TrimHandle.START -> scale.xOf(currentSelection.startMs)
                                }
                            },
                            onHorizontalDrag = { change, amount ->
                                change.consume()
                                target += amount
                                currentOnDrag(handle, scale.millisAt(target))
                            },
                        )
                    },
            ) {
                drawTrimBar(brush = glow, positionMs = selection.clamp(currentPosition()), selection = selection)
            }
            TrimTimes(selection = selection)
            if (selection.isTrimmable) {
                TrimNudges(onNudge = { handle, amount -> if (isEnabled) onNudge(handle, amount) }, selection = selection)
            }
        }
    }
}

@Composable
private fun TrimTimes(selection: TrimSelection, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(maxLines = 1, style = AppTextStyles.listMeta, text = DurationFormat.formatTenths(selection.startMs))
        Text(maxLines = 1, style = AppTextStyles.listMeta, text = DurationFormat.formatTenths(selection.endMs))
    }
}

@Composable
private fun TrimNudges(onNudge: (TrimHandle, Long) -> Unit, selection: TrimSelection, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        AppIconButton(contentDescription = stringResource(R.string.action_start_earlier), icon = Icons.Outlined.Remove, onClick = { onNudge(TrimHandle.START, -NUDGE_MS) })
        AppIconButton(contentDescription = stringResource(R.string.action_start_later), icon = Icons.Outlined.Add, onClick = { onNudge(TrimHandle.START, NUDGE_MS) })
        Text(
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = AppTextStyles.listMeta.copy(color = AppColors.textPrimary, textAlign = TextAlign.Center),
            text = stringResource(R.string.trim_length, DurationFormat.formatTenths(selection.endMs - selection.startMs)),
        )
        AppIconButton(contentDescription = stringResource(R.string.action_end_earlier), icon = Icons.Outlined.Remove, onClick = { onNudge(TrimHandle.END, -NUDGE_MS) })
        AppIconButton(contentDescription = stringResource(R.string.action_end_later), icon = Icons.Outlined.Add, onClick = { onNudge(TrimHandle.END, NUDGE_MS) })
    }
}

private fun DrawScope.drawTrimBar(positionMs: Long, brush: Brush, selection: TrimSelection) {
    val handle = AppSpacing.trimHandle.toPx()
    val track = AppSpacing.trimTrack.toPx()
    val scale = TrimScale(durationMs = selection.durationMs, handle = handle, width = size.width)
    val end = scale.xOf(selection.endMs)
    val start = scale.xOf(selection.startMs)
    val top = (size.height - track) / 2f

    drawRoundRect(color = AppColors.surfaceSunken, cornerRadius = CornerRadius(track / 2f), size = Size(height = track, width = size.width), topLeft = Offset(x = 0f, y = top))
    inset(bottom = top, left = start, right = size.width - end, top = top) {
        drawRect(brush = brush)
    }
    if (selection.isTrimmable) {
        drawHandle(left = start - handle)
        drawHandle(left = end)
    }
    val centre = Offset(x = scale.xOf(positionMs), y = size.height / 2f)
    drawCircle(center = centre, color = AppColors.primary, radius = AppSpacing.playhead.toPx() / 2f)
    drawCircle(center = centre, color = AppColors.primaryOn, radius = AppSpacing.playhead.toPx() / 2f - AppSpacing.playheadStroke.toPx())
}

private fun DrawScope.drawHandle(left: Float) {
    val height = AppSpacing.trimHandleHeight.toPx()
    val width = AppSpacing.trimHandle.toPx()

    drawRoundRect(color = AppColors.primary, cornerRadius = CornerRadius(width / 2f), size = Size(height = height, width = width), topLeft = Offset(x = left, y = (size.height - height) / 2f))
}
