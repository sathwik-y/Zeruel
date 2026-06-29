package dev.sathwiky.zeruel.core.model.trust

import com.google.common.truth.Truth.assertThat
import dev.sathwiky.zeruel.core.model.TriggerType
import dev.sathwiky.zeruel.core.model.TrustLevel
import org.junit.Test

class TrustGateTest {

    @Test fun `ask-every-time local unconfirmed needs confirmation`() {
        assertThat(TrustGate.evaluate(TrustLevel.ASK_EVERY_TIME, TriggerType.TEXT, confirmed = false))
            .isEqualTo(TrustDecision.NEEDS_CONFIRMATION)
    }

    @Test fun `ask-every-time local confirmed allows`() {
        assertThat(TrustGate.evaluate(TrustLevel.ASK_EVERY_TIME, TriggerType.VOICE, confirmed = true))
            .isEqualTo(TrustDecision.ALLOW)
    }

    @Test fun `auto-notify local allows without confirmation`() {
        assertThat(TrustGate.evaluate(TrustLevel.AUTO_NOTIFY, TriggerType.TEXT, confirmed = false))
            .isEqualTo(TrustDecision.ALLOW)
    }

    @Test fun `auto-silent local allows`() {
        assertThat(TrustGate.evaluate(TrustLevel.AUTO_SILENT, TriggerType.SCHEDULED, confirmed = false))
            .isEqualTo(TrustDecision.ALLOW)
    }

    @Test fun `mcp below auto-remote is denied even if confirmed`() {
        assertThat(TrustGate.evaluate(TrustLevel.AUTO_SILENT, TriggerType.MCP, confirmed = true))
            .isEqualTo(TrustDecision.DENY)
        assertThat(TrustGate.evaluate(TrustLevel.ASK_EVERY_TIME, TriggerType.MCP, confirmed = true))
            .isEqualTo(TrustDecision.DENY)
    }

    @Test fun `mcp with auto-remote allows`() {
        assertThat(TrustGate.evaluate(TrustLevel.AUTO_REMOTE, TriggerType.MCP, confirmed = false))
            .isEqualTo(TrustDecision.ALLOW)
    }
}
