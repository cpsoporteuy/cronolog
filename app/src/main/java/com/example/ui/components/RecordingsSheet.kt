package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.MicNone
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.PlaybackState
import com.example.data.model.CronoFormat
import com.example.data.model.RecordingItem
import com.example.ui.theme.LocalCronoColors
import com.example.ui.theme.RecordRedBright
import com.example.ui.theme.TABULAR_NO_SLASH_ZERO

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordingsSheet(
    recordings: List<RecordingItem>,
    playbackState: PlaybackState,
    onDismiss: () -> Unit,
    onTogglePlay: (RecordingItem) -> Unit,
    onSeek: (RecordingItem, Long) -> Unit,
    onSeekAndPlay: (RecordingItem, Long) -> Unit,
    onRename: (String, String) -> Unit,
    onDelete: (RecordingItem) -> Unit,
    onExport: (RecordingItem) -> Unit,
    onShareSystem: (RecordingItem) -> Unit,
    onShareWhatsApp: (RecordingItem) -> Unit,
    onShareTelegram: (RecordingItem) -> Unit,
    onShareEmail: (RecordingItem) -> Unit,
    onCopySummary: (RecordingItem) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val cronoColors = LocalCronoColors.current

    var renameTarget by remember { mutableStateOf<RecordingItem?>(null) }
    var deleteTarget by remember { mutableStateOf<RecordingItem?>(null) }
    var shareTarget by remember { mutableStateOf<RecordingItem?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = cronoColors.panelSurface,
        contentColor = cronoColors.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 260.dp, max = 640.dp)
                .navigationBarsPadding()
        ) {
            // Sheet Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (recordings.isEmpty()) {
                        stringResource(R.string.action_recordings)
                    } else {
                        "${stringResource(R.string.action_recordings)} · ${recordings.size}"
                    },
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFeatureSettings = TABULAR_NO_SLASH_ZERO
                    ),
                    color = cronoColors.textPrimary
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_close),
                        tint = cronoColors.textSecondary
                    )
                }
            }

            HorizontalDivider(color = cronoColors.subtleBorder)

            if (recordings.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp, vertical = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MicNone,
                        contentDescription = null,
                        tint = cronoColors.textSecondary.copy(alpha = 0.7f),
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.recordings_empty_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = cronoColors.textPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.recordings_empty_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cronoColors.textSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(items = recordings, key = { it.id }) { item ->
                        RecordingRowCard(
                            item = item,
                            isActive = playbackState.activeRecordingId == item.id,
                            isPlaying = playbackState.activeRecordingId == item.id && playbackState.isPlaying,
                            positionMs = if (playbackState.activeRecordingId == item.id) {
                                playbackState.positionMs
                            } else 0L,
                            totalMs = if (playbackState.activeRecordingId == item.id && playbackState.durationMs > 0L) {
                                playbackState.durationMs
                            } else item.durationMs.coerceAtLeast(1000L),
                            onTogglePlay = { onTogglePlay(item) },
                            onSeek = { target -> onSeek(item, target) },
                            onSeekAndPlay = { target -> onSeekAndPlay(item, target) },
                            onShareClick = { shareTarget = item },
                            onRenameClick = { renameTarget = item },
                            onExportClick = { onExport(item) },
                            onDeleteClick = { deleteTarget = item }
                        )
                    }
                }
            }
        }
    }

    // Rename dialog
    renameTarget?.let { target ->
        var text by remember(target.id) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = cronoColors.panelSurface,
            title = { Text(stringResource(R.string.recordings_rename_title)) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.recordings_rename_hint)) },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRename(target.id, text)
                        renameTarget = null
                    },
                    enabled = text.isNotBlank()
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    // Delete confirmation dialog
    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = cronoColors.panelSurface,
            title = { Text(stringResource(R.string.recordings_delete_title)) },
            text = {
                Text(stringResource(R.string.recordings_delete_message, target.title))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDelete(target)
                        deleteTarget = null
                    }
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = RecordRedBright
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    // Share options dialog
    shareTarget?.let { target ->
        ShareOptionsDialog(
            item = target,
            onDismiss = { shareTarget = null },
            onShareSystem = {
                shareTarget = null
                onShareSystem(target)
            },
            onShareWhatsApp = {
                shareTarget = null
                onShareWhatsApp(target)
            },
            onShareTelegram = {
                shareTarget = null
                onShareTelegram(target)
            },
            onShareEmail = {
                shareTarget = null
                onShareEmail(target)
            },
            onCopySummary = {
                shareTarget = null
                onCopySummary(target)
            },
            onExportCopy = {
                shareTarget = null
                onExport(target)
            }
        )
    }
}

