package dev.sathwiky.zeruel.feature.actions.ladder

import dev.sathwiky.zeruel.core.model.ActionResult
import dev.sathwiky.zeruel.core.model.ActionStep
import dev.sathwiky.zeruel.core.model.Tier

/**
 * Tier 1 — Android AppFunctions. Dormant until detected on-device (Android 16+ EAP); the real
 * implementation invokes a target app's exposed AppFunctions. Returns null while unavailable.
 */
class AppFunctionsAdapter : TierAdapter {
    override val tier: Tier = Tier.APPFUNCTIONS
    override suspend fun isAvailable(): Boolean = false
    override suspend fun execute(step: ActionStep): ActionResult? = null
}
