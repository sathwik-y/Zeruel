package dev.sathwiky.zeruel.feature.assistant.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.sathwiky.zeruel.core.model.Plan
import dev.sathwiky.zeruel.core.model.TriggerType
import dev.sathwiky.zeruel.feature.assistant.AssistantEngine
import dev.sathwiky.zeruel.feature.assistant.SpeechInput
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** One line in the conversation. */
data class ChatMessage(val text: String, val fromUser: Boolean)

data class ConversationUiState(
    val messages: List<ChatMessage> = emptyList(),
    val isThinking: Boolean = false,
    val awaitingConfirmation: Boolean = false,
    val isListening: Boolean = false,
)

/**
 * Drives the chat screen. When the assistant gates an action (trust level ASK_EVERY_TIME) it replies
 * "About to: …"; the VM holds that input as [pendingInput] and surfaces a confirm/cancel affordance.
 */
@HiltViewModel
class ConversationViewModel @Inject constructor(
    private val engine: AssistantEngine,
    private val speech: SpeechInput,
) : ViewModel() {

    private val _state = MutableStateFlow(ConversationUiState())
    val state: StateFlow<ConversationUiState> = _state.asStateFlow()

    private var pendingPlan: Plan? = null

    /** Tap-to-talk: capture one utterance, then send it as a normal request. */
    fun listen() {
        if (_state.value.isThinking || _state.value.isListening) return
        _state.update { it.copy(isListening = true) }
        viewModelScope.launch {
            val text = runCatching { speech.listenOnce() }.getOrDefault("")
            _state.update { it.copy(isListening = false) }
            if (text.isNotBlank()) send(text)
        }
    }

    fun send(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || _state.value.isThinking) return
        // While a confirmation is pending, let the user type "yes"/"confirm" or "no"/"cancel".
        if (_state.value.awaitingConfirmation) {
            when (trimmed.lowercase().trimEnd('.', '!')) {
                in CONFIRM_WORDS -> { echoUser(trimmed); confirmPending(); return }
                in CANCEL_WORDS -> { echoUser(trimmed); cancelPending(); return }
            }
        }
        _state.update {
            it.copy(
                messages = it.messages + ChatMessage(trimmed, fromUser = true),
                isThinking = true,
                awaitingConfirmation = false,
            )
        }
        viewModelScope.launch {
            val reply = runCatching { engine.handle(trimmed, TriggerType.TEXT) }
                .getOrElse { t -> appendAssistant("Something went wrong: ${t.message}", awaiting = false); return@launch }
            pendingPlan = reply.pendingPlan
            appendAssistant(reply.message, awaiting = reply.pendingPlan != null)
        }
    }

    fun confirmPending() {
        val plan = pendingPlan ?: return
        if (_state.value.isThinking) return
        pendingPlan = null
        _state.update { it.copy(isThinking = true, awaitingConfirmation = false) }
        viewModelScope.launch {
            val reply = runCatching { engine.confirm(plan, TriggerType.TEXT) }
                .getOrElse { t -> appendAssistant("Something went wrong: ${t.message}", awaiting = false); return@launch }
            pendingPlan = reply.pendingPlan
            appendAssistant(reply.message, awaiting = reply.pendingPlan != null)
        }
    }

    fun cancelPending() {
        pendingPlan = null
        _state.update {
            it.copy(
                messages = it.messages + ChatMessage("Cancelled.", fromUser = false),
                awaitingConfirmation = false,
            )
        }
    }

    private fun echoUser(text: String) {
        _state.update { it.copy(messages = it.messages + ChatMessage(text, fromUser = true)) }
    }

    private fun appendAssistant(text: String, awaiting: Boolean) {
        _state.update {
            it.copy(
                messages = it.messages + ChatMessage(text, fromUser = false),
                isThinking = false,
                awaitingConfirmation = awaiting,
            )
        }
    }

    private companion object {
        val CONFIRM_WORDS = setOf("yes", "y", "confirm", "ok", "okay", "do it", "go", "sure")
        val CANCEL_WORDS = setOf("no", "n", "cancel", "stop", "don't", "dont", "nope")
    }
}
