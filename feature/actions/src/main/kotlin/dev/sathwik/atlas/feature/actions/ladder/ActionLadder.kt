package dev.sathwik.atlas.feature.actions.ladder

import dev.sathwik.atlas.core.model.ActionResult
import dev.sathwik.atlas.core.model.ActionStep
import dev.sathwik.atlas.core.model.Tier
import dev.sathwik.atlas.feature.actions.control.AccessibilityController
import dev.sathwik.atlas.feature.actions.driver.DriverRegistry

/**
 * The three-tier action ladder. Tier 1 (AppFunctions) is feature-detected and currently dormant;
 * Tier 2 (Accessibility) is the workhorse and runs the resolved driver; Tier 3 (Vision) is wired in
 * Phase 8. [controllerProvider] yields the live controller (or a fake in tests).
 */
class ActionLadder(
    private val registry: DriverRegistry,
    private val controllerProvider: () -> AccessibilityController?,
) {
    suspend fun execute(step: ActionStep): ActionResult {
        val driver = registry.forSkill(step.skill)
            ?: return ActionResult.Failure(Tier.ACCESSIBILITY, 0, "no driver for skill '${step.skill}'")
        val controller = controllerProvider()
            ?: return ActionResult.Failure(Tier.ACCESSIBILITY, 0, "accessibility service not connected")
        // Tier 1 AppFunctions check would go here (dormant). Fall through to Tier 2.
        return driver.execute(step.action, step.params, controller)
    }
}
