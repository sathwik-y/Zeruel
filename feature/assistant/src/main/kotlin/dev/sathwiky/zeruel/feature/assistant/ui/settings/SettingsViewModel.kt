package dev.sathwiky.zeruel.feature.assistant.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.sathwiky.zeruel.core.data.repo.McpClientRepository
import dev.sathwiky.zeruel.core.model.MemorySource
import dev.sathwiky.zeruel.feature.memory.store.MemoryStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Settings: register MCP clients (one-time key reveal) and forget memory by source. */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val clients: McpClientRepository,
    private val store: MemoryStore,
) : ViewModel() {

    val clientNames: StateFlow<List<String>> = clients.stream()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _lastKey = MutableStateFlow<String?>(null)
    val lastKey: StateFlow<String?> = _lastKey.asStateFlow()

    fun registerClient(name: String) {
        val trimmed = name.trim().ifEmpty { "client" }
        viewModelScope.launch { _lastKey.value = clients.register(trimmed).second }
    }

    fun dismissKey() { _lastKey.value = null }

    fun forget(source: MemorySource) {
        viewModelScope.launch { store.forget(source) }
    }
}
