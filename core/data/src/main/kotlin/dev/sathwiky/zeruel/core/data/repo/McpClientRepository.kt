package dev.sathwiky.zeruel.core.data.repo

import dev.sathwiky.zeruel.core.common.ZeruelClock
import dev.sathwiky.zeruel.core.common.Sha256
import dev.sathwiky.zeruel.core.data.dao.McpClientDao
import dev.sathwiky.zeruel.core.data.entity.McpClientEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject

/** Registers MCP clients. The plaintext key is returned once at creation; only its hash is stored. */
class McpClientRepository @Inject constructor(
    private val dao: McpClientDao,
    private val clock: ZeruelClock,
) {
    /** Returns (clientId, plaintextApiKey). Show the key to the user once; it is not recoverable. */
    suspend fun register(name: String): Pair<String, String> {
        val id = UUID.randomUUID().toString()
        val key = "zeruel_" + UUID.randomUUID().toString().replace("-", "")
        dao.upsert(
            McpClientEntity(
                id = id, name = name, apiKeyHash = Sha256.hashHex(key),
                createdAt = clock.nowEpochMillis(), lastUsedAt = null, permissionsJson = "{}",
            ),
        )
        return id to key
    }

    suspend fun revoke(id: String) = dao.delete(id)

    fun stream(): Flow<List<String>> = dao.stream().map { rows -> rows.map { it.name } }
}
