package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.BlacklistedFolderEntity
import com.example.data.repository.MusicRepository
import com.example.domain.model.AppPreferences
import com.example.domain.model.FolderItem
import com.example.domain.model.ShakeSensitivity
import com.example.domain.model.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: MusicRepository
) : ViewModel() {

    val preferences: StateFlow<AppPreferences> = repository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppPreferences())

    val isScanning: StateFlow<Boolean> = repository.isScanning

    val blacklistedFolders: StateFlow<List<BlacklistedFolderEntity>> = repository.blacklistedFoldersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allFolders: StateFlow<List<FolderItem>> = repository.allScannedFoldersFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setDynamicAlbumColors(enabled: Boolean) {
        viewModelScope.launch { repository.setDynamicAlbumColors(enabled) }
    }

    fun setMinDurationSec(seconds: Int) {
        viewModelScope.launch { repository.setMinDurationSec(seconds) }
    }

    fun setCrossfadeSec(seconds: Int) {
        viewModelScope.launch { repository.setCrossfadeSec(seconds) }
    }

    fun setShakeToSkip(enabled: Boolean) {
        viewModelScope.launch { repository.setShakeToSkip(enabled) }
    }

    fun setShakeSensitivity(sensitivity: ShakeSensitivity) {
        viewModelScope.launch { repository.setShakeSensitivity(sensitivity) }
    }

    fun blacklistFolder(path: String, displayName: String) {
        viewModelScope.launch { repository.blacklistFolder(path, displayName) }
    }

    fun unblacklistFolder(path: String) {
        viewModelScope.launch { repository.unblacklistFolder(path) }
    }

    fun rescanLibrary() {
        viewModelScope.launch { repository.scanLibrary() }
    }
}
