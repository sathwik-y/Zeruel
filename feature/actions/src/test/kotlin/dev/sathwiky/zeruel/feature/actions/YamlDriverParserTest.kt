package dev.sathwiky.zeruel.feature.actions

import com.google.common.truth.Truth.assertThat
import dev.sathwiky.zeruel.feature.actions.driver.yaml.YamlDriverException
import dev.sathwiky.zeruel.feature.actions.driver.yaml.YamlDriverParser
import org.junit.Assert.assertThrows
import org.junit.Test

class YamlDriverParserTest {
    private val sample = """
        package: com.example.app
        display_name: Example App
        actions:
          - name: search
            params: [query]
            steps:
              - type: launch_app
              - type: wait_for_node
                selector: { resource_id: search_input }
              - type: type_text
                target: search_input
                text: "{query}"
              - type: tap
                selector: { text: Search }
    """.trimIndent()

    @Test fun `parses package and display name`() {
        val d = YamlDriverParser.parse(sample)
        assertThat(d.pkg).isEqualTo("com.example.app")
        assertThat(d.displayName).isEqualTo("Example App")
    }

    @Test fun `parses an action with params and steps`() {
        val action = YamlDriverParser.parse(sample).actions.single()
        assertThat(action.name).isEqualTo("search")
        assertThat(action.params).containsExactly("query")
        assertThat(action.steps).hasSize(4)
    }

    @Test fun `parses step types and selectors`() {
        val steps = YamlDriverParser.parse(sample).actions.single().steps
        assertThat(steps[0].type).isEqualTo("launch_app")
        assertThat(steps[1].selector?.resourceId).isEqualTo("search_input")
        assertThat(steps[2].target).isEqualTo("search_input")
        assertThat(steps[2].text).isEqualTo("{query}")
        assertThat(steps[3].selector?.text).isEqualTo("Search")
    }

    @Test fun `throws on missing package`() {
        val bad = "display_name: X\nactions: []"
        val ex = assertThrows(YamlDriverException::class.java) { YamlDriverParser.parse(bad) }
        assertThat(ex).hasMessageThat().contains("package")
    }
}
