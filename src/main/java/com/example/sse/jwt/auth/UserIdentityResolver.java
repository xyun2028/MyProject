package com.example.sse.jwt.auth;

import java.util.Map;

public interface UserIdentityResolver {
    
    String resolveUserId(Map<String, Object> claims);
    
    default String resolveUserName(Map<String, Object> claims) {
        return (String) claims.get("name");
    }
}
