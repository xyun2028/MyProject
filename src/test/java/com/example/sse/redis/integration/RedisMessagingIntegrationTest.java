package com.example.sse.redis.integration;

import com.example.sse.redis.RedisTestConfiguration;
import com.example.sse.redis.config.RedisMessagingAutoConfiguration;
import com.example.sse.redis.model.SseMessage;
import com.example.sse.redis.service.SseMessageService;
import com.redis.testcontainers.RedisContainer;
import org.junit.jupiter.api.AfterEach;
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
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(classes = {
    RedisMessagingIntegrationTest.TestConfig.class,
    RedisMessagingAutoConfiguration.class,
    JacksonAutoConfiguration.class
})
@TestPropertySource(properties = {
    "sse.redis.enabled=true",
    "sse.redis.key-prefix=test",
    "sse.redis.messaging.ttl=10m",
    "sse.redis.messaging.max-messages-per-user=100",
    "sse.redis.pub-sub.enabled=false"
})
@Import(RedisTestConfiguration.class)
class RedisMessagingIntegrationTest {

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

    @AfterEach
    void tearDown() {
        if (messageService.isUserOnline("user123")) {
            messageService.unsubscribe("user123");
        }
        if (messageService.isUserOnline("offline-user")) {
            messageService.unsubscribe("offline-user");
        }
        if (messageService.isUserOnline("user1")) {
            messageService.unsubscribe("user1");
        }
        if (messageService.isUserOnline("user2")) {
            messageService.unsubscribe("user2");
        }
        if (messageService.isUserOnline("user3")) {
            messageService.unsubscribe("user3");
        }
    }

    @Test
    void testSendMessageToOnlineUser() throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<SseMessage> receivedMessage = new AtomicReference<>();

        messageService.subscribe("user123", message -> {
            receivedMessage.set(message);
            latch.countDown();
        });

        messageService.sendMessage("user123", "test-event", Map.of("data", "value")).join();

        assertTrue(latch.await(5, TimeUnit.SECONDS));
        assertNotNull(receivedMessage.get());
        assertEquals("user123", receivedMessage.get().getUserId());
        assertEquals("test-event", receivedMessage.get().getEventType());
    }

    @Test
    void testOfflineMessagePersistence() throws Exception {
        messageService.sendMessage("offline-user", "event1", Map.of("data", "value1")).join();
        messageService.sendMessage("offline-user", "event2", Map.of("data", "value2")).join();

        CountDownLatch latch = new CountDownLatch(2);
        AtomicInteger receivedCount = new AtomicInteger(0);

        messageService.subscribe("offline-user", message -> {
            receivedCount.incrementAndGet();
            latch.countDown();
        });

        messageService.replayOfflineMessages("offline-user").join();

        assertTrue(latch.await(5, TimeUnit.SECONDS));
        assertEquals(2, receivedCount.get());
    }

    @Test
    void testBroadcastToMultipleUsers() throws Exception {
        CountDownLatch latch = new CountDownLatch(3);
        AtomicInteger user1Count = new AtomicInteger(0);
        AtomicInteger user2Count = new AtomicInteger(0);
        AtomicInteger user3Count = new AtomicInteger(0);

        messageService.subscribe("user1", message -> {
            user1Count.incrementAndGet();
            latch.countDown();
        });

        messageService.subscribe("user2", message -> {
            user2Count.incrementAndGet();
            latch.countDown();
        });

        messageService.subscribe("user3", message -> {
            user3Count.incrementAndGet();
            latch.countDown();
        });

        messageService.broadcastMessage("broadcast-event", Map.of("data", "broadcast")).join();

        assertTrue(latch.await(5, TimeUnit.SECONDS));
        assertEquals(1, user1Count.get());
        assertEquals(1, user2Count.get());
        assertEquals(1, user3Count.get());
    }

    @Test
    void testUserOnlineStatus() {
        assertFalse(messageService.isUserOnline("user123"));

        messageService.subscribe("user123", message -> {});

        assertTrue(messageService.isUserOnline("user123"));

        messageService.unsubscribe("user123");

        assertFalse(messageService.isUserOnline("user123"));
    }

    @Test
    void testMultipleMessagesInOrder() throws Exception {
        CountDownLatch latch = new CountDownLatch(3);
        AtomicInteger eventCounter = new AtomicInteger(0);

        messageService.subscribe("user123", message -> {
            String eventType = message.getEventType();
            if (eventType.equals("event1") && eventCounter.get() == 0) {
                eventCounter.incrementAndGet();
            } else if (eventType.equals("event2") && eventCounter.get() == 1) {
                eventCounter.incrementAndGet();
            } else if (eventType.equals("event3") && eventCounter.get() == 2) {
                eventCounter.incrementAndGet();
            }
            latch.countDown();
        });

        messageService.sendMessage("user123", "event1", Map.of("seq", 1)).join();
        messageService.sendMessage("user123", "event2", Map.of("seq", 2)).join();
        messageService.sendMessage("user123", "event3", Map.of("seq", 3)).join();

        assertTrue(latch.await(5, TimeUnit.SECONDS));
        assertEquals(3, eventCounter.get());
    }
}
