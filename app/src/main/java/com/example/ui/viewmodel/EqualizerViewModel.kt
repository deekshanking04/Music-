package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.EqPresetEntity
import com.example.data.repository.MusicRepository
import com.example.domain.model.EqState
import com.example.service.AudioEffectsManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class EqualizerViewModel @Inject constructor(
    private val audioEffectsManager: AudioEffectsManager,
    private val repository: MusicRepository
) : ViewModel() {

    val eqState: StateFlow<EqState> = audioEffectsManager.eqState
    val savedPresets: StateFlow<List<EqPresetEntity>> = repository.savedEqPresetsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setEnabled(enabled: Boolean) = audioEffectsManager.setEnabled(enabled)

    fun setBandLevel(bandIndex: Int, levelMb: Int) = audioEffectsManager.setBandLevel(bandIndex, levelMb)

    fun applyPreset(presetName: String, bandsMb: List<Int>) = audioEffectsManager.applyPreset(presetName, bandsMb)

    fun applySavedPreset(preset: EqPresetEntity) {
        val bands = preset.bandLevelsCsv.split(",").mapNotNull { it.trim().toIntOrNull() }
        audioEffectsManager.applyPreset(preset.name, bands)
        audioEffectsManager.setBassBoost(preset.bassBoost)
        audioEffectsManager.setVirtualizer(preset.virtualizer)
    }

    fun setBassBoost(strength: Int) = audioEffectsManager.setBassBoost(strength)

    fun setVirtualizer(strength: Int) = audioEffectsManager.setVirtualizer(strength)

    fun saveCustomPreset(name: String) {
        if (name.isBlank()) return
        val s = eqState.value
        viewModelScope.launch {
            repository.saveCustomEqPreset(name, s.bandLevelsMb, s.bassBoostStrength, s.virtualizerStrength)
        }
    }

    fun deleteCustomPreset(name: String) {
        viewModelScope.launch { repository.deleteCustomEqPreset(name) }
    }
}
