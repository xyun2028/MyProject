# Redis Messaging for SSE

This document describes the Redis messaging capabilities for Server-Sent Events (SSE) in the SSE JWT Spring Boot Starter.

## Features

- 🔄 **Message Persistence** - Offline message storage using Redis Lists with TTL and max message limits
- 🌐 **Multi-Instance Support** - Redis Pub/Sub for distributing messages across multiple application instances
- ⚡ **Async Operations** - Coroutine-friendly using Lettuce async APIs
- 🛡️ **Error Handling** - Configurable retry logic with exponential backoff
- 🔧 **Flexible Configuration** - Support for standalone and cluster Redis deployments
- 📦 **Jackson Serialization** - JSON serialization for message payloads

## Quick Start

### 1. Enable Redis Messaging

Add to your `application.yml`:

```yaml
sse:
  redis:
    enabled: true
    uri: redis://localhost:6379
```

### 2. Send Messages

Inject and use the `SseMessageService`:

```java
@Autowired
private SseMessageService messageService;

// Send message to a specific user
messageService.sendMessage("user123", "notification", Map.of(
    "title", "New Message",
    "body", "You have a new notification"
));

// Broadcast to all online users
messageService.broadcastMessage("system-alert", Map.of(
    "level", "warning",
    "message", "System maintenance in 10 minutes"
));
```

### 3. Subscribe Users

```java
@GetMapping(value = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
public SseEmitter stream() {
    SseAuthentication auth = SseAuthenticationContext.get();
    String userId = auth.getUserId();
    
    SseEmitter emitter = new SseEmitter(Long.MAX_VALUE);
    
    // Subscribe user to receive messages
    messageService.subscribe(userId, message -> {
        try {
            emitter.send(SseEmitter.event()
                .name(message.getEventType())
                .data(message.getData()));
        } catch (IOException e) {
            emitter.completeWithError(e);
        }
    });
    
    // Replay any offline messages
    messageService.replayOfflineMessages(userId);
    
    emitter.onCompletion(() -> messageService.unsubscribe(userId));
    emitter.onTimeout(() -> messageService.unsubscribe(userId));
    emitter.onError(e -> messageService.unsubscribe(userId));
    
    return emitter;
}
```

## Configuration

### Standalone Redis

```yaml
sse:
  redis:
    enabled: true
    uri: redis://localhost:6379
    key-prefix: myapp
    messaging:
      ttl: 24h
      max-messages-per-user: 500
```

### Redis Cluster

```yaml
sse:
  redis:
    enabled: true
    cluster:
      enabled: true
      nodes:
        - redis://node1:7000
        - redis://node2:7001
        - redis://node3:7002
    key-prefix: myapp
```

### Multi-Instance Synchronization

Enable Pub/Sub for distributing messages across multiple application instances:

```yaml
sse:
  redis:
    enabled: true
    uri: redis://localhost:6379
    pub-sub:
      enabled: true
      topic-name: myapp-sse-messages
      max-retries: 3
      retry-backoff: 100ms
```

### Complete Configuration

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| `sse.redis.enabled` | boolean | `false` | Enable Redis messaging |
| `sse.redis.uri` | string | - | Redis connection URI |
| `sse.redis.cluster.enabled` | boolean | `false` | Enable cluster mode |
| `sse.redis.cluster.nodes` | string[] | `[]` | Cluster node URIs |
| `sse.redis.key-prefix` | string | `sse` | Prefix for Redis keys |
| `sse.redis.messaging.ttl` | duration | `7d` | Message TTL |
| `sse.redis.messaging.max-messages-per-user` | int | `1000` | Max messages per user |
| `sse.redis.pub-sub.enabled` | boolean | `false` | Enable Pub/Sub |
| `sse.redis.pub-sub.topic-name` | string | `sse-messages` | Pub/Sub topic |
| `sse.redis.pub-sub.max-retries` | int | `3` | Publish retry attempts |
| `sse.redis.pub-sub.retry-backoff` | duration | `100ms` | Retry backoff |

## Architecture

### Message Flow

#### Online User
```
Application → SseMessageService → Local Delivery → SseEmitter
```

#### Offline User
```
Application → SseMessageService → Redis Persistence
                                        ↓
User Connects → Replay Messages → Local Delivery → SseEmitter
```

#### Multi-Instance (Pub/Sub Enabled)
```
Instance A → Publish to Redis → Redis Pub/Sub → Subscribe (Instance B) → Local Delivery
```

### Components

#### 1. SseMessage
The domain model representing a message:
- `id` - Unique message identifier
- `userId` - Target user ID
- `eventType` - Event type/name
- `data` - Message payload (Map)
- `timestamp` - Creation timestamp
- `originInstanceId` - Source instance ID (for feedback loop prevention)

#### 2. OfflineMessageStore
Interface for persisting messages when users are offline:
- `store(message)` - Store a message
- `retrieve(userId)` - Retrieve all messages for a user
- `acknowledge(userId, messageId)` - Remove a delivered message
- `acknowledgeAll(userId)` - Clear all messages for a user

Default implementation: `RedisOfflineMessageStore` using Redis Lists

#### 3. MessageSerializer
Interface for serializing/deserializing messages:
- `serialize(message)` - Convert to bytes
- `deserialize(bytes)` - Convert from bytes

Default implementation: `JacksonMessageSerializer` using Jackson ObjectMapper

