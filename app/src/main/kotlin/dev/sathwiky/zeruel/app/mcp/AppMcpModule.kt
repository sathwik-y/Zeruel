package dev.sathwiky.zeruel.app.mcp

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.sathwiky.zeruel.feature.mcp.tool.ActivityPort
import dev.sathwiky.zeruel.feature.mcp.tool.McpAuditPort
import dev.sathwiky.zeruel.feature.mcp.tool.MemoryQueryPort
import dev.sathwiky.zeruel.feature.mcp.tool.ScreenReaderPort
import dev.sathwiky.zeruel.feature.mcp.tool.SkillCatalogPort
import dev.sathwiky.zeruel.feature.mcp.tool.SkillExecutionPort
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AppMcpModule {
    @Binds @Singleton abstract fun memory(a: MemoryQueryAdapter): MemoryQueryPort
    @Binds @Singleton abstract fun skills(a: SkillCatalogAdapter): SkillCatalogPort
    @Binds @Singleton abstract fun activity(a: ActivityAdapter): ActivityPort
    @Binds @Singleton abstract fun screen(a: ScreenReaderAdapter): ScreenReaderPort
    @Binds @Singleton abstract fun exec(a: ExecuteSkillAdapter): SkillExecutionPort
    @Binds @Singleton abstract fun audit(a: McpAuditAdapter): McpAuditPort
}
