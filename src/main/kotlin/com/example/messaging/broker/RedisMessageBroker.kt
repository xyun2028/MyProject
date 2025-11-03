package com.example.messaging.broker

import com.example.messaging.config.MessagingProperties
import com.example.messaging.logging.MdcContext
import com.example.messaging.metrics.MessagingMetrics
import com.example.messaging.model.Message
import com.fasterxml.jackson.databind.ObjectMapper
import org.slf4j.LoggerFactory
import org.springframework.data.redis.connection.MessageListener
import org.springframework.data.redis.connection.RedisConnectionFactory
import org.springframework.data.redis.core.RedisTemplate
import org.springframework.data.redis.listener.ChannelTopic
import org.springframework.data.redis.listener.RedisMessageListenerContainer
import org.springframework.stereotype.Component
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import javax.annotation.PreDestroy

@Component
class RedisMessageBroker(
    private val redisConnectionFactory: RedisConnectionFactory,
    private val redisTemplate: RedisTemplate<String, String>,
    private val messagingProperties: MessagingProperties,
    private val messagingMetrics: MessagingMetrics,
    private val objectMapper: ObjectMapper
) {
    
    private val logger = LoggerFactory.getLogger(javaClass)
    private val running = AtomicBoolean(false)
    private val listenerContainer = RedisMessageListenerContainer()
    private val subscriptions = ConcurrentHashMap<String, MessageListener>()

    fun start() {
        if (running.compareAndSet(false, true)) {
            logger.info("Starting Redis message broker")
            listenerContainer.setConnectionFactory(redisConnectionFactory)
            listenerContainer.afterPropertiesSet()
            listenerContainer.start()
            messagingMetrics.incrementRedisConnections()
            logger.info("Redis message broker started successfully")
        }
    }

    fun publish(channel: String, message: Message) {
        MdcContext.withContext(
            userId = message.userId,
            messageId = message.id,
            origin = message.origin
        ) {
            try {
                val fullChannel = "${messagingProperties.redis.pubSubChannelPrefix}$channel"
                val messageJson = objectMapper.writeValueAsString(message)
                
                messagingMetrics.recordRedisOperation {
                    redisTemplate.convertAndSend(fullChannel, messageJson)
                }
                
                messagingMetrics.recordMessagePublished()
                logger.debug("Published message to channel: $fullChannel")
            } catch (e: Exception) {
                logger.error("Failed to publish message to channel: $channel", e)
                messagingMetrics.recordMessageFailed()
                throw e
            }
        }
    }

    fun subscribe(channel: String, handler: (Message) -> Unit) {
        val fullChannel = "${messagingProperties.redis.pubSubChannelPrefix}$channel"
        val listener = MessageListener { message, _ ->
            try {
                val messageJson = String(message.body)
                val msg = objectMapper.readValue(messageJson, Message::class.java)
                
                MdcContext.withContext(
                    userId = msg.userId,
                    messageId = msg.id,
                    origin = msg.origin
                ) {
                    logger.debug("Received message from channel: $fullChannel")
                    handler(msg)
                }
            } catch (e: Exception) {
                logger.error("Failed to process message from channel: $fullChannel", e)
            }
        }
        
        subscriptions[fullChannel] = listener
        listenerContainer.addMessageListener(listener, ChannelTopic(fullChannel))
        messagingMetrics.incrementActiveSubscriptions()
        logger.info("Subscribed to channel: $fullChannel")
    }

    fun unsubscribe(channel: String) {
        val fullChannel = "${messagingProperties.redis.pubSubChannelPrefix}$channel"
        subscriptions.remove(fullChannel)?.let { listener ->
            listenerContainer.removeMessageListener(listener)
            messagingMetrics.decrementActiveSubscriptions()
            logger.info("Unsubscribed from channel: $fullChannel")
        }
    }

    @PreDestroy
    fun shutdown() {
        if (running.compareAndSet(true, false)) {
            logger.info("Shutting down Redis message broker")
            try {
                subscriptions.keys.forEach { channel ->
                    unsubscribe(channel.removePrefix(messagingProperties.redis.pubSubChannelPrefix))
                }
                listenerContainer.stop()
                listenerContainer.destroy()
                messagingMetrics.decrementRedisConnections()
                logger.info("Redis message broker shut down successfully")
            } catch (e: Exception) {
                logger.error("Error during Redis message broker shutdown", e)
            }
        }
    }

    fun isRunning(): Boolean = running.get()

    fun getSubscriptionCount(): Int = subscriptions.size
}
