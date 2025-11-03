# MessageStore

Interface for managing offline message persistence.

## Package

`com.example.messaging.store`

## Description

`MessageStore` provides an abstraction for storing and retrieving messages for offline users. The default implementation uses Redis, but you can implement custom storage backends (database, cloud storage, etc.).

## Interface Definition

```kotlin
package com.example.messaging.store

import java.time.Duration

/**
 * Storage interface for offline messages.
 * 
 * This interface defines operations for persisting messages when users are offline
 * and retrieving them when users reconnect. Implementations should handle:
 * - Message queueing with FIFO ordering
 * - TTL-based expiration
 * - Per-user message limits
 * - Efficient batch operations
 * 
 * The default Redis implementation provides:
 * - Distributed storage across instances
 * - Atomic operations
 * - Automatic expiration
 * - High performance
 * 
 * @see RedisMessageStore
 */
interface MessageStore {
    
    /**
     * Queue a message for an offline user.
     * 
     * Messages are stored in FIFO order and will be delivered when the user
     * reconnects. If the user's queue is full (exceeds max-offline-messages),
     * the oldest message is removed.
     * 
     * @param userId The target user ID
     * @param message The message to queue
     * @param ttl Time-to-live for the message
     * @return true if message was queued, false if rejected
     * 
     * @sample queueMessageExample
     */
    fun queueMessage(userId: String, message: StoredMessage, ttl: Duration): Boolean
    
    /**
     * Retrieve all queued messages for a user.
     * 
     * This method is called when a user connects to deliver all pending messages.
     * Messages are returned in FIFO order (oldest first).
     * 
     * @param userId The user ID
     * @return List of queued messages
     * 
     * @sample getQueuedMessagesExample
     */
    fun getQueuedMessages(userId: String): List<StoredMessage>
    
    /**
     * Retrieve and remove queued messages (atomic operation).
     * 
     * This method atomically retrieves and removes messages, preventing
     * duplicate delivery in multi-instance deployments.
     * 
     * @param userId The user ID
     * @param limit Maximum number of messages to retrieve
     * @return List of queued messages (up to limit)
     */
    fun popQueuedMessages(userId: String, limit: Int = 100): List<StoredMessage>
    
    /**
     * Get the count of queued messages for a user.
     * 
     * @param userId The user ID
     * @return Number of queued messages
     */
    fun getQueuedMessageCount(userId: String): Int
    
    /**
     * Clear all queued messages for a user.
     * 
     * @param userId The user ID
     * @return Number of messages cleared
     */
    fun clearQueuedMessages(userId: String): Int
    
    /**
     * Check if a message has already been delivered (deduplication).
     * 
     * @param messageId The message ID
     * @return true if message was already delivered
     */
    fun isMessageDelivered(messageId: String): Boolean
    
    /**
     * Mark a message as delivered.
     * 
     * @param messageId The message ID
     * @param ttl How long to remember this delivery (for deduplication)
     */
    fun markMessageDelivered(messageId: String, ttl: Duration = Duration.ofDays(7))
    
    /**
     * Get total count of queued messages across all users.
     * 
     * @return Total queued message count
     */
    fun getTotalQueuedMessages(): Long
    
    /**
     * Get statistics about the message store.
     * 
     * @return Map containing statistics (total messages, users with queued messages, etc.)
     */
    fun getStatistics(): Map<String, Any>
}

/**
 * Represents a stored message with metadata.
 */
data class StoredMessage(
    /**
     * Unique message identifier.
     */
    val id: String,
    
    /**
     * Target user ID.
     */
    val userId: String,
    
    /**
     * Message destination.
     */
    val destination: String,
    
    /**
     * Serialized message payload.
     */
    val payload: ByteArray,
    
    /**
     * Message priority.
     */
    val priority: MessagePriority = MessagePriority.NORMAL,
    
    /**
     * Timestamp when message was created.
     */
    val timestamp: Long = System.currentTimeMillis(),
    
    /**
     * When the message expires.
     */
    val expiresAt: Long,
    
    /**
     * Additional metadata.
     */
    val metadata: Map<String, String> = emptyMap()
) {
    /**
     * Check if message has expired.
     */
    fun isExpired(): Boolean = System.currentTimeMillis() > expiresAt
    
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is StoredMessage) return false
        return id == other.id
    }
    
    override fun hashCode(): Int = id.hashCode()
}
```

## Default Implementation (Redis)

