package com.example.messaging.integration

import com.example.messaging.broker.RedisMessageBroker
import com.example.messaging.config.MessagingProperties
import com.example.messaging.metrics.MessagingMetrics
import com.example.messaging.model.Message
import com.example.messaging.service.MessageService
import com.example.messaging.websocket.WebSocketConnectionManager
import com.fasterxml.jackson.databind.ObjectMapper
import io.micrometer.core.instrument.simple.SimpleMeterRegistry
import org.awaitility.kotlin.await
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory
import org.springframework.data.redis.core.RedisTemplate
import org.springframework.data.redis.serializer.StringRedisSerializer
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.testcontainers.containers.GenericContainer
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import java.time.Duration
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class MessagingIntegrationTest {

    companion object {
        @Container
        val redisContainer = GenericContainer("redis:7-alpine")
            .withExposedPorts(6379)

        @JvmStatic
        @DynamicPropertySource
        fun registerRedisProperties(registry: DynamicPropertyRegistry) {
            registry.add("spring.redis.host") { redisContainer.host }
            registry.add("spring.redis.port") { redisContainer.getMappedPort(6379) }
        }
    }

    private lateinit var redisTemplate: RedisTemplate<String, String>
    private lateinit var messagingMetrics: MessagingMetrics
    private lateinit var messagingProperties: MessagingProperties
    private lateinit var redisMessageBroker: RedisMessageBroker
    private lateinit var webSocketConnectionManager: WebSocketConnectionManager
    private lateinit var messageService: MessageService
    private lateinit var objectMapper: ObjectMapper

    @BeforeEach
    fun setup() {
        val connectionFactory = LettuceConnectionFactory(
            redisContainer.host,
            redisContainer.getMappedPort(6379)
        )
        connectionFactory.afterPropertiesSet()

        redisTemplate = RedisTemplate<String, String>().apply {
            this.connectionFactory = connectionFactory
            keySerializer = StringRedisSerializer()
            valueSerializer = StringRedisSerializer()
            hashKeySerializer = StringRedisSerializer()
            hashValueSerializer = StringRedisSerializer()
            afterPropertiesSet()
        }

        val meterRegistry = SimpleMeterRegistry()
        messagingMetrics = MessagingMetrics(meterRegistry)
        messagingProperties = MessagingProperties()
        objectMapper = ObjectMapper().findAndRegisterModules()

        redisMessageBroker = RedisMessageBroker(
            connectionFactory,
            redisTemplate,
            messagingProperties,
            messagingMetrics,
            objectMapper
        )

        webSocketConnectionManager = WebSocketConnectionManager(
            messagingProperties,
            messagingMetrics,
            objectMapper
        )

        messageService = MessageService(webSocketConnectionManager, redisMessageBroker)

        redisMessageBroker.start()
    }

    @AfterEach
    fun cleanup() {
        redisMessageBroker.shutdown()
    }

    @Test
    fun `should publish and receive messages through Redis`() {
        val receivedMessages = CopyOnWriteArrayList<Message>()

        redisMessageBroker.subscribe("test-channel") { message ->
            receivedMessages.add(message)
        }

        val testMessage = Message(
            userId = "user123",
            destination = "/queue/test",
            payload = mapOf("text" to "Hello World")
        )

        redisMessageBroker.publish("test-channel", testMessage)

        await.atMost(Duration.ofSeconds(5)).until {
            receivedMessages.isNotEmpty()
        }

        assertEquals(1, receivedMessages.size)
        assertEquals("user123", receivedMessages[0].userId)
        assertEquals("/queue/test", receivedMessages[0].destination)
    }

    @Test
    fun `should track metrics when publishing messages`() {
        val initialPublished = messagingMetrics.recordRedisOperation {
            redisTemplate.opsForValue().get("test") ?: "0"
        }

        val testMessage = Message(
            userId = "user123",
            destination = "/queue/test",
            payload = "test"
        )

        redisMessageBroker.publish("test-channel", testMessage)

        assertTrue(messagingMetrics.getRedisConnections() > 0)
    }

    @Test
    fun `should handle multiple subscriptions`() {
        val receivedMessages1 = CopyOnWriteArrayList<Message>()
        val receivedMessages2 = CopyOnWriteArrayList<Message>()

        redisMessageBroker.subscribe("channel1") { message ->
            receivedMessages1.add(message)
        }

        redisMessageBroker.subscribe("channel2") { message ->
            receivedMessages2.add(message)
        }

        val message1 = Message(
            userId = "user1",
            destination = "/queue/1",
            payload = "message1"
        )

        val message2 = Message(
            userId = "user2",
            destination = "/queue/2",
            payload = "message2"
        )

        redisMessageBroker.publish("channel1", message1)
        redisMessageBroker.publish("channel2", message2)

        await.atMost(Duration.ofSeconds(5)).until {
            receivedMessages1.isNotEmpty() && receivedMessages2.isNotEmpty()
        }

        assertEquals(1, receivedMessages1.size)
        assertEquals(1, receivedMessages2.size)
        assertEquals("user1", receivedMessages1[0].userId)
        assertEquals("user2", receivedMessages2[0].userId)
    }

    @Test
    fun `should unsubscribe from channels`() {
        val receivedMessages = CopyOnWriteArrayList<Message>()

        redisMessageBroker.subscribe("test-channel") { message ->
            receivedMessages.add(message)
        }

        val message1 = Message(
            userId = "user1",
            destination = "/queue/1",
            payload = "message1"
        )

        redisMessageBroker.publish("test-channel", message1)

        await.atMost(Duration.ofSeconds(5)).until {
            receivedMessages.isNotEmpty()
        }

        assertEquals(1, receivedMessages.size)

        redisMessageBroker.unsubscribe("test-channel")

        val message2 = Message(
            userId = "user2",
            destination = "/queue/2",
            payload = "message2"
        )

        redisMessageBroker.publish("test-channel", message2)

        Thread.sleep(1000)

        assertEquals(1, receivedMessages.size)
    }

    @Test
    fun `should track active subscriptions`() {
        assertEquals(0, messagingMetrics.getActiveSubscriptions())

        redisMessageBroker.subscribe("channel1") { }
        assertEquals(1, messagingMetrics.getActiveSubscriptions())

        redisMessageBroker.subscribe("channel2") { }
        assertEquals(2, messagingMetrics.getActiveSubscriptions())

        redisMessageBroker.unsubscribe("channel1")
        assertEquals(1, messagingMetrics.getActiveSubscriptions())

        redisMessageBroker.unsubscribe("channel2")
        assertEquals(0, messagingMetrics.getActiveSubscriptions())
    }
}
