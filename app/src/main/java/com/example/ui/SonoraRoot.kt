package com.example.ui

import android.Manifest
import android.app.Activity
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.CollectionType
import com.example.domain.model.Song
import com.example.domain.model.ThemeMode
import com.example.service.ShakeDetector
import com.example.ui.components.AddToPlaylistSheet
import com.example.ui.components.CreatePlaylistDialog
import com.example.ui.components.GlassmorphicMiniPlayer
import com.example.ui.components.PlaybackSpeedSheet
import com.example.ui.components.SleepTimerSheet
import com.example.ui.components.SongDetailsDialog
import com.example.ui.components.SongOptionsBottomSheet
import com.example.ui.components.UpNextQueueSheet
import com.example.ui.screens.CollectionDetailScreen
import com.example.ui.screens.EqualizerScreen
import com.example.ui.screens.HomeLibraryScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.PermissionScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.SonoraTheme
import com.example.ui.viewmodel.EqualizerViewModel
import com.example.ui.viewmodel.LibraryViewModel
import com.example.ui.viewmodel.PlayerViewModel
import com.example.ui.viewmodel.SettingsViewModel

private enum class RootDestination {
    LIBRARY, EQUALIZER, SETTINGS
}

private data class ActiveCollection(
    val type: CollectionType,
    val title: String,
    val subtitle: String,
    val albumId: Long = -1L,
    val artistName: String = "",
    val playlistId: Long = -1L,
    val folderPath: String = ""
)

