package com.example.service

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.media.AlbumArtPaletteExtractor
import com.example.data.media.LyricsParser
import com.example.data.repository.MusicRepository
import com.example.domain.model.DynamicColors
import com.example.domain.model.LyricLine
import com.example.domain.model.RepeatModeState
import com.example.domain.model.SleepTimerState
import com.example.domain.model.Song
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlaybackController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: MusicRepository,
    private val lyricsParser: LyricsParser,
    private val paletteExtractor: AlbumArtPaletteExtractor
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var progressJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var crossfadeSec: Int = 0
    private var lastRecordedSongId: Long = -1L

    private val _queue = MutableStateFlow<List<Song>>(emptyList())
    val queue: StateFlow<List<Song>> = _queue.asStateFlow()

    private val _currentIndex = MutableStateFlow(0)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    private val _currentSong = MutableStateFlow<Song?>(null)
    val currentSong: StateFlow<Song?> = _currentSong.asStateFlow()

    private val _playingContextLabel = MutableStateFlow("Library")
    val playingContextLabel: StateFlow<String> = _playingContextLabel.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled.asStateFlow()

    private val _repeatMode = MutableStateFlow(RepeatModeState.OFF)
    val repeatMode: StateFlow<RepeatModeState> = _repeatMode.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _lyrics = MutableStateFlow<List<LyricLine>>(emptyList())
    val lyrics: StateFlow<List<LyricLine>> = _lyrics.asStateFlow()

    private val _dynamicColors = MutableStateFlow(DynamicColors())
    val dynamicColors: StateFlow<DynamicColors> = _dynamicColors.asStateFlow()

    private val _sleepTimer = MutableStateFlow(SleepTimerState())
    val sleepTimer: StateFlow<SleepTimerState> = _sleepTimer.asStateFlow()

    init {
        scope.launch {
            repository.preferencesFlow.collect { prefs ->
                crossfadeSec = prefs.crossfadeSec
            }
        }
        scope.launch {
            // Keep favorite status in current song and queue synced with DB updates
            repository.songsFlow.collect { latestSongs ->
                val map = latestSongs.associateBy { it.id }
                val current = _currentSong.value
                if (current != null) {
                    map[current.id]?.let { _currentSong.value = it }
                }
                if (_queue.value.isNotEmpty()) {
                    _queue.value = _queue.value.map { map[it.id] ?: it }
                }
            }
        }
    }

    fun connect() {
        if (controllerFuture != null) return
        val sessionToken = SessionToken(context, ComponentName(context, MusicService::class.java))
        controllerFuture = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture?.addListener(
            {
                runCatching {
                    val controller = controllerFuture?.get() ?: return@addListener
                    mediaController = controller
                    controller.addListener(playerListener)
                    syncStateFromController(controller)
                    startProgressPolling()
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _isPlaying.value = isPlaying
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val controller = mediaController ?: return
            if (_sleepTimer.value.endOfTrack && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                controller.pause()
                controller.volume = 1f
                _sleepTimer.value = SleepTimerState()
                return
            }
            val index = controller.currentMediaItemIndex
            _currentIndex.value = index
            val matched = _queue.value.getOrNull(index)
                ?: _queue.value.firstOrNull { it.id.toString() == mediaItem?.mediaId }
            if (matched != null) {
                onActiveSongChanged(matched)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val controller = mediaController ?: return
            if (controller.duration > 0L) {
                _durationMs.value = controller.duration
            }
            if (playbackState == Player.STATE_ENDED && _sleepTimer.value.endOfTrack) {
                _sleepTimer.value = SleepTimerState()
            }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            _shuffleEnabled.value = shuffleModeEnabled
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            _repeatMode.value = when (repeatMode) {
                Player.REPEAT_MODE_ONE -> RepeatModeState.ONE
                Player.REPEAT_MODE_ALL -> RepeatModeState.ALL
                else -> RepeatModeState.OFF
            }
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            _playbackSpeed.value = playbackParameters.speed
        }
    }

    private fun syncStateFromController(controller: MediaController) {
        _isPlaying.value = controller.isPlaying
        _shuffleEnabled.value = controller.shuffleModeEnabled
        _repeatMode.value = when (controller.repeatMode) {
            Player.REPEAT_MODE_ONE -> RepeatModeState.ONE
            Player.REPEAT_MODE_ALL -> RepeatModeState.ALL
            else -> RepeatModeState.OFF
        }
        _playbackSpeed.value = controller.playbackParameters.speed
        _positionMs.value = controller.currentPosition.coerceAtLeast(0L)
        if (controller.duration > 0L) _durationMs.value = controller.duration
    }

    private fun onActiveSongChanged(song: Song) {
        _currentSong.value = song
        _durationMs.value = song.durationMs
        _positionMs.value = mediaController?.currentPosition?.coerceAtLeast(0L) ?: 0L

        if (song.id != lastRecordedSongId) {
            lastRecordedSongId = song.id
            scope.launch { repository.recordPlayed(song.id) }
        }
        scope.launch {
            _lyrics.value = lyricsParser.loadLyrics(song)
        }
        scope.launch {
            _dynamicColors.value = paletteExtractor.extractColors(song.albumArtUri)
        }
    }

    private fun startProgressPolling() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val controller = mediaController
                if (controller != null) {
                    val pos = controller.currentPosition.coerceAtLeast(0L)
                    val dur = controller.duration.takeIf { it > 0L } ?: _currentSong.value?.durationMs ?: 0L
                    _positionMs.value = pos
                    _durationMs.value = dur

                    // Smooth crossfade envelope when enabled
                    if (crossfadeSec > 0 && controller.isPlaying && dur > crossfadeSec * 2000L && !_sleepTimer.value.isActive) {
                        val fadeMs = crossfadeSec * 1000f
                        val remaining = (dur - pos).coerceAtLeast(0L)
                        val vol = when {
                            pos < fadeMs -> (pos / fadeMs).coerceIn(0.08f, 1f)
                            remaining < fadeMs -> (remaining / fadeMs).coerceIn(0.08f, 1f)
                            else -> 1f
                        }
                        controller.volume = vol
                    } else if (!_sleepTimer.value.isActive && controller.volume != 1f) {
                        controller.volume = 1f
                    }
                }
                delay(200L)
            }
        }
    }

    fun playQueue(
        songs: List<Song>,
        startIndex: Int = 0,
        contextLabel: String = "Library",
        shuffle: Boolean = false
    ) {
        if (songs.isEmpty()) return
        val ordered = if (shuffle) songs.shuffled() else songs
        val safeIndex = startIndex.coerceIn(0, ordered.lastIndex)
        _queue.value = ordered
        _currentIndex.value = safeIndex
        _playingContextLabel.value = contextLabel
        val targetSong = ordered[safeIndex]
        onActiveSongChanged(targetSong)

        val controller = mediaController ?: run {
            connect()
            scope.launch {
                repeat(20) {
                    delay(100)
                    mediaController?.let { c ->
                        applyQueueToController(c, ordered, safeIndex, shuffle)
                        return@launch
                    }
                }
            }
            return
        }
        applyQueueToController(controller, ordered, safeIndex, shuffle)
    }

    private fun applyQueueToController(
        controller: MediaController,
        songs: List<Song>,
        startIndex: Int,
        shuffle: Boolean
    ) {
        val items = songs.map { it.toMediaItem() }
        controller.setMediaItems(items, startIndex, 0L)
        controller.shuffleModeEnabled = shuffle
        controller.volume = 1f
        controller.prepare()
        controller.play()
    }

    fun playSingleExternalUri(uri: Uri, title: String = "Audio File") {
        val song = Song(
            id = uri.hashCode().toLong(),
            title = title,
            artist = "External Audio",
            album = "Files",
            albumId = -1L,
            durationMs = 0L,
            sizeBytes = 0L,
            dateAddedSec = System.currentTimeMillis() / 1000,
            folderPath = "",
            folderName = "Files",
            filePath = "",
            contentUri = uri,
            albumArtUri = Uri.EMPTY
        )
        playQueue(listOf(song), 0, "External File")
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            controller.pause()
        } else {
            controller.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        controller.seekTo(positionMs.coerceAtLeast(0L))
        _positionMs.value = positionMs.coerceAtLeast(0L)
    }

    fun skipNext() {
        val controller = mediaController ?: return
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
            controller.play()
        } else if (_queue.value.isNotEmpty()) {
            controller.seekTo(0, 0L)
            controller.play()
        }
    }

    fun skipPrevious() {
        val controller = mediaController ?: return
        if (controller.currentPosition > 3500L) {
            controller.seekTo(0L)
        } else if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
            controller.play()
        } else if (_queue.value.isNotEmpty()) {
            controller.seekTo(_queue.value.lastIndex, 0L)
            controller.play()
        }
    }

    fun skipToQueueIndex(index: Int) {
        val controller = mediaController ?: return
        if (index in _queue.value.indices) {
            controller.seekTo(index, 0L)
            controller.play()
        }
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        controller.shuffleModeEnabled = !controller.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        val controller = mediaController ?: return
        controller.repeatMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        _playbackSpeed.value = clamped
        mediaController?.setPlaybackSpeed(clamped)
    }

    fun playNext(song: Song) {
        val controller = mediaController ?: return
        if (_queue.value.isEmpty()) {
            playQueue(listOf(song), 0, "Queue")
            return
        }
        val insertIndex = (controller.currentMediaItemIndex + 1).coerceAtMost(_queue.value.size)
        val mutable = _queue.value.toMutableList()
        mutable.add(insertIndex, song)
        _queue.value = mutable
        controller.addMediaItem(insertIndex, song.toMediaItem())
    }

    fun addToQueue(song: Song) {
        val controller = mediaController ?: return
        if (_queue.value.isEmpty()) {
            playQueue(listOf(song), 0, "Queue")
            return
        }
        _queue.value = _queue.value + song
        controller.addMediaItem(song.toMediaItem())
    }

    fun removeFromQueue(index: Int) {
        val controller = mediaController ?: return
        if (index !in _queue.value.indices) return
        val mutable = _queue.value.toMutableList()
        mutable.removeAt(index)
        _queue.value = mutable
        controller.removeMediaItem(index)
        _currentIndex.value = controller.currentMediaItemIndex.coerceAtLeast(0)
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val controller = mediaController ?: return
        if (fromIndex == toIndex) return
        if (fromIndex !in _queue.value.indices || toIndex !in _queue.value.indices) return
        val mutable = _queue.value.toMutableList()
        val item = mutable.removeAt(fromIndex)
        mutable.add(toIndex, item)
        _queue.value = mutable
        controller.moveMediaItem(fromIndex, toIndex)
        _currentIndex.value = controller.currentMediaItemIndex.coerceAtLeast(0)
    }

    fun startSleepTimerMinutes(minutes: Int) {
        cancelSleepTimer()
        val totalMs = minutes.coerceAtLeast(1) * 60_000L
        _sleepTimer.value = SleepTimerState(isActive = true, remainingMs = totalMs, endOfTrack = false)
        sleepTimerJob = scope.launch {
            var remaining = totalMs
            while (remaining > 0L && isActive) {
                delay(1000L)
                remaining -= 1000L
                _sleepTimer.value = SleepTimerState(
                    isActive = true,
                    remainingMs = remaining.coerceAtLeast(0L),
                    endOfTrack = false
                )
                // Smooth volume fade-out during last 10 seconds
                if (remaining in 1L..10_000L) {
                    mediaController?.volume = (remaining / 10_000f).coerceIn(0.02f, 1f)
                }
            }
            mediaController?.pause()
            mediaController?.volume = 1f
            _sleepTimer.value = SleepTimerState()
        }
    }

    fun startSleepTimerEndOfTrack() {
        cancelSleepTimer()
        _sleepTimer.value = SleepTimerState(isActive = true, remainingMs = 0L, endOfTrack = true)
    }

    fun cancelSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        mediaController?.volume = 1f
        _sleepTimer.value = SleepTimerState()
    }

    suspend fun toggleCurrentFavorite(): Boolean {
        val song = _currentSong.value ?: return false
        return repository.toggleFavorite(song.id)
    }

    fun release() {
        progressJob?.cancel()
        sleepTimerJob?.cancel()
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
    }

    private fun Song.toMediaItem(): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(albumArtUri)
            .build()
        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(contentUri)
            .setMediaMetadata(metadata)
            .build()
    }
}
