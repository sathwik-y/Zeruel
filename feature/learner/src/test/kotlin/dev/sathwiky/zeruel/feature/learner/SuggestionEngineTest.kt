package dev.sathwiky.zeruel.feature.learner

import com.google.common.truth.Truth.assertThat
import dev.sathwiky.zeruel.core.model.ExecutionStep
import dev.sathwiky.zeruel.core.model.LedgerEntry
import dev.sathwiky.zeruel.core.model.Outcome
import dev.sathwiky.zeruel.core.model.SuggestionType
import dev.sathwiky.zeruel.core.model.Tier
import dev.sathwiky.zeruel.core.model.TriggerType
import org.junit.Test

class SuggestionEngineTest {
    private val engine = SuggestionEngine()

    private fun entry(
        id: String,
        intent: String,
        result: String,
        outcome: Outcome,
        skill: String = "whatsapp",
        action: String = "send_message",
    ) = LedgerEntry(
        id = id,
        timestampIso = "2026-06-26T00:00:00Z",
        trigger = TriggerType.TEXT,
        triggerSource = "assistant",
        intent = intent,
        steps = listOf(ExecutionStep(skill, action, Tier.ACCESSIBILITY, result, 1L)),
        outcome = outcome,
        prevHash = "p",
        entryHash = "h$id",
    )

    @Test fun `repeated failures yield a selector-update suggestion`() {
        val history = listOf(
            entry("1", "send a", "FAILED: no node", Outcome.FAILED),
            entry("2", "send b", "FAILED: no node", Outcome.FAILED),
        )
        val suggestions = engine.analyze(history)
        val s = suggestions.single { it.suggestionType == SuggestionType.SELECTOR_UPDATE }
        assertThat(s.id).isEqualTo("selector_update:whatsapp.send_message")
        assertThat(s.evidenceInteractionIds).containsExactly("1", "2")
    }

    @Test fun `repeated successes yield a trust-promotion suggestion`() {
        val history = (1..3).map { entry("$it", "send $it", "SUCCESS", Outcome.COMPLETED) }
        val s = engine.analyze(history).single { it.suggestionType == SuggestionType.TRUST_PROMOTION }
        assertThat(s.id).isEqualTo("trust_promotion:whatsapp.send_message")
        assertThat(s.evidenceInteractionIds).hasSize(3)
    }

    @Test fun `repeated identical intents yield an intent-pattern suggestion`() {
        val history = (1..3).map { entry("$it", "Order Dosa", "SUCCESS", Outcome.COMPLETED) }
        val s = engine.analyze(history).single { it.suggestionType == SuggestionType.INTENT_PATTERN }
        assertThat(s.id).isEqualTo("intent_pattern:order dosa")
    }

    @Test fun `below threshold yields nothing`() {
        val history = listOf(entry("1", "send a", "FAILED: x", Outcome.FAILED))
        assertThat(engine.analyze(history)).isEmpty()
    }
}
