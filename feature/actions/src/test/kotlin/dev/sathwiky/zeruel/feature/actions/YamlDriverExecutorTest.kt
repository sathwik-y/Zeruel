package dev.sathwiky.zeruel.feature.actions

import com.google.common.truth.Truth.assertThat
import dev.sathwiky.zeruel.core.model.ActionResult
import dev.sathwiky.zeruel.feature.actions.driver.yaml.YamlDriverExecutor
import dev.sathwiky.zeruel.feature.actions.driver.yaml.YamlDriverParser
import kotlinx.coroutines.test.runTest
import org.junit.Test

class YamlDriverExecutorTest {
    private val driver = YamlDriverParser.parse(
        """
        package: com.example.app
        display_name: Example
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
        """.trimIndent(),
    )

    @Test fun `executes the step sequence with param substitution`() = runTest {
        val fake = FakeAccessibilityController()
        val action = driver.actions.single()
        val result = YamlDriverExecutor(fake).execute(driver.pkg, action, mapOf("query" to "dosa"))
        assertThat(result).isInstanceOf(ActionResult.Success::class.java)
        // The meaningful calls appear in order (findNode lookups interleave and are ignored).
        assertThat(fake.calls).containsAtLeast(
            "launchApp:com.example.app",
            "setText:search_input=dosa",
            "click:Search",
        ).inOrder()
    }

    @Test fun `returns RequiresManual on a secure surface`() = runTest {
        val fake = FakeAccessibilityController(secure = true)
        val result = YamlDriverExecutor(fake).execute(driver.pkg, driver.actions.single(), mapOf("query" to "x"))
        assertThat(result).isInstanceOf(ActionResult.RequiresManual::class.java)
    }

    @Test fun `returns Failure when a required node is missing`() = runTest {
        val fake = FakeAccessibilityController(nodesPresent = false)
        val result = YamlDriverExecutor(fake).execute(driver.pkg, driver.actions.single(), mapOf("query" to "x"))
        assertThat(result).isInstanceOf(ActionResult.Failure::class.java)
    }
}
