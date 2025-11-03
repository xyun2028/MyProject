package com.example.sse.config

import com.example.sse.controller.SsePushController
import com.example.sse.properties.SsePushProperties
import com.example.sse.service.SseConnectionManager
import com.example.sse.service.SseMessageService
import com.fasterxml.jackson.databind.ObjectMapper
import kotlinx.coroutines.CoroutineDispatcher
import org.junit.jupiter.api.Test
import org.springframework.boot.autoconfigure.AutoConfigurations
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.util.concurrent.ScheduledExecutorService
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SsePushAutoConfigurationTest {
    
    private val contextRunner = ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(SsePushAutoConfiguration::class.java))
        .withUserConfiguration(TestConfiguration::class.java)
    
    @Test
    fun `should auto-configure when enabled`() {
        contextRunner
            .withPropertyValues("sse.push.enabled=true")
            .run { context ->
                assertNotNull(context.getBean(SsePushProperties::class.java))
                assertNotNull(context.getBean(SseConnectionManager::class.java))
                assertNotNull(context.getBean(SseMessageService::class.java))
                assertNotNull(context.getBean(SsePushController::class.java))
            }
    }
    
    @Test
    fun `should not auto-configure when disabled`() {
        contextRunner
            .withPropertyValues("sse.push.enabled=false")
            .run { context ->
                assertNull(context.getBeanNamesForType(SseConnectionManager::class.java).firstOrNull())
                assertNull(context.getBeanNamesForType(SseMessageService::class.java).firstOrNull())
            }
    }
    
    @Test
    fun `should not register controller when auto-register is disabled`() {
        contextRunner
            .withPropertyValues(
                "sse.push.enabled=true",
                "sse.push.endpoint.auto-register=false"
            )
            .run { context ->
                assertNotNull(context.getBean(SseConnectionManager::class.java))
                assertNotNull(context.getBean(SseMessageService::class.java))
                assertNull(context.getBeanNamesForType(SsePushController::class.java).firstOrNull())
            }
    }
    
    @Test
    fun `should create scheduler executor`() {
        contextRunner
            .withPropertyValues("sse.push.enabled=true")
            .run { context ->
                assertNotNull(context.getBean("sseHeartbeatScheduler", ScheduledExecutorService::class.java))
            }
    }
    
    @Test
    fun `should create message dispatcher`() {
        contextRunner
            .withPropertyValues("sse.push.enabled=true")
            .run { context ->
                assertNotNull(context.getBean("sseMessageDispatcher", CoroutineDispatcher::class.java))
            }
    }
    
    @Configuration
    class TestConfiguration {
        @Bean
        fun objectMapper(): ObjectMapper = ObjectMapper()
    }
}