#### 4. RedisPubSubBridge
Interface for multi-instance message distribution:
- `publish(message)` - Publish message to all instances
- `subscribe(consumer)` - Subscribe to incoming messages
- `isMessageFromThisInstance(message)` - Check origin to prevent loops

Default implementation: `DefaultRedisPubSubBridge` using Spring Data Redis

#### 5. SseMessageService
Main service interface for sending and managing messages:
- `sendMessage(userId, eventType, data)` - Send to specific user
- `broadcastMessage(eventType, data)` - Send to all online users
- `subscribe(userId, consumer)` - Register user as online
- `unsubscribe(userId)` - Unregister user
- `isUserOnline(userId)` - Check user status
- `replayOfflineMessages(userId)` - Deliver stored messages

Default implementation: `DefaultSseMessageService`

## Advanced Usage

### Custom Message Serialization

Provide your own serializer:

```java
@Bean
public MessageSerializer customMessageSerializer() {
    return new MessageSerializer() {
        @Override
        public byte[] serialize(SseMessage message) {
            // Custom serialization logic
        }
        
        @Override
        public SseMessage deserialize(byte[] data) {
            // Custom deserialization logic
        }
    };
}
```

### Custom Redis Configuration

Reuse an existing Redis connection:

```java
@Bean
public RedisConnectionFactory sseRedisConnectionFactory() {
    // Return your custom configured connection factory
    return myCustomConnectionFactory;
}
```

### Monitoring

The implementation provides logging at various levels:

- `DEBUG` - Individual message operations
- `INFO` - Lifecycle events, message replay
- `WARN` - Retry attempts, recoverable errors
- `ERROR` - Failed operations, unrecoverable errors

### Error Handling

All async operations return `CompletableFuture` for proper error handling:

```java
messageService.sendMessage("user123", "event", data)
    .exceptionally(error -> {
        log.error("Failed to send message", error);
        return null;
    });
```

## Performance Considerations

### Message Limits

Configure appropriate limits based on your use case:

```yaml
sse:
  redis:
    messaging:
      max-messages-per-user: 500  # Adjust based on expected offline duration
      ttl: 24h  # How long to keep offline messages
```

### Pub/Sub Overhead

Enable Pub/Sub only when running multiple instances:

```yaml
sse:
  redis:
    pub-sub:
      enabled: ${MULTI_INSTANCE:false}  # Environment-based
```

### Feedback Loop Prevention

The implementation automatically prevents feedback loops by:
1. Tagging messages with origin instance ID
2. Filtering out messages from the same instance
3. Only delivering to locally connected users

## Testing

The starter includes comprehensive tests:

- **Unit Tests** - Mock-based tests for service logic
- **Integration Tests** - Testcontainers-based Redis tests
- **Pub/Sub Tests** - Multi-instance simulation
- **Serialization Tests** - Message encoding/decoding

Run tests:

```bash
mvn test
```

## Examples

### Real-time Notifications

```java
@Service
public class NotificationService {
    @Autowired
    private SseMessageService messageService;
    
    public void notifyUser(String userId, Notification notification) {
        messageService.sendMessage(userId, "notification", Map.of(
            "id", notification.getId(),
            "title", notification.getTitle(),
            "body", notification.getBody(),
            "timestamp", notification.getCreatedAt()
        ));
    }
}
```

### Chat Messages

```java
@Service
public class ChatService {
    @Autowired
    private SseMessageService messageService;
    
    public void sendChatMessage(String fromUser, String toUser, String message) {
        messageService.sendMessage(toUser, "chat-message", Map.of(
            "from", fromUser,
            "message", message,
            "timestamp", Instant.now()
        ));
    }
}
```

### System Alerts

```java
@Service
public class AlertService {
    @Autowired
    private SseMessageService messageService;
    
    public void broadcastSystemAlert(String message, AlertLevel level) {
        messageService.broadcastMessage("system-alert", Map.of(
            "message", message,
            "level", level.name(),
            "timestamp", Instant.now()
        ));
    }
}
```

## Troubleshooting

### Messages Not Persisting

Check Redis connectivity:
```bash
redis-cli -h localhost -p 6379 ping
```

Verify keys are being created:
```bash
redis-cli -h localhost -p 6379 keys "sse:offline:*"
```

### Pub/Sub Not Working

Check Redis Pub/Sub channels:
```bash
redis-cli -h localhost -p 6379 pubsub channels
```

Ensure multiple instances are using the same topic name.

### Messages Not Delivered

Check if user is subscribed:
```java
boolean isOnline = messageService.isUserOnline(userId);
```

Review application logs for delivery errors.

## Best Practices

1. **Always replay offline messages** when a user connects
2. **Clean up subscriptions** on connection close/timeout/error
3. **Use appropriate TTL** based on your domain requirements
4. **Monitor Redis memory usage** when storing many messages
5. **Enable Pub/Sub only for multi-instance deployments**
6. **Use meaningful event types** for client-side routing
7. **Keep message payloads small** for better performance
8. **Handle delivery failures gracefully** in message consumers

## Migration Guide

If you have an existing SSE implementation, follow these steps:

1. Add Redis dependency and enable in configuration
2. Replace direct emitter sends with `messageService.sendMessage()`
3. Subscribe users via `messageService.subscribe()` 
4. Add offline message replay on connection
5. Enable Pub/Sub if running multiple instances

## License

This feature is part of the SSE JWT Spring Boot Starter and follows the same license.
