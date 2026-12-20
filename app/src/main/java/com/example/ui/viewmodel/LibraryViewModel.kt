package com.example.ui.viewmodel

import android.content.IntentSender
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.MusicRepository
import com.example.domain.model.Album
import com.example.domain.model.AppPreferences
import com.example.domain.model.Artist
import com.example.domain.model.FolderItem
import com.example.domain.model.Playlist
import com.example.domain.model.Song
import com.example.domain.model.SortOrder
import com.example.service.PlaybackController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val repository: MusicRepository,
    private val playbackController: PlaybackController
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isSearchActive = MutableStateFlow(false)
    val isSearchActive: StateFlow<Boolean> = _isSearchActive.asStateFlow()

    val isScanning: StateFlow<Boolean> = repository.isScanning

    val preferences: StateFlow<AppPreferences> = repository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppPreferences())

    val allSongs: StateFlow<List<Song>> = combine(
        repository.songsFlow,
        preferences
    ) { songs, prefs ->
        sortSongs(songs, prefs.sortOrder)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredSongs: StateFlow<List<Song>> = combine(
        allSongs,
        _searchQuery
    ) { songs, query ->
        if (query.isBlank()) songs
        else {
            val q = query.trim().lowercase()
            songs.filter {
                it.title.lowercase().contains(q) ||
                    it.artist.lowercase().contains(q) ||
                    it.album.lowercase().contains(q) ||
                    it.folderName.lowercase().contains(q)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val albums: StateFlow<List<Album>> = combine(repository.albumsFlow, _searchQuery) { list, q ->
        if (q.isBlank()) list
        else list.filter {
            it.title.contains(q, ignoreCase = true) || it.artist.contains(q, ignoreCase = true)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val artists: StateFlow<List<Artist>> = combine(repository.artistsFlow, _searchQuery) { list, q ->
        if (q.isBlank()) list
        else list.filter { it.name.contains(q, ignoreCase = true) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val folders: StateFlow<List<FolderItem>> = repository.allScannedFoldersFlow
        .map { list -> list.filterNot { it.isBlacklisted } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allFolders: StateFlow<List<FolderItem>> = repository.allScannedFoldersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<Playlist>> = repository.playlistsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favoriteSongs: StateFlow<List<Song>> = allSongs
        .map { songs -> songs.filter { it.isFavorite } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val mostPlayedSongs: StateFlow<List<Song>> = allSongs
        .map { songs -> songs.filter { it.playCount > 0 }.sortedByDescending { it.playCount } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyPlayedSongs: StateFlow<List<Song>> = combine(
        allSongs,
        repository.recentlyPlayedIdsFlow
    ) { songs, ids ->
        val map = songs.associateBy { it.id }
        ids.mapNotNull { map[it] }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyAddedSongs: StateFlow<List<Song>> = allSongs
        .map { songs -> songs.sortedByDescending { it.dateAddedSec }.take(60) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun scanLibrary() {
        viewModelScope.launch { repository.scanLibrary() }
    }

    fun setSearchActive(active: Boolean) {
        _isSearchActive.value = active
        if (!active) _searchQuery.value = ""
    }

    fun onSearchQueryChange(query: String) {
        _searchQuery.value = query
    }

    fun setSortOrder(order: SortOrder) {
        viewModelScope.launch { repository.setSortOrder(order) }
    }

    fun playSongs(songs: List<Song>, startIndex: Int = 0, contextLabel: String = "Library", shuffle: Boolean = false) {
        playbackController.playQueue(songs, startIndex, contextLabel, shuffle)
    }

    fun playNext(song: Song) = playbackController.playNext(song)

    fun addToQueue(song: Song) = playbackController.addToQueue(song)

    fun toggleFavorite(songId: Long) {
        viewModelScope.launch { repository.toggleFavorite(songId) }
    }

    fun createPlaylist(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { repository.createPlaylist(name) }
    }

    fun renamePlaylist(playlistId: Long, name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { repository.renamePlaylist(playlistId, name) }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch { repository.deletePlaylist(playlistId) }
    }

    fun addSongToPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch { repository.addSongToPlaylist(playlistId, songId) }
    }

    fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch { repository.removeSongFromPlaylist(playlistId, songId) }
    }

    fun blacklistFolder(folder: FolderItem) {
        viewModelScope.launch { repository.blacklistFolder(folder.path, folder.name) }
    }

    fun buildDeleteIntentSender(song: Song): IntentSender? = repository.buildDeleteIntentSender(song)

    fun deleteSongLegacy(song: Song, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = repository.deleteSongFromDevice(song)
            onResult(ok)
        }
    }

    fun onSongDeletedViaSystem(songId: Long) {
        repository.removeSongAfterSystemDelete(songId)
    }

    private fun sortSongs(songs: List<Song>, order: SortOrder): List<Song> = when (order) {
        SortOrder.TITLE_ASC -> songs.sortedBy { it.title.lowercase() }
        SortOrder.DATE_ADDED_DESC -> songs.sortedByDescending { it.dateAddedSec }
        SortOrder.DURATION_DESC -> songs.sortedByDescending { it.durationMs }
        SortOrder.SIZE_DESC -> songs.sortedByDescending { it.sizeBytes }
        SortOrder.ARTIST_ASC -> songs.sortedBy { it.artist.lowercase() }
    }
}