@Composable
fun SonoraRoot(
    shakeDetector: ShakeDetector,
    initialExternalUri: Uri?,
    initialExternalTitle: String,
    hasAudioPermission: () -> Boolean,
    onOpenAppSettings: () -> Unit,
    libraryViewModel: LibraryViewModel = hiltViewModel(),
    playerViewModel: PlayerViewModel = hiltViewModel(),
    eqViewModel: EqualizerViewModel = hiltViewModel(),
    settingsViewModel: SettingsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val activity = context as? Activity

    val preferences by settingsViewModel.preferences.collectAsStateWithLifecycle()
    val dynamicColors by playerViewModel.dynamicColors.collectAsStateWithLifecycle()

    val useDynamicAccents = preferences.dynamicAlbumColors || preferences.themeMode == ThemeMode.DYNAMIC
    SonoraTheme(
        themeMode = preferences.themeMode,
        dynamicPrimary = if (useDynamicAccents) dynamicColors.primary else null,
        dynamicSecondary = if (useDynamicAccents) dynamicColors.secondary else null
    ) {
        var permissionGranted by remember { mutableStateOf(hasAudioPermission()) }
        var isPermanentlyDenied by remember { mutableStateOf(false) }

        val requiredPermissions = remember {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                arrayOf(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
            } else {
                arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }

        val permissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { result ->
            val audioPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_AUDIO
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }
            val granted = result[audioPerm] == true || hasAudioPermission()
            permissionGranted = granted
            if (granted) {
                isPermanentlyDenied = false
                libraryViewModel.scanLibrary()
            } else if (activity != null) {
                isPermanentlyDenied = !ActivityCompat.shouldShowRequestPermissionRationale(activity, audioPerm)
            }
        }

        val visualizerPermissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) playerViewModel.onVisualizerPermissionGranted()
        }

        LaunchedEffect(permissionGranted, initialExternalUri) {
            if (permissionGranted || initialExternalUri != null) {
                playerViewModel.connectService()
            }
            if (permissionGranted) {
                libraryViewModel.scanLibrary()
            }
            if (initialExternalUri != null) {
                playerViewModel.playExternalUri(initialExternalUri, initialExternalTitle)
            }
        }

        // Shake-to-skip sensor lifecycle
        DisposableEffect(preferences.shakeToSkip, preferences.shakeSensitivity) {
            if (preferences.shakeToSkip) {
                shakeDetector.start(preferences.shakeSensitivity) {
                    playerViewModel.skipNext()
                }
            } else {
                shakeDetector.stop()
            }
            onDispose { shakeDetector.stop() }
        }

        if (!permissionGranted && initialExternalUri == null) {
            PermissionScreen(
                isPermanentlyDenied = isPermanentlyDenied,
                onRequestPermissions = { permissionLauncher.launch(requiredPermissions) },
                onOpenSettings = onOpenAppSettings
            )
            return@SonoraTheme
        }

        // State collectors
        val allSongs by libraryViewModel.allSongs.collectAsStateWithLifecycle()
        val filteredSongs by libraryViewModel.filteredSongs.collectAsStateWithLifecycle()
        val albums by libraryViewModel.albums.collectAsStateWithLifecycle()
        val artists by libraryViewModel.artists.collectAsStateWithLifecycle()
        val folders by libraryViewModel.folders.collectAsStateWithLifecycle()
        val allFolders by settingsViewModel.allFolders.collectAsStateWithLifecycle()
        val blacklistedFolders by settingsViewModel.blacklistedFolders.collectAsStateWithLifecycle()
        val playlists by libraryViewModel.playlists.collectAsStateWithLifecycle()
        val favoriteSongs by libraryViewModel.favoriteSongs.collectAsStateWithLifecycle()
        val mostPlayedSongs by libraryViewModel.mostPlayedSongs.collectAsStateWithLifecycle()
        val recentlyPlayedSongs by libraryViewModel.recentlyPlayedSongs.collectAsStateWithLifecycle()
        val recentlyAddedSongs by libraryViewModel.recentlyAddedSongs.collectAsStateWithLifecycle()
        val isScanning by libraryViewModel.isScanning.collectAsStateWithLifecycle()
        val searchQuery by libraryViewModel.searchQuery.collectAsStateWithLifecycle()
        val isSearchActive by libraryViewModel.isSearchActive.collectAsStateWithLifecycle()

        val queue by playerViewModel.queue.collectAsStateWithLifecycle()
        val currentIndex by playerViewModel.currentIndex.collectAsStateWithLifecycle()
        val currentSong by playerViewModel.currentSong.collectAsStateWithLifecycle()
        val contextLabel by playerViewModel.playingContextLabel.collectAsStateWithLifecycle()
        val isPlaying by playerViewModel.isPlaying.collectAsStateWithLifecycle()
        val positionMs by playerViewModel.positionMs.collectAsStateWithLifecycle()
        val durationMs by playerViewModel.durationMs.collectAsStateWithLifecycle()
        val shuffleEnabled by playerViewModel.shuffleEnabled.collectAsStateWithLifecycle()
        val repeatMode by playerViewModel.repeatMode.collectAsStateWithLifecycle()
        val playbackSpeed by playerViewModel.playbackSpeed.collectAsStateWithLifecycle()
        val lyrics by playerViewModel.lyrics.collectAsStateWithLifecycle()
        val sleepTimer by playerViewModel.sleepTimer.collectAsStateWithLifecycle()
        val fftBands by playerViewModel.fftBands.collectAsStateWithLifecycle()

        val eqState by eqViewModel.eqState.collectAsStateWithLifecycle()
        val savedPresets by eqViewModel.savedPresets.collectAsStateWithLifecycle()

        var currentTab by remember { mutableStateOf(RootDestination.LIBRARY) }
        var activeCollection by remember { mutableStateOf<ActiveCollection?>(null) }
        var showNowPlaying by remember { mutableStateOf(false) }

        var optionsTargetSong by remember { mutableStateOf<Song?>(null) }
        var detailsTargetSong by remember { mutableStateOf<Song?>(null) }
        var addToPlaylistSong by remember { mutableStateOf<Song?>(null) }
        var showCreatePlaylistDialog by remember { mutableStateOf(false) }
        var renamePlaylistId by remember { mutableStateOf<Long?>(null) }
        var pendingDeleteSongId by remember { mutableStateOf<Long?>(null) }

        var showSleepTimerSheet by remember { mutableStateOf(false) }
        var showSpeedSheet by remember { mutableStateOf(false) }
        var showQueueSheet by remember { mutableStateOf(false) }

        val deleteLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.StartIntentSenderForResult()
        ) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                pendingDeleteSongId?.let { libraryViewModel.onSongDeletedViaSystem(it) }
                Toast.makeText(context, "Track deleted", Toast.LENGTH_SHORT).show()
            }
            pendingDeleteSongId = null
        }

        // Handle back press across overlays and secondary screens
        BackHandler(enabled = showNowPlaying || activeCollection != null || currentTab != RootDestination.LIBRARY) {
            when {
                showNowPlaying -> showNowPlaying = false
                activeCollection != null -> activeCollection = null
                currentTab != RootDestination.LIBRARY -> currentTab = RootDestination.LIBRARY
            }
        }

        val listBottomPadding = if (currentSong != null) 176.dp else 96.dp

        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                    ) {
                        currentSong?.let { active ->
                            val frac = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()) else 0f
                            GlassmorphicMiniPlayer(
                                song = active,
                                isPlaying = isPlaying,
                                progressFraction = frac,
                                onExpand = { showNowPlaying = true },
                                onTogglePlayPause = { playerViewModel.togglePlayPause() },
                                onNext = { playerViewModel.skipNext() },
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }

                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            tonalElevation = 0.dp
                        ) {
                            NavigationBarItem(
                                selected = currentTab == RootDestination.LIBRARY,
                                onClick = { currentTab = RootDestination.LIBRARY },
                                icon = {
                                    Icon(
                                        imageVector = if (currentTab == RootDestination.LIBRARY) Icons.Rounded.LibraryMusic else Icons.Outlined.LibraryMusic,
                                        contentDescription = stringResource(R.string.nav_library)
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_library)) },
                                modifier = Modifier.testTag("nav_library")
                            )
                            NavigationBarItem(
                                selected = currentTab == RootDestination.EQUALIZER,
                                onClick = { currentTab = RootDestination.EQUALIZER },
                                icon = {
                                    Icon(
                                        imageVector = if (currentTab == RootDestination.EQUALIZER) Icons.Rounded.Equalizer else Icons.Outlined.Equalizer,
                                        contentDescription = stringResource(R.string.nav_equalizer)
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_equalizer)) },
                                modifier = Modifier.testTag("nav_equalizer")
                            )
                            NavigationBarItem(
                                selected = currentTab == RootDestination.SETTINGS,
                                onClick = { currentTab = RootDestination.SETTINGS },
                                icon = {
                                    Icon(
                                        imageVector = if (currentTab == RootDestination.SETTINGS) Icons.Rounded.Settings else Icons.Outlined.Settings,
                                        contentDescription = stringResource(R.string.nav_settings)
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_settings)) },
                                modifier = Modifier.testTag("nav_settings")
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(bottom = innerPadding.calculateBottomPadding().coerceAtLeast(0.dp))
                ) {
                    val col = activeCollection
                    if (col != null && currentTab == RootDestination.LIBRARY) {
                        val collectionSongs = when (col.type) {
                            CollectionType.FAVORITES -> favoriteSongs
                            CollectionType.MOST_PLAYED -> mostPlayedSongs
                            CollectionType.RECENTLY_PLAYED -> recentlyPlayedSongs
                            CollectionType.RECENTLY_ADDED -> recentlyAddedSongs
                            CollectionType.ALBUM -> allSongs.filter { it.albumId == col.albumId }
                            CollectionType.ARTIST -> allSongs.filter { it.artist == col.artistName }
                            CollectionType.FOLDER -> allSongs.filter { it.folderPath == col.folderPath }
                            CollectionType.PLAYLIST -> {
                                val pl = playlists.firstOrNull { it.id == col.playlistId }
                                val songMap = allSongs.associateBy { it.id }
                                pl?.songIds?.mapNotNull { songMap[it] } ?: emptyList()
                            }
                        }
                        val artUris = collectionSongs.map { it.albumArtUri }.distinct().take(4)
                        CollectionDetailScreen(
                            title = if (col.type == CollectionType.PLAYLIST) {
                                playlists.firstOrNull { it.id == col.playlistId }?.name ?: col.title
                            } else col.title,
                            subtitle = "${collectionSongs.size} songs",
                            artUris = artUris,
                            songs = collectionSongs,
                            currentSongId = currentSong?.id,
                            isPlaying = isPlaying,
                            isEditablePlaylist = col.type == CollectionType.PLAYLIST,
                            bottomContentPadding = 24.dp,
                            onBack = { activeCollection = null },
                            onPlayAll = { shuffle -> libraryViewModel.playSongs(collectionSongs, 0, col.title, shuffle) },
                            onSongClick = { idx -> libraryViewModel.playSongs(collectionSongs, idx, col.title, false) },
                            onSongMoreClick = { optionsTargetSong = it },
                            onRenamePlaylist = if (col.type == CollectionType.PLAYLIST) {
                                { renamePlaylistId = col.playlistId }
                            } else null,
                            onDeletePlaylist = if (col.type == CollectionType.PLAYLIST) {
                                {
                                    libraryViewModel.deletePlaylist(col.playlistId)
                                    activeCollection = null
                                }
                            } else null
                        )
                    } else {
                        when (currentTab) {
                            RootDestination.LIBRARY -> HomeLibraryScreen(
                                songs = filteredSongs,
                                albums = albums,
                                artists = artists,
                                folders = folders,
                                playlists = playlists,
                                favoriteCount = favoriteSongs.size,
                                mostPlayedCount = mostPlayedSongs.size,
                                recentlyPlayedCount = recentlyPlayedSongs.size,
                                recentlyAddedCount = recentlyAddedSongs.size,
                                currentSongId = currentSong?.id,
                                isPlaying = isPlaying,
                                isScanning = isScanning,
                                searchQuery = searchQuery,
                                isSearchActive = isSearchActive,
                                sortOrder = preferences.sortOrder,
                                bottomContentPadding = listBottomPadding - 84.dp,
                                onSearchActiveChange = libraryViewModel::setSearchActive,
                                onSearchQueryChange = libraryViewModel::onSearchQueryChange,
                                onScanClick = libraryViewModel::scanLibrary,
                                onSettingsClick = { currentTab = RootDestination.SETTINGS },
                                onSortOrderChange = libraryViewModel::setSortOrder,
                                onPlaySong = { list, idx, ctx, shuffle ->
                                    libraryViewModel.playSongs(list, idx, ctx, shuffle)
                                },
                                onSongMoreClick = { optionsTargetSong = it },
                                onOpenQuickCollection = { type ->
                                    val label = when (type) {
                                        CollectionType.FAVORITES -> "Favorites"
                                        CollectionType.MOST_PLAYED -> "Most Played"
                                        CollectionType.RECENTLY_PLAYED -> "Recently Played"
                                        else -> "Recently Added"
                                    }
                                    activeCollection = ActiveCollection(type = type, title = label, subtitle = "")
                                },
                                onOpenAlbum = { album ->
                                    activeCollection = ActiveCollection(
                                        type = CollectionType.ALBUM,
                                        title = album.title,
                                        subtitle = album.artist,
                                        albumId = album.id
                                    )
                                },
                                onOpenArtist = { artist ->
                                    activeCollection = ActiveCollection(
                                        type = CollectionType.ARTIST,
                                        title = artist.name,
                                        subtitle = "${artist.songCount} songs",
                                        artistName = artist.name
                                    )
                                },
                                onOpenFolder = { folder ->
                                    activeCollection = ActiveCollection(
                                        type = CollectionType.FOLDER,
                                        title = folder.name,
                                        subtitle = folder.path,
                                        folderPath = folder.path
                                    )
                                },
                                onBlacklistFolder = { folder ->
                                    libraryViewModel.blacklistFolder(folder)
                                    Toast.makeText(context, "Hidden ${folder.name}", Toast.LENGTH_SHORT).show()
                                },
                                onOpenPlaylist = { playlist ->
                                    activeCollection = ActiveCollection(
                                        type = CollectionType.PLAYLIST,
                                        title = playlist.name,
                                        subtitle = "${playlist.songIds.size} songs",
                                        playlistId = playlist.id
                                    )
                                },
                                onCreatePlaylistClick = { showCreatePlaylistDialog = true }
                            )

                            RootDestination.EQUALIZER -> EqualizerScreen(
                                eqState = eqState,
                                savedPresets = savedPresets,
                                bottomContentPadding = 24.dp,
                                onToggleEnabled = eqViewModel::setEnabled,
                                onBandLevelChange = eqViewModel::setBandLevel,
                                onApplyPreset = eqViewModel::applyPreset,
                                onApplySavedPreset = eqViewModel::applySavedPreset,
                                onSaveCustomPreset = eqViewModel::saveCustomPreset,
                                onDeleteSavedPreset = eqViewModel::deleteCustomPreset,
                                onBassBoostChange = eqViewModel::setBassBoost,
                                onVirtualizerChange = eqViewModel::setVirtualizer
                            )

                            RootDestination.SETTINGS -> SettingsScreen(
                                preferences = preferences,
                                isScanning = isScanning,
                                blacklistedFolders = blacklistedFolders,
                                allFolders = allFolders,
                                bottomContentPadding = 24.dp,
                                onThemeModeChange = settingsViewModel::setThemeMode,
                                onDynamicAlbumColorsChange = settingsViewModel::setDynamicAlbumColors,
                                onCrossfadeSecChange = settingsViewModel::setCrossfadeSec,
                                onShakeToSkipChange = settingsViewModel::setShakeToSkip,
                                onShakeSensitivityChange = settingsViewModel::setShakeSensitivity,
                                onMinDurationSecChange = settingsViewModel::setMinDurationSec,
                                onBlacklistFolder = settingsViewModel::blacklistFolder,
                                onUnblacklistFolder = settingsViewModel::unblacklistFolder,
                                onRescanLibrary = settingsViewModel::rescanLibrary
                            )
                        }
                    }
                }
            }

            // Full-Screen Now Playing Sheet Overlay with spring slide transition
            AnimatedVisibility(
                visible = showNowPlaying && currentSong != null,
                enter = slideInVertically(
                    initialOffsetY = { it },
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)
                ) + fadeIn(),
                exit = slideOutVertically(
                    targetOffsetY = { it },
                    animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMedium)
                ) + fadeOut(),
                modifier = Modifier.align(Alignment.Center)
            ) {
                currentSong?.let { active ->
                    NowPlayingScreen(
                        song = active,
                        queue = queue,
                        currentIndex = currentIndex,
                        contextLabel = contextLabel,
                        isPlaying = isPlaying,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        shuffleEnabled = shuffleEnabled,
                        repeatMode = repeatMode,
                        playbackSpeed = playbackSpeed,
                        lyrics = lyrics,
                        dynamicColors = dynamicColors,
                        sleepTimer = sleepTimer,
                        fftBands = fftBands,
                        onCollapse = { showNowPlaying = false },
                        onMoreClick = { optionsTargetSong = active },
                        onTogglePlayPause = { playerViewModel.togglePlayPause() },
                        onSeekTo = { playerViewModel.seekTo(it) },
                        onSkipNext = { playerViewModel.skipNext() },
                        onSkipPrevious = { playerViewModel.skipPrevious() },
                        onSkipToIndex = { playerViewModel.skipToQueueIndex(it) },
                        onToggleShuffle = { playerViewModel.toggleShuffle() },
                        onCycleRepeat = { playerViewModel.cycleRepeatMode() },
                        onToggleFavorite = { playerViewModel.toggleFavorite() },
                        onOpenEqualizer = {
                            showNowPlaying = false
                            currentTab = RootDestination.EQUALIZER
                        },
                        onOpenSpeedSheet = { showSpeedSheet = true },
                        onOpenSleepTimerSheet = { showSleepTimerSheet = true },
                        onOpenQueueSheet = { showQueueSheet = true },
                        onRequestVisualizerPermission = {
                            visualizerPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    )
                }
            }
        }

        // Bottom Sheets & Dialogs
        optionsTargetSong?.let { song ->
            SongOptionsBottomSheet(
                song = song,
                onDismiss = { optionsTargetSong = null },
                onPlayNext = {
                    libraryViewModel.playNext(song)
                    Toast.makeText(context, "Playing next: ${song.title}", Toast.LENGTH_SHORT).show()
                },
                onAddToQueue = {
                    libraryViewModel.addToQueue(song)
                    Toast.makeText(context, "Added to queue", Toast.LENGTH_SHORT).show()
                },
                onAddToPlaylist = { addToPlaylistSong = song },
                onToggleFavorite = { libraryViewModel.toggleFavorite(song.id) },
                onGoToAlbum = {
                    showNowPlaying = false
                    currentTab = RootDestination.LIBRARY
                    activeCollection = ActiveCollection(
                        type = CollectionType.ALBUM,
                        title = song.album,
                        subtitle = song.artist,
                        albumId = song.albumId
                    )
                },
                onGoToArtist = {
                    showNowPlaying = false
                    currentTab = RootDestination.LIBRARY
                    activeCollection = ActiveCollection(
                        type = CollectionType.ARTIST,
                        title = song.artist,
                        subtitle = "",
                        artistName = song.artist
                    )
                },
                onShowDetails = { detailsTargetSong = song },
                onDeleteRequest = {
                    val sender = libraryViewModel.buildDeleteIntentSender(song)
                    if (sender != null) {
                        pendingDeleteSongId = song.id
                        deleteLauncher.launch(IntentSenderRequest.Builder(sender).build())
                    } else {
                        libraryViewModel.deleteSongLegacy(song) { ok ->
                            Toast.makeText(
                                context,
                                if (ok) "Deleted from device" else "Could not delete file",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            )
        }

        detailsTargetSong?.let { song ->
            SongDetailsDialog(song = song, onDismiss = { detailsTargetSong = null })
        }

        addToPlaylistSong?.let { song ->
            AddToPlaylistSheet(
                playlists = playlists,
                onDismiss = { addToPlaylistSong = null },
                onSelectPlaylist = { pl ->
                    libraryViewModel.addSongToPlaylist(pl.id, song.id)
                    Toast.makeText(context, "Added to ${pl.name}", Toast.LENGTH_SHORT).show()
                },
                onCreateNewClick = { showCreatePlaylistDialog = true }
            )
        }

        if (showCreatePlaylistDialog) {
            CreatePlaylistDialog(
                onDismiss = { showCreatePlaylistDialog = false },
                onConfirm = { name ->
                    libraryViewModel.createPlaylist(name)
                    Toast.makeText(context, "Playlist \"$name\" created", Toast.LENGTH_SHORT).show()
                }
            )
        }

        renamePlaylistId?.let { plId ->
            val currentName = playlists.firstOrNull { it.id == plId }?.name ?: ""
            CreatePlaylistDialog(
                initialName = currentName,
                title = "Rename Playlist",
                confirmLabel = "Save",
                onDismiss = { renamePlaylistId = null },
                onConfirm = { newName -> libraryViewModel.renamePlaylist(plId, newName) }
            )
        }

        if (showSleepTimerSheet) {
            SleepTimerSheet(
                sleepTimer = sleepTimer,
                onDismiss = { showSleepTimerSheet = false },
                onStartMinutes = playerViewModel::startSleepTimerMinutes,
                onStartEndOfTrack = playerViewModel::startSleepTimerEndOfTrack,
                onCancelTimer = playerViewModel::cancelSleepTimer
            )
        }

        if (showSpeedSheet) {
            PlaybackSpeedSheet(
                currentSpeed = playbackSpeed,
                onDismiss = { showSpeedSheet = false },
                onSpeedSelected = playerViewModel::setPlaybackSpeed
            )
        }

        if (showQueueSheet) {
            UpNextQueueSheet(
                queue = queue,
                currentIndex = currentIndex,
                onDismiss = { showQueueSheet = false },
                onSelectIndex = playerViewModel::skipToQueueIndex,
                onMoveItem = playerViewModel::moveQueueItem,
                onRemoveItem = playerViewModel::removeFromQueue
            )
        }
    }
}
