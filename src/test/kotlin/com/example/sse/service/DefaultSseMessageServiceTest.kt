package com.example.sse.service

import com.example.sse.properties.SsePushProperties
import com.fasterxml.jackson.databind.ObjectMapper
import io.mockk.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultSseMessageServiceTest {
    
    private lateinit var connectionManager: SseConnectionManager
    private lateinit var properties: SsePushProperties
    private lateinit var objectMapper: ObjectMapper
    private lateinit var messageService: DefaultSseMessageService
    
    @BeforeEach
    fun setup() {
        connectionManager = mockk()
        properties = SsePushProperties(
            timeout = SsePushProperties.TimeoutConfig(
                sendMessage = Duration.ofSeconds(5)
            )
        )
        objectMapper = ObjectMapper()
        messageService = DefaultSseMessageService(
            connectionManager,
            properties,
            objectMapper,
            Dispatchers.Default
        )
    }
    
    @Test
    fun `should send message to connection`() = runTest {
        val connectionId = "test-1"
        val emitter = mockk<SseEmitter>(relaxed = true)
        val event = "testEvent"
        val data = mapOf("key" to "value")
        
        every { connectionManager.getEmitter(connectionId) } returns emitter
        
        val result = messageService.sendToConnection(connectionId, event, data)
        
        assertTrue(result)
        verify { emitter.send(any<SseEmitter.SseEventBuilder>()) }
    }
    
    @Test
    fun `should return false when connection not found`() = runTest {
        val connectionId = "non-existent"
        val event = "testEvent"
        val data = "test data"
        
        every { connectionManager.getEmitter(connectionId) } returns null
        
        val result = messageService.sendToConnection(connectionId, event, data)
        
        assertFalse(result)
    }
    
    @Test
    fun `should send string data without serialization`() = runTest {
        val connectionId = "test-1"
        val emitter = mockk<SseEmitter>(relaxed = true)
        val event = "testEvent"
        val data = "plain string"
        
        every { connectionManager.getEmitter(connectionId) } returns emitter
        
        val result = messageService.sendToConnection(connectionId, event, data)
        
        assertTrue(result)
        verify { 
            emitter.send(match<SseEmitter.SseEventBuilder> { 
                true
            }) 
        }
    }
    
    @Test
    fun `should serialize complex objects`() = runTest {
        val connectionId = "test-1"
        val emitter = mockk<SseEmitter>(relaxed = true)
        val event = "testEvent"
        val data = TestDataClass("value1", 42)
        
        every { connectionManager.getEmitter(connectionId) } returns emitter
        
        val result = messageService.sendToConnection(connectionId, event, data)
        
        assertTrue(result)
        verify { emitter.send(any<SseEmitter.SseEventBuilder>()) }
    }
    
    @Test
    fun `should send to multiple connections`() = runTest {
        val connectionIds = listOf("conn-1", "conn-2", "conn-3")
        val emitter1 = mockk<SseEmitter>(relaxed = true)
        val emitter2 = mockk<SseEmitter>(relaxed = true)
        val emitter3 = mockk<SseEmitter>(relaxed = true)
        val event = "testEvent"
        val data = "test data"
        
        every { connectionManager.getEmitter("conn-1") } returns emitter1
        every { connectionManager.getEmitter("conn-2") } returns emitter2
        every { connectionManager.getEmitter("conn-3") } returns emitter3
        
        val results = messageService.sendToConnections(connectionIds, event, data)
        
        assertEquals(3, results.size)
        assertTrue(results["conn-1"] ?: false)
        assertTrue(results["conn-2"] ?: false)
        assertTrue(results["conn-3"] ?: false)
        verify { emitter1.send(any<SseEmitter.SseEventBuilder>()) }
        verify { emitter2.send(any<SseEmitter.SseEventBuilder>()) }
        verify { emitter3.send(any<SseEmitter.SseEventBuilder>()) }
    }
    
    @Test
    fun `should handle partial failures when sending to multiple connections`() = runTest {
        val connectionIds = listOf("conn-1", "conn-2", "conn-3")
        val emitter1 = mockk<SseEmitter>(relaxed = true)
        val emitter3 = mockk<SseEmitter>(relaxed = true)
        val event = "testEvent"
        val data = "test data"
        
        every { connectionManager.getEmitter("conn-1") } returns emitter1
        every { connectionManager.getEmitter("conn-2") } returns null
        every { connectionManager.getEmitter("conn-3") } returns emitter3
        
        val results = messageService.sendToConnections(connectionIds, event, data)
        
        assertEquals(3, results.size)
        assertTrue(results["conn-1"] ?: false)
        assertFalse(results["conn-2"] ?: true)
        assertTrue(results["conn-3"] ?: false)
    }
    
    @Test
    fun `should broadcast to all connections`() = runTest {
        val connectionIds = setOf("conn-1", "conn-2", "conn-3")
        val emitter1 = mockk<SseEmitter>(relaxed = true)
        val emitter2 = mockk<SseEmitter>(relaxed = true)
        val emitter3 = mockk<SseEmitter>(relaxed = true)
        val event = "broadcast"
        val data = "broadcast data"
        
        every { connectionManager.getActiveConnectionIds() } returns connectionIds
        every { connectionManager.getEmitter("conn-1") } returns emitter1
        every { connectionManager.getEmitter("conn-2") } returns emitter2
        every { connectionManager.getEmitter("conn-3") } returns emitter3
        
        val successCount = messageService.broadcast(event, data)
        
        assertEquals(3, successCount)
        verify { emitter1.send(any<SseEmitter.SseEventBuilder>()) }
        verify { emitter2.send(any<SseEmitter.SseEventBuilder>()) }
        verify { emitter3.send(any<SseEmitter.SseEventBuilder>()) }
    }
    
    @Test
    fun `should return zero when broadcasting to no connections`() = runTest {
        val event = "broadcast"
        val data = "broadcast data"
        
        every { connectionManager.getActiveConnectionIds() } returns emptySet()
        
        val successCount = messageService.broadcast(event, data)
        
        assertEquals(0, successCount)
    }
    
    @Test
    fun `should send to matching connections`() = runTest {
        val connectionIds = setOf("conn-1", "conn-2", "conn-3")
        val metadata1 = mapOf("role" to "admin")
        val metadata2 = mapOf("role" to "user")
        val metadata3 = mapOf("role" to "admin")
        val emitter1 = mockk<SseEmitter>(relaxed = true)
        val emitter3 = mockk<SseEmitter>(relaxed = true)
        val event = "targeted"
        val data = "admin only data"
        
        every { connectionManager.getActiveConnectionIds() } returns connectionIds
        every { connectionManager.getMetadata("conn-1") } returns metadata1
        every { connectionManager.getMetadata("conn-2") } returns metadata2
        every { connectionManager.getMetadata("conn-3") } returns metadata3
        every { connectionManager.getEmitter("conn-1") } returns emitter1
        every { connectionManager.getEmitter("conn-3") } returns emitter3
        
        val predicate: (Map<String, Any>) -> Boolean = { metadata ->
            metadata["role"] == "admin"
        }
        
        val successCount = messageService.sendToMatching(predicate, event, data)
        
        assertEquals(2, successCount)
        verify { emitter1.send(any<SseEmitter.SseEventBuilder>()) }
        verify(exactly = 0) { connectionManager.getEmitter("conn-2") }
        verify { emitter3.send(any<SseEmitter.SseEventBuilder>()) }
    }
    
    @Test
    fun `should return zero when no connections match predicate`() = runTest {
        val connectionIds = setOf("conn-1", "conn-2")
        val metadata1 = mapOf("role" to "user")
        val metadata2 = mapOf("role" to "user")
        val event = "targeted"
        val data = "admin only data"
        
        every { connectionManager.getActiveConnectionIds() } returns connectionIds
        every { connectionManager.getMetadata("conn-1") } returns metadata1
        every { connectionManager.getMetadata("conn-2") } returns metadata2
        
        val predicate: (Map<String, Any>) -> Boolean = { metadata ->
            metadata["role"] == "admin"
        }
        
        val successCount = messageService.sendToMatching(predicate, event, data)
        
        assertEquals(0, successCount)
    }
    
    @Test
    fun `should handle send failure and unregister connection`() = runTest {
        val connectionId = "test-1"
        val emitter = mockk<SseEmitter>()
        val event = "testEvent"
        val data = "test data"
        
        every { connectionManager.getEmitter(connectionId) } returns emitter
        every { emitter.send(any<SseEmitter.SseEventBuilder>()) } throws java.io.IOException("Connection closed")
        every { connectionManager.unregister(connectionId) } returns true
        
        val result = messageService.sendToConnection(connectionId, event, data)
        
        assertFalse(result)
        verify { connectionManager.unregister(connectionId) }
    }
    
    data class TestDataClass(val field1: String, val field2: Int)
}
