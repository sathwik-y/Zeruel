package dev.sathwik.atlas.feature.mcp.auth

import dev.sathwik.atlas.core.common.AtlasClock
import dev.sathwik.atlas.core.common.Sha256
import dev.sathwik.atlas.core.data.dao.McpClientDao

/** Outcome of authenticating an MCP request's API key. */
sealed interface AuthResult {
    data class Authorized(val clientId: String, val clientName: String) : AuthResult
    data object Unauthorized : AuthResult
}

/** Authenticates an API key against the hashed keys in mcp_clients (keys are never stored in plaintext). */
class ApiKeyAuthenticator(
    private val dao: McpClientDao,
    private val clock: AtlasClock,
) {
    suspend fun authenticate(apiKey: String?): AuthResult {
        if (apiKey.isNullOrBlank()) return AuthResult.Unauthorized
        val match = dao.byKeyHash(Sha256.hashHex(apiKey)) ?: return AuthResult.Unauthorized
        dao.touch(match.id, clock.nowEpochMillis())
        return AuthResult.Authorized(match.id, match.name)
    }
}
