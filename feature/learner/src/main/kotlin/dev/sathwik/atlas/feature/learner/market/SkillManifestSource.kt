package dev.sathwik.atlas.feature.learner.market

import dev.sathwik.atlas.core.model.SkillRecord

/** Source of installable skill manifests. On-device only (bundled assets / files dir); never cloud. */
fun interface SkillManifestSource {
    suspend fun available(): List<SkillRecord>
}
