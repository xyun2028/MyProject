package com.example.sse.jwt.auth;

import com.example.sse.jwt.config.SseJwtProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DefaultUserIdentityResolverTest {
    
    private SseJwtProperties properties;
    private DefaultUserIdentityResolver resolver;
    
    @BeforeEach
    void setUp() {
        properties = new SseJwtProperties();
        resolver = new DefaultUserIdentityResolver(properties);
    }
    
    @Test
    void testResolveUserIdFromDefaultClaim() {
        Map<String, Object> claims = new HashMap<>();
        claims.put("sub", "user-123");
        
        String userId = resolver.resolveUserId(claims);
        
        assertEquals("user-123", userId);
    }
    
    @Test
    void testResolveUserIdFromCustomClaim() {
        properties.setUserIdClaim("userId");
        resolver = new DefaultUserIdentityResolver(properties);
        
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", "custom-user-456");
        
        String userId = resolver.resolveUserId(claims);
        
        assertEquals("custom-user-456", userId);
    }
    
    @Test
    void testResolveUserIdMissingClaim() {
        Map<String, Object> claims = new HashMap<>();
        
        assertThrows(IllegalStateException.class, () -> {
            resolver.resolveUserId(claims);
        });
    }
    
    @Test
    void testResolveUserName() {
        Map<String, Object> claims = new HashMap<>();
        claims.put("name", "John Doe");
        
        String userName = resolver.resolveUserName(claims);
        
        assertEquals("John Doe", userName);
    }
    
    @Test
    void testResolveUserNameMissing() {
        Map<String, Object> claims = new HashMap<>();
        
        String userName = resolver.resolveUserName(claims);
        
        assertNull(userName);
    }
}
