package com.example.sse.config

import com.example.sse.controller.SsePushController
import com.example.sse.properties.SsePushProperties
import com.example.sse.service.*
import com.fasterxml.jackson.databind.ObjectMapper
import io.github.oshai.kotlinlogging.KotlinLogging
import kotlinx.coroutines.asCoroutineDispatcher
import org.springframework.boot.autoconfigure.AutoConfiguration
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ThreadFactory
import java.util.concurrent.atomic.AtomicInteger

private val logger = KotlinLogging.logger {}

/**
 * Auto-configuration for SSE push functionality.
 * 
 * Registers beans conditionally based on property enablement, including
 * connection manager, message service, scheduler/executor beans with virtual
 * threads support, and the SSE controller.
 */
@AutoConfiguration
@EnableConfigurationProperties(SsePushProperties::class)
@ConditionalOnProperty(prefix = "sse.push", name = ["enabled"], havingValue = "true", matchIfMissing = true)
class SsePushAutoConfiguration {
    
    /**
     * Creates a scheduled executor service for heartbeat scheduling.
     * Uses virtual threads when available and enabled.
     */
    @Bean(destroyMethod = "shutdown")
    @ConditionalOnMissingBean(name = ["sseHeartbeatScheduler"])
    fun sseHeartbeatScheduler(properties: SsePushProperties): ScheduledExecutorService {
        val corePoolSize = properties.scaling.schedulerCorePoolSize
        
        return if (properties.scaling.useVirtualThreads && isVirtualThreadsAvailable()) {
            logger.info { "Creating heartbeat scheduler with virtual threads" }
            Executors.newScheduledThreadPool(corePoolSize, virtualThreadFactory("sse-heartbeat"))
        } else {
            logger.info { "Creating heartbeat scheduler with platform threads" }
            Executors.newScheduledThreadPool(corePoolSize, namedThreadFactory("sse-heartbeat"))
        }
    }
    
    /**
     * Creates a coroutine dispatcher for message dispatching.
     * Uses virtual threads when available and enabled.
     */
    @Bean
    @ConditionalOnMissingBean(name = ["sseMessageDispatcher"])
    fun sseMessageDispatcher(properties: SsePushProperties): kotlinx.coroutines.CoroutineDispatcher {
        val executor = if (properties.scaling.useVirtualThreads && isVirtualThreadsAvailable()) {
            logger.info { "Creating message dispatcher with virtual threads" }
            createVirtualThreadExecutor("sse-dispatcher")
        } else {
            logger.info { "Creating message dispatcher with platform thread pool" }
            Executors.newFixedThreadPool(
                properties.scaling.executorCorePoolSize,
                namedThreadFactory("sse-dispatcher")
            )
        }
        
        return executor.asCoroutineDispatcher()
    }
    
    /**
     * Creates the SSE connection manager.
     */
    @Bean
    @ConditionalOnMissingBean
    fun sseConnectionManager(
        properties: SsePushProperties,
        sseHeartbeatScheduler: ScheduledExecutorService
    ): SseConnectionManager {
        logger.info { "Creating SSE connection manager with max connections: ${properties.scaling.maxConnections}" }
        return DefaultSseConnectionManager(properties, sseHeartbeatScheduler)
    }
    
    /**
     * Creates the SSE message service.
     */
    @Bean
    @ConditionalOnMissingBean
    fun sseMessageService(
        connectionManager: SseConnectionManager,
        properties: SsePushProperties,
        objectMapper: ObjectMapper,
        sseMessageDispatcher: kotlinx.coroutines.CoroutineDispatcher
    ): SseMessageService {
        logger.info { "Creating SSE message service" }
        return DefaultSseMessageService(connectionManager, properties, objectMapper, sseMessageDispatcher)
    }
    
    /**
     * Creates the SSE push controller when auto-registration is enabled.
     */
    @Configuration
    @ConditionalOnProperty(prefix = "sse.push.endpoint", name = ["autoRegister"], havingValue = "true", matchIfMissing = true)
    class SsePushControllerConfiguration {
        
        @Bean
        @ConditionalOnMissingBean
        fun ssePushController(
            connectionManager: SseConnectionManager,
            properties: SsePushProperties
        ): SsePushController {
            logger.info { "Auto-registering SSE push controller at path: ${properties.endpoint.path}" }
            return SsePushController(connectionManager, properties)
        }
    }
    
    private fun isVirtualThreadsAvailable(): Boolean {
        return try {
            val method = Thread::class.java.getMethod("ofVirtual")
            method != null
        } catch (e: NoSuchMethodException) {
            false
        }
    }
    
    private fun createVirtualThreadExecutor(namePrefix: String): java.util.concurrent.ExecutorService {
        return try {
            val builderMethod = Thread::class.java.getMethod("ofVirtual")
            val builder = builderMethod.invoke(null)
            val nameMethod = builder::class.java.getMethod("name", String::class.java, Long::class.java)
            val factoryMethod = builder::class.java.getMethod("factory")
            
            nameMethod.invoke(builder, "$namePrefix-", 0L)
            val factory = factoryMethod.invoke(builder) as ThreadFactory
            
            val executorsClass = java.util.concurrent.Executors::class.java
            val newThreadPerTaskMethod = executorsClass.getMethod("newThreadPerTaskExecutor", ThreadFactory::class.java)
            newThreadPerTaskMethod.invoke(null, factory) as java.util.concurrent.ExecutorService
        } catch (e: Exception) {
            logger.warn(e) { "Failed to create virtual thread executor, falling back to fixed thread pool" }
            Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors(), namedThreadFactory(namePrefix))
        }
    }
    
    private fun virtualThreadFactory(namePrefix: String): ThreadFactory {
        val builderMethod = Thread::class.java.getMethod("ofVirtual")
        val builder = builderMethod.invoke(null)
        val nameMethod = builder::class.java.getMethod("name", String::class.java, Long::class.java)
        val factoryMethod = builder::class.java.getMethod("factory")
        
        nameMethod.invoke(builder, "$namePrefix-", 0L)
        return factoryMethod.invoke(builder) as ThreadFactory
    }
    
    private fun namedThreadFactory(namePrefix: String): ThreadFactory {
        val counter = AtomicInteger(0)
        return ThreadFactory { runnable ->
            Thread(runnable, "$namePrefix-${counter.incrementAndGet()}")
        }
    }
}
