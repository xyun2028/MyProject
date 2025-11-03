# API Documentation

Complete KDoc/Javadoc reference for the Spring Boot Real-Time Messaging library.

## Core Interfaces

### [MessageService](./MessageService.md)
Primary interface for sending and managing real-time messages.

**Key Methods:**
- `sendToUser()` - Send message to specific user
- `broadcast()` - Broadcast to all users
- `sendToRole()` - Send to users with specific role
- `sendBatch()` - Batch message sending
- `isUserOnline()` - Check user connection status

**Use Cases:**
- User notifications
- System announcements
- Real-time updates
- Chat messaging
- Progress tracking

---

### [MessageStore](./MessageStore.md)
Interface for managing offline message persistence.

**Key Methods:**
- `queueMessage()` - Queue message for offline user
- `getQueuedMessages()` - Retrieve queued messages
- `popQueuedMessages()` - Atomic retrieve and remove
- `getQueuedMessageCount()` - Get queue size
- `markMessageDelivered()` - Track delivery for deduplication

**Use Cases:**
- Offline message queueing
- Message persistence
- Delivery tracking
- Capacity management

---

### [MessageSerializer](./MessageSerializer.md)
Extension point for customizing message serialization.

**Key Methods:**
- `serialize()` - Convert payload to bytes
- `deserialize()` - Parse bytes to object
- `supportsType()` - Check type compatibility
- `getContentType()` - Get content type identifier

**Implementations:**
- JSON (default)
- Protocol Buffers
- MessagePack
- Avro
- Custom formats

**Use Cases:**
- Binary serialization for performance
- Protocol Buffers for type safety
- Compression for large payloads
- Encryption for security

---

### [MessageAuthenticationProvider](./MessageAuthenticationProvider.md)
Extension point for customizing WebSocket connection authentication.

**Key Methods:**
- `authenticate()` - Validate credentials and return principal
- `supports()` - Check if authentication type is supported
- `validateConnection()` - Additional connection validation

**Implementations:**
- JWT token validation
- API key authentication
- Session-based authentication
- OAuth2 token introspection

**Use Cases:**
- User authentication
- Service authentication
- Multi-factor authentication
- Custom authentication schemes

---

### [MessageInterceptor](./MessageInterceptor.md)
Extension point for intercepting message processing.

**Key Methods:**
- `preHandle()` - Called before message processing
- `postHandle()` - Called after successful processing
- `afterCompletion()` - Called after processing completes (success or failure)

**Use Cases:**
- Authorization checks
- Rate limiting
- Logging and auditing
- Content filtering
- Message transformation
- Tenant isolation
- Metrics collection

---

## Data Classes

### MessagePrincipal

Represents an authenticated user in the messaging system.

```kotlin
data class MessagePrincipal(
    val id: String,              // Unique user identifier
    val username: String,        // Username or display name
    val roles: Set<String>,      // User roles
    val attributes: Map<String, Any> = emptyMap()  // Additional attributes
)
```

**Methods:**
- `hasRole(role: String): Boolean`
- `hasAnyRole(vararg roles: String): Boolean`
- `getAttribute<T>(key: String): T?`

---

### MessageOptions

Options for customizing message delivery.

```kotlin
data class MessageOptions(
    val priority: MessagePriority = MessagePriority.NORMAL,
    val ttl: Duration = Duration.ofDays(7),
    val requireDeliveryConfirmation: Boolean = false,
    val headers: Map<String, String> = emptyMap()
)
```

---

### MessageResult

Result of a message sending operation.

```kotlin
data class MessageResult(
    val success: Boolean,
    val messageId: String,
    val deliveredImmediately: Boolean,
    val recipientCount: Int = 1,
    val error: String? = null,
    val metadata: Map<String, Any> = emptyMap()
)
```

---

### StoredMessage

Represents a stored message in the message store.

```kotlin
data class StoredMessage(
    val id: String,
    val userId: String,
    val destination: String,
    val payload: ByteArray,
    val priority: MessagePriority = MessagePriority.NORMAL,
    val timestamp: Long = System.currentTimeMillis(),
    val expiresAt: Long,
    val metadata: Map<String, String> = emptyMap()
)
```

---

### MessageContext

Context object for message interceptors.

```kotlin
data class MessageContext(
    val messageId: String,
    val userId: String?,
    val destination: String,
    val payload: Any,
    val options: MessageOptions,
    val principal: MessagePrincipal?,
    val attributes: MutableMap<String, Any> = mutableMapOf(),
    val timestamp: Long = System.currentTimeMillis()
)
```

---

## Enumerations

### MessagePriority

Priority levels for message delivery.

```kotlin
enum class MessagePriority {
    LOW,      // Low priority, may be delayed
    NORMAL,   // Normal priority (default)
    HIGH,     // High priority, delivered quickly
    URGENT    // Urgent priority, highest precedence
}
```

---

## Exceptions

### MessageSerializationException

Thrown when message serialization or deserialization fails.

```kotlin
class MessageSerializationException(
    message: String,
    cause: Throwable? = null
) : RuntimeException(message, cause)
```

