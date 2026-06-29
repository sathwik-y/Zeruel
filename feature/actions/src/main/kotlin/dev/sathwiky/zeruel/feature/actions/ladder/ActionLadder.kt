package dev.sathwiky.zeruel.feature.actions.ladder

import dev.sathwiky.zeruel.core.model.ActionResult
import dev.sathwiky.zeruel.core.model.ActionStep
import dev.sathwiky.zeruel.core.model.Tier
import dev.sathwiky.zeruel.feature.actions.control.AccessibilityController
import dev.sathwiky.zeruel.feature.actions.driver.DriverRegistry

/**
 * The three-tier action ladder. Tier 1 (AppFunctions) is tried first when available; Tier 2
 * (Accessibility) is the workhorse and runs the resolved driver; Tier 3 (Vision) is a fallback only
 * if Tier 2 fails and it is available. Tier 1/Tier 3 default to dormant adapters, so by default this
 * behaves as a pure Tier-2 ladder. [controllerProvider] yields the live controller (or a fake in tests).
 */
class ActionLadder(
    private val registry: DriverRegistry,
    private val controllerProvider: () -> AccessibilityController?,
    private val tier1: TierAdapter = DormantTierAdapter(Tier.APPFUNCTIONS),
    private val tier3: TierAdapter = DormantTierAdapter(Tier.VISION),
) {
    suspend fun execute(step: ActionStep): ActionResult {
        if (tier1.isAvailable()) {
            tier1.execute(step)?.let { return it }
        }
        val tier2 = executeTier2(step)
        if (tier2 is ActionResult.Failure && tier3.isAvailable()) {
            tier3.execute(step)?.let { return it }
        }
        return tier2
    }

    private suspend fun executeTier2(step: ActionStep): ActionResult {
        val driver = registry.forSkill(step.skill)
            ?: return ActionResult.Failure(Tier.ACCESSIBILITY, 0, "no driver for skill '${step.skill}'")
        val controller = controllerProvider()
            ?: return ActionResult.Failure(Tier.ACCESSIBILITY, 0, "accessibility service not connected")
        return driver.execute(step.action, step.params, controller)
    }
}
