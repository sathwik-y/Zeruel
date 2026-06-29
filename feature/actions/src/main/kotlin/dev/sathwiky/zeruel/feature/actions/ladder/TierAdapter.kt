package dev.sathwiky.zeruel.feature.actions.ladder

import dev.sathwiky.zeruel.core.model.ActionResult
import dev.sathwiky.zeruel.core.model.ActionStep
import dev.sathwiky.zeruel.core.model.Tier

/** A ladder tier that may handle a step. Returns null to defer to the next tier. */
interface TierAdapter {
    val tier: Tier
    suspend fun isAvailable(): Boolean
    suspend fun execute(step: ActionStep): ActionResult?
}

/** A tier present in the design but not active on this device. */
class DormantTierAdapter(override val tier: Tier) : TierAdapter {
    override suspend fun isAvailable(): Boolean = false
    override suspend fun execute(step: ActionStep): ActionResult? = null
}
