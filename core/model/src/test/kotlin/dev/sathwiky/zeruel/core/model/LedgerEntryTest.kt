package dev.sathwiky.zeruel.core.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LedgerEntryTest {
    private fun entry() = LedgerEntry(
        id = "11111111-1111-1111-1111-111111111111",
        timestampIso = "2026-06-25T10:00:00Z",
        trigger = TriggerType.VOICE,
        triggerSource = "user",
        intent = "send mom a message",
        steps = listOf(ExecutionStep("whatsapp", "send_message", Tier.ACCESSIBILITY, "success", 120)),
        outcome = Outcome.COMPLETED,
        prevHash = "GENESIS",
        entryHash = "deadbeef",
    )

    @Test fun `canonicalData excludes the volatile hash fields`() {
        val canonical = entry().canonicalData()
        assertThat(canonical).doesNotContain("deadbeef")   // entryHash excluded
        assertThat(canonical).doesNotContain("GENESIS")     // prevHash excluded
        assertThat(canonical).contains("send mom a message")
    }

    @Test fun `canonicalData is stable across calls`() {
        assertThat(entry().canonicalData()).isEqualTo(entry().canonicalData())
    }
}
