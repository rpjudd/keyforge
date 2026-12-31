package com.keyforge.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.keyforge.app.data.AppSettings
import com.keyforge.app.data.ProfileRepository
import com.keyforge.app.data.ThemeMode
import com.keyforge.app.domain.BuiltInPresets
import com.keyforge.app.domain.GeneratedPassword
import com.keyforge.app.domain.GenerationMode
import com.keyforge.app.domain.GenerationResult
import com.keyforge.app.domain.PasswordEngine
import com.keyforge.app.domain.PasswordRuleConfig
import com.keyforge.app.domain.RuleProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class GeneratorUiState(
    val config: PasswordRuleConfig = BuiltInPresets.STRONG.config,
    val activeProfileId: String? = BuiltInPresets.STRONG.id,
    val activeProfileName: String = BuiltInPresets.STRONG.name,
    val currentPassword: GeneratedPassword? = null,
    val errorMessage: String? = null,
    val isMasked: Boolean = false,
    val savedProfiles: List<RuleProfile> = emptyList(),
    // In-memory session history only; never written to disk and cleared on app close.
    val sessionHistory: List<GeneratedPassword> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val showConstraintsScreen: Boolean = false,
    val showHistorySheet: Boolean = false,
    val showSettingsSheet: Boolean = false,
    val showSaveProfileDialog: Boolean = false
)

class GeneratorViewModel(application: Application) : AndroidViewModel(application) {
    private val engine = PasswordEngine()
    private val repository = ProfileRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(GeneratorUiState())
    val uiState: StateFlow<GeneratorUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val initialConfig = repository.lastConfig.first()
            val initialSettings = repository.settings.first()
            val initialProfiles = repository.savedProfiles.first()
            val matchedPreset = (BuiltInPresets.all + initialProfiles).firstOrNull { it.config == initialConfig }

