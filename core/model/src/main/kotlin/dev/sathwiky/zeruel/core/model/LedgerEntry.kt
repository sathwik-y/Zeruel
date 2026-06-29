package dev.sathwiky.zeruel.core.model

import dev.sathwiky.zeruel.core.common.ZeruelJson
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

/** One executed step inside a ledger entry. */
@Serializable
data class ExecutionStep(
    val skill: String,
    val action: String,
    val tier: Tier,
    val result: String,
    val durationMs: Long,
)

/**
 * A single trust-ledger entry. [canonicalData] is the deterministic projection that gets hashed;
 * it deliberately omits [prevHash] and [entryHash] (those are derived, not inputs to the data).
 */
@Serializable
data class LedgerEntry(
    val id: String,
    val timestampIso: String,
    val trigger: TriggerType,
    val triggerSource: String,
    val intent: String,
    val steps: List<ExecutionStep>,
    val outcome: Outcome,
    val prevHash: String,
    val entryHash: String,
) {
    fun canonicalData(): String = ZeruelJson.encodeToString(
        CanonicalLedgerData(id, timestampIso, trigger, triggerSource, intent, steps, outcome),
    )
}

@Serializable
private data class CanonicalLedgerData(
    val id: String,
    val timestampIso: String,
    val trigger: TriggerType,
    val triggerSource: String,
    val intent: String,
    val steps: List<ExecutionStep>,
    val outcome: Outcome,
)
