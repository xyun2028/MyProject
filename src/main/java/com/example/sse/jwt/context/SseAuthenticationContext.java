package com.example.sse.jwt.context;

public class SseAuthenticationContext {
    
    private static final ThreadLocal<SseAuthentication> context = new ThreadLocal<>();
    
    public static void set(SseAuthentication authentication) {
        context.set(authentication);
    }
    
    public static SseAuthentication get() {
        return context.get();
    }
    
    public static void clear() {
        context.remove();
    }
}