@Composable
private fun RecordingRowCard(
    item: RecordingItem,
    isActive: Boolean,
    isPlaying: Boolean,
    positionMs: Long,
    totalMs: Long,
    onTogglePlay: () -> Unit,
    onSeek: (Long) -> Unit,
    onSeekAndPlay: (Long) -> Unit,
    onShareClick: () -> Unit,
    onRenameClick: () -> Unit,
    onExportClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val colors = LocalCronoColors.current
    val safeTotal = totalMs.coerceAtLeast(1000L)
    val sliderValue = (positionMs.toFloat() / safeTotal.toFloat()).coerceIn(0f, 1f)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colors.canvas,
        border = BorderStroke(1.dp, colors.subtleBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("recording_item_${item.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Circular Play/Pause button (48dp touch target)
                Surface(
                    onClick = onTogglePlay,
                    shape = CircleShape,
                    color = if (isPlaying) RecordRedBright else colors.textPrimary,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(
                                if (isPlaying) R.string.action_pause else R.string.action_start
                            ),
                            tint = if (isPlaying) Color.White else colors.canvas,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    // Clean metadata separated by · without pills
                    Text(
                        text = "${CronoFormat.formatMmSs(item.durationMs)} · ${CronoFormat.formatDateShort(item.createdAt)} · ${CronoFormat.formatFileSize(item.sizeBytes)}",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFeatureSettings = TABULAR_NO_SLASH_ZERO
                        ),
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Progress Slider + current / total MM:SS
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = CronoFormat.formatMmSs(if (isActive) positionMs else 0L),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = TABULAR_NO_SLASH_ZERO
                    ),
                    color = colors.textSecondary
                )
                Slider(
                    value = if (isActive) sliderValue else 0f,
                    onValueChange = { fraction ->
                        val target = (fraction * safeTotal).toLong()
                        if (isActive) onSeek(target) else onSeekAndPlay(target)
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = if (isActive) RecordRedBright else colors.textPrimary,
                        activeTrackColor = if (isActive) RecordRedBright else colors.textPrimary,
                        inactiveTrackColor = colors.subtleBorder
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                )
                Text(
                    text = CronoFormat.formatMmSs(safeTotal),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = TABULAR_NO_SLASH_ZERO
                    ),
                    color = colors.textSecondary
                )
            }

            // Clickable lap markers jumping playback directly to that second
            if (item.laps.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.recordings_marks_prefix),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                    item.laps.forEach { lap ->
                        Text(
                            text = CronoFormat.formatMmSs(lap.timeMs),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFeatureSettings = TABULAR_NO_SLASH_ZERO,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = RecordRedBright,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onSeekAndPlay(lap.timeMs) }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Action icon row: Share, Rename, Export, Delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onShareClick) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = stringResource(R.string.action_share),
                        tint = colors.textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = onRenameClick) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = stringResource(R.string.action_rename),
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = onExportClick) {
                    Icon(
                        imageVector = Icons.Outlined.Download,
                        contentDescription = stringResource(R.string.action_export),
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = onDeleteClick) {
                    Icon(
                        imageVector = Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.action_delete),
                        tint = colors.textSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ShareOptionsDialog(
    item: RecordingItem,
    onDismiss: () -> Unit,
    onShareSystem: () -> Unit,
    onShareWhatsApp: () -> Unit,
    onShareTelegram: () -> Unit,
    onShareEmail: () -> Unit,
    onCopySummary: () -> Unit,
    onExportCopy: () -> Unit
) {
    val colors = LocalCronoColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.panelSurface,
        title = {
            Column {
                Text(
                    text = stringResource(R.string.share_sheet_title),
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${item.title} · ${CronoFormat.formatMmSs(item.durationMs)}",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFeatureSettings = TABULAR_NO_SLASH_ZERO
                    ),
                    color = colors.textSecondary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                ShareOptionRow(Icons.Outlined.Share, stringResource(R.string.share_system), onShareSystem)
                ShareOptionRow(Icons.Rounded.Chat, stringResource(R.string.share_whatsapp), onShareWhatsApp)
                ShareOptionRow(Icons.Outlined.Send, stringResource(R.string.share_telegram), onShareTelegram)
                ShareOptionRow(Icons.Outlined.Email, stringResource(R.string.share_email), onShareEmail)
                ShareOptionRow(Icons.Outlined.ContentCopy, stringResource(R.string.share_copy_summary), onCopySummary)
                ShareOptionRow(Icons.Outlined.Download, stringResource(R.string.share_export_copy), onExportCopy)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}

@Composable
private fun ShareOptionRow(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit
) {
    val colors = LocalCronoColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.textPrimary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textPrimary
        )
    }
}
