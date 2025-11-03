package com.example.messaging.health

import com.example.messaging.metrics.MessagingMetrics
import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.boot.actuate.health.Status
import org.springframework.data.redis.connection.RedisConnection
import org.springframework.data.redis.connection.RedisConnectionFactory

class MessagingHealthIndicatorTest {

    private lateinit var redisConnectionFactory: RedisConnectionFactory
    private lateinit var redisConnection: RedisConnection
    private lateinit var messagingMetrics: MessagingMetrics
    private lateinit var healthIndicator: MessagingHealthIndicator

    @BeforeEach
    fun setup() {
        redisConnectionFactory = mockk()
        redisConnection = mockk(relaxed = true)
        
        val meterRegistry = SimpleMeterRegistry()
        messagingMetrics = MessagingMetrics(meterRegistry)
        
        healthIndicator = MessagingHealthIndicator(redisConnectionFactory, messagingMetrics)
    }

    @Test
    fun `should return UP when Redis is connected`() {
        every { redisConnectionFactory.connection } returns redisConnection
        every { redisConnection.ping() } returns "PONG"
        
        messagingMetrics.incrementActiveConnections()
        messagingMetrics.incrementActiveSubscriptions()
        
        val health = healthIndicator.health()
        
        assertEquals(Status.UP, health.status)
        assertEquals("connected", health.details["redis"])
        assertEquals(1, health.details["activeConnections"])
        assertEquals(1, health.details["activeSubscriptions"])
    }

    @Test
    fun `should return UP with warning when no active subscriptions`() {
        every { redisConnectionFactory.connection } returns redisConnection
        every { redisConnection.ping() } returns "PONG"
        
        messagingMetrics.incrementActiveConnections()
        
        val health = healthIndicator.health()
        
        assertEquals(Status.UP, health.status)
        assertEquals("No active subscriptions", health.details["warning"])
    }

    @Test
    fun `should return UP with warning when queue depth is high`() {
        every { redisConnectionFactory.connection } returns redisConnection
        every { redisConnection.ping() } returns "PONG"
        
        messagingMetrics.setQueueDepth(6000)
        messagingMetrics.incrementActiveSubscriptions()
        
        val health = healthIndicator.health()
        
        assertEquals(Status.UP, health.status)
        assertEquals("High queue depth", health.details["warning"])
        assertEquals(6000, health.details["queueDepth"])
    }

    @Test
    fun `should return DOWN when Redis is disconnected`() {
        every { redisConnectionFactory.connection } throws RuntimeException("Connection failed")
        
        val health = healthIndicator.health()
        
        assertEquals(Status.DOWN, health.status)
        assertEquals("disconnected", health.details["redis"])
        assertTrue(health.details.containsKey("error"))
    }

    @Test
    fun `should return DOWN when ping returns null`() {
        every { redisConnectionFactory.connection } returns redisConnection
        every { redisConnection.ping() } returns null
        
        val health = healthIndicator.health()
        
        assertEquals(Status.DOWN, health.status)
    }

    @Test
    fun `should include all metrics in health details`() {
        every { redisConnectionFactory.connection } returns redisConnection
        every { redisConnection.ping() } returns "PONG"
        
        messagingMetrics.incrementActiveConnections()
        messagingMetrics.incrementActiveConnections()
        messagingMetrics.setQueueDepth(150)
        messagingMetrics.incrementRedisConnections()
        messagingMetrics.incrementActiveSubscriptions()
        
        val health = healthIndicator.health()
        
        assertEquals(Status.UP, health.status)
        assertEquals(2, health.details["activeConnections"])
        assertEquals(150, health.details["queueDepth"])
        assertEquals(1, health.details["redisConnections"])
        assertEquals(1, health.details["activeSubscriptions"])
    }
}
