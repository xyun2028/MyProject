package com.example.sse.properties

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.context.TestPropertySource
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@SpringBootTest(classes = [SsePushPropertiesTestConfiguration::class])
@TestPropertySource(properties = [
    "sse.push.enabled=true",
    "sse.push.endpoint.path=/custom/sse",
    "sse.push.endpoint.auto-register=false",
    "sse.push.heartbeat.enabled=false",
    "sse.push.heartbeat.interval=60s",
    "sse.push.timeout.connection=1h",
    "sse.push.scaling.max-connections=5000",
    "sse.push.scaling.use-virtual-threads=false",
    "sse.push.redis.enabled=true",
    "sse.push.redis.topic=custom:events",
    "sse.push.jwt.enabled=true",
    "sse.push.jwt.extraction-strategy=query"
])
class SsePushPropertiesTest {
    
    @Autowired
    private lateinit var properties: SsePushProperties
    
    @Test
    fun `should bind properties correctly`() {
        assertTrue(properties.enabled)
        assertEquals("/custom/sse", properties.endpoint.path)
        assertFalse(properties.endpoint.autoRegister)
        assertFalse(properties.heartbeat.enabled)
        assertEquals(Duration.ofSeconds(60), properties.heartbeat.interval)
        assertEquals(Duration.ofHours(1), properties.timeout.connection)
        assertEquals(5000, properties.scaling.maxConnections)
        assertFalse(properties.scaling.useVirtualThreads)
        assertTrue(properties.redis.enabled)
        assertEquals("custom:events", properties.redis.topic)
        assertTrue(properties.jwt.enabled)
        assertEquals("query", properties.jwt.extractionStrategy)
    }
    
    @Test
    fun `should use default values when not specified`() {
        assertEquals("heartbeat", properties.heartbeat.eventName)
        assertEquals("ping", properties.heartbeat.payload)
        assertEquals(Duration.ofSeconds(5), properties.timeout.sendMessage)
        assertEquals(4, properties.scaling.schedulerCorePoolSize)
        assertFalse(properties.redis.syncConnectionRegistry)
        assertEquals("Authorization", properties.jwt.headerName)
    }
}

@org.springframework.boot.autoconfigure.SpringBootApplication
@EnableConfigurationProperties(SsePushProperties::class)
class SsePushPropertiesTestConfiguration
