package dev.sathwik.atlas.feature.mcp.tool

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/** MCP tool: list the skills (apps) Atlas can drive. */
class ListSkillsTool(private val port: SkillCatalogPort) : McpTool {
    override val name = "list_skills"
    override val description = "List the apps/skills Atlas can drive and their available actions."
    override val inputSchema: JsonObject = buildJsonObject {
        put("type", "object")
        putJsonObject("properties") { }
    }

    override suspend fun call(arguments: JsonObject): McpContent {
        val skills = port.skills()
        if (skills.isEmpty()) return McpContent("No skills registered.")
        val text = skills.joinToString("\n") { "${it.displayName} (${it.skill}): ${it.actions.joinToString(", ")}" }
        return McpContent(text)
    }
}
