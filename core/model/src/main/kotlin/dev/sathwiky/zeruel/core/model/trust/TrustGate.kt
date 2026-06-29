package dev.sathwiky.zeruel.core.model.trust

import dev.sathwiky.zeruel.core.model.TriggerType
import dev.sathwiky.zeruel.core.model.TrustLevel

/** What the trust ladder permits for one action attempt. */
enum class TrustDecision { ALLOW, NEEDS_CONFIRMATION, DENY }

/**
 * The single place the per-skill trust ladder is enforced. Pure + deterministic.
 *
 * Remote (MCP) execution requires the explicit top rung [TrustLevel.AUTO_REMOTE]; nothing lower may
 * run remotely. Local triggers (voice/text/scheduled) auto-run at any auto-* level, and prompt for
 * confirmation at the default [TrustLevel.ASK_EVERY_TIME] until the user confirms.
 */
object TrustGate {
    fun evaluate(level: TrustLevel, trigger: TriggerType, confirmed: Boolean): TrustDecision {
        if (trigger == TriggerType.MCP) {
            return if (level == TrustLevel.AUTO_REMOTE) TrustDecision.ALLOW else TrustDecision.DENY
        }
        return when (level) {
            TrustLevel.ASK_EVERY_TIME ->
                if (confirmed) TrustDecision.ALLOW else TrustDecision.NEEDS_CONFIRMATION
            else -> TrustDecision.ALLOW
        }
    }
}
