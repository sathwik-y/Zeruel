package dev.sathwik.atlas.feature.learner

import com.google.common.truth.Truth.assertThat
import dev.sathwik.atlas.core.data.dao.SkillDao
import dev.sathwik.atlas.core.data.entity.SkillEntity
import dev.sathwik.atlas.core.model.SkillRecord
import dev.sathwik.atlas.core.model.SkillSource
import dev.sathwik.atlas.core.model.TrustLevel
import dev.sathwik.atlas.feature.learner.market.LocalSkillCatalog
import dev.sathwik.atlas.feature.learner.market.SkillManifestSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test

class LocalSkillCatalogTest {
    private fun record(pkg: String) = SkillRecord(
        id = pkg, packageName = pkg, displayName = pkg, version = "1.0",
        source = SkillSource.MARKETPLACE, trustLevel = TrustLevel.ASK_EVERY_TIME,
        enabled = true, healthScore = 1.0f, manifestJson = "{}",
    )

    private class FakeSkillDao : SkillDao {
        val rows = mutableMapOf<String, SkillEntity>()
        override suspend fun upsert(entity: SkillEntity) { rows[entity.id] = entity }
        override fun stream(): Flow<List<SkillEntity>> = flowOf(rows.values.toList())
        override suspend fun allOnce(): List<SkillEntity> = rows.values.toList()
        override suspend fun byPackage(pkg: String): SkillEntity? = rows.values.firstOrNull { it.packageName == pkg }
    }

    @Test fun `available hides already-installed packages`() = runTest {
        val source = SkillManifestSource { listOf(record("com.a"), record("com.b")) }
        val dao = FakeSkillDao().apply { upsert(SkillEntity("x", "com.a", "A", "1", "BUILTIN", "ASK_EVERY_TIME", true, 1f, "{}")) }
        val catalog = LocalSkillCatalog(source, dao)
        assertThat(catalog.available().map { it.packageName }).containsExactly("com.b")
    }

    @Test fun `install persists the skill`() = runTest {
        val dao = FakeSkillDao()
        val catalog = LocalSkillCatalog({ emptyList() }, dao)
        catalog.install(record("com.c"))
        assertThat(dao.allOnce().map { it.packageName }).containsExactly("com.c")
    }
}
