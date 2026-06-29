package dev.sathwiky.zeruel.feature.assistant.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.sathwiky.zeruel.feature.assistant.AssistantEngine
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
)

/** Drives the chat screen: appends the user's line, asks the assistant, appends the reply. */
@HiltViewModel
class ConversationViewModel @Inject constructor(
    private val engine: AssistantEngine,
) : ViewModel() {

    private val _state = MutableStateFlow(ConversationUiState())
    val state: StateFlow<ConversationUiState> = _state.asStateFlow()

    fun send(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || _state.value.isThinking) return
        _state.update {
            it.copy(messages = it.messages + ChatMessage(trimmed, fromUser = true), isThinking = true)
        }
        viewModelScope.launch {
            val reply = runCatching { engine.handle(trimmed) }
                .getOrElse { return@launch finish("Something went wrong: ${it.message}") }
            finish(reply.message)
        }
    }

    private fun finish(reply: String) {
        _state.update {
            it.copy(messages = it.messages + ChatMessage(reply, fromUser = false), isThinking = false)
        }
    }
}
