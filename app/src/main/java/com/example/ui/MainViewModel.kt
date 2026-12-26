package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CameraPerspective
import com.example.data.GameRepository
import com.example.data.GameWorld
import com.example.data.HairStyle
import com.example.data.OutfitStyle
import com.example.data.PreferencesManager
import com.example.data.QualityPreset
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.game.GameCatalog
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.random.Random

class MainViewModel(
    private val uid: String,
    private val defaultDisplayName: String,
    private val repository: GameRepository,
    private val prefsManager: PreferencesManager
) : ViewModel() {

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeProfile(uid)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(UiState.Error(rootError.message ?: "Failed to load survivor profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val worldsState: StateFlow<UiState<List<GameWorld>>> = repository.observeWorlds(uid)
        .map<List<GameWorld>, UiState<List<GameWorld>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            emit(UiState.Error(rootError.message ?: "Failed to load saved worlds"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureDefaultProfile(defaultDisplayName)
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun saveHeroineBuild(
        displayName: String,
        outfit: OutfitStyle,
        hairStyle: HairStyle,
        hairColor: String,
        skinTone: String
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.updateProfileCustomization(displayName, outfit, hairStyle, hairColor, skinTone)
            _isSaving.value = false
            _toastMessage.value = if (res.isSuccess) "Heroine build saved to cloud!" else "Save failed. Check connection."
        }
    }

    fun setQualityPreset(preset: QualityPreset) {
        viewModelScope.launch {
            val res = repository.updateQualityPreset(preset)
            _toastMessage.value = if (res.isSuccess) "Graphics set to ${preset.titleEn}" else "Could not update graphics"
        }
    }

    fun setPerspectivePreference(perspective: CameraPerspective) {
        viewModelScope.launch {
            prefsManager.setPerspective(perspective)
        }
    }

    fun setAutoAim(enabled: Boolean) {
        viewModelScope.launch {
            prefsManager.setAutoAim(enabled)
        }
    }

    fun setVibration(enabled: Boolean) {
        viewModelScope.launch {
            prefsManager.setVibration(enabled)
        }
    }

    fun resetAgeGate() {
        viewModelScope.launch {
            prefsManager.setAgeVerified(false)
        }
    }

    fun createNewWorld(name: String, onCreated: (GameWorld) -> Unit) {
        viewModelScope.launch {
            _isSaving.value = true
            val seed = Random.nextLong(1000L, 999_999L)
            val res = repository.createWorld(name, seed, GameCatalog.starterInventoryCsv)
            _isSaving.value = false
            res.onSuccess { created ->
                _toastMessage.value = "Created world \"${created.name}\""
                onCreated(created)
            }.onFailure {
                _toastMessage.value = "Failed to create world"
            }
        }
    }

    fun saveWorldSnapshot(world: GameWorld, newLevel: Long, newXp: Long, silent: Boolean = true) {
        viewModelScope.launch {
            _isSaving.value = true
            val saveRes = repository.saveWorldProgress(world)
            val currentProf = (profileState.value as? UiState.Success)?.data
            if (currentProf != null) {
                val bestKills = maxOf(currentProf.totalKills, world.kills)
                val bestDay = maxOf(currentProf.bestDaySurvived, world.dayCount)
                repository.updateProfileStats(bestKills, bestDay, maxOf(currentProf.level, newLevel), newXp)
            }
            _isSaving.value = false
            if (!silent) {
                _toastMessage.value = if (saveRes.isSuccess) "World saved to cloud" else "Sync pending — retry later"
            }
        }
    }

    fun deleteWorld(worldId: String) {
        viewModelScope.launch {
            val res = repository.deleteWorld(worldId)
            _toastMessage.value = if (res.isSuccess) "World deleted" else "Could not delete world"
        }
    }
}
