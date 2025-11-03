# Spring Boot Real-Time Messaging Starter

A production-ready Spring Boot starter library for building real-time messaging and notification systems with WebSocket support, Redis-backed message persistence, and flexible authentication and serialization.

## Overview

This library provides a comprehensive solution for implementing real-time messaging in Spring Boot applications. It supports:

- **WebSocket-based real-time communication** with automatic connection management
- **Redis-backed message persistence** for distributed deployments and offline message queuing
- **Flexible authentication** with customizable security extension points
- **Pluggable serialization** supporting JSON, Protocol Buffers, and custom formats
- **Auto-configuration** with sensible defaults and Spring Boot conventions
- **Production-ready observability** with metrics, health checks, and distributed tracing
- **Horizontal scalability** using Redis Pub/Sub for multi-instance coordination

## Installation

### Gradle (Kotlin DSL)

```kotlin
dependencies {
    implementation("com.example:spring-boot-starter-realtime-messaging:1.0.0")
    implementation("org.springframework.boot:spring-boot-starter-data-redis")
}
```

### Gradle (Groovy DSL)

```groovy
dependencies {
    implementation 'com.example:spring-boot-starter-realtime-messaging:1.0.0'
    implementation 'org.springframework.boot:spring-boot-starter-data-redis'
}
```

### Maven

```xml
<dependency>
    <groupId>com.example</groupId>
    <artifactId>spring-boot-starter-realtime-messaging</artifactId>
    <version>1.0.0</version>
</dependency>
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-data-redis</artifactId>
</dependency>
```

## Quick Start

### 1. Enable Auto-Configuration

Add the starter dependency to your project (as shown above) and configure Redis connection:

```yaml
# application.yml
spring:
  redis:
    host: localhost
    port: 6379

realtime:
  messaging:
    enabled: true
    websocket:
      endpoint: /ws/messages
      allowed-origins: 
        - http://localhost:3000
        - https://app.example.com
```

The auto-configuration will automatically:
- Set up WebSocket endpoints
- Configure Redis message broker
- Enable message persistence
- Register health checks and metrics
- Configure default serialization

### 2. Send Messages Programmatically

```kotlin
import com.example.messaging.MessageService
import org.springframework.stereotype.Service

@Service
class NotificationService(
    private val messageService: MessageService
) {
    fun notifyUser(userId: String, notification: Notification) {
        messageService.sendToUser(
            userId = userId,
            destination = "/queue/notifications",
            payload = notification
        )
    }
    
    fun broadcastAnnouncement(announcement: Announcement) {
        messageService.broadcast(
            destination = "/topic/announcements",
            payload = announcement
        )
    }
}
```

### 3. Client-Side Connection

```javascript
const stompClient = new StompJs.Client({
    brokerURL: 'ws://localhost:8080/ws/messages',
    connectHeaders: {
        Authorization: 'Bearer ' + token
    },
    onConnect: (frame) => {
        stompClient.subscribe('/user/queue/notifications', (message) => {
            const notification = JSON.parse(message.body);
            console.log('Received:', notification);
        });
    }
});

stompClient.activate();
```

## Configuration Reference

### Core Configuration Properties

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| `realtime.messaging.enabled` | Boolean | `true` | Enable/disable the messaging module |
| `realtime.messaging.websocket.endpoint` | String | `/ws/messages` | WebSocket endpoint path |
| `realtime.messaging.websocket.allowed-origins` | List&lt;String&gt; | `["*"]` | CORS allowed origins for WebSocket connections |
| `realtime.messaging.websocket.sockjs-enabled` | Boolean | `true` | Enable SockJS fallback for older browsers |
| `realtime.messaging.websocket.heartbeat-interval` | Duration | `25s` | Client heartbeat interval |
| `realtime.messaging.websocket.disconnect-delay` | Duration | `10s` | Delay before disconnecting idle connections |

