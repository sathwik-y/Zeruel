package dev.sathwiky.zeruel.feature.mcp.tool

/** Cross-feature ports. Implemented by :app adapters; faked in tests. Keeps :feature:mcp decoupled. */

data class MemoryHit(val source: String, val subject: String, val content: String, val score: Double)
interface MemoryQueryPort {
    suspend fun query(text: String, topK: Int): List<MemoryHit>
}

data class SkillSummary(val skill: String, val displayName: String, val actions: List<String>)
interface SkillCatalogPort {
    suspend fun skills(): List<SkillSummary>
}

data class ActivitySummary(val timestampIso: String, val intent: String, val outcome: String)
interface ActivityPort {
    suspend fun recent(limit: Int): List<ActivitySummary>
}

interface ScreenReaderPort {
    /** A textual snapshot of the current screen, or a message if unavailable. */
    suspend fun readScreen(): String
}

data class ExecutionSummary(val status: String, val detail: String)
interface SkillExecutionPort {
    suspend fun execute(skill: String, action: String, params: Map<String, String>): ExecutionSummary
}

/** Records each tools/call to the trust ledger (adapter → LedgerRepository). */
interface McpAuditPort {
    suspend fun recordToolCall(clientName: String, tool: String, argumentsJson: String, outcome: String)
}
