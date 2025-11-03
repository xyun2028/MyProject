# Kotlin Spring Boot Real-Time Messaging Example

This example demonstrates a complete Kotlin-based Spring Boot application using the real-time messaging starter.

## Features Demonstrated

- Manual endpoint usage
- Programmatic message sending
- Custom authentication provider
- Message interceptors
- REST API integration
- WebSocket connection handling

## Running the Example

```bash
./gradlew bootRun
```

The application starts on http://localhost:8080

## Testing

### 1. Connect via WebSocket

```javascript
const socket = new WebSocket('ws://localhost:8080/ws/messages');
const stompClient = Stomp.over(socket);

stompClient.connect({ 
    Authorization: 'Bearer demo-token' 
}, function(frame) {
    console.log('Connected: ' + frame);
    
    // Subscribe to user notifications
    stompClient.subscribe('/user/queue/notifications', function(message) {
        console.log('Notification:', JSON.parse(message.body));
    });
});
```

### 2. Send Messages via REST API

```bash
# Send notification to specific user
curl -X POST http://localhost:8080/api/messages/send \
  -H "Content-Type: application/json" \
  -d '{
    "userId": "user123",
    "destination": "/queue/notifications",
    "payload": {
      "type": "INFO",
      "message": "Hello from REST API"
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

## Project Structure

```
kotlin-app/
├── src/main/kotlin/com/example/demo/
│   ├── Application.kt
│   ├── config/
│   │   ├── WebSocketConfig.kt
│   │   └── SecurityConfig.kt
│   ├── controller/
│   │   └── MessageController.kt
│   ├── service/
│   │   └── NotificationService.kt
│   ├── security/
│   │   └── CustomAuthenticationProvider.kt
│   └── model/
│       └── Notification.kt
├── src/main/resources/
│   └── application.yml
├── build.gradle.kts
└── README.md
```
