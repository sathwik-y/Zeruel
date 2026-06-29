package dev.sathwiky.zeruel.feature.mcp.server

import dev.sathwiky.zeruel.feature.mcp.auth.ApiKeyAuthenticator
import dev.sathwiky.zeruel.feature.mcp.auth.AuthResult
import dev.sathwiky.zeruel.feature.mcp.protocol.McpCodec
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.call
import io.ktor.server.cio.CIO
import io.ktor.server.engine.ApplicationEngine
import io.ktor.server.engine.embeddedServer
import io.ktor.server.request.receiveText
import io.ktor.server.response.respondText
import io.ktor.server.response.respondTextWriter
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing

/** Device-only Ktor transport for the MCP server: POST /rpc (JSON-RPC) + GET /sse (keep-alive). */
class KtorMcpServer(
    private val dispatcher: McpDispatcher,
    private val authenticator: ApiKeyAuthenticator,
    private val port: Int = 8765,
) {
    private var engine: ApplicationEngine? = null

    fun start() {
        engine = embeddedServer(CIO, port = port) {
            routing {
                post("/rpc") {
                    val auth = authenticator.authenticate(call.request.headers["X-API-Key"])
                    if (auth !is AuthResult.Authorized) {
                        call.respondText("Unauthorized", status = HttpStatusCode.Unauthorized)
                        return@post
                    }
                    val body = call.receiveText()
                    val request = runCatching { McpCodec.decodeRequest(body) }.getOrNull()
                    if (request == null) {
                        call.respondText("Bad Request", status = HttpStatusCode.BadRequest)
                        return@post
                    }
                    val response = dispatcher.handle(request, auth.clientName)
                    call.respondText(McpCodec.encodeResponse(response), ContentType.Application.Json)
                }
                get("/sse") {
                    call.respondTextWriter(contentType = ContentType.Text.EventStream) {
                        write(": zeruel mcp connected\n\n")
                        flush()
                    }
                }
            }
        }.also { it.start(wait = false) }
    }

    fun stop() {
        engine?.stop(500, 1000)
        engine = null
    }
}
