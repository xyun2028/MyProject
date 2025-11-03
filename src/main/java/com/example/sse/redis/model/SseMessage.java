package com.example.sse.redis.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public class SseMessage {
    private final String id;
    private final String userId;
    private final String eventType;
    private final Map<String, Object> data;
    private final Instant timestamp;
    private final String originInstanceId;

    public SseMessage(String userId, String eventType, Map<String, Object> data) {
        this(UUID.randomUUID().toString(), userId, eventType, data, Instant.now(), null);
    }

    @JsonCreator
    public SseMessage(
            @JsonProperty("id") String id, 
            @JsonProperty("userId") String userId, 
            @JsonProperty("eventType") String eventType, 
            @JsonProperty("data") Map<String, Object> data, 
            @JsonProperty("timestamp") Instant timestamp, 
            @JsonProperty("originInstanceId") String originInstanceId) {
        this.id = id;
        this.userId = userId;
        this.eventType = eventType;
        this.data = data;
        this.timestamp = timestamp;
        this.originInstanceId = originInstanceId;
    }

    public SseMessage withOriginInstanceId(String originInstanceId) {
        return new SseMessage(id, userId, eventType, data, timestamp, originInstanceId);
    }

    public String getId() {
        return id;
    }

    public String getUserId() {
        return userId;
    }

    public String getEventType() {
        return eventType;
    }

    public Map<String, Object> getData() {
        return data;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public String getOriginInstanceId() {
        return originInstanceId;
    }
}