---

### MessageInterceptorException

Thrown by interceptors to block message processing.

```kotlin
class MessageInterceptorException(
    message: String,
    cause: Throwable? = null
) : RuntimeException(message, cause)
```

---

## Quick Reference

### Sending Messages

```kotlin
// Inject MessageService
@Autowired
private lateinit var messageService: MessageService

// Send to user
messageService.sendToUser(
    userId = "user123",
    destination = "/queue/notifications",
    payload = notification
)

// Broadcast
messageService.broadcast(
    destination = "/topic/announcements",
    payload = announcement
)

// Send to role
messageService.sendToRole(
    role = "ADMIN",
    destination = "/queue/admin-notifications",
    payload = alert
)
```

### Custom Authentication

```kotlin
@Component
class CustomAuthProvider : MessageAuthenticationProvider {
    override fun authenticate(credentials: String): MessagePrincipal? {
        // Validate credentials
        // Return principal or null
    }
    
    override fun supports(authenticationType: String): Boolean {
        return authenticationType == "Bearer"
    }
}
```

### Custom Serialization

```kotlin
@Component
@Primary
class CustomSerializer : MessageSerializer {
    override fun serialize(payload: Any): ByteArray {
        // Serialize payload
    }
    
    override fun deserialize(data: ByteArray, targetType: Class<*>): Any {
        // Deserialize data
    }
    
    override fun getContentType(): String = "application/custom"
}
```

### Message Interceptor

```kotlin
@Component
@Order(1)
class CustomInterceptor : MessageInterceptor {
    override fun preHandle(context: MessageContext): Boolean {
        // Validate message
        return true
    }
    
    override fun postHandle(context: MessageContext, result: MessageResult) {
        // Log success
    }
    
    override fun afterCompletion(context: MessageContext, exception: Exception?) {
        // Cleanup
    }
}
```

---

## Configuration Properties

See [Configuration Reference](../README.md#configuration-reference) for all available properties.

### Core Properties

```yaml
realtime:
  messaging:
    enabled: true
    websocket:
      endpoint: /ws/messages
      allowed-origins: ["*"]
    redis:
      enabled: true
      message-ttl: 7d
    security:
      authentication-required: true
```

---

## Spring Boot Auto-Configuration

The library uses Spring Boot auto-configuration to set up all components automatically:

```kotlin
@SpringBootApplication
class Application

fun main(args: Array<String>) {
    runApplication<Application>(*args)
}
```

Auto-configured beans:
- `MessageService` - Message sending service
- `MessageStore` - Message persistence (Redis-based)
- `MessageSerializer` - JSON serializer by default
- `WebSocketMessageBrokerConfigurer` - WebSocket configuration
- Health indicators and metrics

---

## Best Practices

### 1. Use Constructor Injection

```kotlin
@Service
class NotificationService(
    private val messageService: MessageService  // Constructor injection
) {
    fun sendNotification(userId: String, notification: Notification) {
        messageService.sendToUser(userId, "/queue/notifications", notification)
    }
}
```

### 2. Handle Failures Gracefully

```kotlin
fun sendWithRetry(userId: String, message: Any) {
    val result = messageService.sendToUser(userId, "/queue/notifications", message)
    
    if (!result.success) {
        logger.error("Failed to send message: ${result.error}")
        // Implement retry logic or fallback
    }
}
```

### 3. Use Batch Operations

```kotlin
fun sendToMultipleUsers(userIds: List<String>, notification: Notification) {
    val messages = userIds.map { userId ->
        BatchMessage(userId, "/queue/notifications", notification)
    }
    
    messageService.sendBatch(messages)
}
```

### 4. Implement Custom Beans Carefully

```kotlin
@Bean
@Primary
fun customMessageService(): MessageService {
    // Only override if you need custom behavior
    // Most use cases are covered by configuration
}
```

---

## Getting Started

1. **Add Dependency**
   ```kotlin
   dependencies {
       implementation("com.example:spring-boot-starter-realtime-messaging:1.0.0")
   }
   ```

2. **Configure Application**
   ```yaml
   spring:
     redis:
       host: localhost
       port: 6379
   
   realtime:
     messaging:
       enabled: true
   ```

3. **Inject and Use**
   ```kotlin
   @Service
   class MyService(private val messageService: MessageService) {
       fun notify(userId: String) {
           messageService.sendToUser(userId, "/queue/notifications", "Hello!")
       }
   }
   ```

---

## Additional Resources

- [Main Documentation](../../README.md)
- [Examples](../../examples/)
- [Operations Guide](../OPERATIONS.md)
- [Troubleshooting](../TROUBLESHOOTING.md)

---

## API Versioning

Current API Version: **1.0.0**

The library follows semantic versioning:
- **Major version**: Breaking API changes
- **Minor version**: New features, backward compatible
- **Patch version**: Bug fixes, backward compatible

---

## Support

- **GitHub Issues**: Report bugs or request features
- **Documentation**: Check the main README and guides
- **Examples**: See working code in the examples directory
- **Stack Overflow**: Tag `spring-boot-realtime-messaging`
