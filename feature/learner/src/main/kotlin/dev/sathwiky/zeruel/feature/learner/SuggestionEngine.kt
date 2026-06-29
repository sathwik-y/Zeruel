package dev.sathwiky.zeruel.feature.learner

import dev.sathwiky.zeruel.core.model.LedgerEntry
import dev.sathwiky.zeruel.core.model.LearnerSuggestion
import dev.sathwiky.zeruel.core.model.Outcome
import dev.sathwiky.zeruel.core.model.SuggestionType

/** Mines the trust ledger for improvement suggestions. Pure + deterministic (stable ids/order). */
class SuggestionEngine(private val config: LearnerConfig = LearnerConfig()) {

    fun analyze(history: List<LedgerEntry>): List<LearnerSuggestion> {
        val out = mutableListOf<LearnerSuggestion>()
        out += selectorAndTrust(history)
        out += intentPatterns(history)
        return out.sortedBy { it.id }
    }

    private fun selectorAndTrust(history: List<LedgerEntry>): List<LearnerSuggestion> {
        class Agg {
            val ok = mutableListOf<String>()
            val bad = mutableListOf<String>()
        }
        val byAction = linkedMapOf<String, Agg>()
        for (entry in history) {
            for (step in entry.steps) {
                val key = "${step.skill}.${step.action}"
                val agg = byAction.getOrPut(key) { Agg() }
                if (step.result.startsWith("FAILED") || entry.outcome == Outcome.FAILED) {
                    agg.bad += entry.id
                } else if (step.result.startsWith("SUCCESS") || entry.outcome == Outcome.COMPLETED) {
                    agg.ok += entry.id
                }
            }
        }
        val result = mutableListOf<LearnerSuggestion>()
        byAction.forEach { (key, agg) ->
            if (agg.bad.size >= config.failureThreshold) {
                result += LearnerSuggestion(
                    id = "selector_update:$key",
                    suggestionType = SuggestionType.SELECTOR_UPDATE,
                    rationale = "$key failed ${agg.bad.size} times — its selectors may be stale.",
                    evidenceInteractionIds = agg.bad.toList(),
                    proposedChangeJson = """{"skillAction":"$key"}""",
                    status = "pending",
                )
            }
            if (agg.bad.isEmpty() && agg.ok.size >= config.promotionThreshold) {
                result += LearnerSuggestion(
                    id = "trust_promotion:$key",
                    suggestionType = SuggestionType.TRUST_PROMOTION,
                    rationale = "$key succeeded ${agg.ok.size} times — consider raising its trust level.",
                    evidenceInteractionIds = agg.ok.toList(),
                    proposedChangeJson = """{"skillAction":"$key"}""",
                    status = "pending",
                )
            }
        }
        return result
    }

    private fun intentPatterns(history: List<LedgerEntry>): List<LearnerSuggestion> {
        val byIntent = history.groupBy { it.intent.trim().lowercase() }
        return byIntent
            .filter { it.key.isNotEmpty() && it.value.size >= config.patternThreshold }
            .map { (intent, entries) ->
                LearnerSuggestion(
                    id = "intent_pattern:$intent",
                    suggestionType = SuggestionType.INTENT_PATTERN,
                    rationale = "You asked \"$intent\" ${entries.size} times — Zeruel can offer it as a shortcut.",
                    evidenceInteractionIds = entries.map { it.id },
                    proposedChangeJson = """{"intent":"$intent"}""",
                    status = "pending",
                )
            }
    }
}
