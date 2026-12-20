package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.DynamicColors
import com.example.domain.model.LyricLine
import com.example.domain.model.RepeatModeState
import com.example.domain.model.SleepTimerState
import com.example.domain.model.Song
import com.example.service.AudioEffectsManager
import com.example.service.PlaybackController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val playbackController: PlaybackController,
    private val audioEffectsManager: AudioEffectsManager
) : ViewModel() {

    val queue: StateFlow<List<Song>> = playbackController.queue
    val currentIndex: StateFlow<Int> = playbackController.currentIndex
    val currentSong: StateFlow<Song?> = playbackController.currentSong
    val playingContextLabel: StateFlow<String> = playbackController.playingContextLabel
    val isPlaying: StateFlow<Boolean> = playbackController.isPlaying
    val positionMs: StateFlow<Long> = playbackController.positionMs
    val durationMs: StateFlow<Long> = playbackController.durationMs
    val shuffleEnabled: StateFlow<Boolean> = playbackController.shuffleEnabled
    val repeatMode: StateFlow<RepeatModeState> = playbackController.repeatMode
    val playbackSpeed: StateFlow<Float> = playbackController.playbackSpeed
    val lyrics: StateFlow<List<LyricLine>> = playbackController.lyrics
    val dynamicColors: StateFlow<DynamicColors> = playbackController.dynamicColors
    val sleepTimer: StateFlow<SleepTimerState> = playbackController.sleepTimer
    val fftBands: StateFlow<List<Float>> = audioEffectsManager.fftBands

    fun connectService() = playbackController.connect()

    fun playExternalUri(uri: Uri, title: String) = playbackController.playSingleExternalUri(uri, title)

    fun togglePlayPause() = playbackController.togglePlayPause()

    fun seekTo(positionMs: Long) = playbackController.seekTo(positionMs)

    fun skipNext() = playbackController.skipNext()

    fun skipPrevious() = playbackController.skipPrevious()

    fun skipToQueueIndex(index: Int) = playbackController.skipToQueueIndex(index)

    fun toggleShuffle() = playbackController.toggleShuffle()

    fun cycleRepeatMode() = playbackController.cycleRepeatMode()

    fun setPlaybackSpeed(speed: Float) = playbackController.setPlaybackSpeed(speed)

    fun removeFromQueue(index: Int) = playbackController.removeFromQueue(index)

    fun moveQueueItem(fromIndex: Int, toIndex: Int) = playbackController.moveQueueItem(fromIndex, toIndex)

    fun toggleFavorite() {
        viewModelScope.launch { playbackController.toggleCurrentFavorite() }
    }

    fun startSleepTimerMinutes(minutes: Int) = playbackController.startSleepTimerMinutes(minutes)

    fun startSleepTimerEndOfTrack() = playbackController.startSleepTimerEndOfTrack()

    fun cancelSleepTimer() = playbackController.cancelSleepTimer()

    fun onVisualizerPermissionGranted() = audioEffectsManager.setupVisualizerIfPermitted()
}