```kotlin
package com.example.messaging.store

import org.springframework.data.redis.core.RedisTemplate
import org.springframework.stereotype.Component
import java.time.Duration

/**
 * Redis-based message store implementation.
 * 
 * Uses Redis lists for message queues and Redis sets for delivery tracking.
 * Provides distributed storage with atomic operations.
 */
@Component
class RedisMessageStore(
    private val redisTemplate: RedisTemplate<String, ByteArray>,
    private val config: MessageStoreConfig
) : MessageStore {
    
    companion object {
        private const val QUEUE_PREFIX = "messaging:offline:"
        private const val DELIVERED_PREFIX = "messaging:delivered:"
    }
    
    override fun queueMessage(userId: String, message: StoredMessage, ttl: Duration): Boolean {
        val key = QUEUE_PREFIX + userId
        
        return try {
            redisTemplate.execute { connection ->
                // Add message to list
                connection.rPush(key.toByteArray(), serializeMessage(message))
                
                // Set expiration
                connection.expire(key.toByteArray(), ttl.seconds)
                
                // Trim to max size
                connection.lTrim(key.toByteArray(), -config.maxOfflineMessages.toLong(), -1)
            }
            true
        } catch (e: Exception) {
            logger.error("Failed to queue message for user: $userId", e)
            false
        }
    }
    
    override fun getQueuedMessages(userId: String): List<StoredMessage> {
        val key = QUEUE_PREFIX + userId
        val messages = redisTemplate.opsForList().range(key, 0, -1) ?: return emptyList()
        
        return messages.mapNotNull { deserializeMessage(it) }
            .filter { !it.isExpired() }
    }
    
    override fun popQueuedMessages(userId: String, limit: Int): List<StoredMessage> {
        val key = QUEUE_PREFIX + userId
        val messages = mutableListOf<StoredMessage>()
        
        repeat(limit) {
            val data = redisTemplate.opsForList().leftPop(key) ?: return@repeat
            val message = deserializeMessage(data)
            if (message != null && !message.isExpired()) {
                messages.add(message)
            }
        }
        
        return messages
    }
    
    override fun getQueuedMessageCount(userId: String): Int {
        val key = QUEUE_PREFIX + userId
        return redisTemplate.opsForList().size(key)?.toInt() ?: 0
    }
    
    override fun clearQueuedMessages(userId: String): Int {
        val key = QUEUE_PREFIX + userId
        val count = getQueuedMessageCount(userId)
        redisTemplate.delete(key)
        return count
    }
    
    override fun isMessageDelivered(messageId: String): Boolean {
        val key = DELIVERED_PREFIX + messageId
        return redisTemplate.hasKey(key)
    }
    
    override fun markMessageDelivered(messageId: String, ttl: Duration) {
        val key = DELIVERED_PREFIX + messageId
        redisTemplate.opsForValue().set(key, "1".toByteArray(), ttl)
    }
    
    override fun getTotalQueuedMessages(): Long {
        val pattern = "$QUEUE_PREFIX*"
        val keys = redisTemplate.keys(pattern)
        
        return keys.sumOf { key ->
            redisTemplate.opsForList().size(key) ?: 0L
        }
    }
    
    override fun getStatistics(): Map<String, Any> {
        val pattern = "$QUEUE_PREFIX*"
        val keys = redisTemplate.keys(pattern)
        
        return mapOf(
            "totalQueuedMessages" to getTotalQueuedMessages(),
            "usersWithQueuedMessages" to keys.size,
            "averageQueueSize" to if (keys.isEmpty()) 0 else getTotalQueuedMessages() / keys.size
        )
    }
}
```

## Custom Implementation Examples

### Database Message Store

