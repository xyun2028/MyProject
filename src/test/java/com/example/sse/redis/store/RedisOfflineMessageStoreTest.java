package com.example.sse.redis.store;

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
import org.springframework.data.redis.serializer.RedisSerializer;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Import(RedisTestConfiguration.class)
class RedisOfflineMessageStoreTest {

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
        public RedisOfflineMessageStore offlineMessageStore(
                RedisTemplate<String, byte[]> redisTemplate,
                MessageSerializer messageSerializer) {
            return new RedisOfflineMessageStore(
                redisTemplate,
                messageSerializer,
                "test",
                Duration.ofMinutes(10),
                100
            );
        }
    }

    @Autowired
    private RedisOfflineMessageStore messageStore;

    @Autowired
    private RedisTemplate<String, byte[]> redisTemplate;

    @BeforeEach
    void setUp() {
        redisTemplate.getConnectionFactory().getConnection().serverCommands().flushAll();
    }

    @AfterEach
    void tearDown() {
        redisTemplate.getConnectionFactory().getConnection().serverCommands().flushAll();
    }

    @Test
    void testStoreAndRetrieveMessage() throws Exception {
        String userId = "user123";
        SseMessage message = new SseMessage(userId, "test-event", Map.of("key", "value"));

        CompletableFuture<Void> storeFuture = messageStore.store(message);
        storeFuture.join();

        CompletableFuture<List<SseMessage>> retrieveFuture = messageStore.retrieve(userId);
        List<SseMessage> messages = retrieveFuture.get();

        assertNotNull(messages);
        assertEquals(1, messages.size());
        assertEquals(message.getId(), messages.get(0).getId());
        assertEquals(userId, messages.get(0).getUserId());
        assertEquals("test-event", messages.get(0).getEventType());
    }

    @Test
    void testStoreMultipleMessages() throws Exception {
        String userId = "user123";
        SseMessage message1 = new SseMessage(userId, "event1", Map.of("key", "value1"));
        SseMessage message2 = new SseMessage(userId, "event2", Map.of("key", "value2"));
        SseMessage message3 = new SseMessage(userId, "event3", Map.of("key", "value3"));

        messageStore.store(message1).join();
        messageStore.store(message2).join();
        messageStore.store(message3).join();

        List<SseMessage> messages = messageStore.retrieve(userId).get();

        assertEquals(3, messages.size());
        assertEquals("event1", messages.get(0).getEventType());
        assertEquals("event2", messages.get(1).getEventType());
        assertEquals("event3", messages.get(2).getEventType());
    }

    @Test
    void testAcknowledgeMessage() throws Exception {
        String userId = "user123";
        SseMessage message1 = new SseMessage(userId, "event1", Map.of("key", "value1"));
        SseMessage message2 = new SseMessage(userId, "event2", Map.of("key", "value2"));

        messageStore.store(message1).join();
        messageStore.store(message2).join();

        messageStore.acknowledge(userId, message1.getId()).join();

        List<SseMessage> messages = messageStore.retrieve(userId).get();

        assertEquals(1, messages.size());
        assertEquals(message2.getId(), messages.get(0).getId());
    }

    @Test
    void testAcknowledgeAllMessages() throws Exception {
        String userId = "user123";
        SseMessage message1 = new SseMessage(userId, "event1", Map.of("key", "value1"));
        SseMessage message2 = new SseMessage(userId, "event2", Map.of("key", "value2"));

        messageStore.store(message1).join();
        messageStore.store(message2).join();

        messageStore.acknowledgeAll(userId).join();

        List<SseMessage> messages = messageStore.retrieve(userId).get();

        assertTrue(messages.isEmpty());
    }

    @Test
    void testRetrieveEmptyMessages() throws Exception {
        String userId = "user123";

        List<SseMessage> messages = messageStore.retrieve(userId).get();

        assertNotNull(messages);
        assertTrue(messages.isEmpty());
    }
}
