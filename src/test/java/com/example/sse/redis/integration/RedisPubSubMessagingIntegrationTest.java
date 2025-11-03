package com.example.sse.redis.integration;

import com.example.sse.redis.RedisTestConfiguration;
import com.example.sse.redis.config.RedisMessagingAutoConfiguration;
import com.example.sse.redis.model.SseMessage;
import com.example.sse.redis.service.SseMessageService;
import com.redis.testcontainers.RedisContainer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.test.context.TestPropertySource;

import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(classes = {
    RedisPubSubMessagingIntegrationTest.TestConfig.class,
    RedisMessagingAutoConfiguration.class,
    JacksonAutoConfiguration.class
})
@TestPropertySource(properties = {
    "sse.redis.enabled=true",
    "sse.redis.key-prefix=test",
    "sse.redis.messaging.ttl=10m",
    "sse.redis.messaging.max-messages-per-user=100",
    "sse.redis.pub-sub.enabled=true",
    "sse.redis.pub-sub.topic-name=test-sse-messages",
    "sse.redis.pub-sub.max-retries=3",
    "sse.redis.pub-sub.retry-backoff=100ms"
})
@Import(RedisTestConfiguration.class)
class RedisPubSubMessagingIntegrationTest {

    @Configuration
    static class TestConfig {
        @Bean
        public LettuceConnectionFactory sseRedisConnectionFactory(RedisContainer redisContainer) {
            RedisStandaloneConfiguration config = new RedisStandaloneConfiguration();
            config.setHostName(redisContainer.getHost());
            config.setPort(redisContainer.getFirstMappedPort());
            return new LettuceConnectionFactory(config);
        }
    }

    @Autowired
    private SseMessageService messageService;

    @Test
    void testMessageDistributionWithPubSub() throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<SseMessage> receivedMessage = new AtomicReference<>();

        messageService.subscribe("user123", message -> {
            receivedMessage.set(message);
            latch.countDown();
        });

        Thread.sleep(500);

        messageService.sendMessage("user123", "test-event", Map.of("data", "value")).join();

        assertTrue(latch.await(5, TimeUnit.SECONDS));
        assertNotNull(receivedMessage.get());
        assertEquals("user123", receivedMessage.get().getUserId());
        assertEquals("test-event", receivedMessage.get().getEventType());
    }

    @Test
    void testBroadcastWithPubSub() throws Exception {
        CountDownLatch latch = new CountDownLatch(2);

        messageService.subscribe("user1", message -> latch.countDown());
        messageService.subscribe("user2", message -> latch.countDown());

        Thread.sleep(500);

        messageService.broadcastMessage("broadcast-event", Map.of("data", "broadcast")).join();

        assertTrue(latch.await(5, TimeUnit.SECONDS));
    }

    @Test
    void testOfflineMessageWithPubSub() throws Exception {
        messageService.sendMessage("offline-user", "event1", Map.of("data", "value1")).join();

        Thread.sleep(500);

        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<SseMessage> receivedMessage = new AtomicReference<>();

        messageService.subscribe("offline-user", message -> {
            receivedMessage.set(message);
            latch.countDown();
        });

        messageService.replayOfflineMessages("offline-user").join();

        assertTrue(latch.await(5, TimeUnit.SECONDS));
        assertNotNull(receivedMessage.get());
        assertEquals("offline-user", receivedMessage.get().getUserId());
        assertEquals("event1", receivedMessage.get().getEventType());
    }
}
