package dev.sathwik.atlas.feature.actions.ladder

import dev.sathwik.atlas.core.model.ActionResult
import dev.sathwik.atlas.core.model.ActionStep
import dev.sathwik.atlas.core.model.Tier

/**
 * Tier 1 — Android AppFunctions. Dormant until detected on-device (Android 16+ EAP); the real
 * implementation invokes a target app's exposed AppFunctions. Returns null while unavailable.
 */
class AppFunctionsAdapter : TierAdapter {
    override val tier: Tier = Tier.APPFUNCTIONS
    override suspend fun isAvailable(): Boolean = false
    override suspend fun execute(step: ActionStep): ActionResult? = null
}
