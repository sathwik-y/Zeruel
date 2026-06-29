package dev.sathwiky.zeruel.feature.learner.market

import dev.sathwiky.zeruel.core.model.SkillRecord

/** Source of installable skill manifests. On-device only (bundled assets / files dir); never cloud. */
fun interface SkillManifestSource {
    suspend fun available(): List<SkillRecord>
}
