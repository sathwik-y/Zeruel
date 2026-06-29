package dev.sathwiky.zeruel.core.data

import com.google.common.truth.Truth.assertThat
import dev.sathwiky.zeruel.core.data.repo.SkillRepository
import dev.sathwiky.zeruel.core.model.SkillRecord
import dev.sathwiky.zeruel.core.model.SkillSource
import dev.sathwiky.zeruel.core.model.TrustLevel
import kotlinx.coroutines.test.runTest
import org.junit.Test

class SkillRepositoryTest {

    private fun record(pkg: String, trust: TrustLevel) = SkillRecord(
        id = pkg,
        packageName = pkg,
        displayName = pkg.substringAfterLast('.'),
        version = "1.0.0",
        source = SkillSource.BUILTIN,
        trustLevel = trust,
        enabled = true,
        healthScore = 1f,
        manifestJson = "{}",
    )

    @Test fun `unknown package defaults to ask-every-time`() = runTest {
        val repo = SkillRepository(FakeSkillDao())
        assertThat(repo.trustLevelForPackage("com.unknown")).isEqualTo(TrustLevel.ASK_EVERY_TIME)
    }

    @Test fun `returns the stored trust level`() = runTest {
        val dao = FakeSkillDao()
        val repo = SkillRepository(dao)
        repo.seedIfAbsent(record("com.whatsapp", TrustLevel.AUTO_NOTIFY))
        assertThat(repo.trustLevelForPackage("com.whatsapp")).isEqualTo(TrustLevel.AUTO_NOTIFY)
    }

    @Test fun `setTrustForPackage updates an existing skill`() = runTest {
        val repo = SkillRepository(FakeSkillDao())
        repo.seedIfAbsent(record("com.whatsapp", TrustLevel.ASK_EVERY_TIME))
        repo.setTrustForPackage("com.whatsapp", TrustLevel.AUTO_REMOTE)
        assertThat(repo.trustLevelForPackage("com.whatsapp")).isEqualTo(TrustLevel.AUTO_REMOTE)
    }

    @Test fun `seedIfAbsent is idempotent and does not overwrite`() = runTest {
        val repo = SkillRepository(FakeSkillDao())
        repo.seedIfAbsent(record("com.whatsapp", TrustLevel.AUTO_NOTIFY))
        // A later seed with the safe default must NOT clobber the user's promotion.
        repo.seedIfAbsent(record("com.whatsapp", TrustLevel.ASK_EVERY_TIME))
        assertThat(repo.trustLevelForPackage("com.whatsapp")).isEqualTo(TrustLevel.AUTO_NOTIFY)
    }
}
