package com.example.sse.redis.service;

import com.example.sse.redis.model.SseMessage;
import com.example.sse.redis.pubsub.RedisPubSubBridge;
import com.example.sse.redis.store.OfflineMessageStore;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class DefaultSseMessageServiceTest {

    @Mock
    private OfflineMessageStore offlineMessageStore;

    @Mock
    private RedisPubSubBridge pubSubBridge;

    private DefaultSseMessageService messageService;

    @BeforeEach
    void setUp() {
        lenient().when(offlineMessageStore.store(any())).thenReturn(CompletableFuture.completedFuture(null));
        lenient().when(offlineMessageStore.retrieve(anyString())).thenReturn(CompletableFuture.completedFuture(List.of()));
        lenient().when(offlineMessageStore.acknowledge(anyString(), anyString())).thenReturn(CompletableFuture.completedFuture(null));
        lenient().when(offlineMessageStore.acknowledgeAll(anyString())).thenReturn(CompletableFuture.completedFuture(null));
    }

    @Test
    void testSendMessageToOnlineUser() {
        messageService = new DefaultSseMessageService(offlineMessageStore, null, false);

        AtomicInteger messageCount = new AtomicInteger(0);
        messageService.subscribe("user123", message -> messageCount.incrementAndGet());

        messageService.sendMessage("user123", "test-event", Map.of("key", "value")).join();

        assertEquals(1, messageCount.get());
        verify(offlineMessageStore, never()).store(any());
    }

    @Test
    void testSendMessageToOfflineUser() {
        messageService = new DefaultSseMessageService(offlineMessageStore, null, false);

        messageService.sendMessage("user123", "test-event", Map.of("key", "value")).join();

        verify(offlineMessageStore, times(1)).store(any(SseMessage.class));
    }

    @Test
    void testSubscribeAndUnsubscribe() {
        messageService = new DefaultSseMessageService(offlineMessageStore, null, false);

        assertFalse(messageService.isUserOnline("user123"));

        messageService.subscribe("user123", message -> {});

        assertTrue(messageService.isUserOnline("user123"));

        messageService.unsubscribe("user123");

        assertFalse(messageService.isUserOnline("user123"));
    }

    @Test
    void testBroadcastMessage() {
        messageService = new DefaultSseMessageService(offlineMessageStore, null, false);

        AtomicInteger user1Count = new AtomicInteger(0);
        AtomicInteger user2Count = new AtomicInteger(0);

        messageService.subscribe("user1", message -> user1Count.incrementAndGet());
        messageService.subscribe("user2", message -> user2Count.incrementAndGet());

        messageService.broadcastMessage("broadcast-event", Map.of("key", "value")).join();

        assertEquals(1, user1Count.get());
        assertEquals(1, user2Count.get());
    }

    @Test
    void testReplayOfflineMessages() {
        SseMessage message1 = new SseMessage("user123", "event1", Map.of("key", "value1"));
        SseMessage message2 = new SseMessage("user123", "event2", Map.of("key", "value2"));

        when(offlineMessageStore.retrieve("user123"))
            .thenReturn(CompletableFuture.completedFuture(List.of(message1, message2)));

        messageService = new DefaultSseMessageService(offlineMessageStore, null, false);

        AtomicInteger messageCount = new AtomicInteger(0);
        messageService.subscribe("user123", message -> messageCount.incrementAndGet());

        messageService.replayOfflineMessages("user123").join();

        assertEquals(2, messageCount.get());
    }

    @Test
    void testSendMessageWithPubSubEnabled() {
        when(pubSubBridge.publish(any())).thenReturn(CompletableFuture.completedFuture(null));

        messageService = new DefaultSseMessageService(offlineMessageStore, pubSubBridge, true);

        messageService.sendMessage("user123", "test-event", Map.of("key", "value")).join();

        verify(pubSubBridge, times(1)).publish(any(SseMessage.class));
        verify(offlineMessageStore, times(1)).store(any(SseMessage.class));
    }

    @Test
    void testBroadcastMessageWithPubSubEnabled() {
        when(pubSubBridge.publish(any())).thenReturn(CompletableFuture.completedFuture(null));

        messageService = new DefaultSseMessageService(offlineMessageStore, pubSubBridge, true);

        AtomicInteger user1Count = new AtomicInteger(0);
        messageService.subscribe("user1", message -> user1Count.incrementAndGet());

        messageService.broadcastMessage("broadcast-event", Map.of("key", "value")).join();

        assertEquals(1, user1Count.get());
        verify(pubSubBridge, times(1)).publish(any(SseMessage.class));
    }
}
