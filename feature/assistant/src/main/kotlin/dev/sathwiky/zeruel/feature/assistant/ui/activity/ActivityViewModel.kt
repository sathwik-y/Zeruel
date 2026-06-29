package dev.sathwiky.zeruel.feature.assistant.ui.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.sathwiky.zeruel.core.data.repo.ChainVerification
import dev.sathwiky.zeruel.core.data.repo.LedgerRepository
import dev.sathwiky.zeruel.core.model.LedgerEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The tamper-evident trust ledger, plus an on-demand chain verification. */
@HiltViewModel
class ActivityViewModel @Inject constructor(
    private val ledger: LedgerRepository,
) : ViewModel() {

    val entries: StateFlow<List<LedgerEntry>> = ledger.stream()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _verification = MutableStateFlow<String?>(null)
    val verification: StateFlow<String?> = _verification.asStateFlow()

    fun verify() {
        viewModelScope.launch {
            _verification.value = when (val v = ledger.verifyChain()) {
                is ChainVerification.Valid -> "Chain valid — ${entries.value.size} entries intact."
                is ChainVerification.Broken -> "Chain broken at #${v.atIndex}: ${v.reason}"
            }
        }
    }
}