### Redis Configuration

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| `realtime.messaging.redis.enabled` | Boolean | `true` | Enable Redis message broker |
| `realtime.messaging.redis.channel-prefix` | String | `messaging:` | Prefix for Redis pub/sub channels |
| `realtime.messaging.redis.message-ttl` | Duration | `7d` | Time-to-live for offline messages |
| `realtime.messaging.redis.max-offline-messages` | Integer | `1000` | Maximum offline messages per user |
| `realtime.messaging.redis.subscription-timeout` | Duration | `30s` | Timeout for Redis subscriptions |

### Security Configuration

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| `realtime.messaging.security.enabled` | Boolean | `true` | Enable message-level security |
| `realtime.messaging.security.authentication-required` | Boolean | `true` | Require authentication for connections |
| `realtime.messaging.security.authorization-required` | Boolean | `false` | Enable destination-level authorization |
| `realtime.messaging.security.jwt-enabled` | Boolean | `false` | Enable JWT token authentication |
| `realtime.messaging.security.jwt-secret` | String | - | JWT signing secret (required if JWT enabled) |

### Message Processing Configuration

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| `realtime.messaging.serialization.format` | Enum | `JSON` | Default serialization format (JSON, PROTOBUF, MSGPACK) |
| `realtime.messaging.serialization.pretty-print` | Boolean | `false` | Pretty-print JSON output (dev only) |
| `realtime.messaging.processing.thread-pool-size` | Integer | `10` | Thread pool size for message processing |
| `realtime.messaging.processing.queue-capacity` | Integer | `1000` | Message queue capacity |
| `realtime.messaging.processing.max-message-size` | DataSize | `64KB` | Maximum message size |

### Observability Configuration

| Property | Type | Default | Description |
|----------|------|---------|-------------|
| `realtime.messaging.metrics.enabled` | Boolean | `true` | Enable Micrometer metrics |
| `realtime.messaging.health.enabled` | Boolean | `true` | Enable health check endpoint |
| `realtime.messaging.health.redis-check` | Boolean | `true` | Include Redis connectivity in health check |
| `realtime.messaging.tracing.enabled` | Boolean | `true` | Enable distributed tracing |

## Advanced Usage

### Custom Authentication

Implement `MessageAuthenticationProvider` to customize authentication:

```kotlin
import com.example.messaging.security.MessageAuthenticationProvider
import com.example.messaging.security.MessagePrincipal
import org.springframework.stereotype.Component

@Component
class CustomAuthenticationProvider : MessageAuthenticationProvider {
    
    override fun authenticate(token: String): MessagePrincipal? {
        // Custom authentication logic
        val user = validateToken(token) ?: return null
        
        return MessagePrincipal(
            id = user.id,
            username = user.username,
            roles = user.roles,
            attributes = mapOf(
                "tenantId" to user.tenantId,
                "permissions" to user.permissions
            )
        )
    }
    
    override fun supports(authenticationType: String): Boolean {
        return authenticationType == "Bearer"
    }
}
```

### Custom Serialization

Implement `MessageSerializer` for custom serialization formats:

```kotlin
import com.example.messaging.serialization.MessageSerializer
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import org.springframework.stereotype.Component

@Component
class ProtobufMessageSerializer : MessageSerializer {
    
    override fun serialize(payload: Any): ByteArray {
        // Convert to Protocol Buffer format
        return when (payload) {
            is com.google.protobuf.Message -> payload.toByteArray()
            else -> throw IllegalArgumentException("Unsupported type")
        }
    }
    
    override fun deserialize(data: ByteArray, targetType: Class<*>): Any {
        // Parse Protocol Buffer
        val parser = targetType.getMethod("parser")
            .invoke(null) as com.google.protobuf.Parser<*>
        return parser.parseFrom(data)
    }
    
    override fun supportsType(type: Class<*>): Boolean {
        return com.google.protobuf.Message::class.java.isAssignableFrom(type)
    }
}
```

### Manual Endpoint Configuration

If you prefer manual configuration over auto-configuration:

