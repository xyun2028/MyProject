package com.example.sse.jwt.sample;

import com.example.sse.jwt.context.SseAuthentication;
import com.example.sse.jwt.context.SseAuthenticationContext;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/sse")
public class SampleSseController {
    
    private final ScheduledExecutorService executor = Executors.newScheduledThreadPool(1);
    
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter streamEvents() {
        SseAuthentication auth = SseAuthenticationContext.get();
        String userId = auth.getUserId();
        String userName = auth.getUserName();
        
        SseEmitter emitter = new SseEmitter(Long.MAX_VALUE);
        
        emitter.onCompletion(() -> System.out.println("SSE completed for user: " + userId));
        emitter.onTimeout(() -> System.out.println("SSE timeout for user: " + userId));
        emitter.onError((ex) -> System.out.println("SSE error for user: " + userId));
        
        executor.scheduleAtFixedRate(() -> {
            try {
                SseEmitter.SseEventBuilder event = SseEmitter.event()
                    .name("message")
                    .id(String.valueOf(System.currentTimeMillis()))
                    .data("Hello " + userName + " (ID: " + userId + ")");
                
                emitter.send(event);
            } catch (IOException e) {
                emitter.completeWithError(e);
            }
        }, 0, 1, TimeUnit.SECONDS);
        
        return emitter;
    }
    
    @GetMapping("/user-info")
    public UserInfo getUserInfo() {
        SseAuthentication auth = SseAuthenticationContext.get();
        
        return new UserInfo(
            auth.getUserId(),
            auth.getUserName(),
            (String) auth.getClaim("email"),
            auth.getClaims()
        );
    }
    
    static class UserInfo {
        private final String userId;
        private final String userName;
        private final String email;
        private final Object allClaims;
        
        public UserInfo(String userId, String userName, String email, Object allClaims) {
            this.userId = userId;
            this.userName = userName;
            this.email = email;
            this.allClaims = allClaims;
        }
        
        public String getUserId() {
            return userId;
        }
        
        public String getUserName() {
            return userName;
        }
        
        public String getEmail() {
            return email;
        }
        
        public Object getAllClaims() {
            return allClaims;
        }
    }
}
