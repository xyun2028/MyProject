package com.example.sse.redis.serialization;

import com.example.sse.redis.model.SseMessage;

public interface MessageSerializer {
    byte[] serialize(SseMessage message);
    SseMessage deserialize(byte[] data);
}
