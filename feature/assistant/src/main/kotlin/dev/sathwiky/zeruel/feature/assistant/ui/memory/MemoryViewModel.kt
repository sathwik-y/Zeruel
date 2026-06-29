package dev.sathwiky.zeruel.feature.assistant.ui.memory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.sathwiky.zeruel.feature.memory.SearchHit
import dev.sathwiky.zeruel.feature.memory.search.MemorySearchEngine
import dev.sathwiky.zeruel.feature.memory.store.MemoryStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MemoryUiState(
    val query: String = "",
    val results: List<SearchHit> = emptyList(),
    val searching: Boolean = false,
    val searched: Boolean = false,
)

/** Hybrid search over indexed on-device memory. */
@HiltViewModel
class MemoryViewModel @Inject constructor(
    private val store: MemoryStore,
    private val engine: MemorySearchEngine,
) : ViewModel() {

    private val _state = MutableStateFlow(MemoryUiState())
    val state: StateFlow<MemoryUiState> = _state.asStateFlow()

    fun onQueryChange(query: String) = _state.update { it.copy(query = query) }

    fun search() {
        val query = _state.value.query.trim()
        if (query.isEmpty() || _state.value.searching) return
        _state.update { it.copy(searching = true) }
        viewModelScope.launch {
            val hits = runCatching { engine.search(query, store.all(), topK = 20) }.getOrDefault(emptyList())
            _state.update { it.copy(results = hits, searching = false, searched = true) }
        }
    }
}
