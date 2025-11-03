package com.example.messaging.websocket

import com.example.messaging.config.MessagingProperties
import com.example.messaging.logging.MdcContext
import com.example.messaging.metrics.MessagingMetrics
import com.example.messaging.model.Message
import com.fasterxml.jackson.databind.ObjectMapper
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.web.socket.CloseStatus
import org.springframework.web.socket.TextMessage
import org.springframework.web.socket.WebSocketSession
import java.util.concurrent.ConcurrentHashMap
import javax.annotation.PreDestroy

@Component
class WebSocketConnectionManager(
    private val messagingProperties: MessagingProperties,
    private val messagingMetrics: MessagingMetrics,
    private val objectMapper: ObjectMapper
) {
    
    private val logger = LoggerFactory.getLogger(javaClass)
    private val sessions = ConcurrentHashMap<String, ConcurrentHashMap<String, WebSocketSession>>()

    fun addSession(userId: String, session: WebSocketSession) {
        sessions.computeIfAbsent(userId) { ConcurrentHashMap() }[session.id] = session
        messagingMetrics.incrementActiveConnections()
        logger.info("Added WebSocket session for user: $userId, sessionId: ${session.id}")
    }

    fun removeSession(userId: String, sessionId: String) {
        sessions[userId]?.remove(sessionId)?.let {
            if (sessions[userId]?.isEmpty() == true) {
                sessions.remove(userId)
            }
            messagingMetrics.decrementActiveConnections()
            logger.info("Removed WebSocket session for user: $userId, sessionId: $sessionId")
        }
    }

    fun sendToUser(userId: String, message: Message) {
        val userSessions = sessions[userId]
        if (userSessions.isNullOrEmpty()) {
            logger.warn("No active sessions for user: $userId")
            return
        }

        MdcContext.withContext(
            userId = userId,
            messageId = message.id,
            origin = message.origin
        ) {
            val messageJson = objectMapper.writeValueAsString(message)
            val textMessage = TextMessage(messageJson)
            
            val deadSessions = mutableListOf<String>()
            
            messagingMetrics.recordDeliveryLatency {
                userSessions.forEach { (sessionId, session) ->
                    try {
                        if (session.isOpen) {
                            session.sendMessage(textMessage)
                            messagingMetrics.recordMessageDelivered()
                            logger.debug("Sent message to user: $userId, sessionId: $sessionId")
                        } else {
                            deadSessions.add(sessionId)
                        }
                    } catch (e: Exception) {
                        logger.error("Failed to send message to user: $userId, sessionId: $sessionId", e)
                        messagingMetrics.recordMessageFailed()
                        deadSessions.add(sessionId)
                    }
                }
            }
            
            deadSessions.forEach { sessionId ->
                removeSession(userId, sessionId)
            }
        }
    }

    fun broadcast(message: Message) {
        MdcContext.withContext(
            messageId = message.id,
            origin = message.origin
        ) {
            val messageJson = objectMapper.writeValueAsString(message)
            val textMessage = TextMessage(messageJson)
            
            val allSessionIds = mutableListOf<Pair<String, String>>()
            sessions.forEach { (userId, userSessions) ->
                userSessions.keys.forEach { sessionId ->
                    allSessionIds.add(userId to sessionId)
                }
            }
            
            messagingMetrics.recordDeliveryLatency {
                allSessionIds.forEach { (userId, sessionId) ->
                    sessions[userId]?.get(sessionId)?.let { session ->
                        try {
                            if (session.isOpen) {
                                session.sendMessage(textMessage)
                                messagingMetrics.recordMessageDelivered()
                            } else {
                                removeSession(userId, sessionId)
                            }
                        } catch (e: Exception) {
                            logger.error("Failed to broadcast message to user: $userId, sessionId: $sessionId", e)
                            messagingMetrics.recordMessageFailed()
                            removeSession(userId, sessionId)
                        }
                    }
                }
            }
            
            logger.info("Broadcast message to ${allSessionIds.size} sessions")
        }
    }

    fun getActiveConnectionCount(): Int = sessions.values.sumOf { it.size }

    fun getUserSessionCount(userId: String): Int = sessions[userId]?.size ?: 0

    @PreDestroy
    fun shutdown() {
        logger.info("Shutting down WebSocket connection manager")
        try {
            val allSessions = mutableListOf<Pair<String, String>>()
            sessions.forEach { (userId, userSessions) ->
                userSessions.keys.forEach { sessionId ->
                    allSessions.add(userId to sessionId)
                }
            }
            
            allSessions.forEach { (userId, sessionId) ->
                sessions[userId]?.get(sessionId)?.let { session ->
                    try {
                        if (session.isOpen) {
                            session.close(CloseStatus.GOING_AWAY)
                        }
                    } catch (e: Exception) {
                        logger.error("Error closing WebSocket session: $sessionId", e)
                    }
                }
            }
            
            sessions.clear()
            logger.info("WebSocket connection manager shut down successfully")
        } catch (e: Exception) {
            logger.error("Error during WebSocket connection manager shutdown", e)
        }
    }
}
