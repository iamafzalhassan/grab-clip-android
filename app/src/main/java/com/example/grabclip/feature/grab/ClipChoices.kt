package com.example.grabclip.feature.grab

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.example.grabclip.R
import com.example.grabclip.domain.trim.ClipEdit
import com.example.grabclip.domain.trim.ClipSound
import com.example.grabclip.ui.components.control.AppChip
import com.example.grabclip.ui.components.control.AppSwitch
import com.example.grabclip.ui.theme.AppSpacing
import com.example.grabclip.ui.theme.AppTextStyles

@Composable
fun ClipChoices(isEnabled: Boolean, onEdit: (ClipEdit) -> Unit, edit: ClipEdit, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
            ClipSound.entries.forEach { sound ->
                AppChip(isSelected = sound == edit.sound, label = soundLabel(sound), onClick = { if (isEnabled) onEdit(edit.copy(sound = sound)) })
            }
        }
        if (edit.sound != ClipSound.ONLY) {
            Spacer(modifier = Modifier.height(AppSpacing.lg))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AppSpacing.md), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(maxLines = 1, overflow = TextOverflow.Ellipsis, style = AppTextStyles.listPrimary, text = stringResource(R.string.smaller_title))
                    Spacer(modifier = Modifier.height(AppSpacing.xs))
                    Text(maxLines = 1, overflow = TextOverflow.Ellipsis, style = AppTextStyles.listSecondary, text = stringResource(R.string.smaller_message))
                }
                AppSwitch(isChecked = edit.isSmaller, onCheckedChange = { isSmaller -> if (isEnabled) onEdit(edit.copy(isSmaller = isSmaller)) })
            }
        }
    }
}

@Composable
private fun soundLabel(sound: ClipSound): String = when (sound) {
    ClipSound.KEEP -> stringResource(R.string.sound_keep)
    ClipSound.MUTE -> stringResource(R.string.sound_mute)
    ClipSound.ONLY -> stringResource(R.string.sound_only)
}
