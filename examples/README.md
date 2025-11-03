# Examples

This directory contains working examples demonstrating how to use the Spring Boot Real-Time Messaging Starter.

## Available Examples

### 1. [Kotlin Application](./kotlin-app)

A comprehensive Kotlin-based Spring Boot application demonstrating:
- Auto-configuration with YAML properties
- Programmatic message sending via REST API
- Custom authentication provider
- Message interceptors
- Service layer patterns
- Data models with KDoc

**Run it:**
```bash
cd kotlin-app
./gradlew bootRun
```

### 2. [Java Application](./java-app)

A complete Java-based Spring Boot application showing:
- Maven-based project setup
- REST API for message sending
- Async message processing
- Javadoc documentation
- Batch message operations
- Configuration with properties files

**Run it:**
```bash
cd java-app
./mvnw spring-boot:run
```

## Quick Start

### Prerequisites

- JDK 17 or higher
- Redis server running on localhost:6379
- Gradle or Maven (wrappers included)

### Running Redis

**Using Docker:**
```bash
docker run -d -p 6379:6379 --name redis redis:7-alpine
```

**Using Redis CLI:**
```bash
# Start Redis
redis-server

# Verify Redis is running
redis-cli PING  # Should return: PONG
```

### Testing the Examples

Once an example is running, you can test it:

#### 1. Connect via WebSocket

**Browser Console (JavaScript):**
```javascript
const socket = new WebSocket('ws://localhost:8080/ws/messages');
const stompClient = Stomp.over(socket);

stompClient.connect(
    { Authorization: 'Bearer demo-token' },
    function(frame) {
        console.log('Connected: ' + frame);
        
        // Subscribe to notifications
        stompClient.subscribe('/user/queue/notifications', function(message) {
            console.log('Received:', JSON.parse(message.body));
        });
    }
);
```

#### 2. Send Message via REST API

```bash
# Send notification to a user
curl -X POST http://localhost:8080/api/messages/send \
  -H "Content-Type: application/json" \
  -d '{
    "userId": "user123",
    "destination": "/queue/notifications",
    "payload": {
      "type": "INFO",
      "message": "Hello from REST API",
      "timestamp": 1234567890
    }
  }'

# Broadcast announcement
curl -X POST http://localhost:8080/api/messages/broadcast \
  -H "Content-Type: application/json" \
  -d '{
    "destination": "/topic/announcements",
    "payload": {
      "message": "System maintenance in 10 minutes"
    }
  }'
```

#### 3. Check Metrics

```bash
# View health status
curl http://localhost:8080/actuator/health

# View metrics
curl http://localhost:8080/actuator/metrics/messaging.connections.active
curl http://localhost:8080/actuator/metrics/messaging.messages.sent.total
```

## Example Projects

### Kotlin Application Structure

```
kotlin-app/
├── src/main/kotlin/com/example/demo/
│   ├── Application.kt              # Main application entry point
│   ├── controller/
│   │   └── MessageController.kt    # REST API endpoints
│   ├── service/
│   │   └── NotificationService.kt  # Business logic for messaging
│   ├── security/
│   │   └── CustomAuthenticationProvider.kt  # Custom auth
│   └── model/
│       └── Notification.kt         # Message data models
├── src/main/resources/
│   └── application.yml             # Configuration
└── build.gradle.kts                # Gradle build file
```

### Java Application Structure

```
java-app/
├── src/main/java/com/example/demo/
│   ├── Application.java            # Main application entry point
│   ├── controller/
│   │   └── NotificationController.java  # REST API
│   ├── service/
│   │   └── MessagingService.java   # Business logic
│   └── model/
│       └── Message.java            # Data models
├── src/main/resources/
│   └── application.properties      # Configuration
└── pom.xml                         # Maven POM file
```

## Client Examples

### STOMP.js Client (JavaScript)

```html
<!DOCTYPE html>
<html>
<head>
    <title>WebSocket Demo</title>
    <script src="https://cdn.jsdelivr.net/npm/@stomp/stompjs@7/bundles/stomp.umd.min.js"></script>
</head>
<body>
    <h1>Real-Time Messaging Demo</h1>
    <div id="messages"></div>
    
    <script>
        const stompClient = new StompJs.Client({
            brokerURL: 'ws://localhost:8080/ws/messages',
            connectHeaders: {
                Authorization: 'Bearer demo-token'
            },
            debug: function (str) {
                console.log('STOMP: ' + str);
            },
            reconnectDelay: 5000,
            heartbeatIncoming: 4000,
            heartbeatOutgoing: 4000,
        });
        
        stompClient.onConnect = function (frame) {
            console.log('Connected: ' + frame);
            
            // Subscribe to user-specific notifications
            stompClient.subscribe('/user/queue/notifications', function (message) {
                const notification = JSON.parse(message.body);
                displayMessage(notification);
            });
            
            // Subscribe to broadcast announcements
            stompClient.subscribe('/topic/announcements', function (message) {
                const announcement = JSON.parse(message.body);
                displayMessage(announcement);
            });
        };
        
        stompClient.onWebSocketError = function (error) {
            console.error('WebSocket error:', error);
        };
        
        stompClient.onStompError = function (frame) {
            console.error('STOMP error:', frame.headers['message']);
        };
        
        function displayMessage(msg) {
            const div = document.createElement('div');
            div.textContent = JSON.stringify(msg, null, 2);
            document.getElementById('messages').appendChild(div);
        }
        
        stompClient.activate();
    </script>
</body>
</html>
```

