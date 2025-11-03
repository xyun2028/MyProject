# Operational Guide

This guide covers operational considerations for running the Spring Boot Real-Time Messaging system in production environments.

## Table of Contents

- [Deployment Architecture](#deployment-architecture)
- [Scaling with Redis](#scaling-with-redis)
- [Monitoring and Metrics](#monitoring-and-metrics)
- [Health Checks](#health-checks)
- [Performance Tuning](#performance-tuning)
- [Troubleshooting](#troubleshooting)
- [Security Hardening](#security-hardening)
- [Disaster Recovery](#disaster-recovery)

## Deployment Architecture

### Single Instance Deployment

Simplest deployment for development or small-scale applications:

```
┌─────────────┐         ┌──────────────┐         ┌─────────┐
│   Clients   │────────▶│ Spring Boot  │────────▶│  Redis  │
│  (WebSocket)│         │   Instance   │         │  Single │
└─────────────┘         └──────────────┘         └─────────┘
```

**Pros:**
- Simple to deploy and manage
- Lower infrastructure costs
- Easier debugging

**Cons:**
- Single point of failure
- Limited scalability
- No high availability

### Multi-Instance with Load Balancer

Recommended for production deployments:

```
                        ┌──────────────┐
                   ┌───▶│ Spring Boot  │─────┐
                   │    │  Instance 1  │     │
┌─────────────┐   │    └──────────────┘     │    ┌─────────────┐
│   Clients   │───┤                          ├───▶│    Redis    │
│  (WebSocket)│   │    ┌──────────────┐     │    │   Cluster   │
└─────────────┘   ├───▶│ Spring Boot  │─────┤    └─────────────┘
                   │    │  Instance 2  │     │
                   │    └──────────────┘     │
                   │                          │
                   │    ┌──────────────┐     │
                   └───▶│ Spring Boot  │─────┘
                        │  Instance N  │
                        └──────────────┘
             ↑
      Load Balancer
```

**Key Components:**

1. **Load Balancer Configuration**
   - Enable sticky sessions (session affinity) for WebSocket connections
   - Configure health check endpoint: `/actuator/health`
   - Set appropriate timeout values (> WebSocket heartbeat interval)

2. **Redis Cluster**
   - 3+ master nodes for fault tolerance
   - Read replicas for improved read performance
   - Automatic failover with Redis Sentinel or Cluster mode

3. **Application Instances**
   - Horizontally scalable
   - Stateless (all state in Redis)
   - Auto-scaling based on CPU/connections

### Kubernetes Deployment

Example Kubernetes configuration:

```yaml
# deployment.yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: realtime-messaging-app
spec:
  replicas: 3
  selector:
    matchLabels:
      app: realtime-messaging
  template:
    metadata:
      labels:
        app: realtime-messaging
    spec:
      containers:
      - name: app
        image: your-registry/realtime-messaging-app:1.0.0
        ports:
        - containerPort: 8080
          name: http
        env:
        - name: SPRING_REDIS_HOST
          value: redis-cluster
        - name: SPRING_REDIS_PORT
          value: "6379"
        - name: REALTIME_MESSAGING_ENABLED
          value: "true"
        resources:
          requests:
            memory: "512Mi"
            cpu: "500m"
          limits:
            memory: "1Gi"
            cpu: "1000m"
        livenessProbe:
          httpGet:
            path: /actuator/health/liveness
            port: 8080
          initialDelaySeconds: 30
          periodSeconds: 10
        readinessProbe:
          httpGet:
            path: /actuator/health/readiness
            port: 8080
          initialDelaySeconds: 20
          periodSeconds: 5
---
# service.yaml
apiVersion: v1
kind: Service
metadata:
  name: realtime-messaging-service
spec:
  type: LoadBalancer
  sessionAffinity: ClientIP  # Sticky sessions for WebSocket
  ports:
  - port: 80
    targetPort: 8080
    protocol: TCP
  selector:
    app: realtime-messaging
---
# hpa.yaml
apiVersion: autoscaling/v2
kind: HorizontalPodAutoscaler
metadata:
  name: realtime-messaging-hpa
spec:
  scaleTargetRef:
    apiVersion: apps/v1
    kind: Deployment
    name: realtime-messaging-app
  minReplicas: 3
  maxReplicas: 10
  metrics:
  - type: Resource
    resource:
      name: cpu
      target:
        type: Utilization
        averageUtilization: 70
  - type: Pods
    pods:
      metric:
        name: messaging_connections_active
      target:
        type: AverageValue
        averageValue: "1000"
```

## Scaling with Redis

### Redis Configuration for Scale

#### Single Redis Instance

For development or small deployments:

```yaml
spring:
  redis:
    host: localhost
    port: 6379
    password: ${REDIS_PASSWORD}
    lettuce:
      pool:
        max-active: 20
        max-idle: 10
        min-idle: 5
      shutdown-timeout: 100ms
```

#### Redis Sentinel (High Availability)

For production deployments requiring failover:

```yaml
spring:
  redis:
    sentinel:
      master: mymaster
      nodes:
        - sentinel-1:26379
        - sentinel-2:26379
        - sentinel-3:26379
    password: ${REDIS_PASSWORD}
    lettuce:
      pool:
        max-active: 50
        max-idle: 20
        min-idle: 10
```

#### Redis Cluster (Sharding + HA)

For large-scale deployments:

```yaml
spring:
  redis:
    cluster:
      nodes:
        - redis-node-1:6379
        - redis-node-2:6379
        - redis-node-3:6379
        - redis-node-4:6379
        - redis-node-5:6379
        - redis-node-6:6379
      max-redirects: 3
    password: ${REDIS_PASSWORD}
    lettuce:
      pool:
        max-active: 100
        max-idle: 50
        min-idle: 20
      cluster:
        refresh:
          period: 30s
          adaptive: true

realtime:
  messaging:
    redis:
      connection-pool-size: 100
      subscription-pool-size: 50
```

### Redis Capacity Planning

**Memory Requirements:**

```
Total Memory = (Active Connections × Connection Metadata) + (Queued Messages × Average Message Size)
```

Example calculation:
- 10,000 active connections × 1 KB = 10 MB
- 50,000 queued messages × 2 KB = 100 MB
- Overhead (20%) = 22 MB
- **Total: ~132 MB**

**Recommended Redis Configuration:**

```bash
# /etc/redis/redis.conf

# Memory
maxmemory 2gb
maxmemory-policy allkeys-lru

# Persistence (for durability)
save 900 1
save 300 10
save 60 10000
appendonly yes
appendfsync everysec

# Performance
tcp-backlog 511
timeout 300
tcp-keepalive 300

# Pub/Sub
notify-keyspace-events Ex

# Network
bind 0.0.0.0
protected-mode yes
requirepass your-secure-password
```

### Connection Pool Tuning

Optimize Redis connection pools based on load:

```yaml
realtime:
  messaging:
    redis:
      # Connection pool for general operations
      connection-pool-size: ${REDIS_POOL_SIZE:50}
      
      # Separate pool for pub/sub subscriptions
      subscription-pool-size: ${REDIS_SUB_POOL_SIZE:20}
      
      # Connection timeout
      connection-timeout: 5s
      
      # Command timeout
      command-timeout: 3s

spring:
  redis:
    lettuce:
      pool:
        # Maximum active connections
        max-active: ${REDIS_POOL_SIZE:50}
        
        # Maximum idle connections
        max-idle: 25
        
        # Minimum idle connections (warm pool)
        min-idle: 10
        
        # Maximum wait time for connection
        max-wait: 1s
        
        # Enable connection validation
        test-on-borrow: true
        test-on-return: false
        test-while-idle: true
        
        # Idle connection eviction
        time-between-eviction-runs: 30s
        min-evictable-idle-time: 60s
```

## Monitoring and Metrics

### Prometheus Metrics

The library exposes comprehensive metrics via Micrometer:

#### Connection Metrics

```promql
# Active WebSocket connections
messaging_connections_active

# Total connections (counter)
messaging_connections_total

# Failed connection attempts
messaging_connections_failed_total

# Connection duration histogram
messaging_connection_duration_seconds
```

#### Message Metrics

```promql
# Messages sent (counter)
messaging_messages_sent_total{destination="/queue/notifications"}

# Messages delivered successfully
messaging_messages_delivered_total

# Message delivery failures
messaging_messages_failed_total

# Messages queued for offline users
messaging_messages_queued_total

# Message size distribution
messaging_message_size_bytes
```

#### Performance Metrics

```promql
# Message processing duration
messaging_processing_duration_seconds

# End-to-end delivery time
messaging_delivery_duration_seconds

# Queue size
messaging_queue_size

# Queue capacity utilization
messaging_queue_utilization_ratio
```

#### Redis Metrics

```promql
# Redis operations
messaging_redis_operations_total{operation="publish"}

# Redis latency
messaging_redis_operation_duration_seconds

# Active Redis connections
messaging_redis_connections_active

# Redis pub/sub messages
messaging_redis_pubsub_published_total
messaging_redis_pubsub_received_total
```

### Grafana Dashboard

Example queries for Grafana:

```promql
# Connection rate (connections/sec)
rate(messaging_connections_total[5m])

# Average message delivery time
rate(messaging_delivery_duration_seconds_sum[5m]) / 
rate(messaging_delivery_duration_seconds_count[5m])

# Message throughput
rate(messaging_messages_sent_total[1m])

# Error rate
rate(messaging_messages_failed_total[5m]) / 
rate(messaging_messages_sent_total[5m])

# Queue depth
messaging_queue_size

# P95 delivery latency
histogram_quantile(0.95, 
  rate(messaging_delivery_duration_seconds_bucket[5m]))
```

### Alerting Rules

Example Prometheus alerting rules:

```yaml
groups:
- name: realtime_messaging
  rules:
  # High error rate
  - alert: HighMessageErrorRate
    expr: |
      rate(messaging_messages_failed_total[5m]) / 
      rate(messaging_messages_sent_total[5m]) > 0.05
    for: 5m
    labels:
      severity: warning
    annotations:
      summary: "High message error rate"
      description: "{{ $value | humanizePercentage }} of messages failing"

  # Queue near capacity
  - alert: MessageQueueNearCapacity
    expr: messaging_queue_utilization_ratio > 0.8
    for: 5m
    labels:
      severity: warning
    annotations:
      summary: "Message queue near capacity"
      description: "Queue is {{ $value | humanizePercentage }} full"

  # High connection count
  - alert: HighConnectionCount
    expr: messaging_connections_active > 10000
    for: 10m
    labels:
      severity: info
    annotations:
      summary: "High number of active connections"
      description: "{{ $value }} active connections"

  # Redis connectivity issues
  - alert: RedisConnectivityIssue
    expr: messaging_redis_operations_failed_total > 0
    for: 2m
    labels:
      severity: critical
    annotations:
      summary: "Redis connectivity issues detected"
      description: "Redis operations failing"

  # High delivery latency
  - alert: HighDeliveryLatency
    expr: |
      histogram_quantile(0.95, 
        rate(messaging_delivery_duration_seconds_bucket[5m])) > 1.0
    for: 10m
    labels:
      severity: warning
    annotations:
      summary: "High message delivery latency"
      description: "P95 latency is {{ $value }}s"
```

## Health Checks

### Health Check Endpoints

The library provides comprehensive health checks:

```bash
# Overall health
curl http://localhost:8080/actuator/health

# Liveness probe (for Kubernetes)
curl http://localhost:8080/actuator/health/liveness

# Readiness probe (for Kubernetes)
curl http://localhost:8080/actuator/health/readiness
```

### Health Check Response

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
          "endpoint": "/ws/messages",
          "queueSize": 45,
          "queueCapacity": 1000
        },
        "redis": {
          "status": "UP",
          "cluster": "redis-cluster",
          "nodes": 6,
          "latency": "2ms",
          "pubsubChannels": 3
        },
        "messageProcessor": {
          "status": "UP",
          "threadPoolSize": 50,
          "activeThreads": 12,
          "queuedTasks": 23
        }
      }
    },
    "diskSpace": {
      "status": "UP",
      "details": {
        "total": 107374182400,
        "free": 64424509440,
        "threshold": 10485760
      }
    }
  }
}
```

### Custom Health Indicators

Add custom health checks:

```kotlin
import org.springframework.boot.actuate.health.Health
import org.springframework.boot.actuate.health.HealthIndicator
import org.springframework.stereotype.Component

@Component
class MessagingCapacityHealthIndicator(
    private val messageService: MessageService
) : HealthIndicator {
    
    override fun health(): Health {
        val activeConnections = messageService.getActiveConnectionCount()
        val maxConnections = 10000
        val utilizationPercent = (activeConnections.toDouble() / maxConnections) * 100
        
        return when {
            utilizationPercent < 80 -> Health.up()
                .withDetail("connections", activeConnections)
                .withDetail("capacity", maxConnections)
                .withDetail("utilization", "$utilizationPercent%")
                .build()
                
            utilizationPercent < 95 -> Health.status("WARNING")
                .withDetail("connections", activeConnections)
                .withDetail("capacity", maxConnections)
                .withDetail("utilization", "$utilizationPercent%")
                .withDetail("message", "Approaching connection limit")
                .build()
                
            else -> Health.down()
                .withDetail("connections", activeConnections)
                .withDetail("capacity", maxConnections)
                .withDetail("utilization", "$utilizationPercent%")
                .withDetail("message", "Connection limit exceeded")
                .build()
        }
    }
}
```

## Performance Tuning

### Application-Level Tuning

```yaml
realtime:
  messaging:
    # WebSocket settings
    websocket:
      heartbeat-interval: 20s  # Reduce for faster disconnect detection
      disconnect-delay: 5s      # How long to wait before closing idle connections
    
    # Processing threads
    processing:
      thread-pool-size: 50      # Increase for high throughput
      queue-capacity: 5000      # Increase for burst handling
      max-message-size: 256KB   # Limit message size
    
    # Redis settings
    redis:
      connection-pool-size: 100
      subscription-pool-size: 50
      message-ttl: 3d           # Reduce to save memory
      max-offline-messages: 500  # Limit per-user queue size
```

### JVM Tuning

Recommended JVM flags:

```bash
java -Xms2g -Xmx2g \
  -XX:+UseG1GC \
  -XX:MaxGCPauseMillis=200 \
  -XX:ParallelGCThreads=4 \
  -XX:ConcGCThreads=2 \
  -XX:InitiatingHeapOccupancyPercent=45 \
  -XX:+HeapDumpOnOutOfMemoryError \
  -XX:HeapDumpPath=/var/log/app/heapdump.hprof \
  -jar app.jar
```

### Load Balancer Configuration

**Nginx:**

```nginx
upstream messaging_backend {
    least_conn;
    server app1:8080 max_fails=3 fail_timeout=30s;
    server app2:8080 max_fails=3 fail_timeout=30s;
    server app3:8080 max_fails=3 fail_timeout=30s;
}

server {
    listen 80;
    
    location /ws/ {
        proxy_pass http://messaging_backend;
        proxy_http_version 1.1;
        proxy_set_header Upgrade $http_upgrade;
        proxy_set_header Connection "upgrade";
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        
        # WebSocket timeouts
        proxy_read_timeout 3600s;
        proxy_send_timeout 3600s;
        
        # Sticky sessions
        ip_hash;
    }
    
    location /api/ {
        proxy_pass http://messaging_backend;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
    }
}
```

## Troubleshooting

See [TROUBLESHOOTING.md](./TROUBLESHOOTING.md) for detailed troubleshooting guide.

## Security Hardening

See main [README.md](../README.md#security-considerations) for security best practices.

## Disaster Recovery

### Backup Strategy

1. **Redis Backup**
   ```bash
   # Manual snapshot
   redis-cli BGSAVE
   
   # Automated backups
   redis-cli CONFIG SET save "900 1 300 10 60 10000"
   ```

2. **Configuration Backup**
   - Store all configuration in version control
   - Use configuration management tools (Ansible, Terraform)
   - Document manual configuration steps

### Recovery Procedures

1. **Redis Failure Recovery**
   - Automatic failover with Sentinel/Cluster
   - Manual recovery: Restore from RDB/AOF
   - Queued messages may be lost (configure retention policy)

2. **Application Instance Failure**
   - Load balancer automatically removes failed instance
   - WebSocket connections reconnect to healthy instances
   - Offline messages preserved in Redis

3. **Complete System Failure**
   - Restore Redis from backup
   - Deploy application instances
   - Clients reconnect automatically
   - Offline messages delivered on reconnection

### Testing Disaster Recovery

```bash
# Chaos engineering tests
# 1. Kill random instance
kubectl delete pod -l app=realtime-messaging --field-selector=status.phase=Running --output=name | shuf -n 1 | xargs kubectl delete

# 2. Simulate Redis failure
kubectl delete pod redis-cluster-0

# 3. Network partition test
kubectl exec -it app-pod -- tc qdisc add dev eth0 root netem loss 50%
```
