package com.example.sse.redis.store;

import com.example.sse.redis.model.SseMessage;
import com.example.sse.redis.serialization.MessageSerializer;
import io.lettuce.core.RedisFuture;
import io.lettuce.core.api.async.RedisAsyncCommands;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

public class RedisOfflineMessageStore implements OfflineMessageStore {
    private static final Logger logger = LoggerFactory.getLogger(RedisOfflineMessageStore.class);
    
    private final RedisTemplate<String, byte[]> redisTemplate;
    private final MessageSerializer serializer;
    private final String keyPrefix;
    private final Duration ttl;
    private final int maxMessagesPerUser;

    public RedisOfflineMessageStore(
            RedisTemplate<String, byte[]> redisTemplate,
            MessageSerializer serializer,
            String keyPrefix,
            Duration ttl,
            int maxMessagesPerUser) {
        this.redisTemplate = redisTemplate;
        this.serializer = serializer;
        this.keyPrefix = keyPrefix;
        this.ttl = ttl;
        this.maxMessagesPerUser = maxMessagesPerUser;
    }

    @Override
    public CompletableFuture<Void> store(SseMessage message) {
        return CompletableFuture.runAsync(() -> {
            try {
                String key = getUserMessagesKey(message.getUserId());
                byte[] serializedMessage = serializer.serialize(message);
                
                redisTemplate.opsForList().rightPush(key, serializedMessage);
                redisTemplate.expire(key, ttl);
                
                Long size = redisTemplate.opsForList().size(key);
                if (size != null && size > maxMessagesPerUser) {
                    redisTemplate.opsForList().trim(key, size - maxMessagesPerUser, -1);
                }
                
                logger.debug("Stored message {} for user {}", message.getId(), message.getUserId());
            } catch (Exception e) {
                logger.error("Failed to store message {} for user {}", 
                    message.getId(), message.getUserId(), e);
                throw new RuntimeException("Failed to store message", e);
            }
        });
    }

    @Override
    public CompletableFuture<List<SseMessage>> retrieve(String userId) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                String key = getUserMessagesKey(userId);
                List<byte[]> serializedMessages = redisTemplate.opsForList().range(key, 0, -1);
                
                if (serializedMessages == null || serializedMessages.isEmpty()) {
                    return List.of();
                }
                
                List<SseMessage> messages = serializedMessages.stream()
                    .map(serializer::deserialize)
                    .collect(Collectors.toList());
                
                logger.debug("Retrieved {} messages for user {}", messages.size(), userId);
                return messages;
            } catch (Exception e) {
                logger.error("Failed to retrieve messages for user {}", userId, e);
                return List.of();
            }
        });
    }

    @Override
    public CompletableFuture<Void> acknowledge(String userId, String messageId) {
        return CompletableFuture.runAsync(() -> {
            try {
                String key = getUserMessagesKey(userId);
                List<byte[]> serializedMessages = redisTemplate.opsForList().range(key, 0, -1);
                
                if (serializedMessages == null || serializedMessages.isEmpty()) {
                    return;
                }
                
                for (byte[] serialized : serializedMessages) {
                    SseMessage message = serializer.deserialize(serialized);
                    if (message.getId().equals(messageId)) {
                        redisTemplate.opsForList().remove(key, 1, serialized);
                        logger.debug("Acknowledged message {} for user {}", messageId, userId);
                        break;
                    }
                }
            } catch (Exception e) {
                logger.error("Failed to acknowledge message {} for user {}", messageId, userId, e);
                throw new RuntimeException("Failed to acknowledge message", e);
            }
        });
    }

    @Override
    public CompletableFuture<Void> acknowledgeAll(String userId) {
        return CompletableFuture.runAsync(() -> {
            try {
                String key = getUserMessagesKey(userId);
                redisTemplate.delete(key);
                logger.debug("Acknowledged all messages for user {}", userId);
            } catch (Exception e) {
                logger.error("Failed to acknowledge all messages for user {}", userId, e);
                throw new RuntimeException("Failed to acknowledge all messages", e);
            }
        });
    }

    private String getUserMessagesKey(String userId) {
        return keyPrefix + ":offline:" + userId;
    }
}
