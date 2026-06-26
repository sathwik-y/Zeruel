package dev.sathwik.atlas.feature.mcp.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.sathwik.atlas.core.common.AtlasClock
import dev.sathwik.atlas.core.data.dao.McpClientDao
import dev.sathwik.atlas.feature.mcp.auth.ApiKeyAuthenticator
import dev.sathwik.atlas.feature.mcp.server.KtorMcpServer
import dev.sathwik.atlas.feature.mcp.server.McpDispatcher
import dev.sathwik.atlas.feature.mcp.tool.ActivityPort
import dev.sathwik.atlas.feature.mcp.tool.ExecuteSkillTool
import dev.sathwik.atlas.feature.mcp.tool.ListSkillsTool
import dev.sathwik.atlas.feature.mcp.tool.McpAuditPort
import dev.sathwik.atlas.feature.mcp.tool.McpTool
import dev.sathwik.atlas.feature.mcp.tool.MemoryQueryPort
import dev.sathwik.atlas.feature.mcp.tool.QueryMemoryTool
import dev.sathwik.atlas.feature.mcp.tool.ReadScreenTool
import dev.sathwik.atlas.feature.mcp.tool.RecentActivityTool
import dev.sathwik.atlas.feature.mcp.tool.ScreenReaderPort
import dev.sathwik.atlas.feature.mcp.tool.SkillCatalogPort
import dev.sathwik.atlas.feature.mcp.tool.SkillExecutionPort
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object McpModule {
    @Provides @Singleton
    fun authenticator(dao: McpClientDao, clock: AtlasClock) = ApiKeyAuthenticator(dao, clock)

    @Provides @Singleton
    fun tools(
        memory: MemoryQueryPort,
        skills: SkillCatalogPort,
        activity: ActivityPort,
        screen: ScreenReaderPort,
        exec: SkillExecutionPort,
    ): List<McpTool> = listOf(
        QueryMemoryTool(memory),
        ListSkillsTool(skills),
        RecentActivityTool(activity),
        ReadScreenTool(screen),
        ExecuteSkillTool(exec),
    )

    @Provides @Singleton
    fun dispatcher(tools: List<McpTool>, audit: McpAuditPort) = McpDispatcher(tools, audit)

    @Provides @Singleton
    fun server(dispatcher: McpDispatcher, authenticator: ApiKeyAuthenticator) =
        KtorMcpServer(dispatcher, authenticator)
}
