# Troubleshooting Guide

This guide helps diagnose and resolve common issues with the Spring Boot Real-Time Messaging system.

## Table of Contents

- [Messages Not Delivered](#messages-not-delivered)
- [Connection Issues](#connection-issues)
- [Performance Problems](#performance-problems)
- [Redis Issues](#redis-issues)
- [Memory Issues](#memory-issues)
- [Authentication Failures](#authentication-failures)
- [Debugging Tools](#debugging-tools)

## Messages Not Delivered

### Symptom: Messages sent but clients don't receive them

**Diagnostic Steps:**

1. **Check if user is connected**
   ```bash
   curl http://localhost:8080/actuator/metrics/messaging.connections.active
   ```

2. **Verify message was sent**
   ```bash
   # Check sent message count
   curl http://localhost:8080/actuator/metrics/messaging.messages.sent.total
   ```

3. **Check for errors**
   ```bash
   # Check error count
   curl http://localhost:8080/actuator/metrics/messaging.messages.failed.total
   
   # Check application logs
   tail -f logs/application.log | grep ERROR
   ```

4. **Inspect Redis**
   ```bash
   # Check if message queued for offline user
   redis-cli LLEN messaging:offline:user123
   
   # View queued messages
   redis-cli LRANGE messaging:offline:user123 0 -1
   ```

**Common Causes and Solutions:**

| Cause | Solution |
|-------|----------|
| User offline | Messages are queued - verify with Redis inspection |
| Wrong destination | Check destination path matches client subscription |
| Serialization error | Check logs for `MessageSerializationException` |
| Redis connection lost | Verify Redis health check |
| Message too large | Check against `max-message-size` configuration |
| Client not subscribed | Verify client subscription path |

**Solutions:**

```kotlin
// Enable debug logging
logging:
  level:
    com.example.messaging: DEBUG
    org.springframework.messaging: DEBUG
    org.springframework.web.socket: DEBUG

// Verify user online status
val isOnline = messageService.isUserOnline("user123")
logger.info("User online: $isOnline")

// Check queued message count
val queuedCount = redisMessageStore.getQueuedMessageCount("user123")
logger.info("Queued messages: $queuedCount")
```

### Symptom: Messages delivered with delay

**Diagnostic Steps:**

1. **Check delivery latency**
   ```promql
   histogram_quantile(0.95, 
     rate(messaging_delivery_duration_seconds_bucket[5m]))
   ```

2. **Check queue size**
   ```bash
   curl http://localhost:8080/actuator/metrics/messaging.queue.size
   ```

3. **Check Redis latency**
   ```bash
   redis-cli --latency
   redis-cli --latency-history
   ```

**Solutions:**

```yaml
# Increase thread pool size
realtime:
  messaging:
    processing:
      thread-pool-size: 50      # Increase from default 10
      queue-capacity: 5000      # Increase queue capacity

# Optimize Redis connection pool
spring:
  redis:
    lettuce:
      pool:
        max-active: 100
        max-idle: 50
```

## Connection Issues

### Symptom: WebSocket connections failing

**Diagnostic Steps:**

1. **Check endpoint configuration**
   ```bash
   curl http://localhost:8080/actuator/health
   ```

2. **Verify CORS settings**
   ```yaml
   realtime:
     messaging:
       websocket:
         allowed-origins:
           - http://localhost:3000  # Add your client origin
   ```

3. **Check load balancer configuration**
   - Ensure WebSocket upgrade headers are forwarded
   - Verify timeout settings (should be > heartbeat interval)
   - Check if sticky sessions are enabled

**Common Errors:**

| Error | Cause | Solution |
|-------|-------|----------|
| 403 Forbidden | CORS misconfiguration | Add client origin to `allowed-origins` |
| 401 Unauthorized | Authentication failure | Check authentication token |
| 404 Not Found | Wrong endpoint path | Verify endpoint matches configuration |
| 503 Service Unavailable | All instances down | Check application health |
| Connection timeout | Load balancer timeout | Increase timeout or reduce heartbeat interval |

**Example Client Connection:**

```javascript
// Correct connection with authentication
const socket = new WebSocket('ws://localhost:8080/ws/messages');
const stompClient = Stomp.over(socket);

stompClient.connect(
    { Authorization: 'Bearer ' + token },
    function(frame) {
        console.log('Connected: ' + frame);
    },
    function(error) {
        console.error('Connection error:', error);
        // Check error.headers for details
    }
);
```

### Symptom: Connections dropping frequently

**Diagnostic Steps:**

1. **Check heartbeat configuration**
   ```yaml
   realtime:
     messaging:
       websocket:
         heartbeat-interval: 25s
   ```

2. **Monitor connection duration**
   ```promql
   messaging_connection_duration_seconds
   ```

3. **Check for network issues**
   ```bash
   # Monitor network packet loss
   ping -c 100 your-server.com
   
   # Check for connection resets
   netstat -s | grep -i reset
   ```

**Solutions:**

```yaml
# Adjust heartbeat settings
realtime:
  messaging:
    websocket:
      heartbeat-interval: 20s  # More frequent heartbeats
      disconnect-delay: 5s     # Faster disconnect detection

# Enable SockJS fallback
realtime:
  messaging:
    websocket:
      sockjs-enabled: true
```

```javascript
// Client-side reconnection logic
let reconnectAttempts = 0;
const maxReconnectAttempts = 5;

function connect() {
    const socket = new WebSocket('ws://localhost:8080/ws/messages');
    
    socket.onclose = function() {
        if (reconnectAttempts < maxReconnectAttempts) {
            reconnectAttempts++;
            const delay = Math.min(1000 * Math.pow(2, reconnectAttempts), 30000);
            console.log(`Reconnecting in ${delay}ms...`);
            setTimeout(connect, delay);
        }
    };
    
    socket.onopen = function() {
        reconnectAttempts = 0;
        console.log('Connected');
    };
}
```

## Performance Problems

### Symptom: High CPU usage

**Diagnostic Steps:**

1. **Profile the application**
   ```bash
   # Enable JMX
   java -Dcom.sun.management.jmxremote \
        -Dcom.sun.management.jmxremote.port=9010 \
        -Dcom.sun.management.jmxremote.authenticate=false \
        -jar app.jar
   
   # Connect with JVisualVM or JProfiler
   ```

2. **Check message throughput**
   ```promql
   rate(messaging_messages_sent_total[1m])
   ```

3. **Check thread pool utilization**
   ```bash
   curl http://localhost:8080/actuator/metrics/messaging.processing.active.threads
   ```

**Solutions:**

```yaml
# Optimize thread pool
realtime:
  messaging:
    processing:
      thread-pool-size: 50
      queue-capacity: 5000

# Use async processing
spring:
  task:
    execution:
      pool:
        core-size: 20
        max-size: 50
        queue-capacity: 1000
```

```kotlin
// Batch message sending for efficiency
@Async
fun sendBatchNotifications(notifications: List<Notification>) {
    val batchMessages = notifications.map { notification ->
        BatchMessage(
            userId = notification.userId,
            destination = "/queue/notifications",
            payload = notification
        )
    }
    messageService.sendBatch(batchMessages)
}
```

### Symptom: High memory usage

See [Memory Issues](#memory-issues) section below.

### Symptom: Slow message delivery

**Diagnostic Steps:**

1. **Check P95 latency**
   ```promql
   histogram_quantile(0.95, 
     rate(messaging_delivery_duration_seconds_bucket[5m]))
   ```

2. **Check Redis latency**
   ```bash
   redis-cli --latency
   # Should be < 1ms for local Redis
   ```

3. **Check serialization overhead**
   ```bash
   # Enable serialization metrics
   curl http://localhost:8080/actuator/metrics/messaging.serialization.duration
   ```

**Solutions:**

```yaml
# Use binary serialization
realtime:
  messaging:
    serialization:
      format: PROTOBUF  # Or MSGPACK

# Optimize Redis
spring:
  redis:
    lettuce:
      pool:
        max-active: 100
        min-idle: 20
```

## Redis Issues

### Symptom: Redis connection failures

**Diagnostic Steps:**

1. **Test Redis connectivity**
   ```bash
   redis-cli -h localhost -p 6379 PING
   # Should return: PONG
   ```

2. **Check Redis health**
   ```bash
   curl http://localhost:8080/actuator/health/redis
   ```

3. **Check Redis logs**
   ```bash
   tail -f /var/log/redis/redis-server.log
   ```

**Common Issues:**

| Issue | Solution |
|-------|----------|
| Connection refused | Check Redis is running: `systemctl status redis` |
| Authentication failed | Verify password in configuration |
| Timeout | Increase timeout or check network latency |
| Too many connections | Increase Redis `maxclients` setting |

**Solutions:**

```yaml
# Increase connection timeout
spring:
  redis:
    timeout: 5s
    lettuce:
      pool:
        max-active: 100

# Configure connection retry
realtime:
  messaging:
    redis:
      connection-timeout: 5s
      command-timeout: 3s
      retry-attempts: 3
```

### Symptom: Redis running out of memory

**Diagnostic Steps:**

1. **Check Redis memory usage**
   ```bash
   redis-cli INFO memory
   ```

2. **Check offline message queues**
   ```bash
   redis-cli --scan --pattern "messaging:offline:*" | wc -l
   ```

3. **Check largest keys**
   ```bash
   redis-cli --bigkeys
   ```

**Solutions:**

```yaml
# Reduce message TTL
realtime:
  messaging:
    redis:
      message-ttl: 24h          # Reduce from default 7d
      max-offline-messages: 100  # Limit per-user queue

# Configure Redis eviction
# In redis.conf:
# maxmemory 2gb
# maxmemory-policy allkeys-lru
```

```bash
# Clear old offline messages
redis-cli --scan --pattern "messaging:offline:*" | while read key; do
    redis-cli LTRIM "$key" 0 99  # Keep only 100 most recent
done
```

## Memory Issues

### Symptom: OutOfMemoryError

**Diagnostic Steps:**

1. **Generate heap dump**
   ```bash
   jmap -dump:live,format=b,file=heapdump.hprof <pid>
   ```

2. **Analyze with Eclipse MAT or JVisualVM**

3. **Check memory metrics**
   ```bash
   curl http://localhost:8080/actuator/metrics/jvm.memory.used
   curl http://localhost:8080/actuator/metrics/jvm.memory.max
   ```

**Common Causes:**

| Cause | Solution |
|-------|----------|
| Too many connections | Limit max connections or increase heap size |
| Message queue overflow | Increase queue capacity or reduce message size |
| Memory leak | Update library version or report bug |
| Large messages | Implement message size limits |

**Solutions:**

```bash
# Increase heap size
java -Xms2g -Xmx4g -jar app.jar

# Enable GC logging
java -Xlog:gc*:file=gc.log -jar app.jar
```

```yaml
# Limit message sizes
realtime:
  messaging:
    processing:
      max-message-size: 64KB

# Reduce connection overhead
realtime:
  messaging:
    websocket:
      disconnect-delay: 5s  # Close idle connections faster
```

### Symptom: Memory leaks

**Diagnostic Steps:**

1. **Monitor memory over time**
   ```promql
   jvm_memory_used_bytes{area="heap"}
   ```

2. **Check for thread leaks**
   ```bash
   jstack <pid> | grep "Thread count"
   ```

3. **Profile with async-profiler**
   ```bash
   ./profiler.sh -d 30 -f flamegraph.html <pid>
   ```

**Solutions:**

- Update to latest library version
- Check for unclosed resources in custom code
- Report issue with heap dump

## Authentication Failures

### Symptom: 401 Unauthorized on connection

**Diagnostic Steps:**

1. **Check authentication configuration**
   ```yaml
   realtime:
     messaging:
       security:
         authentication-required: true
   ```

2. **Verify token format**
   ```javascript
   // Correct format
   { Authorization: 'Bearer eyJhbGc...' }
   
   // Incorrect
   { Authorization: 'eyJhbGc...' }  // Missing "Bearer"
   ```

3. **Check authentication provider logs**
   ```bash
   tail -f logs/application.log | grep "Authentication"
   ```

**Solutions:**

```kotlin
// Add debug logging to authentication provider
@Component
class JwtAuthenticationProvider : MessageAuthenticationProvider {
    override fun authenticate(credentials: String): MessagePrincipal? {
        logger.debug("Authenticating with credentials: ${credentials.take(20)}...")
        
        try {
            // Validate token
            val principal = validateToken(credentials)
            logger.info("Authentication successful for user: ${principal.id}")
            return principal
        } catch (e: Exception) {
            logger.error("Authentication failed", e)
            return null
        }
    }
}
```

```yaml
# Disable authentication for testing (dev only!)
realtime:
  messaging:
    security:
      authentication-required: false
```

## Debugging Tools

### Enable Debug Logging

```yaml
logging:
  level:
    com.example.messaging: DEBUG
    org.springframework.messaging: DEBUG
    org.springframework.web.socket: DEBUG
    io.lettuce: DEBUG  # Redis client
```

### JMX Monitoring

```bash
# Enable JMX
java -Dcom.sun.management.jmxremote=true \
     -Dcom.sun.management.jmxremote.port=9010 \
     -Dcom.sun.management.jmxremote.ssl=false \
     -Dcom.sun.management.jmxremote.authenticate=false \
     -jar app.jar
```

### Redis Monitoring

```bash
# Monitor Redis commands in real-time
redis-cli MONITOR

# Check slow queries
redis-cli SLOWLOG GET 10

# Get Redis stats
redis-cli INFO stats
```

### Network Debugging

```bash
# Capture WebSocket traffic
tcpdump -i any -s 0 -w websocket.pcap 'tcp port 8080'

# Analyze with Wireshark
wireshark websocket.pcap
```

### Load Testing

```javascript
// k6 load test script
import ws from 'k6/ws';
import { check } from 'k6';

export let options = {
    stages: [
        { duration: '1m', target: 100 },
        { duration: '3m', target: 100 },
        { duration: '1m', target: 0 },
    ],
};

export default function () {
    const url = 'ws://localhost:8080/ws/messages';
    
    const response = ws.connect(url, {}, function (socket) {
        socket.on('open', function open() {
            console.log('connected');
            socket.send(JSON.stringify({
                type: 'CONNECT',
                headers: { Authorization: 'Bearer test-token' }
            }));
        });
        
        socket.on('message', function (data) {
            check(data, { 'message received': (d) => d !== null });
        });
        
        socket.setTimeout(function () {
            socket.close();
        }, 60000);
    });
}
```

## Getting Help

If you can't resolve the issue:

1. **Check existing issues**: https://github.com/example/spring-boot-realtime-messaging/issues
2. **Enable debug logging** and capture logs
3. **Collect diagnostic information**:
   - Application logs
   - Health check output
   - Metrics snapshot
   - Configuration files
   - Redis INFO output
4. **Create a minimal reproduction** if possible
5. **Open an issue** with all diagnostic information

## Common Configuration Mistakes

| Mistake | Impact | Correct Configuration |
|---------|--------|----------------------|
| CORS not configured | Connection refused | Add client origins to `allowed-origins` |
| Heartbeat > LB timeout | Connections drop | Ensure heartbeat < timeout |
| Small thread pool | Poor performance | Increase `thread-pool-size` |
| No Redis password | Security risk | Set Redis password |
| Large message TTL | Memory issues | Reduce `message-ttl` |
| Wrong endpoint path | 404 errors | Match client and server paths |
| No authentication | Security risk | Enable authentication in production |
