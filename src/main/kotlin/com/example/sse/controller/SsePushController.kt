package com.example.sse.controller

import com.example.sse.properties.SsePushProperties
import com.example.sse.service.SseConnectionManager
import io.github.oshai.kotlinlogging.KotlinLogging
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.MediaType
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import java.util.*

private val logger = KotlinLogging.logger {}

/**
 * REST controller for SSE connections.
 * 
 * Provides endpoint for clients to establish SSE connections with support for
 * connection initialization, heartbeat, and custom metadata.
 */
@RestController
class SsePushController(
    private val connectionManager: SseConnectionManager,
    private val properties: SsePushProperties
) {
    
    /**
     * Establishes an SSE connection for the client.
     * 
     * @param connectionId Optional connection identifier (generated if not provided)
     * @param request The HTTP servlet request for extracting metadata
     * @return SseEmitter for the connection
     */
    @GetMapping("\${sse.push.endpoint.path:/sse/events}", produces = [MediaType.TEXT_EVENT_STREAM_VALUE])
    fun connect(
        @RequestParam(required = false) connectionId: String?,
        request: HttpServletRequest
    ): SseEmitter {
        val actualConnectionId = connectionId ?: generateConnectionId()
        
        logger.info { "SSE connection request: $actualConnectionId from ${request.remoteAddr}" }
        
        val emitter = SseEmitter(properties.timeout.connection.toMillis())
        
        val metadata = extractMetadata(request)
        
        val registered = connectionManager.register(actualConnectionId, emitter, metadata)
        
        if (!registered) {
            logger.warn { "Failed to register SSE connection: $actualConnectionId" }
            emitter.completeWithError(
                IllegalStateException("Failed to register connection - connection may already exist or max connections reached")
            )
            return emitter
        }
        
        try {
            emitter.send(
                SseEmitter.event()
                    .name("connected")
                    .data(mapOf(
                        "connectionId" to actualConnectionId,
                        "timestamp" to System.currentTimeMillis()
                    ))
            )
        } catch (e: Exception) {
            logger.error(e) { "Failed to send initial connection event to $actualConnectionId" }
            connectionManager.unregister(actualConnectionId)
            emitter.completeWithError(e)
        }
        
        properties.endpoint.customHeaders.forEach { (name, value) ->
            try {
                emitter.send(
                    SseEmitter.event()
                        .comment("$name: $value")
                )
            } catch (e: Exception) {
                logger.debug(e) { "Failed to send custom header as comment" }
            }
        }
        
        logger.info { "SSE connection established: $actualConnectionId" }
        
        return emitter
    }
    
    private fun generateConnectionId(): String {
        return "sse-${UUID.randomUUID()}"
    }
    
    private fun extractMetadata(request: HttpServletRequest): Map<String, Any> {
        val metadata = mutableMapOf<String, Any>()
        
        metadata["remoteAddr"] = request.remoteAddr ?: "unknown"
        metadata["remoteHost"] = request.remoteHost ?: "unknown"
        metadata["userAgent"] = request.getHeader("User-Agent") ?: "unknown"
        
        val queryParams = request.parameterMap
            .filter { (key, _) -> key != "connectionId" }
            .mapValues { (_, values) -> values.firstOrNull() ?: "" }
        
        if (queryParams.isNotEmpty()) {
            metadata["queryParams"] = queryParams
        }
        
        if (properties.jwt.enabled) {
            extractJwtMetadata(request)?.let { jwtData ->
                metadata["jwt"] = jwtData
            }
        }
        
        return metadata
    }
    
    private fun extractJwtMetadata(request: HttpServletRequest): Map<String, Any>? {
        val token = when (properties.jwt.extractionStrategy) {
            "header" -> {
                val header = request.getHeader(properties.jwt.headerName)
                header?.removePrefix("Bearer ")?.trim()
            }
            "query" -> {
                request.getParameter(properties.jwt.queryParamName)
            }
            "cookie" -> {
                request.cookies?.find { it.name == properties.jwt.cookieName }?.value
            }
            else -> null
        }
        
        if (token.isNullOrBlank()) {
            return null
        }
        
        return mapOf(
            "token" to token,
            "extractedFrom" to properties.jwt.extractionStrategy
        )
    }
}