```kotlin
import com.example.messaging.config.WebSocketMessageBrokerConfigurer
import org.springframework.context.annotation.Configuration
import org.springframework.messaging.simp.config.MessageBrokerRegistry
import org.springframework.web.socket.config.annotation.StompEndpointRegistry
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer

@Configuration
class CustomWebSocketConfig : WebSocketMessageBrokerConfigurer {
    
    override fun configureMessageBroker(registry: MessageBrokerRegistry) {
        registry.enableSimpleBroker("/topic", "/queue")
        registry.setApplicationDestinationPrefixes("/app")
        registry.setUserDestinationPrefix("/user")
    }
    
    override fun registerStompEndpoints(registry: StompEndpointRegistry) {
        registry.addEndpoint("/ws/messages")
            .setAllowedOrigins("http://localhost:3000")
            .withSockJS()
    }
}
```

### Programmatic Message Sending

```kotlin
@Service
class MessageExamples(
    private val messageService: MessageService,
    private val redisMessageStore: RedisMessageStore
) {
    
    // Send to specific user
    fun sendToUser(userId: String) {
        messageService.sendToUser(
            userId = userId,
            destination = "/queue/notifications",
            payload = mapOf(
                "type" to "ALERT",
                "message" to "New message received",
                "timestamp" to System.currentTimeMillis()
            )
        )
    }
    
    // Broadcast to all users
    fun broadcast() {
        messageService.broadcast(
            destination = "/topic/announcements",
            payload = mapOf(
                "type" to "MAINTENANCE",
                "message" to "System maintenance in 10 minutes"
            )
        )
    }
    
    // Send to users with specific role
    fun sendToRole(role: String) {
        messageService.sendToRole(
            role = role,
            destination = "/queue/role-notifications",
            payload = mapOf("message" to "Role-specific notification")
        )
    }
    
    // Queue message for offline user
    fun queueForOfflineUser(userId: String) {
        redisMessageStore.queueMessage(
            userId = userId,
            message = Message(
                destination = "/queue/notifications",
                payload = "This will be delivered when user comes online",
                priority = MessagePriority.HIGH,
                ttl = Duration.ofHours(24)
            )
        )
    }
}
```

### Custom Message Interceptors

```kotlin
import com.example.messaging.interceptor.MessageInterceptor
import com.example.messaging.model.MessageContext
import org.springframework.stereotype.Component

@Component
class LoggingInterceptor : MessageInterceptor {
    
    override fun preHandle(context: MessageContext): Boolean {
        logger.info("Sending message to ${context.destination} for user ${context.userId}")
        return true // Return false to block message
    }
    
    override fun postHandle(context: MessageContext, result: MessageResult) {
        if (result.isSuccess) {
            logger.info("Message delivered successfully")
        } else {
            logger.error("Message delivery failed: ${result.error}")
        }
    }
}
```

## Message Flow Architecture

### Online Message Flow

```
┌──────────┐         ┌──────────────┐         ┌──────────┐
│  Client  │────────▶│ Spring Boot  │────────▶│  Redis   │
│          │ WebSocket│  Instance 1  │  Pub/Sub│          │
└──────────┘         └──────────────┘         └────┬─────┘
                            │                       │
                            │ Subscribe             │ Publish
                            │                       │
                            ▼                       ▼
                     ┌──────────────┐         ┌──────────────┐
                     │ Spring Boot  │◀────────│    Redis     │
                     │  Instance 2  │  Notify │  Pub/Sub     │
                     └──────┬───────┘         └──────────────┘
                            │
                            │ WebSocket
                            ▼
                     ┌──────────┐
                     │  Client  │
                     └──────────┘
```

**Sequence:**
1. Application sends message via `MessageService`
2. Message published to Redis pub/sub channel
3. All Spring Boot instances subscribed to channel receive notification
4. Instance with active WebSocket connection delivers message to client
5. Delivery confirmation tracked in Redis

### Offline Message Flow

