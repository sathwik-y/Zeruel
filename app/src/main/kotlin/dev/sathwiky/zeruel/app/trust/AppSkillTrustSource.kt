package dev.sathwiky.zeruel.app.trust

import dev.sathwiky.zeruel.core.data.repo.SkillRepository
import dev.sathwiky.zeruel.core.model.TrustLevel
import dev.sathwiky.zeruel.core.model.trust.SkillTrustSource
import dev.sathwiky.zeruel.feature.actions.driver.DriverRegistry
import javax.inject.Inject

/**
 * Resolves a skill's trust level by mapping the planner's skill name → its driver package → the
 * skills table. Unknown skills (no driver / not seeded) default to ASK_EVERY_TIME.
 */
class AppSkillTrustSource @Inject constructor(
    private val registry: DriverRegistry,
    private val skills: SkillRepository,
) : SkillTrustSource {
    override suspend fun trustLevel(skill: String): TrustLevel {
        val pkg = registry.forSkill(skill)?.packageName ?: return TrustLevel.ASK_EVERY_TIME
        return skills.trustLevelForPackage(pkg)
    }
}
