package com.example.sse.redis.pubsub;

import com.example.sse.redis.RedisTestConfiguration;
import com.example.sse.redis.model.SseMessage;
import com.example.sse.redis.serialization.JacksonMessageSerializer;
import com.example.sse.redis.serialization.MessageSerializer;
import com.redis.testcontainers.RedisContainer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.data.redis.serializer.RedisSerializer;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Import(RedisTestConfiguration.class)
class RedisPubSubIntegrationTest {

    @Configuration
    static class TestConfig {
        @Bean
        public LettuceConnectionFactory redisConnectionFactory(RedisContainer redisContainer) {
            RedisStandaloneConfiguration config = new RedisStandaloneConfiguration();
            config.setHostName(redisContainer.getHost());
            config.setPort(redisContainer.getFirstMappedPort());
            return new LettuceConnectionFactory(config);
        }

        @Bean
        public RedisTemplate<String, byte[]> redisTemplate(LettuceConnectionFactory connectionFactory) {
            RedisTemplate<String, byte[]> template = new RedisTemplate<>();
            template.setConnectionFactory(connectionFactory);
            template.setKeySerializer(RedisSerializer.string());
            template.setValueSerializer(RedisSerializer.byteArray());
            template.afterPropertiesSet();
            return template;
        }

        @Bean
        public MessageSerializer messageSerializer() {
            return new JacksonMessageSerializer();
        }

        @Bean
        public RedisMessageListenerContainer redisMessageListenerContainer(
                LettuceConnectionFactory connectionFactory) {
            RedisMessageListenerContainer container = new RedisMessageListenerContainer();
            container.setConnectionFactory(connectionFactory);
            return container;
        }

        @Bean
        public DefaultRedisPubSubBridge pubSubBridge(
                RedisTemplate<String, byte[]> redisTemplate,
                RedisMessageListenerContainer listenerContainer,
                MessageSerializer messageSerializer) {
            return new DefaultRedisPubSubBridge(
                redisTemplate,
                listenerContainer,
                messageSerializer,
                "test-topic",
                3,
                Duration.ofMillis(100)
            );
        }
    }

    @Autowired
    private DefaultRedisPubSubBridge pubSubBridge;

    @Autowired
    private RedisTemplate<String, byte[]> redisTemplate;

    @BeforeEach
    void setUp() {
        redisTemplate.getConnectionFactory().getConnection().serverCommands().flushAll();
        pubSubBridge.start();
    }

    @AfterEach
    void tearDown() {
        pubSubBridge.stop();
        redisTemplate.getConnectionFactory().getConnection().serverCommands().flushAll();
    }

    @Test
    void testPublishAndReceiveMessage() throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<SseMessage> receivedMessage = new AtomicReference<>();

        pubSubBridge.subscribe(message -> {
            receivedMessage.set(message);
            latch.countDown();
        });

        SseMessage message = new SseMessage("user123", "test-event", Map.of("key", "value"));
        CompletableFuture<Void> publishFuture = pubSubBridge.publish(message);
        publishFuture.join();

        assertTrue(latch.await(5, TimeUnit.SECONDS), "Message should be received within timeout");

        assertNotNull(receivedMessage.get());
        assertEquals(message.getId(), receivedMessage.get().getId());
        assertEquals("user123", receivedMessage.get().getUserId());
        assertEquals("test-event", receivedMessage.get().getEventType());
    }

    @Test
    void testMessageOriginDetection() {
        SseMessage message = new SseMessage("user123", "test-event", Map.of("key", "value"));
        SseMessage messageWithOrigin = message.withOriginInstanceId("instance123");

        assertFalse(pubSubBridge.isMessageFromThisInstance(message));
        assertFalse(pubSubBridge.isMessageFromThisInstance(messageWithOrigin));
    }

    @Test
    void testPublishMultipleMessages() throws Exception {
        CountDownLatch latch = new CountDownLatch(3);
        AtomicReference<Integer> receivedCount = new AtomicReference<>(0);

        pubSubBridge.subscribe(message -> {
            receivedCount.updateAndGet(v -> v + 1);
            latch.countDown();
        });

        pubSubBridge.publish(new SseMessage("user1", "event1", Map.of("key", "value1"))).join();
        pubSubBridge.publish(new SseMessage("user2", "event2", Map.of("key", "value2"))).join();
        pubSubBridge.publish(new SseMessage("user3", "event3", Map.of("key", "value3"))).join();

        assertTrue(latch.await(5, TimeUnit.SECONDS), "All messages should be received within timeout");
        assertEquals(3, receivedCount.get());
    }
}
