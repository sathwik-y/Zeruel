package dev.sathwiky.zeruel.app.startup

import dev.sathwiky.zeruel.core.data.repo.SkillRepository
import dev.sathwiky.zeruel.core.model.SkillRecord
import dev.sathwiky.zeruel.core.model.SkillSource
import dev.sathwiky.zeruel.core.model.TrustLevel
import dev.sathwiky.zeruel.feature.actions.driver.DriverRegistry
import javax.inject.Inject

/** Registers the built-in drivers in the skills table (default trust ASK_EVERY_TIME) on first run. */
class SkillSeeder @Inject constructor(
    private val registry: DriverRegistry,
    private val skills: SkillRepository,
) {
    suspend fun seed() {
        registry.all().forEach { driver ->
            skills.seedIfAbsent(
                SkillRecord(
                    id = driver.packageName,
                    packageName = driver.packageName,
                    displayName = driver.displayName,
                    version = "1.0.0",
                    source = SkillSource.BUILTIN,
                    trustLevel = TrustLevel.ASK_EVERY_TIME,
                    enabled = true,
                    healthScore = 1f,
                    manifestJson = "{}",
                ),
            )
        }
    }
}
