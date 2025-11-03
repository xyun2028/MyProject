# Java Spring Boot Real-Time Messaging Example

This example demonstrates a complete Java-based Spring Boot application using the real-time messaging starter.

## Features Demonstrated

- Manual endpoint usage in Java
- Programmatic message sending
- Custom serialization
- Message interceptors
- REST API integration
- Async message processing

## Running the Example

```bash
./mvnw spring-boot:run
```

The application starts on http://localhost:8080

## Testing

### Send Messages via REST API

```bash
# Send notification to specific user
curl -X POST http://localhost:8080/api/notify/user/user123 \
  -H "Content-Type: application/json" \
  -d '{
    "type": "INFO",
    "message": "Hello from Java REST API",
    "priority": "NORMAL"
  }'

# Send to multiple users
curl -X POST http://localhost:8080/api/notify/batch \
  -H "Content-Type: application/json" \
  -d '{
    "userIds": ["user1", "user2", "user3"],
    "notification": {
      "type": "INFO",
      "message": "Batch notification"
    }
  }'
```

## Project Structure

```
java-app/
├── src/main/java/com/example/demo/
│   ├── Application.java
│   ├── controller/
│   │   └── NotificationController.java
│   ├── service/
│   │   └── MessagingService.java
│   ├── config/
│   │   ├── WebSocketConfig.java
│   │   └── MessageSerializationConfig.java
│   ├── interceptor/
│   │   └── LoggingMessageInterceptor.java
│   └── model/
│       └── Message.java
├── src/main/resources/
│   └── application.properties
├── pom.xml
└── README.md
```
