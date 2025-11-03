# MessageService

Primary interface for sending and managing real-time messages.

## Package

`com.example.messaging`

## Description

`MessageService` is the main entry point for programmatic message sending in the real-time messaging library. It provides methods for sending messages to individual users, broadcasting to all users, and managing message delivery across distributed application instances using Redis.

## Interface Definition

```kotlin
package com.example.messaging

import java.time.Duration

/**
 * Service for sending and managing real-time messages.
 * 
 * This is the primary interface for interacting with the real-time messaging system.
 * It provides methods for:
 * - Sending messages to individual users
 * - Broadcasting messages to all connected users
 * - Sending messages to users with specific roles
 * - Batch message sending
 * - Message delivery tracking and confirmation
 * 
 * All methods handle both online and offline users automatically:
 * - Online users receive messages immediately via WebSocket
 * - Offline users have messages queued in Redis for later delivery
 * 
 * @see MessageStore
 * @see MessageSerializer
 */
interface MessageService {
    
    /**
     * Send a message to a specific user.
     * 
     * If the user is currently connected, the message is delivered immediately.
     * If the user is offline, the message is queued in Redis and will be delivered
     * when the user reconnects.
     * 
     * @param userId The target user's unique identifier
     * @param destination The WebSocket destination (e.g., "/queue/notifications")
     * @param payload The message payload (will be serialized according to configured serializer)
     * @param options Optional message delivery options (TTL, priority, etc.)
     * @return MessageResult containing delivery status and metadata
     * @throws IllegalArgumentException if userId is null or empty
     * @throws MessageSerializationException if payload cannot be serialized
     * 
     * @sample sendToUserExample
     */
    fun sendToUser(
        userId: String,
        destination: String,
        payload: Any,
        options: MessageOptions = MessageOptions.DEFAULT
    ): MessageResult
    
    /**
     * Broadcast a message to all connected users.
     * 
     * Uses Redis Pub/Sub to ensure the message reaches all users across
     * multiple application instances in a distributed deployment.
     * 
     * @param destination The broadcast destination (e.g., "/topic/announcements")
     * @param payload The message payload
     * @param options Optional message delivery options
     * @return MessageResult containing broadcast statistics
     * @throws MessageSerializationException if payload cannot be serialized
     * 
     * @sample broadcastExample
     */
    fun broadcast(
        destination: String,
        payload: Any,
        options: MessageOptions = MessageOptions.DEFAULT
    ): MessageResult
    
    /**
     * Send a message to all users with a specific role.
     * 
     * The role is matched against the roles in the user's MessagePrincipal.
     * Only users currently connected with the specified role will receive the message.
     * 
     * @param role The target role (e.g., "ADMIN", "MODERATOR")
     * @param destination The message destination
     * @param payload The message payload
     * @param options Optional message delivery options
     * @return MessageResult containing delivery statistics
     * @throws IllegalArgumentException if role is null or empty
     * 
     * @sample sendToRoleExample
     */
    fun sendToRole(
        role: String,
        destination: String,
        payload: Any,
        options: MessageOptions = MessageOptions.DEFAULT
    ): MessageResult
    
    /**
     * Send messages to multiple users efficiently in batch.
     * 
     * This method is optimized for sending different messages to different users
     * in a single operation, reducing Redis round-trips and improving performance.
     * 
     * @param messages List of batch messages to send
     * @return List of MessageResult for each message
     * @throws IllegalArgumentException if messages list is empty
     * 
     * @sample sendBatchExample
     */
    fun sendBatch(messages: List<BatchMessage>): List<MessageResult>
    
    /**
     * Check if a user is currently connected.
     * 
     * @param userId The user ID to check
     * @return true if the user has an active WebSocket connection, false otherwise
     */
    fun isUserOnline(userId: String): Boolean
    
    /**
     * Get the count of active connections.
     * 
     * In a distributed deployment, this returns the count for the current instance only.
     * Use the metrics API to get total connections across all instances.
     * 
     * @return The number of active WebSocket connections
     */
    fun getActiveConnectionCount(): Int
    
    /**
     * Get all currently connected user IDs for this instance.
     * 
     * @return Set of user IDs with active connections
     */
    fun getConnectedUserIds(): Set<String>
}

/**
 * Options for customizing message delivery behavior.
 */
data class MessageOptions(
    /**
     * Message priority level. Higher priority messages are delivered first.
     */
    val priority: MessagePriority = MessagePriority.NORMAL,
    
    /**
     * Time-to-live for queued messages. After this duration, undelivered messages expire.
     */
    val ttl: Duration = Duration.ofDays(7),
    
    /**
     * Whether to require delivery confirmation from the client.
     */
    val requireDeliveryConfirmation: Boolean = false,
    
    /**
     * Custom headers to include with the message.
     */
    val headers: Map<String, String> = emptyMap()
) {
    companion object {
        val DEFAULT = MessageOptions()
    }
}

/**
 * Message priority levels.
 */
enum class MessagePriority {
    LOW,
    NORMAL,
    HIGH,
    URGENT
}

/**
 * Represents a message to be sent in batch operations.
 */
data class BatchMessage(
    val userId: String,
    val destination: String,
    val payload: Any,
    val options: MessageOptions = MessageOptions.DEFAULT
)

/**
 * Result of a message sending operation.
 */
data class MessageResult(
    /**
     * Whether the message was sent successfully.
     */
    val success: Boolean,
    
    /**
     * Unique message identifier.
     */
    val messageId: String,
    
    /**
     * Whether the message was delivered immediately (true) or queued (false).
     */
    val deliveredImmediately: Boolean,
    
    /**
     * Number of recipients that received the message.
     */
    val recipientCount: Int = 1,
    
    /**
     * Error message if success is false.
     */
    val error: String? = null,
    
    /**
     * Additional metadata about the delivery.
     */
    val metadata: Map<String, Any> = emptyMap()
)
```

