# Spring Boot Real-Time Messaging Starter

A production-ready Spring Boot starter library for building real-time messaging and notification systems with WebSocket support, Redis-backed message persistence, and comprehensive operational features.

## Features

✅ **Graceful Shutdown** - Ensures emitters complete, Redis listeners unsubscribe, and executors close without dropping in-flight messages  
✅ **Micrometer Metrics** - Connection counts, message throughput, delivery latency, queue depth  
✅ **Health Indicators** - Reports Redis connectivity and pub/sub listener status  
✅ **Structured Logging** - MDC values (userId, messageId, origin) for distributed tracing  
✅ **Configuration-Driven** - Tunable connection pools, executor sizes, and batching strategies  
✅ **High Concurrency** - Tested and configured for 800+ concurrent users  
✅ **Comprehensive Tests** - Unit and integration tests for lifecycle management and metrics

## Quick Start

### 1. Add Dependency

```kotlin
dependencies {
    implementation("com.example:spring-boot-starter-realtime-messaging:1.0.0")
    implementation("org.springframework.boot:spring-boot-starter-data-redis")
}
```

### 2. Configure Application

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

management:
  endpoints:
    web:
      exposure:
        include: health,metrics,prometheus
```

### 3. Send Messages

```kotlin
@Service
class NotificationService(
    private val messageService: MessageService
) {
    fun notifyUser(userId: String, notification: Any) {
        messageService.sendToUser(
            userId = userId,
            destination = "/queue/notifications",
            payload = notification
        )
    }
}
```

## Operational Readiness

### Graceful Shutdown

The library implements comprehensive graceful shutdown:

1. **WebSocket connections** are closed cleanly with proper status codes
2. **Redis pub/sub listeners** are unsubscribed before shutdown
3. **Executor service** waits for in-flight tasks to complete
4. **No message loss** during shutdown with configurable timeout

```yaml
realtime:
  messaging:
    redis:
      shutdown-timeout: 10s
    executor:
      await-termination-seconds: 30
```

### Metrics

All metrics are exposed via Micrometer and available at `/actuator/prometheus`:

- `messaging.connections.active` - Active WebSocket connections (Gauge)
- `messaging.queue.depth` - Current message queue depth (Gauge)
- `messaging.redis.connections` - Active Redis connections (Gauge)
- `messaging.redis.subscriptions` - Active subscriptions (Gauge)
- `messaging.messages.published` - Total published messages (Counter)
- `messaging.messages.delivered` - Total delivered messages (Counter)
- `messaging.messages.failed` - Total failed deliveries (Counter)
- `messaging.delivery.latency` - Message delivery time (Timer)
- `messaging.redis.operation` - Redis operation duration (Timer)

### Health Checks

Health indicator reports system status at `/actuator/health`:

```json
{
  "status": "UP",
  "components": {
    "messaging": {
      "status": "UP",
      "details": {
        "redis": "connected",
        "activeConnections": 245,
        "queueDepth": 12,
        "redisConnections": 45,
        "activeSubscriptions": 8
      }
    }
  }
}
```

### Structured Logging

All operations include MDC context for distributed tracing:

```
[userId=user123] [messageId=msg-456] [origin=web-app] Processing message operation: sendToUser
```

MDC fields automatically propagate to log aggregation systems (ELK, Splunk, etc.).

## Configuration

### Basic Configuration

```yaml
realtime:
  messaging:
    enabled: true
    websocket:
      endpoint: /ws/messages
      connection-timeout: 30s
      max-connections: 1000
    redis:
      connection-pool-size: 20
      max-connection-pool-size: 50
    executor:
      core-pool-size: 10
      max-pool-size: 50
      queue-capacity: 1000
```

### High Concurrency (800+ Users)

```yaml
realtime:
  messaging:
    websocket:
      max-connections: 1000
    redis:
      connection-pool-size: 50
      max-connection-pool-size: 100
    executor:
      core-pool-size: 20
      max-pool-size: 100
      queue-capacity: 2000
    batching:
      enabled: true
      batch-size: 200
      flush-interval: 50ms
```

See [CONFIGURATION.md](CONFIGURATION.md) for complete tuning guide.

## Testing

### Unit Tests

```bash
./gradlew test
```

### Integration Tests

Integration tests use Testcontainers for Redis:

```bash
./gradlew integrationTest
```

### Test Coverage

The library includes comprehensive tests:
- Lifecycle management tests
- Metrics registration tests
- Health indicator behavior tests
- Graceful shutdown tests
- MDC context propagation tests
- Redis pub/sub integration tests

## Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                     Application Layer                        │
│                   (Your Spring Boot App)                     │
└─────────────────────────────────────────────────────────────┘
                            │
                            │ MessageService API
                            ▼
┌─────────────────────────────────────────────────────────────┐
│              Real-Time Messaging Starter                     │
│                                                               │
│  ┌────────────────┐  ┌──────────────┐  ┌─────────────────┐ │
│  │   WebSocket    │  │    Redis     │  │    Metrics &    │ │
│  │  Connection    │  │   Message    │  │     Health      │ │
│  │   Manager      │  │    Broker    │  │   Indicators    │ │
│  └────────────────┘  └──────────────┘  └─────────────────┘ │
│                                                               │
│  ┌────────────────────────────────────────────────────────┐ │
│  │           Graceful Shutdown Handler                     │ │
│  └────────────────────────────────────────────────────────┘ │
└─────────────────────────────────────────────────────────────┘
                            │
                            │
           ┌────────────────┴────────────────┐
           ▼                                  ▼
    ┌─────────────┐                   ┌─────────────┐
    │  WebSocket  │                   │    Redis    │
    │   Clients   │                   │   Server    │
    └─────────────┘                   └─────────────┘
```

## Requirements

- Java 17+
- Spring Boot 3.2+
- Redis 6.0+
- Kotlin 1.9+ (optional, Java fully supported)

## License

Apache License 2.0

## Support

For issues and questions, please open a GitHub issue.
