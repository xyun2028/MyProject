package com.example.sse.redis.store;

import com.example.sse.redis.model.SseMessage;

import java.util.List;
import java.util.concurrent.CompletableFuture;

public interface OfflineMessageStore {
    CompletableFuture<Void> store(SseMessage message);
    
    CompletableFuture<List<SseMessage>> retrieve(String userId);
    
    CompletableFuture<Void> acknowledge(String userId, String messageId);
    
    CompletableFuture<Void> acknowledgeAll(String userId);
}
