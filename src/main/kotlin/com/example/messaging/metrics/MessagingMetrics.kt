package com.example.messaging.metrics

import io.micrometer.core.instrument.Counter
import io.micrometer.core.instrument.Gauge
import io.micrometer.core.instrument.MeterRegistry
import io.micrometer.core.instrument.Timer
import org.springframework.stereotype.Component
import java.util.concurrent.atomic.AtomicInteger

@Component
class MessagingMetrics(
    private val meterRegistry: MeterRegistry
) {
    private val activeConnections = AtomicInteger(0)
    private val queueDepth = AtomicInteger(0)
    private val redisConnections = AtomicInteger(0)
    private val activeSubscriptions = AtomicInteger(0)

    private val messagesPublished: Counter
    private val messagesDelivered: Counter
    private val messagesFailedCounter: Counter
    private val deliveryTimer: Timer
    private val redisOperationTimer: Timer

    init {
        messagesPublished = Counter.builder("messaging.messages.published")
            .description("Total number of messages published")
            .tag("type", "outbound")
            .register(meterRegistry)

        messagesDelivered = Counter.builder("messaging.messages.delivered")
            .description("Total number of messages successfully delivered")
            .tag("type", "outbound")
            .register(meterRegistry)

        messagesFailedCounter = Counter.builder("messaging.messages.failed")
            .description("Total number of messages failed to deliver")
            .tag("type", "outbound")
            .register(meterRegistry)

        deliveryTimer = Timer.builder("messaging.delivery.latency")
            .description("Message delivery latency")
            .register(meterRegistry)

        redisOperationTimer = Timer.builder("messaging.redis.operation")
            .description("Redis operation duration")
            .register(meterRegistry)

        Gauge.builder("messaging.connections.active", activeConnections) { it.get().toDouble() }
            .description("Number of active WebSocket connections")
            .register(meterRegistry)

        Gauge.builder("messaging.queue.depth", queueDepth) { it.get().toDouble() }
            .description("Current message queue depth")
            .register(meterRegistry)

        Gauge.builder("messaging.redis.connections", redisConnections) { it.get().toDouble() }
            .description("Number of active Redis connections")
            .register(meterRegistry)

        Gauge.builder("messaging.redis.subscriptions", activeSubscriptions) { it.get().toDouble() }
            .description("Number of active Redis pub/sub subscriptions")
            .register(meterRegistry)
    }

    fun incrementActiveConnections() {
        activeConnections.incrementAndGet()
    }

    fun decrementActiveConnections() {
        activeConnections.decrementAndGet()
    }

    fun getActiveConnections(): Int = activeConnections.get()

    fun setQueueDepth(depth: Int) {
        queueDepth.set(depth)
    }

    fun getQueueDepth(): Int = queueDepth.get()

    fun incrementRedisConnections() {
        redisConnections.incrementAndGet()
    }

    fun decrementRedisConnections() {
        redisConnections.decrementAndGet()
    }

    fun getRedisConnections(): Int = redisConnections.get()

    fun incrementActiveSubscriptions() {
        activeSubscriptions.incrementAndGet()
    }

    fun decrementActiveSubscriptions() {
        activeSubscriptions.decrementAndGet()
    }

    fun getActiveSubscriptions(): Int = activeSubscriptions.get()

    fun recordMessagePublished() {
        messagesPublished.increment()
    }

    fun recordMessageDelivered() {
        messagesDelivered.increment()
    }

    fun recordMessageFailed() {
        messagesFailedCounter.increment()
    }

    fun recordDeliveryLatency(runnable: () -> Unit) {
        deliveryTimer.record(runnable)
    }

    fun <T> recordRedisOperation(operation: () -> T): T {
        return redisOperationTimer.recordCallable(operation)!!
    }
}
