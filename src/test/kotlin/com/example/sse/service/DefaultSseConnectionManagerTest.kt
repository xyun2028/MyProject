package com.example.sse.service

import com.example.sse.properties.SsePushProperties
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import java.time.Duration
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import kotlin.test.*

class DefaultSseConnectionManagerTest {
    
    private lateinit var properties: SsePushProperties
    private lateinit var scheduler: ScheduledExecutorService
    private lateinit var connectionManager: DefaultSseConnectionManager
    
    @BeforeEach
    fun setup() {
        properties = SsePushProperties(
            heartbeat = SsePushProperties.HeartbeatConfig(
                enabled = false
            ),
            scaling = SsePushProperties.ScalingConfig(
                maxConnections = 10
            )
        )
        scheduler = Executors.newScheduledThreadPool(1)
        connectionManager = DefaultSseConnectionManager(properties, scheduler)
    }
    
    @AfterEach
    fun tearDown() {
        connectionManager.shutdown()
        scheduler.shutdown()
    }
    
    @Test
    fun `should register new connection`() {
        val emitter = mockk<SseEmitter>(relaxed = true)
        val connectionId = "test-1"
        val metadata = mapOf("user" to "testUser")
        
        val result = connectionManager.register(connectionId, emitter, metadata)
        
        assertTrue(result)
        assertEquals(1, connectionManager.getConnectionCount())
        assertTrue(connectionManager.hasConnection(connectionId))
        verify { emitter.onCompletion(any()) }
        verify { emitter.onTimeout(any()) }
        verify { emitter.onError(any()) }
    }
    
    @Test
    fun `should not register duplicate connection`() {
        val emitter1 = mockk<SseEmitter>(relaxed = true)
        val emitter2 = mockk<SseEmitter>(relaxed = true)
        val connectionId = "test-1"
        
        val result1 = connectionManager.register(connectionId, emitter1)
        val result2 = connectionManager.register(connectionId, emitter2)
        
        assertTrue(result1)
        assertFalse(result2)
        assertEquals(1, connectionManager.getConnectionCount())
    }
    
    @Test
    fun `should not exceed max connections`() {
        val maxConnections = properties.scaling.maxConnections
        
        for (i in 0 until maxConnections) {
            val emitter = mockk<SseEmitter>(relaxed = true)
            val result = connectionManager.register("conn-$i", emitter)
            assertTrue(result, "Should register connection $i")
        }
        
        assertEquals(maxConnections, connectionManager.getConnectionCount())
        
        val extraEmitter = mockk<SseEmitter>(relaxed = true)
        val result = connectionManager.register("conn-extra", extraEmitter)
        assertFalse(result, "Should not register beyond max connections")
    }
    
    @Test
    fun `should unregister connection`() {
        val emitter = mockk<SseEmitter>(relaxed = true)
        val connectionId = "test-1"
        
        connectionManager.register(connectionId, emitter)
        assertEquals(1, connectionManager.getConnectionCount())
        
        val result = connectionManager.unregister(connectionId)
        
        assertTrue(result)
        assertEquals(0, connectionManager.getConnectionCount())
        assertFalse(connectionManager.hasConnection(connectionId))
        verify { emitter.complete() }
    }
    
    @Test
    fun `should return false when unregistering non-existent connection`() {
        val result = connectionManager.unregister("non-existent")
        assertFalse(result)
    }
    
    @Test
    fun `should get emitter by connection id`() {
        val emitter = mockk<SseEmitter>(relaxed = true)
        val connectionId = "test-1"
        
        connectionManager.register(connectionId, emitter)
        
        val retrievedEmitter = connectionManager.getEmitter(connectionId)
        assertSame(emitter, retrievedEmitter)
    }
    
    @Test
    fun `should return null for non-existent emitter`() {
        val retrievedEmitter = connectionManager.getEmitter("non-existent")
        assertNull(retrievedEmitter)
    }
    
    @Test
    fun `should get metadata by connection id`() {
        val emitter = mockk<SseEmitter>(relaxed = true)
        val connectionId = "test-1"
        val metadata = mapOf("user" to "testUser", "role" to "admin")
        
        connectionManager.register(connectionId, emitter, metadata)
        
        val retrievedMetadata = connectionManager.getMetadata(connectionId)
        assertEquals(metadata, retrievedMetadata)
    }
    
