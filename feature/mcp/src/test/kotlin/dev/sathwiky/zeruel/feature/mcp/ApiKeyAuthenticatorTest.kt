package dev.sathwiky.zeruel.feature.mcp

import com.google.common.truth.Truth.assertThat
import dev.sathwiky.zeruel.core.common.FixedZeruelClock
import dev.sathwiky.zeruel.core.common.Sha256
import dev.sathwiky.zeruel.core.data.entity.McpClientEntity
import dev.sathwiky.zeruel.feature.mcp.auth.ApiKeyAuthenticator
import dev.sathwiky.zeruel.feature.mcp.auth.AuthResult
import kotlinx.coroutines.test.runTest
import org.junit.Test

class ApiKeyAuthenticatorTest {
    private fun client(id: String, key: String) = McpClientEntity(
        id = id, name = "client-$id", apiKeyHash = Sha256.hashHex(key),
        createdAt = 0L, lastUsedAt = null, permissionsJson = "{}",
    )

    @Test fun `valid key authorizes the matching client`() = runTest {
        val dao = FakeMcpClientDao(listOf(client("c1", "secret-key")))
        val auth = ApiKeyAuthenticator(dao, FixedZeruelClock(123L))
        val result = auth.authenticate("secret-key")
        assertThat(result).isInstanceOf(AuthResult.Authorized::class.java)
        assertThat((result as AuthResult.Authorized).clientId).isEqualTo("c1")
        assertThat(dao.rows["c1"]?.lastUsedAt).isEqualTo(123L)
    }

    @Test fun `unknown key is unauthorized`() = runTest {
        val dao = FakeMcpClientDao(listOf(client("c1", "secret-key")))
        val auth = ApiKeyAuthenticator(dao, FixedZeruelClock(0L))
        assertThat(auth.authenticate("wrong")).isEqualTo(AuthResult.Unauthorized)
    }

    @Test fun `null key is unauthorized`() = runTest {
        val auth = ApiKeyAuthenticator(FakeMcpClientDao(), FixedZeruelClock(0L))
        assertThat(auth.authenticate(null)).isEqualTo(AuthResult.Unauthorized)
    }
}
