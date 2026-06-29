package dev.sathwiky.zeruel.core.data.repo

import dev.sathwiky.zeruel.core.data.dao.SkillDao
import dev.sathwiky.zeruel.core.data.mapper.toSkillEntity
import dev.sathwiky.zeruel.core.data.mapper.toSkillRecord
import dev.sathwiky.zeruel.core.model.SkillRecord
import dev.sathwiky.zeruel.core.model.TrustLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * Reads and writes per-skill state — chiefly the trust level the [trust ladder][dev.sathwiky.zeruel.core.model.trust.TrustGate]
 * consults before executing. Unknown skills default to [TrustLevel.ASK_EVERY_TIME].
 */
class SkillRepository @Inject constructor(private val dao: SkillDao) {

    /** The skill's trust level, defaulting to the safe ASK_EVERY_TIME when the skill is unknown. */
    suspend fun trustLevelForPackage(pkg: String): TrustLevel =
        dao.byPackage(pkg)?.toSkillRecord()?.trustLevel ?: TrustLevel.ASK_EVERY_TIME

    /** Promotes/demotes an existing skill's trust level. No-op if the skill is not present. */
    suspend fun setTrustForPackage(pkg: String, level: TrustLevel) {
        val existing = dao.byPackage(pkg) ?: return
        dao.upsert(existing.copy(trustLevel = level.name))
    }

    /** Inserts the skill only if its package is not already registered (never clobbers user changes). */
    suspend fun seedIfAbsent(record: SkillRecord) {
        if (dao.byPackage(record.packageName) == null) dao.upsert(record.toSkillEntity())
    }

    fun stream(): Flow<List<SkillRecord>> = dao.stream().map { rows -> rows.map { it.toSkillRecord() } }
}
