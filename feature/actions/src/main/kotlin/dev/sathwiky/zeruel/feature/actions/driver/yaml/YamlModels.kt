package dev.sathwiky.zeruel.feature.actions.driver.yaml

data class YamlSelector(
    val resourceId: String? = null,
    val text: String? = null,
    val contentDesc: String? = null,
)

data class YamlStep(
    val type: String,
    val selector: YamlSelector? = null,
    val target: String? = null,
    val text: String? = null,
)

data class YamlAction(
    val name: String,
    val params: List<String> = emptyList(),
    val steps: List<YamlStep> = emptyList(),
)

data class YamlDriver(
    val pkg: String,
    val displayName: String,
    val actions: List<YamlAction>,
)

class YamlDriverException(message: String) : Exception(message)
