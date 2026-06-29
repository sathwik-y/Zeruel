package dev.sathwiky.zeruel.core.data

import dev.sathwiky.zeruel.core.data.dao.SkillDao
import dev.sathwiky.zeruel.core.data.entity.SkillEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** In-memory [SkillDao] for pure-JVM tests; keyed by id, ordered by displayName like the real query. */
class FakeSkillDao : SkillDao {
    private val rows = mutableMapOf<String, SkillEntity>()
    private val state = MutableStateFlow<List<SkillEntity>>(emptyList())

    override suspend fun upsert(entity: SkillEntity) {
        rows[entity.id] = entity
        state.value = ordered()
    }

    override fun stream(): Flow<List<SkillEntity>> = state

    override suspend fun allOnce(): List<SkillEntity> = ordered()

    override suspend fun byPackage(pkg: String): SkillEntity? =
        rows.values.firstOrNull { it.packageName == pkg }

    private fun ordered() = rows.values.sortedBy { it.displayName }
}
