package com.example.messaging.config

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

@ConfigurationProperties(prefix = "realtime.messaging")
data class MessagingProperties(
    val enabled: Boolean = true,
    val websocket: WebSocketProperties = WebSocketProperties(),
    val redis: RedisProperties = RedisProperties(),
    val executor: ExecutorProperties = ExecutorProperties(),
    val batching: BatchingProperties = BatchingProperties()
)

data class WebSocketProperties(
    val endpoint: String = "/ws/messages",
    val allowedOrigins: List<String> = listOf("*"),
    val connectionTimeout: Duration = Duration.ofSeconds(30),
    val maxConnections: Int = 1000
)

data class RedisProperties(
    val pubSubChannelPrefix: String = "messaging:",
    val connectionPoolSize: Int = 20,
    val maxConnectionPoolSize: Int = 50,
    val connectionTimeout: Duration = Duration.ofSeconds(5),
    val commandTimeout: Duration = Duration.ofSeconds(3),
    val shutdownTimeout: Duration = Duration.ofSeconds(10)
)

data class ExecutorProperties(
    val corePoolSize: Int = 10,
    val maxPoolSize: Int = 50,
    val queueCapacity: Int = 1000,
    val threadNamePrefix: String = "messaging-",
    val awaitTerminationSeconds: Int = 30
)

data class BatchingProperties(
    val enabled: Boolean = true,
    val batchSize: Int = 100,
    val flushInterval: Duration = Duration.ofMillis(100)
)
