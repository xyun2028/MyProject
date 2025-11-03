package com.example.messaging.health

import com.example.messaging.metrics.MessagingMetrics
import org.springframework.boot.actuate.health.Health
import org.springframework.boot.actuate.health.HealthIndicator
import org.springframework.data.redis.connection.RedisConnectionFactory
import org.springframework.stereotype.Component

@Component
class MessagingHealthIndicator(
    private val redisConnectionFactory: RedisConnectionFactory,
    private val messagingMetrics: MessagingMetrics
) : HealthIndicator {

    override fun health(): Health {
        return try {
            val connection = redisConnectionFactory.connection
            val pong = connection.ping()
            connection.close()

            val activeConnections = messagingMetrics.getActiveConnections()
            val queueDepth = messagingMetrics.getQueueDepth()
            val redisConnections = messagingMetrics.getRedisConnections()
            val activeSubscriptions = messagingMetrics.getActiveSubscriptions()

            val status = when {
                pong == null || pong.isEmpty() -> Health.down()
                activeSubscriptions == 0 -> Health.up().withDetail("warning", "No active subscriptions")
                queueDepth > 5000 -> Health.up().withDetail("warning", "High queue depth")
                else -> Health.up()
            }

            status
                .withDetail("redis", "connected")
                .withDetail("activeConnections", activeConnections)
                .withDetail("queueDepth", queueDepth)
                .withDetail("redisConnections", redisConnections)
                .withDetail("activeSubscriptions", activeSubscriptions)
                .build()

        } catch (e: Exception) {
            Health.down()
                .withDetail("redis", "disconnected")
                .withDetail("error", e.message ?: "Unknown error")
                .build()
        }
    }
}
