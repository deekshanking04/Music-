package com.example.ui.components

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.Song
import com.example.domain.model.formatDuration
import com.example.domain.model.formatFileSize

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongOptionsBottomSheet(
    song: Song,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleFavorite: () -> Unit,
    onGoToAlbum: () -> Unit,
    onGoToArtist: () -> Unit,
    onShowDetails: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AlbumArtwork(
                    artUri = song.albumArtUri,
                    contentDescription = song.title,
                    modifier = Modifier.size(54.dp),
                    cornerRadius = 12.dp
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${song.artist} • ${song.album}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )

            SheetMenuRow(Icons.Rounded.PlaylistPlay, "Play Next") { onPlayNext(); onDismiss() }
            SheetMenuRow(Icons.AutoMirrored.Rounded.QueueMusic, "Add to Queue") { onAddToQueue(); onDismiss() }
            SheetMenuRow(Icons.AutoMirrored.Rounded.PlaylistAdd, "Add to Playlist") { onAddToPlaylist(); onDismiss() }
            SheetMenuRow(
                icon = if (song.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                label = if (song.isFavorite) "Remove from Favorites" else "Add to Favorites",
                tint = if (song.isFavorite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
            ) { onToggleFavorite(); onDismiss() }
            SheetMenuRow(Icons.Rounded.Album, "Go to Album") { onGoToAlbum(); onDismiss() }
            SheetMenuRow(Icons.Rounded.Person, "Go to Artist") { onGoToArtist(); onDismiss() }
            SheetMenuRow(Icons.Rounded.Info, "Song Details & Tag Info") { onShowDetails(); onDismiss() }
            SheetMenuRow(Icons.Rounded.NotificationsActive, "Set as Ringtone") {
                setSongAsRingtone(context, song)
                onDismiss()
            }
            SheetMenuRow(Icons.Rounded.Share, "Share Audio") {
                shareSong(context, song)
                onDismiss()
            }
            SheetMenuRow(
                icon = Icons.Rounded.DeleteOutline,
                label = "Delete from Device",
                tint = MaterialTheme.colorScheme.error
            ) { onDeleteRequest(); onDismiss() }
        }
    }
}

@Composable
private fun SheetMenuRow(
    icon: ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = tint
        )
    }
}

@Composable
fun SongDetailsDialog(song: Song, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text("Track Details", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailRow("Title", song.title)
                DetailRow("Artist", song.artist)
                DetailRow("Album", song.album)
                DetailRow("Duration", formatDuration(song.durationMs))
                DetailRow("Size", formatFileSize(song.sizeBytes))
                DetailRow("Format", song.mimeType)
                if (song.year > 0) DetailRow("Year", song.year.toString())
                DetailRow("Folder", song.folderName)
                DetailRow("Path", song.filePath.ifBlank { song.contentUri.toString() })
                DetailRow("Plays", song.playCount.toString())
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(2.dp))
    }
}

private fun shareSong(context: Context, song: Song) {
    runCatching {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = song.mimeType.ifBlank { "audio/*" }
            putExtra(Intent.EXTRA_STREAM, song.contentUri)
            putExtra(Intent.EXTRA_TITLE, "${song.title} - ${song.artist}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share ${song.title}"))
    }.onFailure {
        Toast.makeText(context, "Unable to share this file", Toast.LENGTH_SHORT).show()
    }
}

private fun setSongAsRingtone(context: Context, song: Song) {
    if (!Settings.System.canWrite(context)) {
        val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        runCatching { context.startActivity(intent) }
        Toast.makeText(context, "Grant 'Modify system settings' to set ringtones", Toast.LENGTH_LONG).show()
        return
    }
    runCatching {
        val values = ContentValues().apply {
            put(android.provider.MediaStore.Audio.Media.IS_RINGTONE, true)
        }
        context.contentResolver.update(song.contentUri, values, null, null)
        RingtoneManager.setActualDefaultRingtoneUri(
            context,
            RingtoneManager.TYPE_RINGTONE,
            song.contentUri
        )
        Toast.makeText(context, "\"${song.title}\" set as ringtone", Toast.LENGTH_SHORT).show()
    }.onFailure {
        Toast.makeText(context, "Could not set ringtone for this file", Toast.LENGTH_SHORT).show()
    }
}
