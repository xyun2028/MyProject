package com.example.messaging.service

import com.example.messaging.broker.RedisMessageBroker
import com.example.messaging.logging.MdcContext
import com.example.messaging.model.Message
import com.example.messaging.websocket.WebSocketConnectionManager
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service

@Service
class MessageService(
    private val webSocketConnectionManager: WebSocketConnectionManager,
    private val redisMessageBroker: RedisMessageBroker
) {
    
    private val logger = LoggerFactory.getLogger(javaClass)

    fun sendToUser(userId: String, destination: String, payload: Any, origin: String? = null): Message {
        val message = Message(
            userId = userId,
            destination = destination,
            payload = payload,
            origin = origin
        )
        
        return MdcContext.withContext(
            userId = userId,
            messageId = message.id,
            origin = origin
        ) {
            logger.debug("Sending message to user: $userId")
            webSocketConnectionManager.sendToUser(userId, message)
            redisMessageBroker.publish("user:$userId", message)
            message
        }
    }

    fun broadcast(destination: String, payload: Any, origin: String? = null): Message {
        val message = Message(
            userId = "broadcast",
            destination = destination,
            payload = payload,
            origin = origin
        )
        
        return MdcContext.withContext(
            messageId = message.id,
            origin = origin
        ) {
            logger.debug("Broadcasting message to all users")
            webSocketConnectionManager.broadcast(message)
            redisMessageBroker.publish("broadcast", message)
            message
        }
    }

    fun sendMessage(message: Message) {
        MdcContext.withContext(
            userId = message.userId,
            messageId = message.id,
            origin = message.origin
        ) {
            logger.debug("Sending pre-constructed message")
            webSocketConnectionManager.sendToUser(message.userId, message)
            redisMessageBroker.publish("user:${message.userId}", message)
        }
    }
}
