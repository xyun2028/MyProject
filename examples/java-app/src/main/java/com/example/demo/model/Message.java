package com.example.demo.model;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Data model representing a message in the real-time messaging system.
 * 
 * <p>This class encapsulates all information needed for a message including
 * content, metadata, priority, and routing information. It is designed to
 * be serialized to JSON for WebSocket transmission.
 * 
 * <p>Example usage:
 * <pre>{@code
 * Message message = new Message();
 * message.setType("INFO");
 * message.setMessage("Hello, user!");
 * message.setPriority("NORMAL");
 * message.addMetadata("category", "system");
 * }</pre>
 * 
 * @author Real-Time Messaging Team
 * @version 1.0.0
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class Message {
    
    /**
     * Unique message identifier.
     */
    private String id;
    
    /**
     * Message type (e.g., INFO, WARNING, ERROR, URGENT_ALERT).
     */
    private String type;
    
    /**
     * The main message content.
     */
    private String message;
    
    /**
     * Optional title for the message.
     */
    private String title;
    
    /**
     * Priority level (LOW, NORMAL, HIGH, URGENT).
     */
    private String priority;
    
    /**
     * Timestamp when the message was created (Unix epoch milliseconds).
     */
    private Long timestamp;
    
    /**
     * Additional metadata for the message.
     */
    private Map<String, Object> metadata;
    
    /**
     * Default constructor. Initializes a new message with a unique ID and current timestamp.
     */
    public Message() {
        this.id = UUID.randomUUID().toString();
        this.timestamp = System.currentTimeMillis();
        this.metadata = new HashMap<>();
        this.priority = "NORMAL";
    }
    
    /**
     * Constructor with type and message.
     * 
     * @param type the message type
     * @param message the message content
     */
    public Message(String type, String message) {
        this();
        this.type = type;
        this.message = message;
    }
    
    // Getters and Setters
    
    /**
     * Gets the unique message identifier.
     * 
     * @return the message ID
     */
    public String getId() {
        return id;
    }
    
    /**
     * Sets the message identifier.
     * 
     * @param id the message ID
     */
    public void setId(String id) {
        this.id = id;
    }
    
    /**
     * Gets the message type.
     * 
     * @return the message type
     */
    public String getType() {
        return type;
    }
    
    /**
     * Sets the message type.
     * 
     * @param type the message type (e.g., INFO, WARNING, ERROR)
     */
    public void setType(String type) {
        this.type = type;
    }
    
    /**
     * Gets the message content.
     * 
     * @return the message content
     */
    public String getMessage() {
        return message;
    }
    
    /**
     * Sets the message content.
     * 
     * @param message the message content
     */
    public void setMessage(String message) {
        this.message = message;
    }
    
    /**
     * Gets the message title.
     * 
     * @return the message title, or null if not set
     */
    public String getTitle() {
        return title;
    }
    
    /**
     * Sets the message title.
     * 
     * @param title the message title
     */
    public void setTitle(String title) {
        this.title = title;
    }
    
    /**
     * Gets the message priority.
     * 
     * @return the priority level
     */
    public String getPriority() {
        return priority;
    }
    
    /**
     * Sets the message priority.
     * 
     * @param priority the priority level (LOW, NORMAL, HIGH, URGENT)
     */
    public void setPriority(String priority) {
        this.priority = priority;
    }
    
    /**
     * Gets the message timestamp.
     * 
     * @return the timestamp in Unix epoch milliseconds
     */
    public Long getTimestamp() {
        return timestamp;
    }
    
    /**
     * Sets the message timestamp.
     * 
     * @param timestamp the timestamp in Unix epoch milliseconds
     */
    public void setTimestamp(Long timestamp) {
        this.timestamp = timestamp;
    }
    
    /**
     * Gets the message metadata.
     * 
     * @return the metadata map
     */
    public Map<String, Object> getMetadata() {
        return metadata;
    }
    
    /**
     * Sets the message metadata.
     * 
     * @param metadata the metadata map
     */
    public void setMetadata(Map<String, Object> metadata) {
        this.metadata = metadata;
    }
    
    /**
     * Adds a metadata entry to this message.
     * 
     * @param key the metadata key
     * @param value the metadata value
     * @return this message instance for method chaining
     */
    public Message addMetadata(String key, Object value) {
        if (this.metadata == null) {
            this.metadata = new HashMap<>();
        }
        this.metadata.put(key, value);
        return this;
    }
    
    /**
     * Gets a metadata value by key.
     * 
     * @param key the metadata key
     * @return the metadata value, or null if not found
     */
    public Object getMetadataValue(String key) {
        return this.metadata != null ? this.metadata.get(key) : null;
    }
    
    @Override
    public String toString() {
        return "Message{" +
                "id='" + id + '\'' +
                ", type='" + type + '\'' +
                ", message='" + message + '\'' +
                ", priority='" + priority + '\'' +
                ", timestamp=" + timestamp +
                '}';
    }
}
