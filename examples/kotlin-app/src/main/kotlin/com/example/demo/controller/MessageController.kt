package com.example.demo.controller

import com.example.demo.model.Notification
import com.example.demo.service.NotificationService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*

/**
 * REST controller demonstrating programmatic message sending.
 * 
 * This controller provides HTTP endpoints that use the MessageService
 * to send real-time messages to connected WebSocket clients.
 */
@RestController
@RequestMapping("/api/messages")
class MessageController(
    private val notificationService: NotificationService
) {
    
    /**
     * Send a notification to a specific user.
     * 
     * If the user is online, the message is delivered immediately via WebSocket.
     * If the user is offline, the message is queued in Redis and will be delivered
     * when the user reconnects.
     * 
     * @param request The message request containing userId, destination, and payload
     * @return Response indicating success or failure
     */
    @PostMapping("/send")
    fun sendMessage(@RequestBody request: SendMessageRequest): ResponseEntity<MessageResponse> {
        try {
            notificationService.sendNotification(
                userId = request.userId,
                notification = request.payload
            )
            return ResponseEntity.ok(MessageResponse(
                success = true,
                message = "Message sent successfully"
            ))
        } catch (e: Exception) {
            return ResponseEntity.badRequest().body(MessageResponse(
                success = false,
                message = "Failed to send message: ${e.message}"
            ))
        }
    }
    
    /**
     * Broadcast a message to all connected users.
     * 
     * Uses Redis Pub/Sub to ensure the message reaches all users
     * across multiple application instances.
     * 
     * @param request The broadcast request containing destination and payload
     * @return Response indicating success or failure
     */
    @PostMapping("/broadcast")
    fun broadcast(@RequestBody request: BroadcastRequest): ResponseEntity<MessageResponse> {
        try {
            notificationService.broadcastAnnouncement(
                announcement = request.payload
            )
            return ResponseEntity.ok(MessageResponse(
                success = true,
                message = "Broadcast sent successfully"
            ))
        } catch (e: Exception) {
            return ResponseEntity.badRequest().body(MessageResponse(
                success = false,
                message = "Failed to broadcast: ${e.message}"
            ))
        }
    }
    
    /**
     * Send a notification to all users with a specific role.
     * 
     * @param role The role to target (e.g., "ADMIN", "MODERATOR")
     * @param request The notification payload
     * @return Response indicating success or failure
     */
    @PostMapping("/send-to-role/{role}")
    fun sendToRole(
        @PathVariable role: String,
        @RequestBody request: NotificationPayload
    ): ResponseEntity<MessageResponse> {
        try {
            notificationService.sendToRole(role, request)
            return ResponseEntity.ok(MessageResponse(
                success = true,
                message = "Message sent to role: $role"
            ))
        } catch (e: Exception) {
            return ResponseEntity.badRequest().body(MessageResponse(
                success = false,
                message = "Failed to send to role: ${e.message}"
            ))
        }
    }
    
    /**
     * Get the count of queued messages for a specific user.
     * 
     * @param userId The user ID
     * @return The count of offline messages waiting to be delivered
     */
    @GetMapping("/queued/{userId}")
    fun getQueuedMessageCount(@PathVariable userId: String): ResponseEntity<QueuedMessageResponse> {
        val count = notificationService.getQueuedMessageCount(userId)
        return ResponseEntity.ok(QueuedMessageResponse(
            userId = userId,
            queuedMessages = count
        ))
    }
}

data class SendMessageRequest(
    val userId: String,
    val destination: String = "/queue/notifications",
    val payload: Notification
)

data class BroadcastRequest(
    val destination: String = "/topic/announcements",
    val payload: Map<String, Any>
)

data class NotificationPayload(
    val type: String,
    val message: String,
    val metadata: Map<String, Any> = emptyMap()
)

data class MessageResponse(
    val success: Boolean,
    val message: String
)

data class QueuedMessageResponse(
    val userId: String,
    val queuedMessages: Int
)
