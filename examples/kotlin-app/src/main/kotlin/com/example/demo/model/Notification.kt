package com.example.demo.model

import com.fasterxml.jackson.annotation.JsonInclude
import java.time.Instant

/**
 * Data model for notifications sent through the real-time messaging system.
 * 
 * This class represents a notification that can be sent to users via WebSocket.
 * It includes type information, content, and metadata for tracking and display.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
data class Notification(
    /**
     * Type of notification (e.g., INFO, WARNING, ERROR, URGENT_ALERT)
     */
    val type: String,
    
    /**
     * The main notification message
     */
    val message: String,
    
    /**
     * Optional title for the notification
     */
    val title: String? = null,
    
    /**
     * Priority level (LOW, NORMAL, HIGH, URGENT)
     */
    val priority: String = "NORMAL",
    
    /**
     * Timestamp when the notification was created
     */
    val timestamp: Long = System.currentTimeMillis(),
    
    /**
     * Optional action link or button
     */
    val action: NotificationAction? = null,
    
    /**
     * Additional metadata
     */
    val metadata: Map<String, Any> = emptyMap(),
    
    /**
     * Unique identifier for the notification
     */
    val id: String = generateNotificationId()
) {
    companion object {
        private var counter = 0L
        
        private fun generateNotificationId(): String {
            return "notif_${System.currentTimeMillis()}_${counter++}"
        }
    }
}

/**
 * Represents an action that can be taken from a notification.
 */
data class NotificationAction(
    /**
     * Label for the action button
     */
    val label: String,
    
    /**
     * URL or action identifier
     */
    val target: String,
    
    /**
     * Action type (LINK, API_CALL, DISMISS)
     */
    val type: String = "LINK"
)

/**
 * Enumeration of notification types for type-safe usage.
 */
enum class NotificationType {
    INFO,
    SUCCESS,
    WARNING,
    ERROR,
    URGENT_ALERT,
    SYSTEM,
    CHAT_MESSAGE,
    USER_MENTION
}

/**
 * Enumeration of priority levels.
 */
enum class NotificationPriority {
    LOW,
    NORMAL,
    HIGH,
    URGENT
}
