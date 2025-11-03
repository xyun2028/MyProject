package com.example.sse.properties

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

/**
 * Configuration properties for SSE push functionality.
 * 
 * Provides comprehensive configuration options for Server-Sent Events including
 * endpoint setup, heartbeat configuration, timeouts, scaling parameters, Redis integration,
 * and JWT security settings.
 */
@ConfigurationProperties(prefix = "sse.push")
data class SsePushProperties(
    /**
     * Enable or disable SSE push functionality.
     */
    val enabled: Boolean = true,
    
    /**
     * Endpoint configuration for SSE connections.
     */
    val endpoint: EndpointConfig = EndpointConfig(),
    
    /**
     * Heartbeat configuration to keep connections alive.
     */
    val heartbeat: HeartbeatConfig = HeartbeatConfig(),
    
    /**
     * Timeout configuration for SSE connections and operations.
     */
    val timeout: TimeoutConfig = TimeoutConfig(),
    
    /**
     * Scaling configuration for thread pools and connection limits.
     */
    val scaling: ScalingConfig = ScalingConfig(),
    
    /**
     * Redis configuration for distributed SSE support.
     */
    val redis: RedisConfig = RedisConfig(),
    
    /**
     * JWT configuration for secure SSE connections.
     */
    val jwt: JwtConfig = JwtConfig()
) {
    
    /**
     * Endpoint configuration for SSE connections.
     */
    data class EndpointConfig(
        /**
         * The path for the SSE endpoint.
         */
        val path: String = "/sse/events",
        
        /**
         * Enable auto-registration of the default SSE controller.
         */
        val autoRegister: Boolean = true,
        
        /**
         * Additional custom headers to include in SSE responses.
         */
        val customHeaders: Map<String, String> = emptyMap()
    )
    
    /**
     * Heartbeat configuration to keep SSE connections alive.
     */
    data class HeartbeatConfig(
        /**
         * Enable heartbeat messages.
         */
        val enabled: Boolean = true,
        
        /**
         * Interval between heartbeat messages.
         */
        val interval: Duration = Duration.ofSeconds(30),
        
        /**
         * The event name for heartbeat messages.
         */
        val eventName: String = "heartbeat",
        
        /**
         * The payload to send with heartbeat messages.
         */
        val payload: String = "ping"
    )
    
    /**
     * Timeout configuration for SSE operations.
     */
    data class TimeoutConfig(
        /**
         * Timeout for SSE connection (emitter timeout).
         */
        val connection: Duration = Duration.ofMinutes(30),
        
        /**
         * Timeout for sending individual messages.
         */
        val sendMessage: Duration = Duration.ofSeconds(5),
        
        /**
         * Timeout for completion of async operations.
         */
        val asyncCompletion: Duration = Duration.ofSeconds(10)
    )
    
    /**
     * Scaling configuration for managing resources.
     */
    data class ScalingConfig(
        /**
         * Maximum number of concurrent SSE connections per instance.
         */
        val maxConnections: Int = 10000,
        
        /**
         * Core pool size for the scheduler executor.
         */
        val schedulerCorePoolSize: Int = 4,
        
        /**
         * Core pool size for the message dispatch executor.
         */
        val executorCorePoolSize: Int = 8,
        
        /**
         * Maximum pool size for the message dispatch executor.
         */
        val executorMaxPoolSize: Int = 32,
        
        /**
         * Queue capacity for the message dispatch executor.
         */
        val executorQueueCapacity: Int = 1000,
        
        /**
         * Use virtual threads when available (Java 21+).
         */
        val useVirtualThreads: Boolean = true
    )
    
    /**
     * Redis configuration for distributed SSE support.
     */
    data class RedisConfig(
        /**
         * Enable Redis-based distributed SSE.
         */
        val enabled: Boolean = false,
        
        /**
         * Redis topic/channel name for SSE messages.
         */
        val topic: String = "sse:events",
        
        /**
         * Enable connection registry synchronization via Redis.
         */
        val syncConnectionRegistry: Boolean = false
    )
    
    /**
     * JWT configuration for secure SSE connections.
     */
    data class JwtConfig(
        /**
         * Enable JWT authentication for SSE endpoints.
         */
        val enabled: Boolean = false,
        
        /**
         * JWT secret key for validation.
         */
        val secret: String? = null,
        
        /**
         * Expected JWT issuer.
         */
        val issuer: String? = null,
        
        /**
         * JWT token extraction strategy: "header", "query", or "cookie".
         */
        val extractionStrategy: String = "header",
        
        /**
         * Header name for JWT token (when using header extraction).
         */
        val headerName: String = "Authorization",
        
        /**
         * Query parameter name for JWT token (when using query extraction).
         */
        val queryParamName: String = "token",
        
        /**
         * Cookie name for JWT token (when using cookie extraction).
         */
        val cookieName: String = "jwt_token"
    )
}
