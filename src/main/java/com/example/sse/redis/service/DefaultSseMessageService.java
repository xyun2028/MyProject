package com.example.sse.redis.service;

import com.example.sse.redis.model.SseMessage;
import com.example.sse.redis.pubsub.RedisPubSubBridge;
import com.example.sse.redis.store.OfflineMessageStore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public class DefaultSseMessageService implements SseMessageService {
    private static final Logger logger = LoggerFactory.getLogger(DefaultSseMessageService.class);
    
    private final OfflineMessageStore offlineMessageStore;
    private final RedisPubSubBridge pubSubBridge;
    private final Map<String, MessageConsumer> onlineUsers;
    private final boolean multiInstanceEnabled;

    public DefaultSseMessageService(
            OfflineMessageStore offlineMessageStore,
            RedisPubSubBridge pubSubBridge,
            boolean multiInstanceEnabled) {
        this.offlineMessageStore = offlineMessageStore;
        this.pubSubBridge = pubSubBridge;
        this.multiInstanceEnabled = multiInstanceEnabled;
        this.onlineUsers = new ConcurrentHashMap<>();
        
        if (pubSubBridge != null) {
            pubSubBridge.subscribe(this::handleIncomingMessage);
        }
    }

    @Override
    public CompletableFuture<Void> sendMessage(String userId, String eventType, Map<String, Object> data) {
        SseMessage message = new SseMessage(userId, eventType, data);
        return sendMessage(message);
    }

    private CompletableFuture<Void> sendMessage(SseMessage message) {
        if (isUserOnline(message.getUserId())) {
            return deliverToLocalUser(message)
                .thenCompose(delivered -> {
                    if (delivered) {
                        return CompletableFuture.completedFuture(null);
                    } else {
                        return offlineMessageStore.store(message);
                    }
                });
        } else {
            if (multiInstanceEnabled && pubSubBridge != null) {
                return pubSubBridge.publish(message)
                    .exceptionally(e -> {
                        logger.warn("Failed to publish message to pub/sub, storing offline", e);
                        return null;
                    })
                    .thenCompose(v -> offlineMessageStore.store(message));
            } else {
                return offlineMessageStore.store(message);
            }
        }
    }

    @Override
    public CompletableFuture<Void> broadcastMessage(String eventType, Map<String, Object> data) {
        SseMessage message = new SseMessage("*", eventType, data);
        
        List<CompletableFuture<Void>> deliveryFutures = onlineUsers.keySet().stream()
            .map(userId -> {
                SseMessage userMessage = new SseMessage(userId, eventType, data);
                return deliverToLocalUser(userMessage);
            })
            .map(future -> future.thenApply(delivered -> (Void) null))
            .toList();

        if (multiInstanceEnabled && pubSubBridge != null) {
            return pubSubBridge.publish(message)
                .thenCompose(v -> CompletableFuture.allOf(deliveryFutures.toArray(new CompletableFuture[0])));
        } else {
            return CompletableFuture.allOf(deliveryFutures.toArray(new CompletableFuture[0]));
        }
    }

    @Override
    public void subscribe(String userId, MessageConsumer consumer) {
        onlineUsers.put(userId, consumer);
        logger.debug("User {} subscribed, total online: {}", userId, onlineUsers.size());
    }

    @Override
    public void unsubscribe(String userId) {
        onlineUsers.remove(userId);
        logger.debug("User {} unsubscribed, total online: {}", userId, onlineUsers.size());
    }

    @Override
    public boolean isUserOnline(String userId) {
        return onlineUsers.containsKey(userId);
    }

    @Override
    public CompletableFuture<Void> replayOfflineMessages(String userId) {
        return offlineMessageStore.retrieve(userId)
            .thenCompose(messages -> {
                if (messages.isEmpty()) {
                    return CompletableFuture.completedFuture(null);
                }
                
                logger.info("Replaying {} offline messages for user {}", messages.size(), userId);
                
                List<CompletableFuture<Void>> deliveryFutures = messages.stream()
                    .map(message -> deliverToLocalUser(message)
                        .thenCompose(delivered -> {
                            if (delivered) {
                                return offlineMessageStore.acknowledge(userId, message.getId());
                            }
                            return CompletableFuture.completedFuture(null);
                        }))
                    .toList();
                
                return CompletableFuture.allOf(deliveryFutures.toArray(new CompletableFuture[0]));
            });
    }

    private CompletableFuture<Boolean> deliverToLocalUser(SseMessage message) {
        return CompletableFuture.supplyAsync(() -> {
            MessageConsumer consumer = onlineUsers.get(message.getUserId());
            if (consumer != null) {
                try {
                    consumer.accept(message);
                    logger.debug("Delivered message {} to user {}", message.getId(), message.getUserId());
                    return true;
                } catch (Exception e) {
                    logger.error("Failed to deliver message {} to user {}", 
                        message.getId(), message.getUserId(), e);
                    return false;
                }
            }
            return false;
        });
    }

    private void handleIncomingMessage(SseMessage message) {
        if (pubSubBridge != null && pubSubBridge.isMessageFromThisInstance(message)) {
            logger.trace("Ignoring message from this instance: {}", message.getId());
            return;
        }
        
        if ("*".equals(message.getUserId())) {
            onlineUsers.keySet().forEach(userId -> {
                SseMessage userMessage = new SseMessage(
                    message.getId(), 
                    userId, 
                    message.getEventType(), 
                    message.getData(),
                    message.getTimestamp(),
                    message.getOriginInstanceId()
                );
                deliverToLocalUser(userMessage);
            });
        } else {
            deliverToLocalUser(message);
        }
    }
}
