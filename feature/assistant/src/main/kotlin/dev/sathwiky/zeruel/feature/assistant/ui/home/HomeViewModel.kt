package dev.sathwiky.zeruel.feature.assistant.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.sathwiky.zeruel.core.data.repo.LedgerRepository
import dev.sathwiky.zeruel.feature.actions.driver.DriverRegistry
import dev.sathwiky.zeruel.feature.assistant.ModelProvisioning
import dev.sathwiky.zeruel.feature.memory.store.MemoryStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** On-device setup readiness. */
data class HomeStatus(
    val voiceModel: Boolean = false,
    val memoryModel: Boolean = false,
    val memoryItems: Int = 0,
)

/** Home dashboard: registered skills, ledger count, and on-device setup status. */
@HiltViewModel
class HomeViewModel @Inject constructor(
    registry: DriverRegistry,
    ledger: LedgerRepository,
    private val provisioning: ModelProvisioning,
    private val store: MemoryStore,
) : ViewModel() {
    val skills: List<String> = registry.all().map { it.displayName }

    val activityCount: StateFlow<Int> = ledger.stream()
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val _status = MutableStateFlow(HomeStatus())
    val status: StateFlow<HomeStatus> = _status.asStateFlow()

    init {
        viewModelScope.launch {
            _status.value = HomeStatus(
                voiceModel = provisioning.voiceInstalled(),
                memoryModel = provisioning.memoryInstalled(),
                memoryItems = runCatching { store.all().size }.getOrDefault(0),
            )
        }
    }
}
