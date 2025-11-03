package com.example.sse.redis.pubsub;

import com.example.sse.redis.model.SseMessage;
import com.example.sse.redis.serialization.MessageSerializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

public class DefaultRedisPubSubBridge implements RedisPubSubBridge, MessageListener {
    private static final Logger logger = LoggerFactory.getLogger(DefaultRedisPubSubBridge.class);
    
    private final RedisTemplate<String, byte[]> redisTemplate;
    private final RedisMessageListenerContainer listenerContainer;
    private final MessageSerializer serializer;
    private final String topicName;
    private final String instanceId;
    private final int maxRetries;
    private final Duration retryBackoff;
    
    private Consumer<SseMessage> messageConsumer;

    public DefaultRedisPubSubBridge(
            RedisTemplate<String, byte[]> redisTemplate,
            RedisMessageListenerContainer listenerContainer,
            MessageSerializer serializer,
            String topicName,
            int maxRetries,
            Duration retryBackoff) {
        this.redisTemplate = redisTemplate;
        this.listenerContainer = listenerContainer;
        this.serializer = serializer;
        this.topicName = topicName;
        this.instanceId = UUID.randomUUID().toString();
        this.maxRetries = maxRetries;
        this.retryBackoff = retryBackoff;
        
        logger.info("Initialized Redis Pub/Sub bridge with instance ID: {}", instanceId);
    }

    @Override
    public CompletableFuture<Void> publish(SseMessage message) {
        SseMessage messageWithOrigin = message.withOriginInstanceId(instanceId);
        return publishWithRetry(messageWithOrigin, 0);
    }

    private CompletableFuture<Void> publishWithRetry(SseMessage message, int attempt) {
        return CompletableFuture.runAsync(() -> {
            try {
                byte[] serialized = serializer.serialize(message);
                redisTemplate.convertAndSend(topicName, serialized);
                logger.debug("Published message {} to topic {}", message.getId(), topicName);
            } catch (Exception e) {
                if (attempt < maxRetries) {
                    logger.warn("Failed to publish message {}, attempt {}/{}. Retrying...", 
                        message.getId(), attempt + 1, maxRetries, e);
                    
                    try {
                        Thread.sleep(retryBackoff.toMillis() * (attempt + 1));
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException("Interrupted while retrying", ie);
                    }
                    
                    publishWithRetry(message, attempt + 1).join();
                } else {
                    logger.error("Failed to publish message {} after {} attempts", 
                        message.getId(), maxRetries, e);
                    throw new RuntimeException("Failed to publish message", e);
                }
            }
        });
    }

    @Override
    public void subscribe(Consumer<SseMessage> messageConsumer) {
        this.messageConsumer = messageConsumer;
    }

    @Override
    public boolean isMessageFromThisInstance(SseMessage message) {
        return instanceId.equals(message.getOriginInstanceId());
    }

    @Override
    public void start() {
        listenerContainer.addMessageListener(this, new ChannelTopic(topicName));
        listenerContainer.start();
        logger.info("Started listening to Redis topic: {}", topicName);
    }

    @Override
    public void stop() {
        listenerContainer.stop();
        logger.info("Stopped listening to Redis topic: {}", topicName);
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        try {
            byte[] body = message.getBody();
            SseMessage sseMessage = serializer.deserialize(body);
            
            if (messageConsumer != null) {
                messageConsumer.accept(sseMessage);
            }
        } catch (Exception e) {
            logger.error("Failed to process incoming message from Redis", e);
        }
    }
}
