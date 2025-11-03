# Configuration Guide

This document describes the configuration options for the Real-Time Messaging Starter and provides guidance on tuning for different deployment scenarios.

## Table of Contents

- [Overview](#overview)
- [Configuration Properties](#configuration-properties)
- [Performance Tuning](#performance-tuning)
- [High Concurrency Setup (800+ users)](#high-concurrency-setup-800-users)
- [Production Defaults](#production-defaults)
- [Runtime Overrides](#runtime-overrides)

## Overview

The Real-Time Messaging Starter is designed to be configuration-driven, allowing you to tune connection pools, executor sizes, and batching strategies to match your workload requirements without code changes.

## Configuration Properties

All configuration properties are under the `realtime.messaging` prefix.

### WebSocket Configuration

```yaml
realtime:
  messaging:
    websocket:
      endpoint: /ws/messages              # WebSocket endpoint path
      allowed-origins:                    # CORS allowed origins
        - http://localhost:3000
        - https://app.example.com
      connection-timeout: 30s             # Connection timeout
      max-connections: 1000               # Maximum concurrent connections
```

### Redis Configuration

```yaml
realtime:
  messaging:
    redis:
      pub-sub-channel-prefix: "messaging:"  # Redis channel prefix
      connection-pool-size: 20              # Initial pool size
      max-connection-pool-size: 50          # Maximum pool size
      connection-timeout: 5s                # Connection timeout
      command-timeout: 3s                   # Command execution timeout
      shutdown-timeout: 10s                 # Graceful shutdown timeout
```

### Executor Configuration

```yaml
realtime:
  messaging:
    executor:
      core-pool-size: 10                    # Core thread pool size
      max-pool-size: 50                     # Maximum thread pool size
      queue-capacity: 1000                  # Task queue capacity
      thread-name-prefix: "messaging-"      # Thread name prefix
      await-termination-seconds: 30         # Shutdown wait time
```

### Batching Configuration

```yaml
realtime:
  messaging:
    batching:
      enabled: true                         # Enable message batching
      batch-size: 100                       # Messages per batch
      flush-interval: 100ms                 # Batch flush interval
```

## Performance Tuning

### Connection Pool Sizing

Connection pools should be sized based on your expected concurrent load:

**Formula**: `connection-pool-size = (number of concurrent users / 10) + buffer`

- **Small deployments (< 100 users)**: 10-20 connections
- **Medium deployments (100-500 users)**: 20-50 connections
- **Large deployments (500+ users)**: 50-100 connections

### Executor Thread Pool Sizing

Thread pool sizing depends on CPU cores and workload type:

**CPU-intensive workloads**: `core-pool-size = number of CPU cores`
**I/O-intensive workloads**: `core-pool-size = number of CPU cores * 2`

### Queue Capacity

Queue capacity should accommodate burst traffic:

**Formula**: `queue-capacity = max-pool-size * 20`

- For 50 max threads: 1000 queue capacity
- For 100 max threads: 2000 queue capacity

## High Concurrency Setup (800+ users)

For deployments targeting 800+ concurrent users, use the following configuration:

```yaml
realtime:
  messaging:
    enabled: true
    websocket:
      endpoint: /ws/messages
      allowed-origins:
        - "*"
      connection-timeout: 45s
      max-connections: 1000
    redis:
      pub-sub-channel-prefix: "messaging:"
      connection-pool-size: 50
      max-connection-pool-size: 100
      connection-timeout: 10s
      command-timeout: 5s
      shutdown-timeout: 15s
    executor:
      core-pool-size: 20
      max-pool-size: 100
      queue-capacity: 2000
      thread-name-prefix: "messaging-"
      await-termination-seconds: 60
    batching:
      enabled: true
      batch-size: 200
      flush-interval: 50ms

# Also configure Spring Boot actuator for monitoring
management:
  endpoints:
    web:
      exposure:
        include: health,metrics,prometheus
  endpoint:
    health:
      show-details: always
  metrics:
    export:
      prometheus:
        enabled: true

# Redis connection settings
spring:
  redis:
    host: ${REDIS_HOST:localhost}
    port: ${REDIS_PORT:6379}
    password: ${REDIS_PASSWORD:}
    lettuce:
      pool:
        max-active: 100
        max-idle: 50
        min-idle: 20
        max-wait: 2000ms
```

### Infrastructure Recommendations for 800+ Users

1. **Redis**: Use Redis Cluster or Sentinel for high availability
2. **Application Instances**: Deploy at least 3 instances behind a load balancer
3. **Load Balancer**: Use sticky sessions for WebSocket connections
4. **Resources per instance**:
   - CPU: 4+ cores
   - Memory: 4GB+ heap
   - Network: Low latency (<10ms) to Redis

## Production Defaults

The library ships with sensible production defaults:

```yaml
# Default configuration (automatically applied)
realtime:
  messaging:
    enabled: true
    websocket:
      endpoint: /ws/messages
      allowed-origins: ["*"]
      connection-timeout: 30s
      max-connections: 1000
    redis:
      pub-sub-channel-prefix: "messaging:"
      connection-pool-size: 20
      max-connection-pool-size: 50
      connection-timeout: 5s
      command-timeout: 3s
      shutdown-timeout: 10s
    executor:
      core-pool-size: 10
      max-pool-size: 50
      queue-capacity: 1000
      thread-name-prefix: "messaging-"
      await-termination-seconds: 30
    batching:
      enabled: true
      batch-size: 100
      flush-interval: 100ms
```

These defaults are suitable for:
- Up to 500 concurrent users
- Moderate message throughput (< 1000 messages/second)
- Standard deployment on 2-4 core machines

## Runtime Overrides

You can override configuration at runtime using:

### 1. Environment Variables

```bash
export REALTIME_MESSAGING_EXECUTOR_CORE_POOL_SIZE=20
export REALTIME_MESSAGING_EXECUTOR_MAX_POOL_SIZE=100
export REALTIME_MESSAGING_REDIS_CONNECTION_POOL_SIZE=50
```

### 2. System Properties

```bash
java -jar app.jar \
  -Drealtime.messaging.executor.core-pool-size=20 \
  -Drealtime.messaging.executor.max-pool-size=100 \
  -Drealtime.messaging.redis.connection-pool-size=50
```

### 3. Spring Cloud Config

Use Spring Cloud Config Server to manage configuration centrally:

```yaml
# bootstrap.yml
spring:
  application:
    name: messaging-app
  cloud:
    config:
      uri: http://config-server:8888
```

### 4. Kubernetes ConfigMap

```yaml
apiVersion: v1
kind: ConfigMap
metadata:
  name: messaging-config
data:
  application.yml: |
    realtime:
      messaging:
        executor:
          core-pool-size: 20
          max-pool-size: 100
        redis:
          connection-pool-size: 50
```

## Monitoring and Metrics

The library exposes Micrometer metrics for monitoring:

- `messaging.connections.active` - Active WebSocket connections
- `messaging.queue.depth` - Current message queue depth
- `messaging.redis.connections` - Active Redis connections
- `messaging.redis.subscriptions` - Active pub/sub subscriptions
- `messaging.messages.published` - Total messages published
- `messaging.messages.delivered` - Total messages delivered
- `messaging.messages.failed` - Total failed deliveries
- `messaging.delivery.latency` - Message delivery latency (timer)
- `messaging.redis.operation` - Redis operation duration (timer)

Access metrics at `/actuator/prometheus` or `/actuator/metrics`.

## Health Checks

Health indicator is available at `/actuator/health`:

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

## Troubleshooting

### High Queue Depth

If `messaging.queue.depth` is consistently high:
- Increase `executor.max-pool-size`
- Increase `executor.queue-capacity`
- Consider horizontal scaling

### Connection Pool Exhaustion

If you see connection timeout errors:
- Increase `redis.max-connection-pool-size`
- Check Redis server capacity
- Review connection leak issues

### Memory Issues

If experiencing OOM errors:
- Reduce `executor.max-pool-size`
- Reduce `executor.queue-capacity`
- Increase JVM heap size
- Enable batching with appropriate `batch-size`

## Best Practices

1. **Start with defaults** and tune based on metrics
2. **Monitor metrics** continuously in production
3. **Load test** before deployment to validate configuration
4. **Use batching** for high-throughput scenarios
5. **Enable health checks** for monitoring and alerting
6. **Set appropriate timeouts** to prevent resource exhaustion
7. **Configure graceful shutdown** to avoid message loss
8. **Use environment-specific** configuration files
