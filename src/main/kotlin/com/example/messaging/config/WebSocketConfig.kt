package com.example.messaging.config

import com.example.messaging.websocket.MessagingWebSocketHandler
import org.springframework.context.annotation.Configuration
import org.springframework.web.socket.config.annotation.EnableWebSocket
import org.springframework.web.socket.config.annotation.WebSocketConfigurer
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry

@Configuration
@EnableWebSocket
class WebSocketConfig(
    private val messagingWebSocketHandler: MessagingWebSocketHandler,
    private val messagingProperties: MessagingProperties
) : WebSocketConfigurer {

    override fun registerWebSocketHandlers(registry: WebSocketHandlerRegistry) {
        registry.addHandler(messagingWebSocketHandler, messagingProperties.websocket.endpoint)
            .setAllowedOrigins(*messagingProperties.websocket.allowedOrigins.toTypedArray())
    }
}
