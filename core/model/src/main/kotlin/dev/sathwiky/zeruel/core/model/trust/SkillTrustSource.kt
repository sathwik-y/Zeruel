package dev.sathwiky.zeruel.core.model.trust

import dev.sathwiky.zeruel.core.model.TrustLevel

/**
 * Resolves a skill's current trust level by skill name. Implemented in `:app` over the skills table;
 * defaults to [TrustLevel.ASK_EVERY_TIME] for unknown skills (the safe default).
 */
fun interface SkillTrustSource {
    suspend fun trustLevel(skill: String): TrustLevel
}
