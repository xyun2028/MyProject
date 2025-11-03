package com.example.demo.controller;

import com.example.demo.model.Message;
import com.example.demo.service.MessagingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * REST controller for sending real-time notifications.
 * 
 * <p>This controller demonstrates programmatic message sending using the
 * MessageService from the spring-boot-starter-realtime-messaging library.
 * It provides HTTP endpoints that trigger WebSocket message delivery to
 * connected clients.
 * 
 * <p>All message sending operations are async to avoid blocking HTTP threads.
 * 
 * @see MessagingService
 */
@RestController
@RequestMapping("/api/notify")
public class NotificationController {
    
    private static final Logger logger = LoggerFactory.getLogger(NotificationController.class);
    
    private final MessagingService messagingService;
    
    @Autowired
    public NotificationController(MessagingService messagingService) {
        this.messagingService = messagingService;
    }
    
    /**
     * Send a notification to a specific user.
     * 
     * <p>If the user is online, the message is delivered immediately via WebSocket.
     * If offline, the message is queued in Redis and delivered on reconnection.
     * 
     * @param userId the target user ID
     * @param message the notification message
     * @return HTTP 200 with success response
     */
    @PostMapping("/user/{userId}")
    public ResponseEntity<Map<String, Object>> notifyUser(
            @PathVariable String userId,
            @RequestBody Message message) {
        
        logger.info("Received notification request for user: {}", userId);
        
        try {
            messagingService.sendToUser(userId, message);
            
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("userId", userId);
            response.put("messageId", message.getId());
            response.put("message", "Notification sent successfully");
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            logger.error("Failed to send notification to user: {}", userId, e);
            
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("error", e.getMessage());
            
            return ResponseEntity.internalServerError().body(response);
        }
    }
    
    /**
     * Send notifications to multiple users in batch.
     * 
     * <p>This method processes notifications asynchronously for better performance.
     * Uses CompletableFuture to handle multiple send operations concurrently.
     * 
     * @param request batch notification request containing user IDs and message
     * @return HTTP 202 (Accepted) indicating async processing
     */
    @PostMapping("/batch")
    public ResponseEntity<Map<String, Object>> notifyBatch(
            @RequestBody BatchNotificationRequest request) {
        
        logger.info("Received batch notification request for {} users", 
                request.getUserIds().size());
        
        CompletableFuture.runAsync(() -> {
            messagingService.sendToBatch(request.getUserIds(), request.getNotification());
        });
        
        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("userCount", request.getUserIds().size());
        response.put("status", "Processing asynchronously");
        
        return ResponseEntity.accepted().body(response);
    }
    
    /**
     * Broadcast an announcement to all connected users.
     * 
     * <p>Uses Redis Pub/Sub to ensure the announcement reaches all users
     * across multiple application instances.
     * 
     * @param announcement the announcement data
     * @return HTTP 200 with success response
     */
    @PostMapping("/broadcast")
    public ResponseEntity<Map<String, Object>> broadcast(
            @RequestBody Map<String, Object> announcement) {
        
        logger.info("Broadcasting announcement");
        
        try {
            messagingService.broadcastToAll(announcement);
            
            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "Broadcast sent successfully");
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            logger.error("Failed to broadcast announcement", e);
            
            Map<String, Object> response = new HashMap<>();
            response.put("success", false);
            response.put("error", e.getMessage());
            
            return ResponseEntity.internalServerError().body(response);
        }
    }
    
    /**
     * Get statistics about queued messages.
     * 
     * @return message queue statistics
     */
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getStats() {
        Map<String, Object> stats = messagingService.getMessageStats();
        return ResponseEntity.ok(stats);
    }
    
    /**
     * Request object for batch notifications.
     */
    public static class BatchNotificationRequest {
        private List<String> userIds;
        private Message notification;
        
        public List<String> getUserIds() {
            return userIds;
        }
        
        public void setUserIds(List<String> userIds) {
            this.userIds = userIds;
        }
        
        public Message getNotification() {
            return notification;
        }
        
        public void setNotification(Message notification) {
            this.notification = notification;
        }
    }
}
