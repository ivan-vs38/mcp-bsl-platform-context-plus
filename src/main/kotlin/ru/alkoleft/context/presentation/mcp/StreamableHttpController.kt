package ru.alkoleft.context.presentation.mcp

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import org.slf4j.LoggerFactory
import org.springframework.ai.tool.ToolCallbackProvider
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Profile
import org.springframework.http.HttpHeaders
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import reactor.core.publisher.Mono
import reactor.core.scheduler.Schedulers

/** Stateless Streamable HTTP. JSON responses only, no server-initiated streams. */
@Profile("streamable-http")
@RestController
class StreamableHttpController(
    provider: ToolCallbackProvider,
    private val mapper: ObjectMapper,
    @Value("\${spring.ai.mcp.server.name}") name: String,
    @Value("\${spring.ai.mcp.server.version}") version: String,
    @Value("\${spring.ai.mcp.server.instructions}") private val instructions: String,
) {
    private val log = LoggerFactory.getLogger(javaClass)
    private val versions = listOf("2025-11-25", "2025-06-18", "2025-03-26")
    private val serverInfo = mapOf("name" to name, "version" to version)
    private val tools = provider.toolCallbacks.associateBy { it.toolDefinition.name() }
    private val catalog = tools.values.map {
        val def = it.toolDefinition
        mapOf("name" to def.name(), "description" to def.description(), "inputSchema" to mapper.readTree(def.inputSchema()))
    }

    @PostMapping("/mcp", consumes = ["application/json"], produces = ["application/json"])
    fun post(@RequestHeader headers: HttpHeaders, @RequestBody body: ByteArray): Mono<ResponseEntity<Any>> {
        // Local non-browser clients only. Never accept cross-origin browser requests.
        if (headers.containsKey(HttpHeaders.ORIGIN)) return Mono.just(ResponseEntity.status(403).build())
        val protocol = headers.getFirst("MCP-Protocol-Version")
        if (protocol != null && protocol !in versions) return Mono.just(ResponseEntity.badRequest().build())
        // HBK loading and tool callbacks are synchronous and must stay off the Netty event loop.
        return Mono.fromCallable { dispatch(body) }.subscribeOn(Schedulers.boundedElastic())
    }

    private fun dispatch(body: ByteArray): ResponseEntity<Any> {
        val request = try {
            mapper.readTree(body)
        } catch (_: com.fasterxml.jackson.core.JsonProcessingException) {
            return error(null, -32700, "Parse error", 400)
        }
        val id = request.get("id")
        if (!request.isObject || request.path("jsonrpc").asText() != "2.0" ||
            (id != null && !id.isIntegralNumber && !id.isTextual)
        ) return error(null, -32600, "Invalid Request", 400)
        if (!request.path("method").isTextual) {
            if (id != null && (request.has("result") xor request.has("error"))) return ResponseEntity.accepted().build()
            return error(id, -32600, "Invalid Request", 400)
        }
        if (id == null) return ResponseEntity.accepted().build()
        val params = request.path("params")
        if (!params.isMissingNode && !params.isObject) return error(id, -32602, "Invalid params")
        val result: Any = when (request["method"].asText()) {
            "initialize" -> {
                val requested = params.path("protocolVersion")
                if (!requested.isTextual || !params.path("clientInfo").isObject || !params.path("capabilities").isObject)
                    return error(id, -32602, "Invalid initialize params")
                mapOf(
                    "protocolVersion" to (requested.asText().takeIf { it in versions } ?: versions.first()),
                    "capabilities" to mapOf("tools" to mapOf("listChanged" to false)),
                    "serverInfo" to serverInfo,
                    "instructions" to instructions,
                )
            }
            "ping" -> emptyMap<String, Any>()
            "tools/list" -> mapOf("tools" to catalog)
            "tools/call" -> {
                val tool = tools[params.path("name").asText()] ?: return error(id, -32602, "Unknown tool")
                val arguments = params.get("arguments") ?: mapper.createObjectNode()
                if (!arguments.isObject) return error(id, -32602, "Invalid arguments")
                try {
                    content(tool.call(arguments.toString()), false)
                } catch (e: Exception) {
                    log.warn("MCP tool {} failed: {}", tool.toolDefinition.name(), e.javaClass.simpleName)
                    content("Tool execution failed. Check the arguments and server log.", true)
                }
            }
            else -> return error(id, -32601, "Method not found")
        }
        return ResponseEntity.ok(mapOf("jsonrpc" to "2.0", "id" to id, "result" to result))
    }

    private fun content(text: String, failed: Boolean) =
        mapOf("content" to listOf(mapOf("type" to "text", "text" to text)), "isError" to failed)

    private fun error(id: JsonNode?, code: Int, message: String, status: Int = 200): ResponseEntity<Any> =
        ResponseEntity.status(status).body(
            mapOf("jsonrpc" to "2.0", "id" to id, "error" to mapOf("code" to code, "message" to message)),
        )
}
