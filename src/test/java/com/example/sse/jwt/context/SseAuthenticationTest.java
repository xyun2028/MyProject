package com.example.sse.jwt.context;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SseAuthenticationTest {
    
    @Test
    void testConstructorAndGetters() {
        Map<String, Object> claims = new HashMap<>();
        claims.put("email", "test@example.com");
        claims.put("role", "admin");
        
        SseAuthentication auth = new SseAuthentication("user-123", "John Doe", claims);
        
        assertEquals("user-123", auth.getUserId());
        assertEquals("John Doe", auth.getUserName());
        assertEquals("test@example.com", auth.getClaim("email"));
        assertEquals("admin", auth.getClaim("role"));
        assertEquals(2, auth.getClaims().size());
    }
    
    @Test
    void testNullClaims() {
        SseAuthentication auth = new SseAuthentication("user-456", "Jane Doe", null);
        
        assertEquals("user-456", auth.getUserId());
        assertEquals("Jane Doe", auth.getUserName());
        assertNotNull(auth.getClaims());
        assertTrue(auth.getClaims().isEmpty());
        assertNull(auth.getClaim("nonexistent"));
    }
    
    @Test
    void testClaimsAreUnmodifiable() {
        Map<String, Object> claims = new HashMap<>();
        claims.put("email", "test@example.com");
        
        SseAuthentication auth = new SseAuthentication("user-789", "Bob Smith", claims);
        
        assertThrows(UnsupportedOperationException.class, () -> {
            auth.getClaims().put("newKey", "newValue");
        });
    }
    
    @Test
    void testToString() {
        SseAuthentication auth = new SseAuthentication("user-111", "Alice Wonder", null);
        
        String toString = auth.toString();
        
        assertTrue(toString.contains("user-111"));
        assertTrue(toString.contains("Alice Wonder"));
    }
}
