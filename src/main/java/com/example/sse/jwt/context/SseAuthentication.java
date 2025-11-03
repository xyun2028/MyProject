package com.example.sse.jwt.context;

import java.util.Collections;
import java.util.Map;

public class SseAuthentication {
    
    private final String userId;
    private final String userName;
    private final Map<String, Object> claims;
    
    public SseAuthentication(String userId, String userName, Map<String, Object> claims) {
        this.userId = userId;
        this.userName = userName;
        this.claims = claims != null ? Collections.unmodifiableMap(claims) : Collections.emptyMap();
    }
    
    public String getUserId() {
        return userId;
    }
    
    public String getUserName() {
        return userName;
    }
    
    public Map<String, Object> getClaims() {
        return claims;
    }
    
    public Object getClaim(String name) {
        return claims.get(name);
    }
    
    @Override
    public String toString() {
        return "SseAuthentication{" +
                "userId='" + userId + '\'' +
                ", userName='" + userName + '\'' +
                '}';
    }
}
