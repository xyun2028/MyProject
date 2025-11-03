package com.example.sse.redis.pubsub;

import com.example.sse.redis.model.SseMessage;

import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

public interface RedisPubSubBridge {
    CompletableFuture<Void> publish(SseMessage message);
    
    void subscribe(Consumer<SseMessage> messageConsumer);
    
    boolean isMessageFromThisInstance(SseMessage message);
    
    void start();
    
    void stop();
}