```
┌──────────┐         ┌──────────────┐         ┌──────────┐
│  Service │────────▶│ MessageStore │────────▶│  Redis   │
│          │  Queue  │              │  RPUSH  │   List   │
└──────────┘         └──────────────┘         └──────────┘
                                                     │
                                                     │ Stored
                                                     │
┌──────────┐         ┌──────────────┐              │
│  Client  │────────▶│  Connect     │──────────────┘
│          │WebSocket│  Event       │  LRANGE + DEL
└──────────┘         └──────┬───────┘
                            │
                            │ Deliver queued
                            ▼
                     ┌──────────┐
                     │  Client  │
                     └──────────┘
```

**Sequence:**
1. Message sent to offline user
2. Stored in Redis list: `messaging:offline:{userId}`
3. Message expires after configured TTL (default 7 days)
4. On user connection, all queued messages retrieved
5. Messages delivered in order with deduplication
6. Delivered messages removed from queue

## Operational Considerations

### Scaling with Redis

**Horizontal Scaling:**
- Deploy multiple Spring Boot instances behind a load balancer
- All instances connect to the same Redis cluster
- Redis Pub/Sub coordinates message delivery across instances
- Each instance maintains WebSocket connections for subset of users

**Redis Configuration for Scale:**

```yaml
spring:
  redis:
    cluster:
      nodes:
        - redis-node-1:6379
        - redis-node-2:6379
        - redis-node-3:6379
    lettuce:
      pool:
        max-active: 20
        max-idle: 10
        min-idle: 5
      cluster:
        refresh:
          period: 30s
          adaptive: true

realtime:
  messaging:
    redis:
      connection-pool-size: 20
      subscription-pool-size: 10
```

**Recommended Redis Setup:**
- Use Redis Cluster for automatic sharding and high availability
- Configure Redis Sentinel for failover in non-clustered setups
- Enable Redis persistence (AOF + RDB) to prevent message loss
- Monitor Redis memory usage and set appropriate `maxmemory-policy`

### Metrics and Monitoring

The library exposes Micrometer metrics for monitoring:

**Connection Metrics:**
- `messaging.connections.active` - Current active WebSocket connections
- `messaging.connections.total` - Total connections since startup
- `messaging.connections.failed` - Failed connection attempts

**Message Metrics:**
- `messaging.messages.sent` - Total messages sent (tags: destination, user)
- `messaging.messages.delivered` - Successfully delivered messages
- `messaging.messages.failed` - Failed deliveries
- `messaging.messages.queued` - Messages queued for offline users
- `messaging.message.size` - Message payload size distribution

**Redis Metrics:**
- `messaging.redis.pubsub.published` - Messages published to Redis
- `messaging.redis.pubsub.received` - Messages received from Redis
- `messaging.redis.operations` - Redis operation counts and latency
- `messaging.redis.pool.active` - Active Redis connections

**Performance Metrics:**
- `messaging.processing.duration` - Message processing time
- `messaging.delivery.duration` - End-to-end delivery time
- `messaging.queue.size` - Message processing queue size

**Example Prometheus Query:**
```promql
# Average message delivery time
rate(messaging_delivery_duration_seconds_sum[5m]) / rate(messaging_delivery_duration_seconds_count[5m])

# Message throughput
rate(messaging_messages_sent_total[1m])

# Connection churn rate
rate(messaging_connections_total[5m])
```

### Health Checks

The library provides comprehensive health checks:

```json
{
  "status": "UP",
  "components": {
    "realtimeMessaging": {
      "status": "UP",
      "details": {
        "websocket": {
          "status": "UP",
          "activeConnections": 1234,
          "endpoint": "/ws/messages"
        },
        "redis": {
          "status": "UP",
          "cluster": "redis-cluster",
          "nodes": 3,
          "latency": "2ms"
        },
        "messageProcessor": {
          "status": "UP",
          "queueSize": 45,
          "queueCapacity": 1000
        }
      }
    }
  }
}
```

**Health Check Configuration:**

```yaml
management:
  endpoint:
    health:
      show-details: always
  health:
    defaults:
      enabled: true
    realtime-messaging:
      enabled: true

realtime:
  messaging:
    health:
      connection-threshold: 10000  # Warning if connections exceed
      queue-threshold: 800          # Warning if queue near capacity
      redis-timeout: 5s             # Redis health check timeout
```

