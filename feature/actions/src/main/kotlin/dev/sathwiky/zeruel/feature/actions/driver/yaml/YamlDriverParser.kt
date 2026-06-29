package dev.sathwiky.zeruel.feature.actions.driver.yaml

import org.yaml.snakeyaml.Yaml

/**
 * Parses a declarative YAML driver into [YamlDriver]. Tolerates `resource_id`/`content_desc`
 * snake_case keys. Throws [YamlDriverException] on structural problems.
 */
object YamlDriverParser {
    fun parse(text: String): YamlDriver {
        val root = runCatching { Yaml().load<Any?>(text) }
            .getOrElse { throw YamlDriverException("invalid YAML: ${it.message}") }
        val map = root as? Map<*, *> ?: throw YamlDriverException("driver root must be a mapping")
        val pkg = map.str("package") ?: throw YamlDriverException("missing 'package'")
        val displayName = map.str("display_name") ?: pkg
        val actions = (map["actions"] as? List<*>).orEmptyList().map { it.toAction() }
        return YamlDriver(pkg = pkg, displayName = displayName, actions = actions)
    }

    private fun Any?.toAction(): YamlAction {
        val m = this as? Map<*, *> ?: throw YamlDriverException("each action must be a mapping")
        val name = m.str("name") ?: throw YamlDriverException("action missing 'name'")
        val params = (m["params"] as? List<*>).orEmptyList().map { it.toString() }
        val steps = (m["steps"] as? List<*>).orEmptyList().map { it.toStep() }
        return YamlAction(name, params, steps)
    }

    private fun Any?.toStep(): YamlStep {
        val m = this as? Map<*, *> ?: throw YamlDriverException("each step must be a mapping")
        val type = m.str("type") ?: throw YamlDriverException("step missing 'type'")
        return YamlStep(
            type = type,
            selector = (m["selector"] as? Map<*, *>)?.toSelector(),
            target = m.str("target"),
            text = m.str("text"),
        )
    }

    private fun Map<*, *>.toSelector(): YamlSelector = YamlSelector(
        resourceId = str("resource_id") ?: str("resourceId"),
        text = str("text"),
        contentDesc = str("content_desc") ?: str("contentDesc"),
    )

    private fun Map<*, *>.str(key: String): String? = this[key]?.toString()
    private fun List<*>?.orEmptyList(): List<*> = this ?: emptyList<Any?>()
}
