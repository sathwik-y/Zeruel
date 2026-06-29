package dev.sathwiky.zeruel.feature.actions.ladder

import dev.sathwiky.zeruel.core.model.ActionResult
import dev.sathwiky.zeruel.core.model.ActionStep
import dev.sathwiky.zeruel.core.model.Tier

/**
 * Tier 3 — Vision fallback (MediaProjection capture + on-device vision). Dormant until enabled;
 * the real implementation locates targets visually when accessibility cannot. Returns null while off.
 */
class VisionAdapter : TierAdapter {
    override val tier: Tier = Tier.VISION
    override suspend fun isAvailable(): Boolean = false
    override suspend fun execute(step: ActionStep): ActionResult? = null
}
