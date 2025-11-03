package com.example.sse.redis.serialization;

import com.example.sse.redis.model.SseMessage;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import java.io.IOException;
import java.io.UncheckedIOException;

public class JacksonMessageSerializer implements MessageSerializer {
    private final ObjectMapper objectMapper;

    public JacksonMessageSerializer() {
        this(createDefaultObjectMapper());
    }

    public JacksonMessageSerializer(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    private static ObjectMapper createDefaultObjectMapper() {
        ObjectMapper mapper = new ObjectMapper();
        mapper.registerModule(new JavaTimeModule());
        mapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        return mapper;
    }

    @Override
    public byte[] serialize(SseMessage message) {
        try {
            return objectMapper.writeValueAsBytes(message);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to serialize message: " + message.getId(), e);
        }
    }

    @Override
    public SseMessage deserialize(byte[] data) {
        try {
            return objectMapper.readValue(data, SseMessage.class);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to deserialize message", e);
        }
    }
}
