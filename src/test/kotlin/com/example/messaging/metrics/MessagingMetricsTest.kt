package com.example.messaging.metrics

import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class MessagingMetricsTest {

    private lateinit var meterRegistry: SimpleMeterRegistry
    private lateinit var messagingMetrics: MessagingMetrics

    @BeforeEach
    fun setup() {
        meterRegistry = SimpleMeterRegistry()
        messagingMetrics = MessagingMetrics(meterRegistry)
    }

    @Test
    fun `should track active connections`() {
        assertEquals(0, messagingMetrics.getActiveConnections())
        
        messagingMetrics.incrementActiveConnections()
        assertEquals(1, messagingMetrics.getActiveConnections())
        
        messagingMetrics.incrementActiveConnections()
        assertEquals(2, messagingMetrics.getActiveConnections())
        
        messagingMetrics.decrementActiveConnections()
        assertEquals(1, messagingMetrics.getActiveConnections())
    }

    @Test
    fun `should track queue depth`() {
        assertEquals(0, messagingMetrics.getQueueDepth())
        
        messagingMetrics.setQueueDepth(100)
        assertEquals(100, messagingMetrics.getQueueDepth())
        
        messagingMetrics.setQueueDepth(0)
        assertEquals(0, messagingMetrics.getQueueDepth())
    }

    @Test
    fun `should track Redis connections`() {
        assertEquals(0, messagingMetrics.getRedisConnections())
        
        messagingMetrics.incrementRedisConnections()
        assertEquals(1, messagingMetrics.getRedisConnections())
        
        messagingMetrics.decrementRedisConnections()
        assertEquals(0, messagingMetrics.getRedisConnections())
    }

    @Test
    fun `should track active subscriptions`() {
        assertEquals(0, messagingMetrics.getActiveSubscriptions())
        
        messagingMetrics.incrementActiveSubscriptions()
        assertEquals(1, messagingMetrics.getActiveSubscriptions())
        
        messagingMetrics.incrementActiveSubscriptions()
        assertEquals(2, messagingMetrics.getActiveSubscriptions())
        
        messagingMetrics.decrementActiveSubscriptions()
        assertEquals(1, messagingMetrics.getActiveSubscriptions())
    }

    @Test
    fun `should record message published`() {
        messagingMetrics.recordMessagePublished()
        
        val counter = meterRegistry.find("messaging.messages.published").counter()
        assertNotNull(counter)
        assertEquals(1.0, counter?.count())
    }

    @Test
    fun `should record message delivered`() {
        messagingMetrics.recordMessageDelivered()
        
        val counter = meterRegistry.find("messaging.messages.delivered").counter()
        assertNotNull(counter)
        assertEquals(1.0, counter?.count())
    }

    @Test
    fun `should record message failed`() {
        messagingMetrics.recordMessageFailed()
        
        val counter = meterRegistry.find("messaging.messages.failed").counter()
        assertNotNull(counter)
        assertEquals(1.0, counter?.count())
    }

    @Test
    fun `should record delivery latency`() {
        messagingMetrics.recordDeliveryLatency {
            Thread.sleep(10)
        }
        
        val timer = meterRegistry.find("messaging.delivery.latency").timer()
        assertNotNull(timer)
        assertEquals(1L, timer?.count())
        assertTrue(timer?.totalTime(java.util.concurrent.TimeUnit.MILLISECONDS)!! > 0)
    }

    @Test
    fun `should record Redis operation`() {
        val result = messagingMetrics.recordRedisOperation { "test" }
        
        assertEquals("test", result)
        
        val timer = meterRegistry.find("messaging.redis.operation").timer()
        assertNotNull(timer)
        assertEquals(1L, timer?.count())
    }

    @Test
    fun `should register gauges for metrics`() {
        messagingMetrics.incrementActiveConnections()
        messagingMetrics.setQueueDepth(50)
        messagingMetrics.incrementRedisConnections()
        messagingMetrics.incrementActiveSubscriptions()
        
        val connectionsGauge = meterRegistry.find("messaging.connections.active").gauge()
        assertNotNull(connectionsGauge)
        assertEquals(1.0, connectionsGauge?.value())
        
        val queueGauge = meterRegistry.find("messaging.queue.depth").gauge()
        assertNotNull(queueGauge)
        assertEquals(50.0, queueGauge?.value())
        
        val redisGauge = meterRegistry.find("messaging.redis.connections").gauge()
        assertNotNull(redisGauge)
        assertEquals(1.0, redisGauge?.value())
        
        val subscriptionsGauge = meterRegistry.find("messaging.redis.subscriptions").gauge()
        assertNotNull(subscriptionsGauge)
        assertEquals(1.0, subscriptionsGauge?.value())
    }
}