## Usage Examples

### Send to User Example

```kotlin
@Service
class NotificationService(
    private val messageService: MessageService
) {
    fun sendNotification(userId: String) {
        val result = messageService.sendToUser(
            userId = userId,
            destination = "/queue/notifications",
            payload = mapOf(
                "type" to "INFO",
                "message" to "You have a new message",
                "timestamp" to System.currentTimeMillis()
            )
        )
        
        if (result.success) {
            if (result.deliveredImmediately) {
                logger.info("Notification delivered to online user")
            } else {
                logger.info("Notification queued for offline user")
            }
        }
    }
}
```

### Broadcast Example

```kotlin
fun broadcastAnnouncement(announcement: String) {
    val result = messageService.broadcast(
        destination = "/topic/announcements",
        payload = mapOf(
            "message" to announcement,
            "timestamp" to System.currentTimeMillis()
        )
    )
    
    logger.info("Announcement sent to ${result.recipientCount} users")
}
```

### Send to Role Example

```kotlin
fun notifyAdmins(alert: SecurityAlert) {
    messageService.sendToRole(
        role = "ADMIN",
        destination = "/queue/security-alerts",
        payload = alert,
        options = MessageOptions(
            priority = MessagePriority.URGENT,
            ttl = Duration.ofHours(1),
            requireDeliveryConfirmation = true
        )
    )
}
```

### Batch Send Example

```kotlin
fun sendDailyDigest(userDigests: Map<String, DailyDigest>) {
    val messages = userDigests.map { (userId, digest) ->
        BatchMessage(
            userId = userId,
            destination = "/queue/digests",
            payload = digest
        )
    }
    
    val results = messageService.sendBatch(messages)
    val successful = results.count { it.success }
    logger.info("Sent $successful/${results.size} digests")
}
```

## Implementation Notes

- The default implementation uses Redis Pub/Sub for message distribution across instances
- Messages are automatically serialized using the configured `MessageSerializer`
- Connection state is tracked using Redis to support distributed deployments
- Failed message deliveries are automatically retried with exponential backoff
- All methods are thread-safe and can be called concurrently

## See Also

- [MessageStore](./MessageStore.md) - For managing offline message queues
- [MessageSerializer](./MessageSerializer.md) - For customizing message serialization
- [MessageAuthenticationProvider](./MessageAuthenticationProvider.md) - For authentication
- [MessageInterceptor](./MessageInterceptor.md) - For intercepting message processing
