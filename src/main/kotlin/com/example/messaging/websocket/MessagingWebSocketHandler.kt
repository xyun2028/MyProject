package com.example.messaging.websocket

import com.example.messaging.logging.MdcContext
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.web.socket.CloseStatus
import org.springframework.web.socket.TextMessage
import org.springframework.web.socket.WebSocketSession
import org.springframework.web.socket.handler.TextWebSocketHandler

@Component
class MessagingWebSocketHandler(
    private val connectionManager: WebSocketConnectionManager
) : TextWebSocketHandler() {
    
    private val logger = LoggerFactory.getLogger(javaClass)

    override fun afterConnectionEstablished(session: WebSocketSession) {
        val userId = extractUserId(session)
        MdcContext.withContext(userId = userId) {
            logger.info("WebSocket connection established for user: $userId, sessionId: ${session.id}")
            connectionManager.addSession(userId, session)
        }
    }

    override fun handleTextMessage(session: WebSocketSession, message: TextMessage) {
        val userId = extractUserId(session)
        MdcContext.withContext(userId = userId) {
            logger.debug("Received WebSocket message from user: $userId, sessionId: ${session.id}")
        }
    }

    override fun afterConnectionClosed(session: WebSocketSession, status: CloseStatus) {
        val userId = extractUserId(session)
        MdcContext.withContext(userId = userId) {
            logger.info("WebSocket connection closed for user: $userId, sessionId: ${session.id}, status: $status")
            connectionManager.removeSession(userId, session.id)
        }
    }

    override fun handleTransportError(session: WebSocketSession, exception: Throwable) {
        val userId = extractUserId(session)
        MdcContext.withContext(userId = userId) {
            logger.error("WebSocket transport error for user: $userId, sessionId: ${session.id}", exception)
            connectionManager.removeSession(userId, session.id)
        }
    }

    private fun extractUserId(session: WebSocketSession): String {
        return session.attributes["userId"] as? String 
            ?: session.principal?.name 
            ?: "anonymous-${session.id}"
    }
}
