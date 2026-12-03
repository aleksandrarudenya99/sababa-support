package dev.sababa.core.mcp

import dev.sababa.core.tools.SababaTools
import io.modelcontextprotocol.kotlin.sdk.CallToolResult
import io.modelcontextprotocol.kotlin.sdk.Implementation
import io.modelcontextprotocol.kotlin.sdk.ServerCapabilities
import io.modelcontextprotocol.kotlin.sdk.TextContent
import io.modelcontextprotocol.kotlin.sdk.Tool
import io.modelcontextprotocol.kotlin.sdk.server.Server
import io.modelcontextprotocol.kotlin.sdk.server.ServerOptions

/**
 * Thin adapter: exposes [SababaTools] over MCP. All business logic lives in the
 * SDK-free `domain` and `tools` packages, so SDK upgrades only touch this file.
 */
fun createSababaMcpServer(tools: SababaTools): Server {
    val server = Server(
        Implementation(name = "sababa-core", version = "0.1.0"),
        ServerOptions(
            capabilities = ServerCapabilities(tools = ServerCapabilities.Tools(listChanged = false)),
        ),
    )

    tools.definitions.forEach { def ->
        server.addTool(
            name = def.name,
            description = def.description,
            inputSchema = Tool.Input(properties = def.properties, required = def.required),
        ) { request ->
            val output = tools.call(def.name, request.arguments)
            CallToolResult(content = listOf(TextContent(output.text)), isError = output.isError)
        }
    }

    return server
}
