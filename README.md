# SSE Push Spring Boot Starter

A Spring Boot starter library for Server-Sent Events (SSE) with support for coroutines, virtual threads, Redis distribution, and JWT authentication.

## Features

- 🚀 **Easy Integration**: Auto-configuration with sensible defaults
- ⚡ **High Performance**: Virtual threads support (Java 21+) and coroutine-based message dispatch
- 🔄 **Connection Management**: Thread-safe connection registry with lifecycle callbacks
- 💓 **Heartbeat**: Configurable heartbeat mechanism to keep connections alive
- 🎯 **Flexible Messaging**: Broadcast, targeted, and filtered message delivery
- 🔒 **Security**: JWT authentication support with multiple extraction strategies
- 📊 **Observability**: Structured logging with MDC context propagation
- 🔌 **Extensible**: Redis support for distributed SSE (optional)

## Quick Start

### Add Dependency

```kotlin
dependencies {
    implementation("com.example:sse-push-spring-boot-starter:1.0.0")
}
```

### Configuration

Add to your `application.yml`:

```yaml
sse:
  push:
    enabled: true
    endpoint:
      path: /sse/events
      auto-register: true
    heartbeat:
      enabled: true
      interval: 30s
    scaling:
      max-connections: 10000
      use-virtual-threads: true
```

### Basic Usage

#### Connecting to SSE Endpoint

```javascript
const eventSource = new EventSource('/sse/events?connectionId=user-123');

eventSource.addEventListener('connected', (event) => {
  console.log('Connected:', JSON.parse(event.data));
});

eventSource.addEventListener('message', (event) => {
  console.log('Message:', JSON.parse(event.data));
});
```

#### Sending Messages

```kotlin
@Service
class NotificationService(
    private val sseMessageService: SseMessageService
) {
    suspend fun notifyUser(userId: String, notification: Notification) {
        sseMessageService.sendToConnection(
            connectionId = "user-$userId",
            event = "notification",
            data = notification
        )
    }
    
    suspend fun broadcastAnnouncement(announcement: Announcement) {
        sseMessageService.broadcast(
            event = "announcement",
            data = announcement
        )
    }
    
    suspend fun notifyAdmins(alert: Alert) {
        sseMessageService.sendToMatching(
            predicate = { metadata -> metadata["role"] == "admin" },
            event = "alert",
            data = alert
        )
    }
}
```

## Configuration Properties

| Property | Default | Description |
|----------|---------|-------------|
| `sse.push.enabled` | `true` | Enable/disable SSE push functionality |
| `sse.push.endpoint.path` | `/sse/events` | SSE endpoint path |
| `sse.push.endpoint.auto-register` | `true` | Auto-register default controller |
| `sse.push.heartbeat.enabled` | `true` | Enable heartbeat messages |
| `sse.push.heartbeat.interval` | `30s` | Heartbeat interval |
| `sse.push.timeout.connection` | `30m` | Connection timeout |
| `sse.push.timeout.send-message` | `5s` | Message send timeout |
| `sse.push.scaling.max-connections` | `10000` | Maximum concurrent connections |
| `sse.push.scaling.use-virtual-threads` | `true` | Use virtual threads when available |
| `sse.push.redis.enabled` | `false` | Enable Redis-based distribution |
| `sse.push.jwt.enabled` | `false` | Enable JWT authentication |

## Advanced Usage

### Custom Controller

Disable auto-registration and create your own controller:

```yaml
sse:
  push:
    endpoint:
      auto-register: false
```

```kotlin
@RestController
class CustomSseController(
    private val connectionManager: SseConnectionManager
) {
    @GetMapping("/api/events")
    fun connect(@AuthenticationPrincipal user: User): SseEmitter {
        val emitter = SseEmitter()
        val metadata = mapOf(
            "userId" to user.id,
            "role" to user.role
        )
        connectionManager.register("user-${user.id}", emitter, metadata)
        return emitter
    }
}
```

### JWT Authentication

```yaml
sse:
  push:
    jwt:
      enabled: true
      secret: your-secret-key
      extraction-strategy: header  # or "query" or "cookie"
      header-name: Authorization
```

### Redis Distribution

```yaml
sse:
  push:
    redis:
      enabled: true
      topic: sse:events
      sync-connection-registry: true
```

## Architecture

- **SseConnectionManager**: Manages SSE emitter lifecycle and connection registry
- **SseMessageService**: Handles message serialization and dispatch with coroutines
- **SsePushController**: REST endpoint for establishing SSE connections
- **SsePushAutoConfiguration**: Spring Boot auto-configuration with conditional bean registration

## Testing

The library includes comprehensive unit tests for all components:

- Properties binding tests
- Connection lifecycle tests
- Message dispatch tests with mock emitters
- Controller endpoint tests
- Auto-configuration tests

## Requirements

- Java 17+
- Spring Boot 3.2+
- Kotlin 1.9+

## License

This project is licensed under the MIT License.