### Troubleshooting

**Issue: Messages not delivered**

1. Check WebSocket connection status:
   ```bash
   curl http://localhost:8080/actuator/metrics/messaging.connections.active
   ```

2. Verify Redis connectivity:
   ```bash
   curl http://localhost:8080/actuator/health/redis
   ```

3. Check message queue:
   ```bash
   redis-cli LLEN messaging:offline:{userId}
   ```

4. Enable debug logging:
   ```yaml
   logging:
     level:
       com.example.messaging: DEBUG
   ```

**Issue: High memory usage**

1. Check offline message accumulation:
   ```bash
   redis-cli --scan --pattern "messaging:offline:*" | wc -l
   ```

2. Reduce message TTL:
   ```yaml
   realtime:
     messaging:
       redis:
         message-ttl: 24h
         max-offline-messages: 100
   ```

3. Implement message compression:
   ```kotlin
   @Bean
   fun compressingSerializer(): MessageSerializer {
       return GzipMessageSerializer(JsonMessageSerializer())
   }
   ```

**Issue: Connection drops**

1. Increase heartbeat frequency:
   ```yaml
   realtime:
     messaging:
       websocket:
         heartbeat-interval: 10s
   ```

2. Check load balancer timeout settings (should be > heartbeat interval)

3. Enable SockJS for better fallback support:
   ```yaml
   realtime:
     messaging:
       websocket:
         sockjs-enabled: true
   ```

**Issue: Slow message delivery**

1. Check Redis latency:
   ```bash
   redis-cli --latency
   ```

2. Increase thread pool size:
   ```yaml
   realtime:
     messaging:
       processing:
         thread-pool-size: 20
         queue-capacity: 2000
   ```

3. Use connection pooling:
   ```yaml
   spring:
     redis:
       lettuce:
         pool:
           max-active: 50
   ```

### Overriding Default Beans

The library uses Spring Boot auto-configuration with conditional bean registration. You can override any default bean by providing your own:

```kotlin
import com.example.messaging.*
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Primary

@Configuration
class CustomMessagingConfig {
    
    // Override default message service
    @Bean
    @Primary
    fun customMessageService(
        redisTemplate: RedisTemplate<String, Any>
    ): MessageService {
        return CustomMessageService(redisTemplate)
    }
    
    // Override default message store with custom implementation
    @Bean
    @Primary
    fun customMessageStore(
        redisTemplate: RedisTemplate<String, Any>
    ): MessageStore {
        return DatabaseMessageStore(dataSource) // Use database instead of Redis
    }
    
    // Override default serializer
    @Bean
    @Primary
    fun customSerializer(): MessageSerializer {
        return AvroMessageSerializer()
    }
    
    // Add custom connection handler
    @Bean
    fun customConnectionHandler(): WebSocketConnectionHandler {
        return object : WebSocketConnectionHandler {
            override fun onConnect(session: WebSocketSession) {
                logger.info("User connected: ${session.principal?.name}")
                // Custom logic
            }
            
            override fun onDisconnect(session: WebSocketSession) {
                logger.info("User disconnected: ${session.principal?.name}")
                // Custom logic
            }
        }
    }
}
```

**Commonly Overridden Beans:**

| Bean Type | Purpose | Default Implementation |
|-----------|---------|----------------------|
| `MessageService` | Send and route messages | `RedisMessageService` |
| `MessageStore` | Store offline messages | `RedisMessageStore` |
| `MessageSerializer` | Serialize message payloads | `JsonMessageSerializer` |
| `MessageAuthenticationProvider` | Authenticate connections | `JwtAuthenticationProvider` |
| `MessageInterceptor` | Intercept message processing | None (optional) |
| `WebSocketConnectionHandler` | Handle connection lifecycle | `DefaultConnectionHandler` |
| `MessageRouter` | Route messages to destinations | `DestinationMessageRouter` |

## Security Considerations

### Authentication

The library supports multiple authentication methods:

**JWT Authentication (Recommended):**
```yaml
realtime:
  messaging:
    security:
      jwt-enabled: true
      jwt-secret: ${JWT_SECRET}
      jwt-issuer: your-app
```

