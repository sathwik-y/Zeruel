package dev.sathwiky.zeruel.feature.reasoning

import com.google.common.truth.Truth.assertThat
import dev.sathwiky.zeruel.feature.reasoning.catalog.ActionInfo
import dev.sathwiky.zeruel.feature.reasoning.catalog.SkillInfo
import dev.sathwiky.zeruel.feature.reasoning.prompt.PromptBuilder
import org.junit.Test

class PromptBuilderTest {
    @Test fun `prompt lists skills and the user request`() {
        val catalog = listOf(
            SkillInfo("whatsapp", "WhatsApp", listOf(ActionInfo("send_message", listOf("to", "text")))),
        )
        val prompt = PromptBuilder.build("send mom hi", catalog, memorySnippets = listOf("Mom = +91..."))
        assertThat(prompt).contains("whatsapp")
        assertThat(prompt).contains("send_message")
        assertThat(prompt).contains("send mom hi")
        assertThat(prompt).contains("JSON")
        assertThat(prompt).contains("Mom = +91...")
    }
}
