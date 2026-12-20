package com.example.data.repository

import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.example.data.local.BlacklistedFolderEntity
import com.example.data.local.EqPresetEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.SonoraDao
import com.example.data.media.MediaStoreScanner
import com.example.domain.model.Album
import com.example.domain.model.AppPreferences
import com.example.domain.model.Artist
import com.example.domain.model.FolderItem
import com.example.domain.model.Playlist
import com.example.domain.model.ShakeSensitivity
import com.example.domain.model.Song
import com.example.domain.model.SortOrder
import com.example.domain.model.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MusicRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val scanner: MediaStoreScanner,
    private val dao: SonoraDao,
    private val prefsManager: PreferencesManager
) {
    private val _rawSongs = MutableStateFlow<List<Song>>(emptyList())
    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    val preferencesFlow: Flow<AppPreferences> = prefsManager.preferencesFlow
    val blacklistedFoldersFlow: Flow<List<BlacklistedFolderEntity>> = dao.observeBlacklistedFolders()
    val savedEqPresetsFlow: Flow<List<EqPresetEntity>> = dao.observeSavedEqPresets()

    val songsFlow: Flow<List<Song>> = combine(
        _rawSongs,
        dao.observeAllSongMeta(),
        dao.observeBlacklistedFolders()
    ) { raw, metaList, blacklisted ->
        val metaMap = metaList.associateBy { it.songId }
        val blackSet = blacklisted.map { it.folderPath }.toSet()
        raw.filterNot { blackSet.contains(it.folderPath) }
            .map { song ->
                val meta = metaMap[song.id]
                if (meta != null) {
                    song.copy(
                        isFavorite = meta.isFavorite,
                        playCount = meta.playCount,
                        lastPlayedMs = meta.lastPlayedMs
                    )
                } else song
            }
    }

    val allScannedFoldersFlow: Flow<List<FolderItem>> = combine(
        _rawSongs,
        dao.observeBlacklistedFolders()
    ) { raw, blacklisted ->
        val blackSet = blacklisted.map { it.folderPath }.toSet()
        raw.groupBy { it.folderPath }
            .map { (path, tracks) ->
                FolderItem(
                    path = path,
                    name = tracks.firstOrNull()?.folderName ?: File(path).name.ifBlank { path },
                    songCount = tracks.size,
                    isBlacklisted = blackSet.contains(path)
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    val albumsFlow: Flow<List<Album>> = combine(songsFlow) { (songs) ->
        songs.groupBy { it.albumId }
            .map { (albumId, tracks) ->
                val first = tracks.first()
                Album(
                    id = albumId,
                    title = first.album,
                    artist = first.artist,
                    songCount = tracks.size,
                    albumArtUri = first.albumArtUri,
                    year = tracks.maxOfOrNull { it.year } ?: 0
                )
            }
            .sortedBy { it.title.lowercase() }
    }

    val artistsFlow: Flow<List<Artist>> = combine(songsFlow) { (songs) ->
        songs.groupBy { it.artist }
            .map { (artistName, tracks) ->
                Artist(
                    name = artistName,
                    albumCount = tracks.map { it.albumId }.distinct().size,
                    songCount = tracks.size,
                    sampleArtUri = tracks.firstOrNull()?.albumArtUri
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    val playlistsFlow: Flow<List<Playlist>> = combine(
        dao.observePlaylists(),
        dao.observeAllPlaylistSongs(),
        songsFlow
    ) { entities, crossRefs, songs ->
        val songMap = songs.associateBy { it.id }
        val refsByPlaylist = crossRefs.groupBy { it.playlistId }
        entities.map { entity ->
            val songIds = refsByPlaylist[entity.id]
                ?.map { it.songId }
                ?.filter { songMap.containsKey(it) }
                ?: emptyList()
            val artUris = songIds.mapNotNull { songMap[it]?.albumArtUri }.distinct().take(4)
            Playlist(
                id = entity.id,
                name = entity.name,
                createdAtMs = entity.createdAtMs,
                songIds = songIds,
                artUris = artUris
            )
        }
    }

    val recentlyPlayedIdsFlow: Flow<List<Long>> = combine(dao.observeRecentHistory()) { (history) ->
        history.map { it.songId }.distinct()
    }

    suspend fun scanLibrary() {
        if (_isScanning.value) return
        _isScanning.value = true
        try {
            val prefs = prefsManager.preferencesFlow.first()
            val scanned = scanner.scanDeviceAudio(
                minDurationMs = prefs.minDurationSec * 1000L,
                blacklistedFolders = emptySet() // keep raw list so blacklist manager shows all folders
            )
            _rawSongs.value = scanned
        } finally {
            _isScanning.value = false
        }
    }

    suspend fun toggleFavorite(songId: Long): Boolean = dao.toggleFavorite(songId)

    suspend fun recordPlayed(songId: Long) = dao.recordSongPlayed(songId)

    suspend fun createPlaylist(name: String): Long =
        dao.insertPlaylist(PlaylistEntity(name = name.trim()))

    suspend fun renamePlaylist(playlistId: Long, name: String) =
        dao.renamePlaylist(playlistId, name.trim())

    suspend fun deletePlaylist(playlistId: Long) = dao.deletePlaylist(playlistId)

    suspend fun addSongToPlaylist(playlistId: Long, songId: Long) =
        dao.addSongToPlaylist(playlistId, songId)

    suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long) =
        dao.removeSongFromPlaylist(playlistId, songId)

    suspend fun blacklistFolder(folderPath: String, displayName: String) {
        dao.addBlacklistedFolder(BlacklistedFolderEntity(folderPath, displayName))
    }

    suspend fun unblacklistFolder(folderPath: String) {
        dao.removeBlacklistedFolder(folderPath)
    }

    suspend fun saveCustomEqPreset(name: String, bands: List<Int>, bass: Int, virtualizer: Int) {
        dao.saveEqPreset(
            EqPresetEntity(
                name = name.trim(),
                bandLevelsCsv = bands.joinToString(","),
                bassBoost = bass,
                virtualizer = virtualizer
            )
        )
    }

    suspend fun deleteCustomEqPreset(name: String) = dao.deleteEqPreset(name)

    suspend fun deleteSongFromDevice(song: Song): Boolean = withContext(Dispatchers.IO) {
        val deleted = runCatching {
            val rows = context.contentResolver.delete(song.contentUri, null, null)
            rows > 0
        }.getOrDefault(false)
        if (deleted) {
            dao.deleteSongReferences(song.id)
            _rawSongs.value = _rawSongs.value.filterNot { it.id == song.id }
        }
        deleted
    }

    fun removeSongAfterSystemDelete(songId: Long) {
        _rawSongs.value = _rawSongs.value.filterNot { it.id == songId }
    }

    fun buildDeleteIntentSender(song: Song): android.content.IntentSender? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                MediaStore.createDeleteRequest(
                    context.contentResolver,
                    listOf(song.contentUri)
                ).intentSender
            }.getOrNull()
        } else null
    }

    fun createShareUri(song: Song): Uri = song.contentUri

    // Preference updates
    suspend fun setThemeMode(mode: ThemeMode) = prefsManager.setThemeMode(mode)
    suspend fun setDynamicAlbumColors(enabled: Boolean) = prefsManager.setDynamicAlbumColors(enabled)
    suspend fun setMinDurationSec(seconds: Int) {
        prefsManager.setMinDurationSec(seconds)
        scanLibrary()
    }
    suspend fun setCrossfadeSec(seconds: Int) = prefsManager.setCrossfadeSec(seconds)
    suspend fun setShakeToSkip(enabled: Boolean) = prefsManager.setShakeToSkip(enabled)
    suspend fun setShakeSensitivity(sensitivity: ShakeSensitivity) = prefsManager.setShakeSensitivity(sensitivity)
    suspend fun setSortOrder(order: SortOrder) = prefsManager.setSortOrder(order)
    suspend fun setEqEnabled(enabled: Boolean) = prefsManager.setEqEnabled(enabled)
    suspend fun setEqPresetAndBands(preset: String, bands: List<Int>) = prefsManager.setEqPresetAndBands(preset, bands)
    suspend fun setBassBoost(strength: Int) = prefsManager.setBassBoost(strength)
    suspend fun setVirtualizer(strength: Int) = prefsManager.setVirtualizer(strength)
}
