package com.example.sse.service

import org.springframework.web.servlet.mvc.method.annotation.SseEmitter

/**
 * Manages SSE connections and emitter lifecycle.
 * 
 * Provides thread-safe registration and management of SSE emitters, including
 * disconnect callbacks, heartbeat scheduling, and graceful shutdown capabilities.
 */
interface SseConnectionManager {
    
    /**
     * Register a new SSE connection.
     * 
     * @param connectionId Unique identifier for the connection
     * @param emitter The SseEmitter instance
     * @param metadata Optional metadata associated with the connection
     * @return true if registered successfully, false if already exists or max connections reached
     */
    fun register(connectionId: String, emitter: SseEmitter, metadata: Map<String, Any> = emptyMap()): Boolean
    
    /**
     * Unregister an SSE connection.
     * 
     * @param connectionId The connection identifier
     * @return true if unregistered successfully, false if not found
     */
    fun unregister(connectionId: String): Boolean
    
    /**
     * Get an emitter by connection ID.
     * 
     * @param connectionId The connection identifier
     * @return The SseEmitter if found, null otherwise
     */
    fun getEmitter(connectionId: String): SseEmitter?
    
    /**
     * Get metadata for a connection.
     * 
     * @param connectionId The connection identifier
     * @return The metadata map if found, null otherwise
     */
    fun getMetadata(connectionId: String): Map<String, Any>?
    
    /**
     * Get all active connection IDs.
     * 
     * @return Set of all active connection identifiers
     */
    fun getActiveConnectionIds(): Set<String>
    
    /**
     * Get the count of active connections.
     * 
     * @return Number of active connections
     */
    fun getConnectionCount(): Int
    
    /**
     * Check if a connection exists.
     * 
     * @param connectionId The connection identifier
     * @return true if the connection exists, false otherwise
     */
    fun hasConnection(connectionId: String): Boolean
    
    /**
     * Shutdown the connection manager gracefully.
     * Completes all active emitters and cleans up resources.
     */
    fun shutdown()
}
