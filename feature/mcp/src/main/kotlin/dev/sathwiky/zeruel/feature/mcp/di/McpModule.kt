package dev.sathwiky.zeruel.feature.mcp.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.sathwiky.zeruel.core.common.ZeruelClock
import dev.sathwiky.zeruel.core.data.dao.McpClientDao
import dev.sathwiky.zeruel.feature.mcp.auth.ApiKeyAuthenticator
import dev.sathwiky.zeruel.feature.mcp.server.KtorMcpServer
import dev.sathwiky.zeruel.feature.mcp.server.McpDispatcher
import dev.sathwiky.zeruel.feature.mcp.tool.ActivityPort
import dev.sathwiky.zeruel.feature.mcp.tool.ExecuteSkillTool
import dev.sathwiky.zeruel.feature.mcp.tool.ListSkillsTool
import dev.sathwiky.zeruel.feature.mcp.tool.McpAuditPort
import dev.sathwiky.zeruel.feature.mcp.tool.McpTool
import dev.sathwiky.zeruel.feature.mcp.tool.MemoryQueryPort
import dev.sathwiky.zeruel.feature.mcp.tool.QueryMemoryTool
import dev.sathwiky.zeruel.feature.mcp.tool.ReadScreenTool
import dev.sathwiky.zeruel.feature.mcp.tool.RecentActivityTool
import dev.sathwiky.zeruel.feature.mcp.tool.ScreenReaderPort
import dev.sathwiky.zeruel.feature.mcp.tool.SkillCatalogPort
import dev.sathwiky.zeruel.feature.mcp.tool.SkillExecutionPort
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object McpModule {
    @Provides @Singleton
    fun authenticator(dao: McpClientDao, clock: ZeruelClock) = ApiKeyAuthenticator(dao, clock)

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
    fun dispatcher(tools: List<@JvmSuppressWildcards McpTool>, audit: McpAuditPort) =
        McpDispatcher(tools, audit)

    @Provides @Singleton
    fun server(dispatcher: McpDispatcher, authenticator: ApiKeyAuthenticator) =
        KtorMcpServer(dispatcher, authenticator)
}
