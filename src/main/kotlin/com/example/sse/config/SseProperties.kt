package com.example.sse.config

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

@ConfigurationProperties(prefix = "sse")
data class SseProperties(
    val enabled: Boolean = true,
    val timeout: Duration = Duration.ofMinutes(30),
    val heartbeatInterval: Duration = Duration.ofSeconds(30),
    val redis: RedisProperties = RedisProperties(),
    val security: SecurityProperties = SecurityProperties(),
    val metrics: MetricsProperties = MetricsProperties()
)

data class RedisProperties(
    val enabled: Boolean = false,
    val channelPrefix: String = "sse",
    val keyExpiration: Duration = Duration.ofHours(1)
)

data class SecurityProperties(
    val enabled: Boolean = true,
    val authenticationRequired: Boolean = true
)

data class MetricsProperties(
    val enabled: Boolean = true,
    val prefix: String = "sse"
)