```kotlin
import org.springframework.jdbc.core.JdbcTemplate

/**
 * Database-based message store using PostgreSQL.
 */
@Component
class DatabaseMessageStore(
    private val jdbcTemplate: JdbcTemplate
) : MessageStore {
    
    override fun queueMessage(userId: String, message: StoredMessage, ttl: Duration): Boolean {
        val sql = """
            INSERT INTO offline_messages (id, user_id, destination, payload, priority, expires_at)
            VALUES (?, ?, ?, ?, ?, ?)
        """
        
        return try {
            jdbcTemplate.update(
                sql,
                message.id,
                userId,
                message.destination,
                message.payload,
                message.priority.name,
                message.expiresAt
            ) > 0
        } catch (e: Exception) {
            logger.error("Failed to queue message", e)
            false
        }
    }
    
    override fun getQueuedMessages(userId: String): List<StoredMessage> {
        val sql = """
            SELECT * FROM offline_messages
            WHERE user_id = ?
            AND expires_at > ?
            ORDER BY timestamp ASC
        """
        
        return jdbcTemplate.query(sql, { rs, _ ->
            StoredMessage(
                id = rs.getString("id"),
                userId = rs.getString("user_id"),
                destination = rs.getString("destination"),
                payload = rs.getBytes("payload"),
                priority = MessagePriority.valueOf(rs.getString("priority")),
                timestamp = rs.getLong("timestamp"),
                expiresAt = rs.getLong("expires_at")
            )
        }, userId, System.currentTimeMillis())
    }
    
    override fun popQueuedMessages(userId: String, limit: Int): List<StoredMessage> {
        // Use transaction to atomically retrieve and delete
        return jdbcTemplate.execute { connection ->
            connection.autoCommit = false
            
            try {
                val selectStmt = connection.prepareStatement("""
                    SELECT * FROM offline_messages
                    WHERE user_id = ?
                    ORDER BY timestamp ASC
                    LIMIT ?
                    FOR UPDATE
                """)
                selectStmt.setString(1, userId)
                selectStmt.setInt(2, limit)
                
                val messages = mutableListOf<StoredMessage>()
                val rs = selectStmt.executeQuery()
                
                while (rs.next()) {
                    messages.add(StoredMessage(
                        id = rs.getString("id"),
                        userId = rs.getString("user_id"),
                        destination = rs.getString("destination"),
                        payload = rs.getBytes("payload"),
                        priority = MessagePriority.valueOf(rs.getString("priority")),
                        timestamp = rs.getLong("timestamp"),
                        expiresAt = rs.getLong("expires_at")
                    ))
                }
                
                if (messages.isNotEmpty()) {
                    val deleteStmt = connection.prepareStatement("""
                        DELETE FROM offline_messages
                        WHERE id IN (${messages.joinToString(",") { "?" }})
                    """)
                    messages.forEachIndexed { index, message ->
                        deleteStmt.setString(index + 1, message.id)
                    }
                    deleteStmt.executeUpdate()
                }
                
                connection.commit()
                messages
            } catch (e: Exception) {
                connection.rollback()
                throw e
            } finally {
                connection.autoCommit = true
            }
        }
    }
    
    // ... implement other methods
}
```

### Hybrid Store (Redis + Database)

```kotlin
/**
 * Hybrid message store using Redis for hot storage and database for cold storage.
 * 
 * Recent messages (< 1 hour old) stored in Redis for fast access.
 * Older messages archived to database to save Redis memory.
 */
@Component
class HybridMessageStore(
    private val redisStore: RedisMessageStore,
    private val databaseStore: DatabaseMessageStore
) : MessageStore {
    
    companion object {
        private val HOT_STORAGE_DURATION = Duration.ofHours(1)
    }
    
    override fun queueMessage(userId: String, message: StoredMessage, ttl: Duration): Boolean {
        // Always queue to Redis first (hot storage)
        return redisStore.queueMessage(userId, message, ttl)
    }
    
    override fun getQueuedMessages(userId: String): List<StoredMessage> {
        // Get messages from both stores and merge
        val hotMessages = redisStore.getQueuedMessages(userId)
        val coldMessages = databaseStore.getQueuedMessages(userId)
        
        return (hotMessages + coldMessages)
            .sortedBy { it.timestamp }
            .distinctBy { it.id }
    }
    
    // Archive old messages from Redis to database
    @Scheduled(fixedRate = 300000) // Every 5 minutes
    fun archiveOldMessages() {
        // Implementation: Move messages older than 1 hour from Redis to database
    }
}
```

## Usage Examples

### Queue Message

```kotlin
val message = StoredMessage(
    id = UUID.randomUUID().toString(),
    userId = "user123",
    destination = "/queue/notifications",
    payload = serializer.serialize(notification),
    priority = MessagePriority.HIGH,
    expiresAt = System.currentTimeMillis() + Duration.ofDays(7).toMillis()
)

messageStore.queueMessage("user123", message, Duration.ofDays(7))
```

### Retrieve Messages on Connection

```kotlin
fun onUserConnected(userId: String) {
    // Get all queued messages
    val messages = messageStore.popQueuedMessages(userId, limit = 100)
    
    // Deliver each message
    messages.forEach { message ->
        if (!messageStore.isMessageDelivered(message.id)) {
            deliverMessage(userId, message)
            messageStore.markMessageDelivered(message.id)
        }
    }
    
    logger.info("Delivered ${messages.size} queued messages to user: $userId")
}
```

### Monitor Queue Sizes

```kotlin
@Scheduled(fixedRate = 60000)
fun monitorQueueSizes() {
    val stats = messageStore.getStatistics()
    
    metricsRegistry.gauge("messaging.offline.total", stats["totalQueuedMessages"] as Long)
    metricsRegistry.gauge("messaging.offline.users", stats["usersWithQueuedMessages"] as Int)
    
    logger.info("Queue statistics: $stats")
}
```

## See Also

- [MessageService](./MessageService.md) - For sending messages
- [Operations Guide](../OPERATIONS.md#redis-capacity-planning) - Capacity planning
- [Configuration Reference](../README.md#redis-configuration) - Redis configuration