    @Test
    fun `should return null for non-existent metadata`() {
        val retrievedMetadata = connectionManager.getMetadata("non-existent")
        assertNull(retrievedMetadata)
    }
    
    @Test
    fun `should get active connection ids`() {
        val emitter1 = mockk<SseEmitter>(relaxed = true)
        val emitter2 = mockk<SseEmitter>(relaxed = true)
        
        connectionManager.register("conn-1", emitter1)
        connectionManager.register("conn-2", emitter2)
        
        val activeIds = connectionManager.getActiveConnectionIds()
        assertEquals(2, activeIds.size)
        assertTrue(activeIds.contains("conn-1"))
        assertTrue(activeIds.contains("conn-2"))
    }
    
    @Test
    fun `should handle disconnect via completion callback`() {
        val emitter = mockk<SseEmitter>(relaxed = true)
        val connectionId = "test-1"
        
        val completionSlot = slot<Runnable>()
        every { emitter.onCompletion(capture(completionSlot)) } returns Unit
        
        connectionManager.register(connectionId, emitter)
        assertEquals(1, connectionManager.getConnectionCount())
        
        completionSlot.captured.run()
        
        assertEquals(0, connectionManager.getConnectionCount())
        assertFalse(connectionManager.hasConnection(connectionId))
    }
    
    @Test
    fun `should handle disconnect via timeout callback`() {
        val emitter = mockk<SseEmitter>(relaxed = true)
        val connectionId = "test-1"
        
        val timeoutSlot = slot<Runnable>()
        every { emitter.onTimeout(capture(timeoutSlot)) } returns Unit
        
        connectionManager.register(connectionId, emitter)
        assertEquals(1, connectionManager.getConnectionCount())
        
        timeoutSlot.captured.run()
        
        assertEquals(0, connectionManager.getConnectionCount())
        assertFalse(connectionManager.hasConnection(connectionId))
    }
    
    @Test
    fun `should handle disconnect via error callback`() {
        val emitter = mockk<SseEmitter>(relaxed = true)
        val connectionId = "test-1"
        
        val errorSlot = slot<java.util.function.Consumer<Throwable>>()
        every { emitter.onError(capture(errorSlot)) } returns Unit
        
        connectionManager.register(connectionId, emitter)
        assertEquals(1, connectionManager.getConnectionCount())
        
        errorSlot.captured.accept(RuntimeException("Test error"))
        
        assertEquals(0, connectionManager.getConnectionCount())
        assertFalse(connectionManager.hasConnection(connectionId))
    }
    
    @Test
    fun `should shutdown gracefully`() {
        val emitter1 = mockk<SseEmitter>(relaxed = true)
        val emitter2 = mockk<SseEmitter>(relaxed = true)
        
        connectionManager.register("conn-1", emitter1)
        connectionManager.register("conn-2", emitter2)
        
        connectionManager.shutdown()
        
        assertEquals(0, connectionManager.getConnectionCount())
        verify { emitter1.complete() }
        verify { emitter2.complete() }
    }
    
    @Test
    fun `should not register after shutdown`() {
        connectionManager.shutdown()
        
        val emitter = mockk<SseEmitter>(relaxed = true)
        val result = connectionManager.register("test-1", emitter)
        
        assertFalse(result)
    }
    
    @Test
    fun `should send heartbeat when enabled`() {
        val propertiesWithHeartbeat = SsePushProperties(
            heartbeat = SsePushProperties.HeartbeatConfig(
                enabled = true,
                interval = Duration.ofMillis(100),
                eventName = "ping",
                payload = "heartbeat"
            )
        )
        
        val schedulerWithHeartbeat = Executors.newScheduledThreadPool(1)
        val managerWithHeartbeat = DefaultSseConnectionManager(propertiesWithHeartbeat, schedulerWithHeartbeat)
        
        try {
            val emitter = mockk<SseEmitter>(relaxed = true)
            managerWithHeartbeat.register("test-1", emitter)
            
            Thread.sleep(250)
            
            verify(atLeast = 1) { emitter.send(any<SseEmitter.SseEventBuilder>()) }
        } finally {
            managerWithHeartbeat.shutdown()
            schedulerWithHeartbeat.shutdown()
        }
    }
}