**Custom Authentication:**
```kotlin
@Component
class ApiKeyAuthenticationProvider : MessageAuthenticationProvider {
    override fun authenticate(credentials: String): MessagePrincipal? {
        val apiKey = credentials.removePrefix("ApiKey ")
        return validateApiKey(apiKey)
    }
}
```

### Authorization

Implement destination-level authorization:

```kotlin
@Component
class DestinationAuthorizationInterceptor : MessageInterceptor {
    
    override fun preHandle(context: MessageContext): Boolean {
        val principal = context.principal ?: return false
        
        return when {
            context.destination.startsWith("/admin/") -> 
                principal.hasRole("ADMIN")
            context.destination.startsWith("/user/") -> 
                context.destination.contains(principal.id)
            else -> true
        }
    }
}
```

### Message Encryption

Enable message encryption for sensitive data:

```kotlin
@Bean
fun encryptingSerializer(
    keyProvider: EncryptionKeyProvider
): MessageSerializer {
    return AesEncryptingSerializer(
        delegate = JsonMessageSerializer(),
        keyProvider = keyProvider
    )
}
```

## Performance Tuning

### Recommended Production Settings

```yaml
realtime:
  messaging:
    websocket:
      heartbeat-interval: 20s
      disconnect-delay: 5s
    processing:
      thread-pool-size: 50
      queue-capacity: 5000
      max-message-size: 256KB
    redis:
      connection-pool-size: 50
      subscription-pool-size: 20
      message-ttl: 3d
      max-offline-messages: 500

spring:
  redis:
    lettuce:
      pool:
        max-active: 100
        max-idle: 50
        min-idle: 20
      cluster:
        refresh:
          period: 30s
          adaptive: true

management:
  metrics:
    export:
      prometheus:
        enabled: true
```

### Load Testing

Example load test using k6:

```javascript
import ws from 'k6/ws';
import { check } from 'k6';

export let options = {
  stages: [
    { duration: '2m', target: 1000 },
    { duration: '5m', target: 1000 },
    { duration: '2m', target: 0 },
  ],
};

export default function () {
  const url = 'ws://localhost:8080/ws/messages';
  const response = ws.connect(url, {}, function (socket) {
    socket.on('open', () => {
      socket.send(JSON.stringify({
        type: 'CONNECT',
        headers: { Authorization: 'Bearer ' + __ENV.TOKEN }
      }));
    });

    socket.on('message', (data) => {
      check(data, { 'received message': (d) => d !== null });
    });

    socket.setTimeout(() => {
      socket.close();
    }, 30000);
  });
}
```

## Examples

See the [examples directory](./examples) for complete working examples:

- **[Kotlin Spring Boot Application](./examples/kotlin-app)** - Full-featured example with custom authentication
- **[Java Spring Boot Application](./examples/java-app)** - Java-based implementation
- **[React Client](./examples/react-client)** - React frontend with WebSocket integration
- **[Custom Serialization](./examples/custom-serialization)** - Protocol Buffers example
- **[Multi-Tenant Setup](./examples/multi-tenant)** - Tenant isolation example

## API Reference

Full KDoc/Javadoc API documentation is available at: [API Documentation](./docs/api)

Key interfaces:
- [`MessageService`](./docs/api/MessageService.md) - Send and manage messages
- [`MessageStore`](./docs/api/MessageStore.md) - Store and retrieve offline messages
- [`MessageSerializer`](./docs/api/MessageSerializer.md) - Custom serialization extension
- [`MessageAuthenticationProvider`](./docs/api/MessageAuthenticationProvider.md) - Authentication extension
- [`MessageInterceptor`](./docs/api/MessageInterceptor.md) - Message processing interception

## License

Apache License 2.0

## Support

- **GitHub Issues**: https://github.com/example/spring-boot-realtime-messaging/issues
- **Documentation**: https://docs.example.com/realtime-messaging
- **Stack Overflow**: Tag `spring-boot-realtime-messaging`
