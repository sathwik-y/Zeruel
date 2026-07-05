package dev.sathwiky.zeruel.feature.assistant.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.sathwiky.zeruel.core.data.repo.LedgerRepository
import dev.sathwiky.zeruel.core.data.repo.McpClientRepository
import dev.sathwiky.zeruel.core.data.repo.SkillRepository
import dev.sathwiky.zeruel.core.model.LearnerSuggestion
import dev.sathwiky.zeruel.core.model.MemorySource
import dev.sathwiky.zeruel.core.model.SkillRecord
import dev.sathwiky.zeruel.core.model.SuggestionType
import dev.sathwiky.zeruel.core.model.TrustLevel
import dev.sathwiky.zeruel.feature.assistant.ModelProvisioning
import dev.sathwiky.zeruel.feature.assistant.ServiceController
import dev.sathwiky.zeruel.feature.learner.LearnerRepository
import dev.sathwiky.zeruel.feature.learner.SuggestionEngine
import dev.sathwiky.zeruel.feature.memory.store.MemoryStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Status of the two on-device models. */
data class ModelStatus(val voiceInstalled: Boolean = false, val memoryInstalled: Boolean = false)

/** Settings: register MCP clients, forget memory, and import the on-device models. */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val clients: McpClientRepository,
    private val store: MemoryStore,
    private val provisioning: ModelProvisioning,
    private val services: ServiceController,
    private val skills: SkillRepository,
    private val ledger: LedgerRepository,
    private val learner: LearnerRepository,
    private val suggestionEngine: SuggestionEngine,
) : ViewModel() {

    val clientNames: StateFlow<List<String>> = clients.stream()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val skillList: StateFlow<List<SkillRecord>> = skills.stream()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val suggestions: StateFlow<List<LearnerSuggestion>> = learner.pending()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _lastKey = MutableStateFlow<String?>(null)
    val lastKey: StateFlow<String?> = _lastKey.asStateFlow()

    private val _models = MutableStateFlow(ModelStatus())
    val models: StateFlow<ModelStatus> = _models.asStateFlow()

    private val _status = MutableStateFlow<String?>(null)
    val status: StateFlow<String?> = _status.asStateFlow()

    private val _voiceRunning = MutableStateFlow(false)
    val voiceRunning: StateFlow<Boolean> = _voiceRunning.asStateFlow()

    private val _mcpRunning = MutableStateFlow(false)
    val mcpRunning: StateFlow<Boolean> = _mcpRunning.asStateFlow()

    init { refreshModels() }

    fun setVoiceRunning(on: Boolean) {
        if (on) {
            if (services.startVoice()) {
                _voiceRunning.value = true
            } else {
                _voiceRunning.value = false
                _status.value = "Grant the microphone permission first (needed for voice)."
            }
        } else {
            services.stopVoice()
            _voiceRunning.value = false
        }
    }

    fun setMcpRunning(on: Boolean) {
        if (on) services.startMcp() else services.stopMcp()
        _mcpRunning.value = on
    }

    fun registerClient(name: String) {
        val trimmed = name.trim().ifEmpty { "client" }
        viewModelScope.launch { _lastKey.value = clients.register(trimmed).second }
    }

    fun dismissKey() { _lastKey.value = null }

    fun forget(source: MemorySource) {
        viewModelScope.launch { store.forget(source) }
    }

    fun refreshModels() {
        _models.value = ModelStatus(provisioning.voiceInstalled(), provisioning.memoryInstalled())
    }

    fun importVoiceModel(uri: Uri) = viewModelScope.launch {
        _status.value = "Importing voice model…"
        val ok = provisioning.importVoice(uri)
        refreshModels()
        _status.value = if (ok) "Voice model imported." else "Voice import failed — check the zip."
    }

    fun importMemoryModel(uri: Uri) = viewModelScope.launch {
        _status.value = "Importing memory model…"
        val ok = provisioning.importMemory(uri)
        refreshModels()
        _status.value = if (ok) {
            val n = provisioning.reindexMemory()
            "Memory model imported. Re-indexed $n items."
        } else {
            "Memory import failed — check the zip."
        }
    }

    fun reindexMemory() = viewModelScope.launch {
        _status.value = "Re-indexing memory…"
        val n = provisioning.reindexMemory()
        _status.value = "Re-indexed $n items."
    }

    /** Cycle a skill's trust level: ASK_EVERY_TIME → AUTO_NOTIFY → AUTO_SILENT → AUTO_REMOTE → … */
    fun cycleTrust(record: SkillRecord) = viewModelScope.launch {
        val levels = TrustLevel.entries
        val next = levels[(record.trustLevel.ordinal + 1) % levels.size]
        skills.setTrustForPackage(record.packageName, next)
    }

    /** Mine the trust ledger for improvement suggestions. */
    fun analyzeActivity() = viewModelScope.launch {
        val history = ledger.stream().first()
        val found = suggestionEngine.analyze(history)
        learner.save(found)
        _status.value = if (found.isEmpty()) {
            "No new suggestions yet — use Zeruel a bit more."
        } else {
            "Found ${found.size} suggestion(s)."
        }
    }

    /**
     * Accepting a suggestion now *applies* it, not just marks it: a TRUST_PROMOTION raises the
     * skill's trust one rung. (Selector/intent suggestions are advisory for now.)
     */
    fun acceptSuggestion(id: String) = viewModelScope.launch {
        val suggestion = suggestions.value.firstOrNull { it.id == id }
        if (suggestion?.suggestionType == SuggestionType.TRUST_PROMOTION) {
            applyTrustPromotion(suggestion)
        }
        learner.updateStatus(id, "accepted")
    }

    private suspend fun applyTrustPromotion(suggestion: LearnerSuggestion) {
        val skill = SKILL_ACTION.find(suggestion.proposedChangeJson)?.groupValues?.get(1)
            ?.substringBefore('.')?.lowercase() ?: return
        val record = skillList.value.firstOrNull {
            it.displayName.lowercase() == skill || it.packageName.lowercase().contains(skill)
        } ?: return
        val levels = TrustLevel.entries
        val next = levels[minOf(record.trustLevel.ordinal + 1, levels.lastIndex)]
        if (next != record.trustLevel) {
            skills.setTrustForPackage(record.packageName, next)
            _status.value = "${record.displayName} trust raised to ${next.name}."
        }
    }

    fun dismissSuggestion(id: String) = viewModelScope.launch { learner.updateStatus(id, "rejected") }

    private companion object {
        val SKILL_ACTION = Regex("\"skillAction\"\\s*:\\s*\"([^\"]+)\"")
    }
}
