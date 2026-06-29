package dev.sathwiky.zeruel.feature.reasoning.prompt

import dev.sathwiky.zeruel.feature.reasoning.catalog.SkillInfo

/** Builds the system prompt instructing the on-device model to emit a strict JSON plan. */
object PromptBuilder {
    fun build(userRequest: String, catalog: List<SkillInfo>, memorySnippets: List<String>): String {
        val skills = catalog.joinToString("\n") { s ->
            val actions = s.actions.joinToString(", ") { a -> "${a.name}(${a.params.joinToString(",")})" }
            "- ${s.skill}: $actions"
        }
        val memory = if (memorySnippets.isEmpty()) "(none)" else memorySnippets.joinToString("\n") { "- $it" }
        return """
            You are Zeruel, an on-device phone assistant. Convert the user request into a JSON plan.
            Only use these skills and actions:
            $skills

            Relevant memory:
            $memory

            Respond with ONLY JSON of shape:
            {"intent":"...","steps":[{"skill":"<skill>","action":"<action>","params":{"k":"v"}}]}

            User request: "$userRequest"
        """.trimIndent()
    }
}
