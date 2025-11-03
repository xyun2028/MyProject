package com.example.sse.service

import com.example.sse.properties.SsePushProperties
import com.fasterxml.jackson.databind.ObjectMapper
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.*
import org.slf4j.MDC
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import java.io.IOException
import kotlin.coroutines.CoroutineContext

private val logger = KotlinLogging.logger {}

/**
 * Default implementation of SseMessageService using coroutines.
 * 
 * Dispatches events to local connections with pluggable serialization,
 * backpressure management, timeout handling, and structured logging with MDC support.
 */
class DefaultSseMessageService(
    private val connectionManager: SseConnectionManager,
    private val properties: SsePushProperties,
    private val objectMapper: ObjectMapper,
    private val messageDispatcher: CoroutineDispatcher
) : SseMessageService {
    
    override suspend fun sendToConnection(connectionId: String, event: String, data: Any): Boolean {
        return withMdcContext(mapOf("connectionId" to connectionId, "event" to event)) {
            try {
                val emitter = connectionManager.getEmitter(connectionId)
                if (emitter == null) {
                    logger.debug { "Connection $connectionId not found" }
                    return@withMdcContext false
                }
                
                sendWithTimeout(emitter, event, data, connectionId)
            } catch (e: Exception) {
                logger.warn(e) { "Failed to send message to connection $connectionId" }
                false
            }
        }
    }
    
    override suspend fun sendToConnections(
        connectionIds: Collection<String>,
        event: String,
        data: Any
    ): Map<String, Boolean> {
        return withMdcContext(mapOf("event" to event, "targetCount" to connectionIds.size.toString())) {
            val results = connectionIds.map { connectionId ->
                async(messageDispatcher) {
                    connectionId to sendToConnection(connectionId, event, data)
                }
            }.awaitAll()
            
            val resultMap = results.toMap()
            val successCount = resultMap.values.count { it }
            logger.debug { "Sent to ${connectionIds.size} connections: $successCount successful, ${connectionIds.size - successCount} failed" }
            
            resultMap
        }
    }
    
    override suspend fun broadcast(event: String, data: Any): Int {
        return withMdcContext(mapOf("event" to event, "broadcast" to "true")) {
            val connectionIds = connectionManager.getActiveConnectionIds()
            if (connectionIds.isEmpty()) {
                logger.debug { "No active connections for broadcast" }
                return@withMdcContext 0
            }
            
            logger.info { "Broadcasting event '$event' to ${connectionIds.size} connections" }
            
            val results = sendToConnections(connectionIds, event, data)
            val successCount = results.values.count { it }
            
            logger.info { "Broadcast complete: $successCount/${connectionIds.size} successful" }
            successCount
        }
    }
    
    override suspend fun sendToMatching(
        predicate: (Map<String, Any>) -> Boolean,
        event: String,
        data: Any
    ): Int {
        return withMdcContext(mapOf("event" to event, "targeted" to "true")) {
            val matchingConnectionIds = connectionManager.getActiveConnectionIds().filter { connectionId ->
                val metadata = connectionManager.getMetadata(connectionId)
                metadata != null && predicate(metadata)
            }
            
            if (matchingConnectionIds.isEmpty()) {
                logger.debug { "No connections matched predicate" }
                return@withMdcContext 0
            }
            
            logger.info { "Sending event '$event' to ${matchingConnectionIds.size} matching connections" }
            
            val results = sendToConnections(matchingConnectionIds, event, data)
            val successCount = results.values.count { it }
            
            logger.info { "Targeted send complete: $successCount/${matchingConnectionIds.size} successful" }
            successCount
        }
    }
    
    private suspend fun sendWithTimeout(
        emitter: SseEmitter,
        event: String,
        data: Any,
        connectionId: String
    ): Boolean {
        return withTimeout(properties.timeout.sendMessage.toMillis()) {
            withContext(Dispatchers.IO) {
                try {
                    val serializedData = serializeData(data)
                    val sseEvent = SseEmitter.event()
                        .name(event)
                        .data(serializedData)
                    
                    emitter.send(sseEvent)
                    logger.trace { "Message sent to $connectionId: event=$event" }
                    true
                } catch (e: IOException) {
                    logger.debug(e) { "IO error sending to $connectionId" }
                    connectionManager.unregister(connectionId)
                    false
                } catch (e: Exception) {
                    logger.warn(e) { "Unexpected error sending to $connectionId" }
                    false
                }
            }
        }
    }
    
    private fun serializeData(data: Any): String {
        return when (data) {
            is String -> data
            is Number -> data.toString()
            is Boolean -> data.toString()
            else -> objectMapper.writeValueAsString(data)
        }
    }
    
    private suspend fun <T> withMdcContext(
        contextMap: Map<String, String>,
        block: suspend CoroutineScope.() -> T
    ): T = coroutineScope {
        val mdcContext = contextMap.entries.fold(coroutineContext) { context, entry ->
            context + MDCContext(entry.key to entry.value)
        }
        withContext(mdcContext, block)
    }
    
    private class MDCContext(
        private val contextPair: Pair<String, String>
    ) : ThreadContextElement<String?> {
        
        companion object Key : CoroutineContext.Key<MDCContext>
        
        override val key: CoroutineContext.Key<MDCContext>
            get() = Key
        
        override fun updateThreadContext(context: CoroutineContext): String? {
            val oldValue = MDC.get(contextPair.first)
            MDC.put(contextPair.first, contextPair.second)
            return oldValue
        }
        
        override fun restoreThreadContext(context: CoroutineContext, oldState: String?) {
            if (oldState != null) {
                MDC.put(contextPair.first, oldState)
            } else {
                MDC.remove(contextPair.first)
            }
        }
    }
}
