package dev.sathwiky.zeruel.feature.assistant.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.sathwiky.zeruel.core.data.repo.LedgerRepository
import dev.sathwiky.zeruel.feature.actions.driver.DriverRegistry
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** Home dashboard: the registered skills and a live count of ledgered actions. */
@HiltViewModel
class HomeViewModel @Inject constructor(
    registry: DriverRegistry,
    ledger: LedgerRepository,
) : ViewModel() {
    val skills: List<String> = registry.all().map { it.displayName }

    val activityCount: StateFlow<Int> = ledger.stream()
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
}