            _uiState.update {
                it.copy(
                    config = initialConfig,
                    activeProfileId = matchedPreset?.id,
                    activeProfileName = matchedPreset?.name ?: "Custom",
                    savedProfiles = initialProfiles,
                    settings = initialSettings
                )
            }
            regenerate(recordHistory = true)
        }

        viewModelScope.launch {
            repository.savedProfiles.collect { profiles ->
                _uiState.update { it.copy(savedProfiles = profiles) }
            }
        }

        viewModelScope.launch {
            repository.settings.collect { settings ->
                _uiState.update { it.copy(settings = settings) }
            }
        }
    }

    fun selectMode(mode: GenerationMode) {
        val current = _uiState.value.config
        if (current.mode == mode) return

        val adjusted = when (mode) {
            GenerationMode.RANDOM -> current.copy(
                mode = GenerationMode.RANDOM,
                length = current.length.coerceIn(
                    PasswordRuleConfig.MIN_RANDOM_LENGTH,
                    PasswordRuleConfig.MAX_RANDOM_LENGTH
                ).let { if (current.mode == GenerationMode.PIN && it < 12) 20 else it }
            )
            GenerationMode.PASSPHRASE -> current.copy(mode = GenerationMode.PASSPHRASE)
            GenerationMode.PIN -> current.copy(
                mode = GenerationMode.PIN,
                length = current.length.coerceIn(
                    PasswordRuleConfig.MIN_PIN_LENGTH,
                    PasswordRuleConfig.MAX_PIN_LENGTH
                ).let { if (current.mode != GenerationMode.PIN) 6 else it }
            )
        }
        applyConfig(adjusted, profileId = null, profileName = mode.label)
    }

    fun applyProfile(profile: RuleProfile) {
        applyConfig(profile.config, profileId = profile.id, profileName = profile.name)
    }

    fun updateConfig(transform: (PasswordRuleConfig) -> PasswordRuleConfig) {
        val updated = transform(_uiState.value.config)
        val matched = (BuiltInPresets.all + _uiState.value.savedProfiles)
            .firstOrNull { it.config == updated }
        applyConfig(
            config = updated,
            profileId = matched?.id,
            profileName = matched?.name ?: "Custom"
        )
    }

    fun resetConstraints() {
        updateConfig { current ->
            current.copy(
                includeSpaces = false,
                minUppercase = 0,
                minLowercase = 0,
                minNumbers = 0,
                minSymbols = 0,
                excludeAmbiguous = true,
                noConsecutiveRepeats = false,
                mustStartWithLetter = false,
                allowedSymbols = PasswordRuleConfig.DEFAULT_SYMBOLS,
                excludedChars = ""
            )
        }
    }

    fun regenerate(recordHistory: Boolean = true) {
        val state = _uiState.value
        when (val result = engine.generate(state.config, state.activeProfileName)) {
            is GenerationResult.Success -> {
                val updatedHistory = if (recordHistory) {
                    (listOf(result.password) + state.sessionHistory)
                        .distinctBy { it.value }
                        .take(MAX_SESSION_HISTORY)
                } else {
                    state.sessionHistory
                }
                _uiState.update {
                    it.copy(
                        currentPassword = result.password,
                        errorMessage = null,
                        sessionHistory = updatedHistory
                    )
                }
            }
            is GenerationResult.Error -> {
                _uiState.update {
                    it.copy(errorMessage = result.message)
                }
            }
        }
    }

    fun validateConfig(config: PasswordRuleConfig): String? = engine.validate(config)

    fun toggleMask() {
        _uiState.update { it.copy(isMasked = !it.isMasked) }
    }

    fun clearSessionHistory() {
        _uiState.update { it.copy(sessionHistory = emptyList()) }
    }

    fun saveCurrentProfile(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val newProfile = RuleProfile(
            id = "custom_${UUID.randomUUID()}",
            name = trimmed,
            config = _uiState.value.config,
            isBuiltIn = false
        )
        val updated = listOf(newProfile) + _uiState.value.savedProfiles
        _uiState.update {
            it.copy(
                savedProfiles = updated,
                activeProfileId = newProfile.id,
                activeProfileName = newProfile.name,
                showSaveProfileDialog = false
            )
        }
        viewModelScope.launch { repository.saveProfiles(updated) }
    }

    fun deleteSavedProfile(profileId: String) {
        val updated = _uiState.value.savedProfiles.filterNot { it.id == profileId }
        _uiState.update { state ->
            state.copy(
                savedProfiles = updated,
                activeProfileId = if (state.activeProfileId == profileId) null else state.activeProfileId,
                activeProfileName = if (state.activeProfileId == profileId) "Custom" else state.activeProfileName
            )
        }
        viewModelScope.launch { repository.saveProfiles(updated) }
    }

    fun updateThemeMode(mode: ThemeMode) {
        val updated = _uiState.value.settings.copy(themeMode = mode)
        _uiState.update { it.copy(settings = updated) }
        viewModelScope.launch { repository.saveSettings(updated) }
    }

    fun updateDynamicColor(enabled: Boolean) {
        val updated = _uiState.value.settings.copy(dynamicColor = enabled)
        _uiState.update { it.copy(settings = updated) }
        viewModelScope.launch { repository.saveSettings(updated) }
    }

    fun updateAutoClearSeconds(seconds: Int) {
        val updated = _uiState.value.settings.copy(autoClearClipboardSeconds = seconds)
        _uiState.update { it.copy(settings = updated) }
        viewModelScope.launch { repository.saveSettings(updated) }
    }

    fun openConstraints(open: Boolean) {
        _uiState.update { it.copy(showConstraintsScreen = open) }
    }

    fun openHistory(open: Boolean) {
        _uiState.update { it.copy(showHistorySheet = open) }
    }

    fun openSettings(open: Boolean) {
        _uiState.update { it.copy(showSettingsSheet = open) }
    }

    fun openSaveProfileDialog(open: Boolean) {
        _uiState.update { it.copy(showSaveProfileDialog = open) }
    }

    private fun applyConfig(
        config: PasswordRuleConfig,
        profileId: String?,
        profileName: String
    ) {
        _uiState.update {
            it.copy(
                config = config,
                activeProfileId = profileId,
                activeProfileName = profileName
            )
        }
        viewModelScope.launch { repository.saveLastConfig(config) }
        regenerate(recordHistory = true)
    }

    private companion object {
        const val MAX_SESSION_HISTORY = 50
    }
}
