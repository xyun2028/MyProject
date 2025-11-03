package com.example.sse.redis.service;

import com.example.sse.redis.model.SseMessage;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

public interface SseMessageService {
    CompletableFuture<Void> sendMessage(String userId, String eventType, Map<String, Object> data);
    
    CompletableFuture<Void> broadcastMessage(String eventType, Map<String, Object> data);
    
    void subscribe(String userId, MessageConsumer consumer);
    
    void unsubscribe(String userId);
    
    boolean isUserOnline(String userId);
    
    CompletableFuture<Void> replayOfflineMessages(String userId);

    @FunctionalInterface
    interface MessageConsumer {
        void accept(SseMessage message);
    }
}
