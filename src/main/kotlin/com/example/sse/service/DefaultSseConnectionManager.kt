package com.example.sse.service

import com.example.sse.properties.SsePushProperties
import io.github.oshai.kotlinlogging.KotlinLogging
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

private val logger = KotlinLogging.logger {}

/**
 * Default implementation of SseConnectionManager.
 * 
 * Manages SSE emitter instances in a thread-safe registry with support for
 * heartbeat scheduling, disconnect callbacks, and graceful shutdown.
 */
class DefaultSseConnectionManager(
    private val properties: SsePushProperties,
    private val heartbeatScheduler: ScheduledExecutorService
) : SseConnectionManager {
    
    private data class ConnectionEntry(
        val emitter: SseEmitter,
        val metadata: Map<String, Any>,
        val registeredAt: Long = System.currentTimeMillis()
    )
    
    private val connections = ConcurrentHashMap<String, ConnectionEntry>()
    private val isShutdown = AtomicBoolean(false)
    
    init {
        if (properties.heartbeat.enabled) {
            scheduleHeartbeat()
        }
    }
    
    override fun register(connectionId: String, emitter: SseEmitter, metadata: Map<String, Any>): Boolean {
        if (isShutdown.get()) {
            logger.warn { "Cannot register connection $connectionId: manager is shutdown" }
            return false
        }
        
        if (connections.size >= properties.scaling.maxConnections) {
            logger.warn { "Cannot register connection $connectionId: max connections (${properties.scaling.maxConnections}) reached" }
            return false
        }
        
        if (connections.containsKey(connectionId)) {
            logger.warn { "Connection $connectionId already exists" }
            return false
        }
        
        val entry = ConnectionEntry(emitter, metadata)
        connections[connectionId] = entry
        
        emitter.onCompletion {
            handleDisconnect(connectionId, "completed")
        }
        
        emitter.onTimeout {
            handleDisconnect(connectionId, "timeout")
        }
        
        emitter.onError { throwable ->
            logger.warn(throwable) { "Error on SSE connection $connectionId" }
            handleDisconnect(connectionId, "error")
        }
        
        logger.info { "Registered SSE connection: $connectionId (total: ${connections.size})" }
        return true
    }
    
    override fun unregister(connectionId: String): Boolean {
        val entry = connections.remove(connectionId)
        if (entry != null) {
            try {
                entry.emitter.complete()
            } catch (e: Exception) {
                logger.debug(e) { "Error completing emitter for $connectionId" }
            }
            logger.info { "Unregistered SSE connection: $connectionId (remaining: ${connections.size})" }
            return true
        }
        return false
    }
    
    override fun getEmitter(connectionId: String): SseEmitter? {
        return connections[connectionId]?.emitter
    }
    
    override fun getMetadata(connectionId: String): Map<String, Any>? {
        return connections[connectionId]?.metadata
    }
    
    override fun getActiveConnectionIds(): Set<String> {
        return connections.keys.toSet()
    }
    
    override fun getConnectionCount(): Int {
        return connections.size
    }
    
    override fun hasConnection(connectionId: String): Boolean {
        return connections.containsKey(connectionId)
    }
    
    override fun shutdown() {
        if (!isShutdown.compareAndSet(false, true)) {
            logger.warn { "Connection manager already shutdown" }
            return
        }
        
        logger.info { "Shutting down SSE connection manager with ${connections.size} active connections" }
        
        val connectionIds = connections.keys.toList()
        connectionIds.forEach { connectionId ->
            try {
                unregister(connectionId)
            } catch (e: Exception) {
                logger.error(e) { "Error unregistering connection $connectionId during shutdown" }
            }
        }
        
        try {
            heartbeatScheduler.shutdown()
            if (!heartbeatScheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                heartbeatScheduler.shutdownNow()
            }
        } catch (e: InterruptedException) {
            heartbeatScheduler.shutdownNow()
            Thread.currentThread().interrupt()
        }
        
        logger.info { "SSE connection manager shutdown complete" }
    }
    
    private fun handleDisconnect(connectionId: String, reason: String) {
        connections.remove(connectionId)
        logger.info { "SSE connection $connectionId disconnected: $reason (remaining: ${connections.size})" }
    }
    
    private fun scheduleHeartbeat() {
        val intervalMillis = properties.heartbeat.interval.toMillis()
        heartbeatScheduler.scheduleAtFixedRate(
            {
                try {
                    sendHeartbeat()
                } catch (e: Exception) {
                    logger.error(e) { "Error sending heartbeat" }
                }
            },
            intervalMillis,
            intervalMillis,
            TimeUnit.MILLISECONDS
        )
        logger.info { "Heartbeat scheduled with interval: ${properties.heartbeat.interval}" }
    }
    
    private fun sendHeartbeat() {
        if (connections.isEmpty()) {
            return
        }
        
        val heartbeatEvent = SseEmitter.event()
            .name(properties.heartbeat.eventName)
            .data(properties.heartbeat.payload)
        
        val connectionIds = connections.keys.toList()
        var successCount = 0
        var errorCount = 0
        
        connectionIds.forEach { connectionId ->
            try {
                val entry = connections[connectionId]
                entry?.emitter?.send(heartbeatEvent)
                successCount++
            } catch (e: Exception) {
                errorCount++
                logger.debug(e) { "Failed to send heartbeat to $connectionId" }
                handleDisconnect(connectionId, "heartbeat-failed")
            }
        }
        
        if (errorCount > 0) {
            logger.debug { "Heartbeat sent: $successCount successful, $errorCount failed" }
        } else {
            logger.trace { "Heartbeat sent to $successCount connections" }
        }
    }
}
