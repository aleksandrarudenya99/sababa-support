package dev.sababa.core

import dev.sababa.core.mcp.createSababaMcpServer
import dev.sababa.core.tools.SababaTools
import io.ktor.server.application.call
import io.ktor.server.cio.CIO
import io.ktor.server.engine.embeddedServer
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.modelcontextprotocol.kotlin.sdk.server.mcp

/**
 * Starts the Sababa Core MCP server over HTTP + SSE.
 * Clients (the Next.js planner, Claude Desktop, Cursor, a partner's backend) connect to `/sse`.
 * The server holds no secrets: demo data is bundled, real providers would read
 * their keys from AWS Secrets Manager the same way the web app does.
 */
fun main() {
    val port = System.getenv("PORT")?.toIntOrNull() ?: 8081
    val tools = SababaTools.demo()

    embeddedServer(CIO, host = "0.0.0.0", port = port) {
        mcp { createSababaMcpServer(tools) }
        routing {
            get("/health") { call.respondText("ok") }
        }
    }.start(wait = true)
}
