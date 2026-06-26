package dev.sathwik.atlas.feature.learner.market

import dev.sathwik.atlas.core.data.dao.SkillDao
import dev.sathwik.atlas.core.data.entity.SkillEntity
import dev.sathwik.atlas.core.model.SkillRecord

/** On-device skill marketplace: lists installable manifests and installs them into the skills table. */
class LocalSkillCatalog(
    private val source: SkillManifestSource,
    private val dao: SkillDao,
) {
    /** Manifests not yet installed. */
    suspend fun available(): List<SkillRecord> {
        val installed = installedPackages()
        return source.available().filter { it.packageName !in installed }
    }

    suspend fun install(record: SkillRecord) {
        dao.upsert(
            SkillEntity(
                id = record.id,
                packageName = record.packageName,
                displayName = record.displayName,
                version = record.version,
                source = record.source.name,
                trustLevel = record.trustLevel.name,
                enabled = record.enabled,
                healthScore = record.healthScore,
                manifestJson = record.manifestJson,
            ),
        )
    }

    private suspend fun installedPackages(): Set<String> =
        runCatching { dao.allOnce().map { it.packageName }.toSet() }.getOrDefault(emptySet())
}
