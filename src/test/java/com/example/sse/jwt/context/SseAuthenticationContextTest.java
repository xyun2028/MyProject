package com.example.sse.jwt.context;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SseAuthenticationContextTest {
    
    @AfterEach
    void cleanup() {
        SseAuthenticationContext.clear();
    }
    
    @Test
    void testSetAndGet() {
        Map<String, Object> claims = new HashMap<>();
        claims.put("email", "test@example.com");
        
        SseAuthentication auth = new SseAuthentication("user-123", "Test User", claims);
        SseAuthenticationContext.set(auth);
        
        SseAuthentication retrieved = SseAuthenticationContext.get();
        
        assertNotNull(retrieved);
        assertEquals("user-123", retrieved.getUserId());
        assertEquals("Test User", retrieved.getUserName());
        assertEquals("test@example.com", retrieved.getClaim("email"));
    }
    
    @Test
    void testClear() {
        SseAuthentication auth = new SseAuthentication("user-456", "Jane Doe", null);
        SseAuthenticationContext.set(auth);
        
        assertNotNull(SseAuthenticationContext.get());
        
        SseAuthenticationContext.clear();
        
        assertNull(SseAuthenticationContext.get());
    }
    
    @Test
    void testThreadLocal() throws InterruptedException {
        SseAuthentication auth1 = new SseAuthentication("user-1", "User One", null);
        SseAuthenticationContext.set(auth1);
        
        Thread otherThread = new Thread(() -> {
            assertNull(SseAuthenticationContext.get());
            
            SseAuthentication auth2 = new SseAuthentication("user-2", "User Two", null);
            SseAuthenticationContext.set(auth2);
            
            assertEquals("user-2", SseAuthenticationContext.get().getUserId());
        });
        
        otherThread.start();
        otherThread.join();
        
        assertEquals("user-1", SseAuthenticationContext.get().getUserId());
    }
}
