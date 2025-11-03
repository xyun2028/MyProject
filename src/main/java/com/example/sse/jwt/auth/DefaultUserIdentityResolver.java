package com.example.sse.jwt.auth;

import com.example.sse.jwt.config.SseJwtProperties;

import java.util.Map;

public class DefaultUserIdentityResolver implements UserIdentityResolver {
    
    private final SseJwtProperties properties;
    
    public DefaultUserIdentityResolver(SseJwtProperties properties) {
        this.properties = properties;
    }
    
    @Override
    public String resolveUserId(Map<String, Object> claims) {
        String claimName = properties.getUserIdClaim();
        Object userId = claims.get(claimName);
        
        if (userId == null) {
            throw new IllegalStateException(
                "User ID claim '" + claimName + "' not found in JWT token");
        }
        
        return userId.toString();
    }
}
