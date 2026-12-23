package ru.alkoleft.context.presentation.mcp

import com.fasterxml.jackson.databind.ObjectMapper
import org.junit.jupiter.api.Test
import org.springframework.ai.tool.annotation.Tool
import org.springframework.ai.tool.method.MethodToolCallbackProvider
import org.springframework.http.MediaType
import org.springframework.test.web.reactive.server.WebTestClient

class StreamableHttpControllerTest {
    class Sample {
        @Tool(description = "Echo the input")
        fun echo(value: String) = value
    }

    private val provider = MethodToolCallbackProvider.builder().toolObjects(Sample()).build()
    private val client = WebTestClient.bindToController(
        StreamableHttpController(provider, ObjectMapper(), "Test", "1", "Local"),
    ).build()

    private fun post(json: String, vararg headers: Pair<String, String>) =
        client.post().uri("/mcp").contentType(MediaType.APPLICATION_JSON)
            .accept(MediaType.APPLICATION_JSON, MediaType.TEXT_EVENT_STREAM)
            .headers { h -> headers.forEach { (k, v) -> h.set(k, v) } }
            .bodyValue(json).exchange()

    @Test
    fun handshakeAndDiscovery() {
        post("""{"jsonrpc":"2.0","id":"a","method":"initialize","params":{"protocolVersion":"2025-06-18","clientInfo":{"name":"client","version":"1"},"capabilities":{}}}""")
            .expectStatus().isOk.expectHeader().doesNotExist("Mcp-Session-Id")
            .expectBody().jsonPath("$.id").isEqualTo("a")
            .jsonPath("$.result.protocolVersion").isEqualTo("2025-06-18")
            .jsonPath("$.result.capabilities.tools.listChanged").isEqualTo(false)
        post("""{"jsonrpc":"2.0","method":"notifications/initialized"}""")
            .expectStatus().isAccepted.expectBody().isEmpty
        post("""{"jsonrpc":"2.0","method":"tools/list","id":2}""")
            .expectStatus().isOk.expectBody().jsonPath("$.result.tools[0].name").isEqualTo("echo")
        post("""{"jsonrpc":"2.0","method":"tools/call","id":3,"params":{"name":"echo","arguments":{"value":"тест"}}}""")
            .expectStatus().isOk.expectBody().jsonPath("$.result.isError").isEqualTo(false)
            .jsonPath("$.result.content[0].text").isEqualTo("\"тест\"")
    }

    @Test
    fun rejectInvalidRequests() {
        client.get().uri("/mcp").exchange().expectStatus().isEqualTo(405)
        post("{}", "Origin" to "https://example.org").expectStatus().isForbidden
        post("{}", "MCP-Protocol-Version" to "unknown").expectStatus().isBadRequest
        post("{").expectStatus().isBadRequest.expectBody().jsonPath("$.error.code").isEqualTo(-32700)
        post("[]").expectStatus().isBadRequest.expectBody().jsonPath("$.error.code").isEqualTo(-32600)
        post("""{"jsonrpc":"2.0","id":0,"method":"unknown"}""")
            .expectBody().jsonPath("$.error.code").isEqualTo(-32601)
        post("""{"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":"unknown"}}""")
            .expectBody().jsonPath("$.error.code").isEqualTo(-32602)
    }
}
