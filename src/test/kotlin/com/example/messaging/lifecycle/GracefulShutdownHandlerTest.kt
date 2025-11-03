package com.example.messaging.lifecycle

import com.example.messaging.broker.RedisMessageBroker
import com.example.messaging.config.ExecutorProperties
import com.example.messaging.config.MessagingProperties
import com.example.messaging.websocket.WebSocketConnectionManager
import io.mockk.*
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.concurrent.TimeUnit

class GracefulShutdownHandlerTest {

    private lateinit var webSocketConnectionManager: WebSocketConnectionManager
    private lateinit var redisMessageBroker: RedisMessageBroker
    private lateinit var messagingProperties: MessagingProperties
    private lateinit var gracefulShutdownHandler: GracefulShutdownHandler

    @BeforeEach
    fun setup() {
        webSocketConnectionManager = mockk(relaxed = true)
        redisMessageBroker = mockk(relaxed = true)
        messagingProperties = MessagingProperties(
            executor = ExecutorProperties(
                corePoolSize = 2,
                awaitTerminationSeconds = 5
            )
        )
        
        gracefulShutdownHandler = GracefulShutdownHandler(
            webSocketConnectionManager,
            redisMessageBroker,
            messagingProperties
        )
    }

    @Test
    fun `should start successfully`() {
        assertFalse(gracefulShutdownHandler.isRunning())
        
        gracefulShutdownHandler.start()
        
        assertTrue(gracefulShutdownHandler.isRunning())
        assertNotNull(gracefulShutdownHandler.getExecutorService())
        verify { redisMessageBroker.start() }
    }

    @Test
    fun `should not start twice`() {
        gracefulShutdownHandler.start()
        gracefulShutdownHandler.start()
        
        verify(exactly = 1) { redisMessageBroker.start() }
    }

    @Test
    fun `should stop gracefully`() {
        gracefulShutdownHandler.start()
        assertTrue(gracefulShutdownHandler.isRunning())
        
        gracefulShutdownHandler.stop()
        
        assertFalse(gracefulShutdownHandler.isRunning())
        verify { webSocketConnectionManager.shutdown() }
        verify { redisMessageBroker.shutdown() }
    }

    @Test
    fun `should shutdown executor service on stop`() {
        gracefulShutdownHandler.start()
        val executorService = gracefulShutdownHandler.getExecutorService()
        assertNotNull(executorService)
        
        gracefulShutdownHandler.stop()
        
        assertTrue(executorService!!.isShutdown)
    }

    @Test
    fun `should execute shutdown in correct order`() {
        gracefulShutdownHandler.start()
        
        val shutdownOrder = mutableListOf<String>()
        
        every { webSocketConnectionManager.shutdown() } answers {
            shutdownOrder.add("websocket")
        }
        
        every { redisMessageBroker.shutdown() } answers {
            shutdownOrder.add("redis")
        }
        
        gracefulShutdownHandler.stop()
        
        assertEquals(listOf("websocket", "redis"), shutdownOrder)
    }

    @Test
    fun `should handle executor that terminates gracefully`() {
        gracefulShutdownHandler.start()
        val executorService = gracefulShutdownHandler.getExecutorService()
        
        gracefulShutdownHandler.stop()
        
        assertTrue(executorService!!.isTerminated || executorService.awaitTermination(1, TimeUnit.SECONDS))
    }

    @Test
    fun `should return correct phase for lifecycle`() {
        assertEquals(Integer.MAX_VALUE, gracefulShutdownHandler.getPhase())
    }

    @Test
    fun `should handle shutdown when not running`() {
        assertFalse(gracefulShutdownHandler.isRunning())
        
        assertDoesNotThrow {
            gracefulShutdownHandler.stop()
        }
        
        verify(exactly = 0) { webSocketConnectionManager.shutdown() }
        verify(exactly = 0) { redisMessageBroker.shutdown() }
    }

    @Test
    fun `should handle PreDestroy annotation`() {
        gracefulShutdownHandler.start()
        
        assertDoesNotThrow {
            gracefulShutdownHandler.shutdown()
        }
        
        verify { webSocketConnectionManager.shutdown() }
        verify { redisMessageBroker.shutdown() }
    }
}
