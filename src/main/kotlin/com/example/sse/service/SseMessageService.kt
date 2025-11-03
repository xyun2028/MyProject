package com.example.sse.service

/**
 * Service for dispatching SSE messages to connected clients.
 * 
 * Provides coroutine-based message dispatch with pluggable serialization,
 * backpressure management, timeout handling, and structured logging.
 */
interface SseMessageService {
    
    /**
     * Send a message to a specific connection.
     * 
     * @param connectionId The target connection identifier
     * @param event The event name
     * @param data The event data (will be serialized)
     * @return true if sent successfully, false otherwise
     */
    suspend fun sendToConnection(connectionId: String, event: String, data: Any): Boolean
    
    /**
     * Send a message to multiple connections.
     * 
     * @param connectionIds The target connection identifiers
     * @param event The event name
     * @param data The event data (will be serialized)
     * @return Map of connection IDs to success status
     */
    suspend fun sendToConnections(connectionIds: Collection<String>, event: String, data: Any): Map<String, Boolean>
    
    /**
     * Broadcast a message to all active connections.
     * 
     * @param event The event name
     * @param data The event data (will be serialized)
     * @return Number of successful sends
     */
    suspend fun broadcast(event: String, data: Any): Int
    
    /**
     * Send a message to connections matching a predicate based on metadata.
     * 
     * @param predicate Function to filter connections by metadata
     * @param event The event name
     * @param data The event data (will be serialized)
     * @return Number of successful sends
     */
    suspend fun sendToMatching(predicate: (Map<String, Any>) -> Boolean, event: String, data: Any): Int
}
