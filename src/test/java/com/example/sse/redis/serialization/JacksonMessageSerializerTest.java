package com.example.sse.redis.serialization;

import com.example.sse.redis.model.SseMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JacksonMessageSerializerTest {

    private JacksonMessageSerializer serializer;

    @BeforeEach
    void setUp() {
        serializer = new JacksonMessageSerializer();
    }

    @Test
    void testSerializeAndDeserialize() {
        SseMessage original = new SseMessage("user123", "test-event", Map.of("key", "value"));

        byte[] serialized = serializer.serialize(original);
        assertNotNull(serialized);
        assertTrue(serialized.length > 0);

        SseMessage deserialized = serializer.deserialize(serialized);
        assertNotNull(deserialized);
        assertEquals(original.getId(), deserialized.getId());
        assertEquals(original.getUserId(), deserialized.getUserId());
        assertEquals(original.getEventType(), deserialized.getEventType());
        assertEquals(original.getData().get("key"), deserialized.getData().get("key"));
    }

    @Test
    void testSerializeWithOriginInstanceId() {
        SseMessage original = new SseMessage(
            "msg123",
            "user456",
            "event-type",
            Map.of("data", "value"),
            Instant.now(),
            "instance-xyz"
        );

        byte[] serialized = serializer.serialize(original);
        SseMessage deserialized = serializer.deserialize(serialized);

        assertEquals("instance-xyz", deserialized.getOriginInstanceId());
    }

    @Test
    void testSerializeComplexData() {
        Map<String, Object> complexData = Map.of(
            "string", "value",
            "number", 42,
            "boolean", true,
            "nested", Map.of("key", "nested-value")
        );

        SseMessage original = new SseMessage("user123", "complex-event", complexData);

        byte[] serialized = serializer.serialize(original);
        SseMessage deserialized = serializer.deserialize(serialized);

        assertEquals(complexData.get("string"), deserialized.getData().get("string"));
        assertEquals(complexData.get("number"), deserialized.getData().get("number"));
        assertEquals(complexData.get("boolean"), deserialized.getData().get("boolean"));
        
        @SuppressWarnings("unchecked")
        Map<String, Object> nestedData = (Map<String, Object>) deserialized.getData().get("nested");
        assertEquals("nested-value", nestedData.get("key"));
    }

    @Test
    void testTimestampPreservation() throws InterruptedException {
        Instant now = Instant.now();
        Thread.sleep(10);
        
        SseMessage original = new SseMessage(
            "msg123",
            "user456",
            "event-type",
            Map.of("data", "value"),
            now,
            null
        );

        byte[] serialized = serializer.serialize(original);
        SseMessage deserialized = serializer.deserialize(serialized);

        assertEquals(now, deserialized.getTimestamp());
    }

    @Test
    void testSerializeNullOriginInstanceId() {
        SseMessage original = new SseMessage("user123", "test-event", Map.of("key", "value"));

        byte[] serialized = serializer.serialize(original);
        SseMessage deserialized = serializer.deserialize(serialized);

        assertNull(deserialized.getOriginInstanceId());
    }
}