### Spring WebSocket Client (Java)

```java
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.*;
import org.springframework.web.socket.client.WebSocketClient;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

public class MessagingClient {
    
    public static void main(String[] args) {
        WebSocketClient client = new StandardWebSocketClient();
        WebSocketStompClient stompClient = new WebSocketStompClient(client);
        stompClient.setMessageConverter(new MappingJackson2MessageConverter());
        
        StompSessionHandler sessionHandler = new StompSessionHandlerAdapter() {
            @Override
            public void afterConnected(StompSession session, StompHeaders connectedHeaders) {
                System.out.println("Connected!");
                
                // Subscribe to notifications
                session.subscribe("/user/queue/notifications", new StompFrameHandler() {
                    @Override
                    public Type getPayloadType(StompHeaders headers) {
                        return Notification.class;
                    }
                    
                    @Override
                    public void handleFrame(StompHeaders headers, Object payload) {
                        Notification notification = (Notification) payload;
                        System.out.println("Received: " + notification);
                    }
                });
            }
            
            @Override
            public void handleException(StompSession session, StompCommand command,
                                       StompHeaders headers, byte[] payload, Throwable exception) {
                exception.printStackTrace();
            }
        };
        
        StompHeaders headers = new StompHeaders();
        headers.add("Authorization", "Bearer demo-token");
        
        stompClient.connect("ws://localhost:8080/ws/messages", headers, sessionHandler);
    }
}
```

### Kotlin Coroutines Client

```kotlin
import kotlinx.coroutines.*
import org.springframework.messaging.converter.MappingJackson2MessageConverter
import org.springframework.messaging.simp.stomp.*
import org.springframework.web.socket.client.standard.StandardWebSocketClient
import org.springframework.web.socket.messaging.WebSocketStompClient

class MessagingClient {
    
    suspend fun connect() = coroutineScope {
        val client = StandardWebSocketClient()
        val stompClient = WebSocketStompClient(client).apply {
            messageConverter = MappingJackson2MessageConverter()
        }
        
        val sessionHandler = object : StompSessionHandlerAdapter() {
            override fun afterConnected(session: StompSession, headers: StompHeaders) {
                println("Connected!")
                
                session.subscribe("/user/queue/notifications", object : StompFrameHandler {
                    override fun getPayloadType(headers: StompHeaders) = Notification::class.java
                    
                    override fun handleFrame(headers: StompHeaders, payload: Any) {
                        val notification = payload as Notification
                        println("Received: $notification")
                    }
                })
            }
        }
        
        val headers = StompHeaders().apply {
            add("Authorization", "Bearer demo-token")
        }
        
        stompClient.connect("ws://localhost:8080/ws/messages", headers, sessionHandler)
    }
}
```

## Common Use Cases

### 1. User Notifications

```kotlin
// Send notification to specific user
messageService.sendToUser(
    userId = "user123",
    destination = "/queue/notifications",
    payload = Notification(
        type = "INFO",
        message = "You have a new message",
        title = "New Message"
    )
)
```

### 2. System Announcements

```kotlin
// Broadcast to all users
messageService.broadcast(
    destination = "/topic/announcements",
    payload = mapOf(
        "type" to "MAINTENANCE",
        "message" to "System maintenance scheduled",
        "timestamp" to System.currentTimeMillis()
    )
)
```

### 3. Real-Time Chat

```kotlin
// Send chat message
messageService.sendToUser(
    userId = recipientId,
    destination = "/queue/chat",
    payload = ChatMessage(
        from = senderId,
        message = "Hello!",
        timestamp = System.currentTimeMillis()
    )
)
```

### 4. Progress Updates

```kotlin
// Send progress updates
fun sendProgressUpdate(userId: String, progress: Int) {
    messageService.sendToUser(
        userId = userId,
        destination = "/queue/progress",
        payload = mapOf(
            "taskId" to taskId,
            "progress" to progress,
            "status" to if (progress == 100) "COMPLETE" else "IN_PROGRESS"
        )
    )
}
```

### 5. Role-Based Notifications

```kotlin
// Notify all admins
messageService.sendToRole(
    role = "ADMIN",
    destination = "/queue/admin-alerts",
    payload = SecurityAlert(
        type = "SUSPICIOUS_ACTIVITY",
        message = "Multiple failed login attempts detected",
        severity = "HIGH"
    )
)
```

## Additional Resources

- [Main Documentation](../README.md)
- [API Reference](../docs/api/)
- [Operations Guide](../docs/OPERATIONS.md)
- [Troubleshooting](../docs/TROUBLESHOOTING.md)

## Contributing

Found an issue or want to add an example? Please open a PR!
